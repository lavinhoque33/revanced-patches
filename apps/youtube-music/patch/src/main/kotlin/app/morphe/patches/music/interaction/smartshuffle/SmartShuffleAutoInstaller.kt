/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 * Written by lavinhoque33, 2026-11-26.
 */
package app.morphe.patches.music.interaction.smartshuffle

import app.morphe.extension.music.patches.smartshuffle.bindings.SmartShuffleAuto
import app.morphe.patches.music.utils.queue.NativeQueueAbi
import app.morphe.patches.music.utils.queue.LIST
import app.morphe.patches.music.utils.queue.classOf
import app.morphe.patches.music.utils.queue.containsInOrder
import app.morphe.patches.music.utils.queue.implementsType
import app.morphe.patches.music.utils.queue.target
import app.reseam.patch.PatchRuntime
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.redirectTo
import app.reseam.patch.types.MethodRef

private const val COMPAT_ITEM = "Landroid/support/v4/media/session/MediaSessionCompat\$QueueItem;"
private const val COMPAT_DESCRIPTION = "Landroid/support/v4/media/MediaDescriptionCompat;"
private const val FRAMEWORK_ITEM = "Landroid/media/session/MediaSession\$QueueItem;"
private const val FRAMEWORK_DESCRIPTION = "Landroid/media/MediaDescription;"
private const val SESSION = "Landroid/media/session/MediaSession;"
private const val BLUETOOTH_METADATA_LOG = "BT metadata: Set playing queue item: %s, %s, %s"
private const val SET_QUEUE_PATHS = 2

private val SET_QUEUE = MethodRef(SESSION, "setQueue", "($LIST)V")
private val COMPAT_CONSTRUCTOR = MethodRef(COMPAT_ITEM, "<init>", "($FRAMEWORK_ITEM${COMPAT_DESCRIPTION}J)V")
private val FRAMEWORK_CONSTRUCTOR = MethodRef(FRAMEWORK_ITEM, "<init>", "(${FRAMEWORK_DESCRIPTION}J)V")

private val NativeAutoQueueFingerprint = method("SmartShuffleNativeAutoQueueFingerprint") {
    returns("V")
    params()
    strings(BLUETOOTH_METADATA_LOG)
    calls { owner(COMPAT_ITEM); name("<init>") }
}

private val PlatformAutoQueueCandidates = methods("SmartShufflePlatformAutoQueueCandidates") {
    returns("V")
    calls { owner(SESSION); name("setQueue") }
    calls { owner(FRAMEWORK_ITEM); name("<init>") }
}

/**
 * Resolves only. The outer patch gates versions and installs this together with the other required hooks.
 *
 * The native builder passes the persistent occurrence id of the native item into the compat queue item, and the
 * platform publisher copies that id into the framework queue item. Only the final platform publication is
 * projected: the compat state, the media ids and the native commands stay unchanged.
 */
internal fun PatchRuntime.resolveSmartShuffleAuto(queue: NativeQueueAbi): () -> Unit {
    val nativeBuilder = NativeAutoQueueFingerprint.method
    verifyAutoOccurrence(nativeBuilder, queue.item.persistentId)

    val publisher = PlatformAutoQueueCandidates.all.map { it.method }.single { method ->
        method.containsInOrder({ it.methodRef == SET_QUEUE }, { it.methodRef == FRAMEWORK_CONSTRUCTOR },
            { it.methodRef == SET_QUEUE })
    }
    verifyPlatformOccurrence(publisher)
    val calls = publisher.instructions.indices.filter { publisher.instructions[it].methodRef == SET_QUEUE }
    check(calls.size == SET_QUEUE_PATHS) { "Smart Shuffle Auto requires both null and populated queue publication paths" }

    return {
        publisher.target().points { where { methodRef == SET_QUEUE } }.all.forEach { it.redirectTo(SmartShuffleAuto.publish) }
    }
}

/** Verifies that the compat constructor receives the same native persistent occurrence the manager reads. */
private fun PatchRuntime.verifyAutoOccurrence(builder: Method, persistentId: Method) {
    val code = builder.instructions
    val constructorIndex = code.indices.single { code[it].methodRef == COMPAT_CONSTRUCTOR }
    check(constructorIndex >= 3) { "Smart Shuffle Auto occurrence construction is incomplete" }

    // The result of the native getter ends in the constructor's long argument. Newer versions no longer
    // keep an instruction between them, so look for it instead of relying on a fixed distance.
    val occurrenceRegister = code[constructorIndex].invokeRegisters?.getOrNull(3)
    val resultIndex = (constructorIndex - 1 downTo constructorIndex - 3).firstOrNull {
        code[it].opcode == Opcode.MOVE_RESULT_WIDE && code[it].regA == occurrenceRegister
    } ?: error("Smart Shuffle Auto occurrence is not passed unchanged to the compat queue item")

    val identity = code[resultIndex - 1].methodRef ?: error("Smart Shuffle Auto has no native occurrence getter")
    check(identity.name == persistentId.name && identity.returnType == "J" && identity.parameterTypes.isEmpty() &&
        implementsType(identity.definingClass, persistentId.owner)) {
        "Smart Shuffle Auto queue IDs do not match native persistent occurrences"
    }
}

/** Verifies that the framework queue ids are copied from the compat constructor's original long id field. */
private fun PatchRuntime.verifyPlatformOccurrence(publisher: Method) {
    val compatConstructor = classOf(COMPAT_ITEM).methods.single {
        it.name == COMPAT_CONSTRUCTOR.name && it.proto == COMPAT_CONSTRUCTOR.proto
    }
    val storedId = compatConstructor.instructions.single { it.opcode == Opcode.IPUT_WIDE }.fieldRef
        ?: error("Smart Shuffle Auto compat occurrence storage is missing")

    val code = publisher.instructions
    val constructorIndex = code.indices.single { code[it].methodRef == FRAMEWORK_CONSTRUCTOR }
    check(constructorIndex >= 3) { "Smart Shuffle Auto platform occurrence construction is incomplete" }

    val source = code[constructorIndex - 3]
    check(source.opcode == Opcode.IGET_WIDE && source.fieldRef == storedId &&
        source.regA == code[constructorIndex].invokeRegisters?.getOrNull(2)) {
        "Smart Shuffle Auto platform occurrence does not preserve the native compat ID"
    }
}
