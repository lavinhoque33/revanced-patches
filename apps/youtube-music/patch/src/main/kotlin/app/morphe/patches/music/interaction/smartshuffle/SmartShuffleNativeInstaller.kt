/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 * Written by lavinhoque33, 2026-11-15.
 */
package app.morphe.patches.music.interaction.smartshuffle

import app.morphe.extension.music.patches.smartshuffle.bindings.SmartShuffleNative
import app.morphe.patches.music.interaction.playlisttracktap.CommandResolverFingerprint
import app.morphe.patches.music.utils.queue.LIST
import app.morphe.patches.music.utils.queue.NativeQueueAbi
import app.morphe.patches.music.utils.queue.OBJECT
import app.morphe.patches.music.utils.queue.classOf
import app.morphe.patches.music.utils.queue.concreteImplementationsOf
import app.morphe.patches.music.utils.queue.decode
import app.morphe.patches.music.utils.queue.installQueueConstructorCapture
import app.morphe.patches.music.utils.queue.interfaceClosure
import app.morphe.patches.music.utils.queue.resolveIsolatedMenuLookup
import app.morphe.patches.music.utils.queue.target
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef

private const val ACCESS = $$"Lapp/morphe/extension/music/patches/smartshuffle/SmartShuffleNative$Access;"
private const val CALLBACK = $$"Lapp/morphe/extension/music/patches/smartshuffle/SmartShuffleNative$Callback;"
private const val OCCURRENCE = $$"Lapp/morphe/extension/music/patches/smartshuffle/SmartShuffleNative$Occurrence;"
private const val COMMAND = $$"Lapp/morphe/extension/music/patches/smartshuffle/SmartShuffleNative$CommandAccess;"
private const val FUTURE = "Ljava/util/concurrent/Future;"
private const val COLLECTION = "Ljava/util/Collection;"
private const val STRING = "Ljava/lang/String;"
private const val PLAY_NEXT = "PLAY_NEXT"
private const val REPLACE_QUEUE_CONTENTS = "replaceQueueContents"
private const val REPLACE_PARAMETERS = 4
private const val DESCRIPTOR_DIAGNOSTIC =
    "PlaybackStartDescriptor:\n  VideoId:%s\n  PlaylistId:%s\n  Index:%d\n  VideoIds:%s"

/** The native queue members only Smart Shuffle needs, on top of the ones [NativeQueueAbi] shares with Jam. */
private class SmartNative(
    val playNext: FieldRef,
    val descriptorGetter: Method,
    val playlistId: Method,
    val storageMethods: List<Method>,
    val model: FieldRef,
    val replacement: Method,
    val refreshMethods: List<Method>,
    val resolver: Method,
    val nativeDispatch: Method,
)

/** The native play-next mode: the last mode constant that the callback constructor reads before it names it. */
private fun PatchRuntime.resolvePlayNext(queue: NativeQueueAbi): FieldRef {
    val constructor = queue.callback.constructor
    val modeType = constructor.parameterTypes[1]
    val code = constructor.instructions
    val label = code.indexOfFirst { it.stringValue == PLAY_NEXT }
    check(label >= 0) { "Native Play-next mode is missing" }

    return code.take(label).mapNotNull { it.fieldRef }.last { it.definingClass == modeType && it.fieldType == modeType }
}

private val DescriptorFingerprint = method("SmartShuffleDescriptorFingerprint") {
    stringsStartingWith("PlaybackStartDescriptor:")
}

/** The descriptor getter of a queue item and the getter of the playlist that the descriptor starts from. */
private fun PatchRuntime.resolvePlaylistSource(queue: NativeQueueAbi): Pair<Method, Method> {
    val diagnostic = DescriptorFingerprint.method
    // Music 9.50 appends another `%s` to the format, so the diagnostic is matched by its prefix.
    check(diagnostic.instructions.any { it.stringValue?.startsWith(DESCRIPTOR_DIAGNOSTIC) == true }) {
        "Native playback descriptor diagnostic changed"
    }
    val descriptorType = diagnostic.owner
    val sourceCalls = diagnostic.instructions.mapNotNull { it.methodRef }.filter {
        it.definingClass == descriptorType && it.returnType == STRING && it.parameterTypes.isEmpty()
    }
    check(sourceCalls.size == 2) { "Native playback playlist source is ambiguous" }
    val playlistCall = sourceCalls[1]
    val playlistId = classOf(descriptorType).methods.single { it.name == playlistCall.name && it.proto == playlistCall.proto }
    val getter = interfaceClosure(queue.item.type).mapNotNull { bytecode.findClass(it) }.flatMap { it.methods }.single {
        it.parameterTypes.isEmpty() && it.returnType == descriptorType
    }

    return getter to playlistId
}

