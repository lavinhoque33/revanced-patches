/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.utils.queue

import app.morphe.extension.music.patches.jam.bindings.NativeQueueHooks
import app.morphe.patches.music.misc.androidauto.expose
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.playservice.is_9_00_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.reseam.patch.CodeScope
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.patch

private const val ACCESS = $$"Lapp/morphe/extension/music/patches/jam/YouTubeMusicBridge$QueueAccess;"
private const val METADATA_ACCESS = $$"Lapp/morphe/extension/music/patches/jam/YouTubeMusicBridge$MetadataAccess;"
private const val FUTURE = "Ljava/util/concurrent/Future;"
private const val OBJECT_ARRAY = "[Ljava/lang/Object;"

/**
 * The native queue of YouTube Music 9.00 and newer, resolved by [nativeQueueBridgePatch]. Null while that
 * patch has not run, on older versions and when the queue could not be resolved.
 */
internal var nativeQueue: NativeQueueAbi? = null
    private set

/**
 * Gives other patches access to the native queue without a feature on top of it. It adds only the
 * queue operations manager's accessors and three hooks, which pass through until a feature registers as
 * the owner of the queue at runtime. It edits no manifest or resource, so it also applies when mounted.
 *
 * Patches depending on it read [nativeQueue]: null means the queue is unavailable and they must install
 * none of their own hooks.
 */
val nativeQueueBridgePatch = patch {
    dependsOn(sharedExtensionPatch, versionCheckPatch)

    execute {
        nativeQueue = null

        if (!is_9_00_or_greater) {
            return@execute log.warn("The native queue bridge requires YouTube Music 9.00 or newer. Skipping.")
        }

        val queue = try {
            resolveNativeQueue()
        } catch (error: Exception) {
            val reason = "${error.message} (${error.resolverLine()})"
            return@execute log.warn("The native queue bridge could not resolve the queue: $reason. Skipping.")
        }

        installNativeQueueBridge(queue)
        nativeQueue = queue
    }
}

private fun PatchRuntime.installNativeQueueBridge(queue: NativeQueueAbi) {
    val manager = queue.manager.target()
    val storage = queue.storage
    fun CodeScope.store() = thisObject.field(storage.field)
    fun CodeScope.toArray(list: app.reseam.patch.ValueRef) =
        list.callInterface(LIST, "toArray", "()$OBJECT_ARRAY")

    manager.classDef.addInterface(ACCESS)

    manager.addMethod("patch_jamEnqueue", "([B)V") {
        NativeQueueHooks.beginLocal()
        thisObject.call(queue.enqueue.target(), decode(queue.command, param(0)))
        NativeQueueHooks.endLocal()
        returnVoid()
    }
    manager.addMethod("patch_jamLocalEnqueue", "($OBJECT)V") {
        NativeQueueHooks.beginLocal()
        thisObject.call(queue.enqueue.target(), param(0).cast(queue.command.type))
        NativeQueueHooks.endLocal()
        returnVoid()
    }
    manager.addMethod("patch_jamExecutor", "()Ljava/util/concurrent/Executor;") {
        returnValue(thisObject.field(queue.executor))
    }
    manager.addMethod("patch_jamLaneItems", "(I)$OBJECT_ARRAY") {
        returnValue(toArray(store().call(storage.items.target(), param(0))))
    }
    manager.addMethod("patch_jamCurrent", "()I") {
        returnValue(store().call(storage.currentIndex.target()))
    }
    manager.addMethod("patch_jamLocal", "()Z") {
        whenEqual(store().call(storage.mode.target()), staticField(storage.localMode)) { returnTrue() }
        returnFalse()
    }
    manager.addMethod("patch_jamVideoId", "($OBJECT)$STRING") {
        returnValue(param(0).cast(queue.item.videoId.owner).call(queue.item.videoId.target()))
    }
    manager.addMethod("patch_jamItemId", "($OBJECT)J") {
        returnValue(param(0).cast(queue.item.persistentId.owner).call(queue.item.persistentId.target()))
    }
    manager.addMethod("patch_jamRemoveItem", "($OBJECT)V") {
        NativeQueueHooks.beginLocal()
        thisObject.call(queue.remove.target(), param(0).cast(queue.item.type))
        NativeQueueHooks.endLocal()
        returnVoid()
    }
    manager.addMethod("patch_jamRequestMenu", "([B)$FUTURE") {
        val request = decode(queue.command, param(0))
        val dispatcher = thisObject.field(queue.menu.dispatcher)
        val executor = thisObject.field(queue.executor)
        returnValue(dispatcher.call(queue.menu.dispatch.target(), request, executor).cast(FUTURE))
    }
    manager.addMethod("patch_jamMenuItems", "($OBJECT)$OBJECT_ARRAY") {
        val items = param(0).cast(queue.menu.responseType).field(queue.menu.responseItems)
        returnValue(toArray(items))
    }
    manager.addMethod("patch_jamRefreshDisplay", "()V") {
        thisObject.field(queue.primary.managerField).call(queue.primary.refresh.target())
        returnVoid()
    }
    manager.addMethod("patch_jamRefreshAutoplay", "()V") {
        thisObject.field(queue.autoplay.managerField).call(queue.autoplay.refresh.target())
        returnVoid()
    }
    // 9.49+ declares the handler private, and the manager reads it from another class.
    expose(queue.primary.handler)
    manager.addMethod("patch_jamViewThread", "(Ljava/lang/Runnable;)V") {
        val handler = thisObject.field(queue.primary.managerField).field(queue.primary.handler)
        handler.callVirtual("Landroid/os/Handler;", "post", "(Ljava/lang/Runnable;)Z", param(0))
        returnVoid()
    }

    installMetadataAccess(queue.item)

    queue.enqueue.target().before {
        whenTrue(NativeQueueHooks.claims()) {
            val command = param(0).callVirtual(queue.command.type, "toByteArray", "()[B")
            whenTrue(NativeQueueHooks.offer(thisObject.cast(ACCESS), command)) { returnVoid() }
        }
    }
    queue.remove.target().before {
        whenTrue(NativeQueueHooks.removes(param(0))) { returnVoid() }
    }
    installQueueConstructorCapture(queue.constructor) { NativeQueueHooks.captured(thisObject.cast(ACCESS)) }
}

/** Gives the queue items the title and the artist, which the queue manager itself cannot read. */
private fun PatchRuntime.installMetadataAccess(item: QueueItemAbi) {
    concreteImplementationsOf(item.metadataType).forEach { implementation ->
        val target = implementation.target()
        target.classDef.addInterface(METADATA_ACCESS)
        target.addMethod("patch_jamTitle", "()$STRING") { returnValue(thisObject.call(item.title.target())) }
        target.addMethod("patch_jamArtist", "()$STRING") { returnValue(thisObject.call(item.artist.target())) }
    }
}

/** Where in the resolver the failure happened, so a warning from an unknown app version is actionable. */
private fun Throwable.resolverLine(): String {
    val frames = stackTrace.filter { it.fileName == "NativeQueueAbi.kt" }
    if (frames.isEmpty()) return "unknown location"

    return frames.take(MAX_RESOLVER_FRAMES).joinToString(" < ") { "${it.methodName}:${it.lineNumber}" }
}

private const val MAX_RESOLVER_FRAMES = 3
