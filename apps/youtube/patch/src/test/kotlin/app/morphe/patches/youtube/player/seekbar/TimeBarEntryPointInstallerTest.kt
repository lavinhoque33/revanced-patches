/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.youtube.player.seekbar

import app.reseam.patch.dex.InstructionBuilder
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The tails of the visibility method of the button beside the timestamp in YouTube 21.39 and 21.45: the result
 * of the check for chapters is kept in a register while the visibility of the button is chosen, and every path
 * ends in the one call that sets it.
 */
class TimeBarEntryPointInstallerTest {
    private val owner = "LTime;"
    private val button = "LButton;"
    private val buttonField = FieldRef(owner, "B", button)
    private val textCheck = "(Ljava/lang/CharSequence;)Z"

    /** The start of the method: a check of a title that is empty. */
    private fun InstructionBuilder.titleCheck() {
        invokeStatic("Landroid/text/TextUtils;", "isEmpty", textCheck, 0)
        moveResult(0, "Z")
    }

    private fun modern2139() = buildInstructions {
        titleCheck()
        invokeVirtual(owner, "L", "(Z)Z", 9, 10)
        moveResult(1, "Z")
        iget(9, 9, buttonField)
        ifNez(0, 5)
        ifEqz(1, 3)
        goto(2)
        move(4, 5, "Z")
        invokeVirtual(button, "k", "(ZZ)V", 9, 4, 10)
        returnVoid()
    }

    private fun modern2145() = buildInstructions {
        titleCheck()
        invokeVirtual(owner, "L", "(Z)Z", 10, 11)
        moveResult(1, "Z")
        iget(10, 10, buttonField)
        ifNez(0, 4)
        ifNez(1, 3)
        move(5, 6, "Z")
        invokeVirtual(button, "k", "(ZZ)V", 10, 5, 11)
        returnVoid()
    }

    private fun seamOf(code: List<Instruction>) = findTimeBarEntryPointSeam(code, owner)

    @Test
    fun youtube2139EndsInTheCallThatSetsTheVisibilityRightAfterTheCheckForChapters() {
        val seam = seamOf(modern2139())!!

        assertEquals(3, seam.isChapterResult)
        assertEquals(9, seam.setVisibility)
    }

    @Test
    fun youtube2145EndsInTheCallThatSetsTheVisibilityRightAfterTheCheckForChapters() {
        val seam = seamOf(modern2145())!!

        assertEquals(3, seam.isChapterResult)
        assertEquals(8, seam.setVisibility)
    }

    @Test
    fun methodWithoutACallThatSetsTheVisibilityOfTheButtonIsNotASeam() {
        val code = buildInstructions {
            titleCheck()
            invokeVirtual(owner, "L", "(Z)Z", 9, 10)
            moveResult(1, "Z")
            iget(9, 9, buttonField)
            invokeVirtual(button, "setVisibility", "(I)V", 9, 4)
            returnVoid()
        }

        assertNull(seamOf(code))
    }

    @Test
    fun visibilityThatIsNotSetOnTheLoadedButtonIsNotASeam() {
        val code = buildInstructions {
            titleCheck()
            invokeVirtual(owner, "L", "(Z)Z", 9, 10)
            moveResult(1, "Z")
            iget(9, 9, buttonField)
            invokeVirtual(button, "k", "(ZZ)V", 8, 4, 10)
            returnVoid()
        }

        assertNull(seamOf(code))
    }

    @Test
    fun checkOfAnotherClassIsNotTheCheckForChapters() {
        val code = buildInstructions {
            titleCheck()
            invokeVirtual("LOther;", "L", "(Z)Z", 9, 10)
            moveResult(1, "Z")
            iget(9, 9, buttonField)
            invokeVirtual(button, "k", "(ZZ)V", 9, 4, 10)
            returnVoid()
        }

        assertNull(seamOf(code))
    }

    @Test
    fun methodWithTheCallThatDoesNotEndTheMethodIsNotASeam() {
        val code = buildInstructions {
            titleCheck()
            invokeVirtual(owner, "L", "(Z)Z", 9, 10)
            moveResult(1, "Z")
            iget(9, 9, buttonField)
            invokeVirtual(button, "k", "(ZZ)V", 9, 4, 10)
            invokeVirtual(owner, "M", "()V", 9)
            returnVoid()
        }

        assertNull(seamOf(code))
    }

    @Test
    fun methodThatEndsTheSameWayTwiceIsAmbiguousAndLeftAlone() {
        val code = buildInstructions {
            titleCheck()
            invokeVirtual(owner, "L", "(Z)Z", 9, 10)
            moveResult(1, "Z")
            iget(9, 9, buttonField)
            invokeVirtual(button, "k", "(ZZ)V", 9, 4, 10)
            returnVoid()
            invokeVirtual(owner, "L", "(Z)Z", 9, 10)
            moveResult(1, "Z")
            iget(9, 9, buttonField)
            invokeVirtual(button, "k", "(ZZ)V", 9, 4, 10)
            returnVoid()
        }

        assertNull(seamOf(code))
    }

    @Test
    fun resultThatIsTheOnlyWriterReachingTheCallCanBeHooked() {
        val code = modern2139()
        val seam = seamOf(code)!!

        assertTrue(canHookTimeBarEntryPoint(code, seam) { _, _ -> listOf(seam.isChapterResult) })
    }

    @Test
    fun resultThatAnotherInstructionOverwritesBeforeTheCallLeavesTheMethodAlone() {
        val code = modern2139()
        val seam = seamOf(code)!!

        assertFalse(canHookTimeBarEntryPoint(code, seam) { _, _ -> listOf(seam.isChapterResult, 8) })
        assertFalse(canHookTimeBarEntryPoint(code, seam) { _, _ -> listOf(8) })
        assertFalse(canHookTimeBarEntryPoint(code, seam) { _, _ -> emptyList() })
        assertFalse(canHookTimeBarEntryPoint(code, seam) { _, _ -> null })
    }

    @Test
    fun resultRegisterThatAnInvokeStaticCannotAddressLeavesTheMethodAlone() {
        val code = buildInstructions {
            titleCheck()
            invokeVirtual(owner, "L", "(Z)Z", 9, 10)
            moveResult(16, "Z")
            iget(9, 9, buttonField)
            invokeVirtual(button, "k", "(ZZ)V", 9, 4, 10)
            returnVoid()
        }
        val seam = seamOf(code)!!

        assertFalse(canHookTimeBarEntryPoint(code, seam) { _, _ -> listOf(seam.isChapterResult) })
    }

    @Test
    fun writersAreAskedAboutTheResultRegisterAtTheCall() {
        val code = modern2145()
        val seam = seamOf(code)!!
        val asked = mutableListOf<Pair<Int, Int>>()

        canHookTimeBarEntryPoint(code, seam) { index, register -> asked.add(index to register); null }

        assertEquals(listOf(seam.setVisibility to 1), asked)
    }
}
