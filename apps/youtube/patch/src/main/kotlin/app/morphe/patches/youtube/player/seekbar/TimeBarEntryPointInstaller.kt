/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 *
 * The seams and the hooks follow Morphe's split of the Chapters and 'In this video' buttons:
 * https://github.com/MorpheApp/morphe-patches/commit/a43dad0
 */
package app.morphe.patches.youtube.player.seekbar

import app.morphe.extension.youtube.patches.bindings.TimeBarEntryPointPatch
import app.morphe.patches.youtube.utils.playservice.is_21_39_or_greater
import app.reseam.patch.ExtMethod
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.writers
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val TEXT_UTILS = "Landroid/text/TextUtils;"
private const val TEXT_VIEW = "Landroid/widget/TextView;"
private const val CHAR_SEQUENCE_SETTER = "(Ljava/lang/CharSequence;)V"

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
 * button in place, or update it only behind a flag. Those two are hooked by [installLegacyTimeBarEntryPoints].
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

// region YouTube 20.05 and 21.13

/** How many instructions may lie between the text of the chapter title and the call that sets its visibility. */
private const val CHAPTER_TITLE_VISIBILITY_WINDOW = 4

/** How many instructions may lie between the content description of "In this video" and its visibility. */
private const val IN_THIS_VIDEO_VISIBILITY_WINDOW = 2

/** The argument of the visibility call `wrapper.visibility(shown, animate)` that holds the flag. */
internal const val VISIBILITY_SHOWN_ARGUMENT = 1

/** The argument of the allocation `Consumer(host, shown, animate, kind)` that holds the flag. */
internal const val CONSUMER_SHOWN_ARGUMENT = 2

private fun Instruction.isTextCall(name: String) = methodRef.let {
    it != null && it.definingClass == TEXT_VIEW && it.name == name && it.proto == CHAR_SEQUENCE_SETTER
}

/** The wrapper of a text view sets its visibility with `(ZZ)V`: shown, animate. */
private fun Instruction.isTextVisibilityCall() = opcode == Opcode.INVOKE_VIRTUAL && methodRef?.proto == "(ZZ)V"

private fun Instruction.isReturn() = opcode == Opcode.RETURN_VOID || opcode == Opcode.RETURN

/**
 * YouTube 20.05 and 21.13: the method that sets the text and the visibility of the chapter title next to the
 * timestamp. It takes whether to animate, checks whether the title is empty, sets its text, and returns right
 * after the call that sets its visibility. On 21.13 the method that sets "In this video" has the same calls,
 * but goes on to call another method after the visibility instead of returning.
 *
 * @return The index of the call that sets the visibility, or null when the method is not that one.
 */
internal fun findLegacyChapterTitleVisibility(code: List<Instruction>): Int? {
    val firstTextCheck = code.indexOfFirst { it.methodRef.isTextUtilsIsEmpty() }
    if (firstTextCheck < 0) return null

    return (firstTextCheck + 1 until code.size).filter { code[it].isTextCall("setText") }
        .mapNotNull { setText -> visibilityReturningAfter(code, setText, CHAPTER_TITLE_VISIBILITY_WINDOW) }
        .distinct().singleOrNull()
}

/** The visibility call within [window] instructions after [start] that the method returns right after. */
private fun visibilityReturningAfter(code: List<Instruction>, start: Int, window: Int): Int? {
    val visibility = (start + 1..start + 1 + window)
        .firstOrNull { code.getOrNull(it)?.isTextVisibilityCall() == true } ?: return null

    return visibility.takeIf { code.getOrNull(visibility + 1)?.isReturn() == true }
}

/**
 * YouTube 20.05: the consumer `accept(Object)` that sets the text and the visibility of "In this video". It reads
 * a flag of the class of the chapter title, [chapterTitleType], before the call that sets the visibility, and
 * returns right after it.
 *
 * @return The index of the call that sets the visibility, or null when the method is not that consumer.
 */
internal fun findLegacyInThisVideoConsumerVisibility(code: List<Instruction>, chapterTitleType: String): Int? {
    val setText = code.indexOfFirst { it.isTextCall("setText") }
    if (setText < 0) return null

    val flag = (setText + 1 until code.size).firstOrNull {
        code[it].opcode == Opcode.IGET_BOOLEAN && code[it].fieldRef?.definingClass == chapterTitleType
    } ?: return null
    val visibility = (flag + 1 until code.size).firstOrNull { code[it].isTextVisibilityCall() } ?: return null

    return visibility.takeIf { code.getOrNull(visibility + 1)?.opcode == Opcode.RETURN_VOID }
}

/**
 * YouTube 21.13: the method of the class of the chapter title that sets the text and the visibility of
 * "In this video". The compiler inlined the consumer of the text view into it and left the allocation of the
 * consumer, `Consumer(host, shown, animate, kind)`, followed by the text, the content description and the
 * visibility.
 *
 * @return The index of the allocation, or null when the method is not that one.
 */