/**
 * Resolves the native queue pieces of Smart Shuffle without changing anything and returns the installer.
 * The native callback, the lookup, the storage and the command resolver are the ones the queue bridge resolved.
 */
internal fun PatchRuntime.resolveSmartShuffleNative(queue: NativeQueueAbi): () -> Unit {
    val manager = queue.manager.target()
    val storage = queue.storage
    val playNext = resolvePlayNext(queue)
    val (descriptorGetter, playlistId) = resolvePlaylistSource(queue)
    check(queue.callback.responseType == queue.menu.responseType) {
        "The native queue callback does not take the menu lookup response"
    }

    val storageClass = classOf(storage.type)
    val storageMethods = storageClass.methods.filter { method ->
        !method.name.startsWith("<") && method.returnType == "V" && method.instructionCount > 0 &&
            method.instructions.none {
                it.methodRef?.let { call -> call.definingClass == "Ljava/util/Set;" && call.name in SET_MUTATIONS } == true
            }
    }
    val model = storage.currentIndex.instructions.mapNotNull { it.fieldRef }.single { it.definingClass == storage.type }
    val replacement = storageMethods.single { method ->
        method.instructions.any { it.stringValue?.contains(REPLACE_QUEUE_CONTENTS) == true }
    }
    val replaceCall = replacement.instructions.mapNotNull { it.methodRef }.firstOrNull {
        it.parameterTypes.size == REPLACE_PARAMETERS && it.parameterTypes.take(3) == listOf(LIST, LIST, "I")
    } ?: error("Native committed replaceQueueContents operation is unavailable")
    check(replaceCall.returnType == "V" || replaceCall.returnType == "Z") {
        "Native replacement acknowledgement is unavailable"
    }
    val modelWriters = storageMethods.filter { method ->
        method.instructions.any { it.opcode == Opcode.IPUT_OBJECT && it.fieldRef == model }
    }
    check(modelWriters.isNotEmpty()) { "Native queue model replacement is unavailable" }
    val refreshMethods = listOf(queue.primary.refresh, queue.autoplay.refresh)

    val resolver = CommandResolverFingerprint.method
    check(resolver.parameterTypes == listOf(queue.command.type, "Ljava/util/Map;")) {
        "The native command resolver does not take the queue command"
    }
    val nativeDispatch = resolver.classDef.methods.single {
        it.name != "<init>" && it.parameterTypes == listOf(queue.command.type) && it.returnType == "V"
    }
    val installActivityDispatcher = resolveSmartShuffleActivityDispatcher(queue, nativeDispatch)
    val installIsolatedLookup = resolveIsolatedMenuLookup(queue)
    val native = SmartNative(playNext, descriptorGetter, playlistId, storageMethods, model, replacement, refreshMethods,
        resolver, nativeDispatch)

    return {
        installActivityDispatcher()
        installIsolatedLookup()
        installInsertion(queue)
        installManagerAccess(queue, native)
        installOccurrenceAccess(queue)
        installReplacementAcks(native, replaceCall.returnType)
        installChangeNotifications(native)
        installCommandResolver(queue, native)
        SmartShuffleNative.supported.target.alwaysReturn(true)
    }
}

private val SET_MUTATIONS = setOf("add", "remove")

/** The callback commits at the index [SmartShuffleNative.commit] armed for it, and natively otherwise. */
private fun PatchRuntime.installInsertion(queue: NativeQueueAbi) {
    val callback = klass(queue.callback.type)
    val success = queue.callback.success.target()
    val commit = success.point {
        where {
            methodRef?.let {
                it.definingClass == queue.storage.laneType && it.name == "addAll" &&
                    it.parameterTypes == listOf("I", COLLECTION) && it.returnType == "Z"
            } == true
        }
    }
    callback.classDef.addInterface(CALLBACK)
    callback.addMethod("smartSuccess", "($OBJECT)V") {
        thisObject.call(success, param(0).cast(queue.callback.success.parameterTypes.single()))
        returnVoid()
    }
    val receiver = success.reserveLocal("smartCallback", queue.callback.type)
    success.before { local(receiver).assign(thisObject) }
    commit.captureArgumentAs("index", 1, "I").before {
        capture("index").assign(SmartShuffleNative.insertionIndex(local(receiver), capture("index")))
    }
}

