/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.OfflineReplayHooks
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.after
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.method
import app.reseam.patch.points

internal fun PatchRuntime.prepareShuffleRequestBinding(
    handler: MethodTarget, command: String, request: String,
): () -> Unit {
    val call = handler.method.instructions.filter { it.opcode == Opcode.INVOKE_INTERFACE }.mapNotNull { it.methodRef }
        .single { it.returnType == "V" && it.parameterTypes.size == 2 && it.parameterTypes.first() == command }
    val controller = method("Music offline shuffle request owner") {
        returns("V")
        params(*call.parameterTypes.toTypedArray())
        custom {
            val builders = instructions.filter { it.opcode == Opcode.IPUT_OBJECT }.mapNotNull { step ->
                step.fieldRef?.takeIf { it.fieldType == command }?.definingClass
            }.toSet()
            instructions.count { step ->
                step.opcode == Opcode.INVOKE_VIRTUAL && step.methodRef?.let {
                    it.definingClass in builders && it.parameterTypes.isEmpty() && it.returnType == request
                } == true
            } == 1
        }
    }
    val builders = controller.method.instructions.filter { it.opcode == Opcode.IPUT_OBJECT }.mapNotNull { step ->
        step.fieldRef?.takeIf { it.fieldType == command }?.definingClass
    }.toSet()
    val result = controller.points {
        opcode(Opcode.INVOKE_VIRTUAL)
        where { methodRef?.let { it.definingClass in builders && it.parameterTypes.isEmpty() && it.returnType == request } == true }
    }.all.single().next { opcode(Opcode.MOVE_RESULT_OBJECT) }.captureAs("savedShuffleRequest", request)
    return { result.after { OfflineReplayHooks.bindShuffleRequest(capture("savedShuffleRequest")) } }
}
