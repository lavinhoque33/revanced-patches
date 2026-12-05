/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3471
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.misc.audiovideoswitch

import app.morphe.extension.music.patches.misc.bindings.AutoSongVersionPatch
import app.morphe.extension.music.patches.misc.bindings.EnableAudioVideoSwitchPatch
import app.morphe.patches.music.utils.queue.decode
import app.morphe.patches.music.utils.queue.installQueueConstructorCapture
import app.morphe.patches.music.utils.queue.target
import app.reseam.patch.CodeScope
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass

private const val ACCESS = $$"Lapp/morphe/extension/music/patches/misc/EnableAudioVideoSwitchPatch$QueueAccess;"
private const val LISTENER = $$"Lapp/morphe/extension/music/patches/misc/AutoSongVersionPatch$QueueListener;"

internal fun PatchRuntime.installAudioVideoSwitchQueue(queue: AudioVideoQueueAbi) {
    val manager = queue.manager.target()
    val storage = queue.storage
    fun CodeScope.store() = thisObject.field(storage.field)
    fun CodeScope.primaryLane() = store().call(storage.lane.target(), int(0))

    manager.classDef.addInterface(ACCESS)
    manager.addMethod("patch_atvEnqueue", "([B)V") {
        thisObject.call(queue.enqueue.target(), decode(queue.command, param(0)))
        returnVoid()
    }
    manager.addMethod("patch_atvExecutor", "()Ljava/util/concurrent/Executor;") {
        returnValue(thisObject.field(queue.executor))
    }
    manager.addMethod("patch_atvCurrentIndex", "()I") {
        returnValue(store().call(storage.currentIndex.target()))
    }
    manager.addMethod("patch_atvItems", "()[Ljava/lang/Object;") {
        returnValue(store().call(storage.items.target(), int(0))
            .callInterface("Ljava/util/List;", "toArray", "()[Ljava/lang/Object;"))
    }
    manager.addMethod("patch_atvVideoId", "(Ljava/lang/Object;)Ljava/lang/String;") {
        returnValue(param(0).cast(queue.videoId.owner).call(queue.videoId.target()))
    }
    manager.addMethod("patch_atvRemove", "(Ljava/lang/Object;)V") {
        thisObject.call(queue.remove.target(), param(0).cast(queue.itemType))
        returnVoid()
    }
    manager.addMethod("patch_atvMove", "(II)V") {
        primaryLane().call(storage.laneMove.target(), param(0), param(1))
        returnVoid()
    }
    manager.addMethod("patch_atvPrimaryLane", "()Ljava/lang/Object;") { returnValue(primaryLane()) }
    manager.addMethod("patch_atvAddListener", "(Ljava/lang/Object;Ljava/lang/Object;)V") {
        param(0).cast(storage.laneType).call(storage.attachListener.target(), param(1).cast(storage.listenerType))
        returnVoid()
    }
    manager.addMethod("patch_atvLocal", "()Z") {
        whenEqual(store().call(storage.mode.target()), staticField(storage.localMode)) { returnTrue() }
        returnFalse()
    }

    val listener = klass(LISTENER)
    listener.classDef.addInterface(storage.listenerType)
    val callbacks = klass(storage.listenerType).classDef.methods.filter { AccessFlags.ABSTRACT.isSet(it.info.accessFlags) }
    callbacks.forEach { callback ->
        listener.addMethod(callback.name, callback.proto) {
            AutoSongVersionPatch.onQueueChanged()
            when (callback.returnType.first()) {
                'V' -> returnVoid()
                'L', '[' -> returnValue(nullObject)
                'J' -> returnValue(long(0))
                'D' -> returnValue(double(0.0))
                'F' -> returnValue(float(0f))
                'Z' -> returnFalse()
                else -> returnValue(int(0))
            }
        }
    }
    installQueueConstructorCapture(queue.constructor) { EnableAudioVideoSwitchPatch.capture(thisObject) }
}
