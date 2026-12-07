/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 *
 * The seam and the hook follow Morphe's split of the Chapters and 'In this video' buttons:
 * https://github.com/MorpheApp/morphe-patches/commit/a43dad0
 */
package app.morphe.patches.youtube.player.seekbar

import app.morphe.extension.youtube.patches.bindings.TimeBarEntryPointPatch
import app.reseam.patch.MethodTarget
import app.reseam.patch.PointTarget
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.writers
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val TEXT_UTILS = "Landroid/text/TextUtils;"

/** The registers of an `invoke-static` hook are four bits wide. */
private const val MAX_HOOK_REGISTER = 15

/** How many instructions after the load of the button the call that sets its visibility may come. */
private const val SET_VISIBILITY_WINDOW = 6

/**
 * Sets the visibility of the button beside the timestamp, which opens the chapters or, for a video
 * without chapters, "In this video". The app shows one of the two with that button, so the visibility
 * call is where each kind can be hidden on its own.
 */
private val visibilityMethods = methods("time bar entry point visibility") {
    returns("V")
    params("Z")
    calls { owner(TEXT_UTILS); name("isEmpty") }
}

/**
 * The two instructions of the visibility method that the hook needs.
 *
 * @property isChapterResult The `move-result` of the check for chapters.
 * @property setVisibility The call that sets the visibility of the button.
 */
internal class TimeBarEntryPointSeam(val isChapterResult: Int, val setVisibility: Int)

/**
 * Finds the end of the visibility method of YouTube 21.39 and 21.45: the check for chapters, the load of
 * the button, and the one call that sets the visibility of the button before the method returns. The call
 * that follows the result of the check for chapters is the visibility of the button itself. YouTube 20.05 and
 * 21.13 have no such call: they toggle the chapter title and "In this video" separately and leave the
 * button in place, or update it only behind a flag.
 *
 * @param owner The class of the method, which declares the check for chapters and the field of the button.
 * @return The seam, or null when the method does not end that way or more than one place does.
 */
internal fun findTimeBarEntryPointSeam(code: List<Instruction>, owner: String): TimeBarEntryPointSeam? {
    val firstTextCheck = code.indexOfFirst { it.methodRef.isTextUtilsIsEmpty() }
    if (firstTextCheck < 0) return null

    return (firstTextCheck + 1 until code.size).mapNotNull { seamAfter(code, owner, it) }.singleOrNull()
}

private fun MethodRef?.isTextUtilsIsEmpty() =
    this != null && definingClass == TEXT_UTILS && name == "isEmpty"

/** The seam that starts with the call at [check], when that call is the check for chapters. */
private fun seamAfter(code: List<Instruction>, owner: String, check: Int): TimeBarEntryPointSeam? {
    val checkCall = code[check].methodRef ?: return null
    if (checkCall.definingClass != owner || checkCall.proto != "(Z)Z") return null

    val result = check + 1
    if (code.getOrNull(result)?.opcode != Opcode.MOVE_RESULT) return null

    val buttonLoad = code.getOrNull(result + 1) ?: return null
    if (buttonLoad.opcode != Opcode.IGET_OBJECT || buttonLoad.fieldRef?.definingClass != owner) return null

    val setVisibility = (result + 2..result + 1 + SET_VISIBILITY_WINDOW).firstOrNull { index ->
        code.getOrNull(index)?.setsVisibilityOf(buttonLoad.regA) == true
    } ?: return null
    if (code.getOrNull(setVisibility + 1)?.opcode != Opcode.RETURN_VOID) return null

    return TimeBarEntryPointSeam(result, setVisibility)
}

/** Whether this is the call that sets the visibility of the button, which is its receiver. */
private fun Instruction.setsVisibilityOf(button: Int?): Boolean =
    opcode == Opcode.INVOKE_VIRTUAL && methodRef?.proto == "(ZZ)V" && invokeRegisters?.firstOrNull() == button

/**
 * Whether the hook can read the result of the check for chapters at the call that sets the visibility:
 * its register fits an `invoke-static` and no other instruction can have written it on the way there.
 *
 * @param writers The indices of the instructions that can write the register at the given index, or null when
 * they are unknown.
 */
internal fun canHookTimeBarEntryPoint(
    code: List<Instruction>,
    seam: TimeBarEntryPointSeam,
    writers: (index: Int, register: Int) -> List<Int>?,
): Boolean {
    val isChapterRegister = code[seam.isChapterResult].regA ?: return false

    return isChapterRegister <= MAX_HOOK_REGISTER &&
        writers(seam.setVisibility, isChapterRegister) == listOf(seam.isChapterResult)
}

private fun MethodTarget.pointAt(index: Int): PointTarget {
    val instruction = method.instructions[index]

    return points { where { this == instruction } }.all.single { it.index == index }
}

/**
 * Installs the hook of the "Hide Chapters button" and "Hide 'In this video' button" switches. The extension
 * decides the visibility right before the call, so that every path of the method goes through it.
 *
 * @return False when this version has no such button visibility call or the check for chapters cannot reach
 * it, and nothing was changed.
 */
internal fun installTimeBarEntryPointButtons(): Boolean {
    val (target, seam) = visibilityMethods.all.mapNotNull { candidate ->
        findTimeBarEntryPointSeam(candidate.method.instructions, candidate.owner)?.let { candidate to it }
    }.singleOrNull() ?: return false

    val canHook = canHookTimeBarEntryPoint(target.method.instructions, seam) { index, register ->
        target.method.writers(index, register)?.takeUnless { it.fromEntry }?.indices
    }
    if (!canHook) return false

    target.pointAt(seam.isChapterResult)
        .captureAs("isChapter")
        .next { invokeVirtual { returns("V"); params("Z", "Z") } }
        .also { check(it.index == seam.setVisibility) { "The visibility of the button is set by another call" } }
        .captureArgumentAs("show", 1)
        .before {
            capture("show").assign(TimeBarEntryPointPatch.showTimeBarEntryPoint(capture("show"), capture("isChapter")))
        }

    return true
}
