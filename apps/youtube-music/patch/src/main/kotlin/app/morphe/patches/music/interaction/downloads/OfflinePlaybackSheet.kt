/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.OfflineReplayHooks
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.points
import app.reseam.patch.reserveLocal

internal fun PatchRuntime.prepareOfflinePlaybackSheet(): () -> Unit {
    val presenter = method("Music offline connection sheet presenter") {
        params()
        returns("V")
        strings("FEmusic_offline")
        custom {
            val ops = instructions.map { it.opcode }.toSet()
            ops.containsAll(listOf(Opcode.SGET_WIDE, Opcode.IPUT_WIDE, Opcode.IPUT_BOOLEAN)) && instructions.any {
                it.opcode == Opcode.INVOKE_INTERFACE && it.methodRef?.proto == "()J"
            }
        }
    }
    val owners = klass(presenter.owner).classDef.instanceFields.mapTo(mutableSetOf()) { it.fieldType }
    val show = presenter.points {
        opcode(Opcode.INVOKE_VIRTUAL)
        where { methodRef?.let { it.definingClass in owners && it.parameterTypes.size == 1 && it.returnType == "V" } == true }
    }.all.single()
    val controller = klass(checkNotNull(show.instruction.methodRef).definingClass)
    val dismiss = controller.classDef.methods.single {
        !it.isStatic && it.name != "<init>" && it.proto == "()V" &&
            it.instructions.map { inst -> inst.opcode }.filterNot { op -> op == Opcode.CHECK_CAST } == listOf(
                Opcode.IGET_OBJECT, Opcode.IGET_OBJECT, Opcode.IF_EQZ, Opcode.INVOKE_VIRTUAL, Opcode.RETURN_VOID,
            )
    }.downloadTarget()
    return {
        controller.classDef.addInterface("${DOWNLOADS_PACKAGE}NoConnectionSheet\$Controller;")
        controller.addMethod("rvxDismiss", "()V") {
            thisObject.call(dismiss)
            returnVoid()
        }
        val receiver = presenter.reserveLocal("offlineConnectionSheet", controller.descriptor)
        show.captureArgumentAs("controller", 0, controller.descriptor).before {
            local(receiver).assign(capture("controller"))
        }
        show.after { OfflineReplayHooks.noConnectionSheetShown(local(receiver)) }
    }
}