/** The manager reads and writes its own native queue for Smart Shuffle, next to the accessors of the bridge. */
private fun PatchRuntime.installManagerAccess(queue: NativeQueueAbi, native: SmartNative) {
    val manager = queue.manager.target()
    val menu = queue.menu
    val callback = queue.callback
    manager.classDef.addInterface(ACCESS)
    manager.addMethod("smartResolve", "([B)$FUTURE") {
        val request = decode(queue.command, param(0))
        val dispatcher = thisObject.field(menu.dispatcher)
        returnValue(dispatcher.call(menu.dispatch.target(), request, thisObject.field(queue.executor)).cast(FUTURE))
    }
    manager.addMethod("smartInsert", "(${OBJECT}I)V") {
        val callbackInstance = newInstance(callback.type, callback.constructor.proto, thisObject,
            staticField(native.playNext))
        SmartShuffleNative.commit(callbackInstance.cast(CALLBACK), param(0), param(1))
        returnVoid()
    }
    manager.addMethod("smartStorage", "()$OBJECT") {
        returnValue(thisObject.field(queue.storage.field))
    }
    manager.addMethod("smartPlaylistId", "($OBJECT)$STRING") {
        val descriptor = param(0).cast(queue.item.type).call(native.descriptorGetter.target())
        whenNull(descriptor) { returnValue(string("")) }
        returnValue(descriptor.call(native.playlistId.target()))
    }
    installQueueConstructorCapture(queue.constructor) { SmartShuffleNative.capture(thisObject.cast(ACCESS)) }
}

/** Each native queue item reports its persistent occurrence id, which tells one row of the queue from another. */
private fun PatchRuntime.installOccurrenceAccess(queue: NativeQueueAbi) {
    concreteImplementationsOf(queue.item.type).forEach { implementation ->
        val item = implementation.target()
        item.classDef.addInterface(OCCURRENCE)
        item.addMethod("smartOccurrenceId", "()J") {
            returnValue(thisObject.call(queue.item.persistentId.target()))
        }
    }
}

/** Acknowledges every committed replacement of the queue contents, which resets the Smart Shuffle generation. */
private fun PatchRuntime.installReplacementAcks(native: SmartNative, replaceResult: String) {
    native.storageMethods.forEach { method ->
        method.target().points { opcode(Opcode.IPUT_OBJECT); where { fieldRef == native.model } }.all.forEach {
            it.captureArgumentAs("store", 0).after { SmartShuffleNative.replaced(capture("store")) }
        }
    }
    val replace = native.replacement.target().point {
        where {
            methodRef?.parameterTypes?.let {
                it.size == REPLACE_PARAMETERS && it.take(3) == listOf(LIST, LIST, "I")
            } == true
        }
    }
    if (replaceResult == "V") {
        replace.after { SmartShuffleNative.replaced(thisObject) }
    } else {
        replace.next { opcode(Opcode.MOVE_RESULT) }.captureAs("updated", "Z").after {
            whenTrue(capture("updated")) { SmartShuffleNative.replaced(thisObject) }
        }
    }
}

/** Native storage and display notifications tell Smart Shuffle that the queue changed; they never activate it. */
private fun installChangeNotifications(native: SmartNative) {
    (native.storageMethods + native.refreshMethods).distinct().forEach { method ->
        method.target().after { SmartShuffleNative.changed() }
    }
}

/** The command resolver is the entry point of the native single-root dispatch, which Smart Shuffle also uses. */
private fun PatchRuntime.installCommandResolver(queue: NativeQueueAbi, native: SmartNative) {
    val resolver = klass(native.resolver.owner)
    resolver.classDef.addInterface(COMMAND)
    resolver.addMethod("smartDispatch", "([B)V") {
        thisObject.call(native.nativeDispatch.target(), decode(queue.command, param(0)))
        returnVoid()
    }
    native.resolver.target().before { SmartShuffleNative.captureDispatcher(thisObject.cast(COMMAND)) }
}
