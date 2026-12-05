/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3471
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.misc.audiovideoswitch

import app.morphe.patches.music.utils.queue.ProtoAbi
import app.morphe.patches.music.utils.queue.QueueEnqueueFingerprint
import app.morphe.patches.music.utils.queue.QueueStorageAbi
import app.morphe.patches.music.utils.queue.interfaceClosure
import app.morphe.patches.music.utils.queue.resolveProto
import app.morphe.patches.music.utils.queue.resolveStorage
import app.reseam.patch.PatchRuntime
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.ref
import app.reseam.patch.types.FieldRef

internal data class AudioVideoQueueAbi(
    val manager: DexClass,
    val constructor: Method,
    val enqueue: Method,
    val command: ProtoAbi,
    val executor: FieldRef,
    val storage: QueueStorageAbi,
    val remove: Method,
    val itemType: String,
    val videoId: Method,
)

internal fun PatchRuntime.resolveAudioVideoQueue(): AudioVideoQueueAbi {
    val enqueue = QueueEnqueueFingerprint.method
    val manager = enqueue.classDef
    val command = resolveProto(enqueue.parameterTypes.single(), "queue command")
    val constructor = manager.methods.single { it.name == "<init>" }
    val executor = manager.fields.single { it.fieldType == "Ljava/util/concurrent/Executor;" }.ref
    val storage = resolveStorage(manager, enqueue)
    val displays = manager.fields.mapNotNull { field ->
        val members = bytecode.findClass(field.fieldType)?.fields ?: return@mapNotNull null
        if (members.any { it.fieldType == storage.type } && members.any { it.fieldType == storage.laneType } &&
            members.any { it.fieldType == "Landroid/os/Handler;" }) field.ref else null
    }.toSet()
    check(displays.size == 2) { "Missing or ambiguous native queue displays" }
    val remove = manager.methods.single { method ->
        method.returnType == "V" && method.parameterTypes.singleOrNull()?.startsWith("L") == true &&
            method.instructions.mapNotNull { it.fieldRef }.containsAll(displays)
    }
    val itemType = remove.parameterTypes.single()
    val videoId = interfaceClosure(itemType).filter { it != "Ljava/lang/Object;" }.mapNotNull(bytecode::findClass)
        .mapNotNull { owner -> owner.methods.singleOrNull {
            it.parameterTypes.isEmpty() && it.returnType == "Ljava/lang/String;"
        } }.single()
    return AudioVideoQueueAbi(manager, constructor, enqueue, command, executor, storage, remove, itemType, videoId)
}