internal fun findLegacyInThisVideoAllocation(code: List<Instruction>): Int? {
    val allocation = code.indexOfFirst {
        it.opcode == Opcode.INVOKE_DIRECT && it.methodRef?.let { ref ->
            ref.name == "<init>" && ref.proto == "(Ljava/lang/Object;ZZI)V"
        } == true
    }
    if (allocation < 0) return null

    val setText = (allocation + 1 until code.size).firstOrNull { code[it].isTextCall("setText") } ?: return null
    val description = (setText + 1 until code.size).firstOrNull { code[it].isTextCall("setContentDescription") }
        ?: return null
    val visibility = (description + 1..description + 1 + IN_THIS_VIDEO_VISIBILITY_WINDOW)
        .firstOrNull { code.getOrNull(it)?.isTextVisibilityCall() == true }

    return allocation.takeIf { visibility != null }
}

private val legacyChapterTitleMethods = methods("legacy time bar chapter title visibility") {
    params("Z")
    calls { owner(TEXT_UTILS); name("isEmpty") }
}

/** A seam of an older version: the method, the call that is given the flag, and the argument that holds it. */
private class LegacySeam(val target: MethodTarget, val index: Int, val shownArgument: Int)

/**
 * Lets the extension veto the `shown` flag that is about to reach the call at the seam, on every path that
 * reaches it. Both calls are of the short invoke form, so the flag is in one of the first 16 registers and
 * the hook reads and writes it in place, also next to the consumer of 21.13 that is not constructed yet.
 */
private fun LegacySeam.hookShown(hook: ExtMethod) {
    target.pointAt(index).captureArgumentAs("show", shownArgument).before {
        capture("show").assign(call(hook, capture("show")))
    }
}

private fun PatchRuntime.findLegacyInThisVideo(chapterTitleType: String): LegacySeam? {
    val inlined = klass(chapterTitleType).methods("legacy In this video of the chapter title") {
        returns("V")
        params("Z")
    }.all.mapNotNull { candidate ->
        findLegacyInThisVideoAllocation(candidate.method.instructions)
            ?.let { LegacySeam(candidate, it, CONSUMER_SHOWN_ARGUMENT) }
    }.singleOrNull()
    if (inlined != null) return inlined

    return methods("legacy In this video consumer") {
        name("accept")
        returns("V")
        params("Ljava/lang/Object;")
        accesses { owner(chapterTitleType); type("Z") }
    }.all.mapNotNull { candidate ->
        findLegacyInThisVideoConsumerVisibility(candidate.method.instructions, chapterTitleType)
            ?.let { LegacySeam(candidate, it, VISIBILITY_SHOWN_ARGUMENT) }
    }.singleOrNull()
}

private fun PatchRuntime.installLegacyTimeBarEntryPoints(): TimeBarEntryPointButtons {
    val chapterTitle = legacyChapterTitleMethods.all.mapNotNull { candidate ->
        findLegacyChapterTitleVisibility(candidate.method.instructions)
            ?.let { LegacySeam(candidate, it, VISIBILITY_SHOWN_ARGUMENT) }
    }.singleOrNull() ?: return TimeBarEntryPointButtons(chapters = false, inThisVideo = false)

    // Both seams are found before either method is changed.
    val inThisVideo = findLegacyInThisVideo(chapterTitle.target.owner)

    chapterTitle.hookShown(TimeBarEntryPointPatch.showTimeBarChapterTitle)
    inThisVideo?.hookShown(TimeBarEntryPointPatch.showTimeBarInThisVideo)

    return TimeBarEntryPointButtons(chapters = true, inThisVideo = inThisVideo != null)
}

// endregion

/** Which of the two switches the app has a hook for. */
internal data class TimeBarEntryPointButtons(val chapters: Boolean, val inThisVideo: Boolean)

/**
 * Installs the hooks of the "Hide Chapters button" and "Hide 'In this video' button" switches. The extension
 * decides the visibility right before the call, so that every path of the method goes through it.
 *
 * YouTube 21.39 and newer have one button that holds either of the two, with one visibility call for both.
 * YouTube 20.05 and 21.13 have one text view for each, which are hooked on their own, so one of the two
 * may be missing from a build. The older hooks are only tried on the versions before 21.39 that have them, so a
 * newer version whose shared button is not found is never given a hook of another shape.
 *
 * @return The switches that were hooked. Nothing was changed for a switch that was not.
 */
internal fun PatchRuntime.installTimeBarEntryPointButtons(): TimeBarEntryPointButtons {
    if (installSharedTimeBarEntryPointButton()) return TimeBarEntryPointButtons(chapters = true, inThisVideo = true)
    if (is_21_39_or_greater) return TimeBarEntryPointButtons(chapters = false, inThisVideo = false)

    return installLegacyTimeBarEntryPoints()
}

/**
 * Installs the hook of the shared button of YouTube 21.39 and newer.
 *
 * @return False when this version has no such button visibility call or the check for chapters cannot reach
 * it, and nothing was changed.
 */
private fun installSharedTimeBarEntryPointButton(): Boolean {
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
