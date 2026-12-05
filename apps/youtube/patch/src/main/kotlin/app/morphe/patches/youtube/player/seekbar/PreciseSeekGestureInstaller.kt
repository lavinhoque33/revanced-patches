/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.youtube.player.seekbar

import app.morphe.extension.youtube.settings.PlayerSeekbarSettings
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.reseam.patch.before
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.jumps
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.settings.whenEnabled

private val precisionController = methods("precise seek controller") {
    returns("Z")
    params()
    literals(45379021L)
}

private fun precisionTouchConstructor(controller: String) = methods("precise seek touch handler") {
    name("<init>")
    hasParam(controller)
    literals(getResourceId(ResourceType.DIMEN, "vertical_touch_offset_to_start_fine_scrubbing"))
}

private fun precisionMovement(handler: String) = methods("precise seek move") {
    inClass(klass(handler))
    returns("Z")
    params("Landroid/view/MotionEvent;", "J")
    opcode(Opcode.NEG_FLOAT)
}

private val guideReasonEnum = methods("player education reasons") {
    name("<clinit>")
    strings("SPEEDMASTER_FAST_FORWARD", "SEEK_UNDO", "FINE_SCRUBBING")
}

private fun precisionGuide(reason: String) = methods("seek guide dispatcher") {
    returns("V")
    params("Z", reason)
    literals(getResourceId(ResourceType.STRING, "fine_scrubbing_edu_text"))
    custom { !isStatic }
}

internal fun installPreciseSeekGestureSwitch(): Boolean {
    val controller = precisionController.all.singleOrNull()?.owner ?: return false
    val touchHandler = precisionTouchConstructor(controller).all.singleOrNull()?.owner ?: return false
    val movement = precisionMovement(touchHandler).all.singleOrNull() ?: return false
    val closed = movement.points { opcode(Opcode.NEG_FLOAT) }.all.singleOrNull() ?: return false
    val (entry, decline) = movement.method.findPrecisionEntry(controller, closed.index) ?: return false
    val code = movement.method.instructions
    val entryInstruction = code[entry]
    val declineInstruction = code[decline]
    // Match the audited positions, not any other return or guard with the same registers.
    val entryPoint = movement.points { where { this == entryInstruction } }.all.single { it.index == entry }
    val declinePoint = movement.points { where { this == declineInstruction } }.all.single { it.index == decline }

    val reason = guideReasonEnum.all.singleOrNull() ?: return false
    val fineScrubbing = reason.point {
        string("FINE_SCRUBBING")
        then { opcode(Opcode.CONST_4) }
        then { opcode(Opcode.INVOKE_DIRECT) }
        then { opcode(Opcode.SPUT_OBJECT) }
    }.field("fine scrubbing guide reason")
    val guide = precisionGuide(fineScrubbing.type).all.singleOrNull() ?: return false

    entryPoint.before {
        whenEnabled(PlayerSeekbarSettings.disablePreciseSeekingGesture) { jumpTo(declinePoint) }
    }
    guide.before {
        whenTrue(param(0)) {
            whenEqual(param(1), staticField(fineScrubbing)) {
                whenEnabled(PlayerSeekbarSettings.disablePreciseSeekingGesture) { returnVoid() }
            }
        }
    }
    return true
}

private fun Method.findPrecisionEntry(controller: String, closed: Int): Pair<Int, Int>? {
    val code = instructions
    val closedBranch = code.indices.singleOrNull {
        code[it].opcode == Opcode.IF_EQZ && jumps(it)?.branch == closed
    } ?: return null
    if (code.getOrNull(closedBranch - 2)?.methodRef?.name != "ordinal" ||
        code.getOrNull(closedBranch - 1)?.opcode != Opcode.MOVE_RESULT || code.getOrNull(closed + 4)?.opcode != Opcode.IF_LEZ
    ) return null
    val decline = jumps(closed + 4)?.branch ?: return null
    if (code[decline].opcode != Opcode.RETURN) return null
    val update = (closed + 5 until decline).singleOrNull {
        code[it].opcode == Opcode.INVOKE_VIRTUAL &&
            code[it].methodRef?.let { call -> call.definingClass == controller && call.parameterTypes == listOf("F") &&
                call.proto == "(F)Z" } == true
    } ?: return null
    val guard = (update - 2 until update).singleOrNull {
        code[it].opcode == Opcode.IF_EQZ && jumps(it)?.branch == decline
    } ?: return null
    return guard + 1 to decline
}
