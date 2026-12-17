/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.patches.youtube.player.seekbar

import app.reseam.patch.dex.InstructionBuilder
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The seams of the seekbar of YouTube 21.39 as an instruction model: the progress update that scales the played
 * part and copies it for drawing, the drawing that loads the x of the thumb, and the clock of the player.
 */
class SmoothSeekbarInstallerTest {
    private val owner = "LBar;"
    private val base = "LBase;"
    private val rect = "Landroid/graphics/Rect;"
    private val holder = "LHolder;"
    private val durations = "LDuration;"
    private val rectInit = "(Landroid/graphics/Rect;)V"

    /** The reads of the progress update up to the branch on whether the thumb is dragged. */
    private fun InstructionBuilder.scalePrefix(branchGap: Int = 1) {
        iget(1, 0, FieldRef(owner, "m", rect))
        iget(2, 0, FieldRef(owner, "V", rect))
        invokeVirtual(rect, "set", rectInit, 1, 2)
        invokeVirtual(base, "L", "()J", 0)
        moveResult(5, "J")
        invokeVirtual(base, "M", "()J", 0)
        moveResult(9, "J")
        // The first call that returns a boolean is not the one the branch follows.
        invokeVirtual(base, "q", "()Z", 4)
        moveResult(7, "Z")
        constLong(11, 0)
        ifEqz(7, 4)
        invokeVirtual(base, "gY", "()Z", 0)
        moveResult(7, "Z")
        repeat(branchGap - 1) { constInt(15, 1) }
        ifEq(15, 7, 3)
    }

    private fun InstructionBuilder.copyAndDuration() {
        iget(2, 0, FieldRef(owner, "i", holder))
        iput(1, 2, FieldRef(holder, "e", rect))
        newInstance(1, rect)
        invokeDirect(rect, "<init>", rectInit, 1, 3)
        iput(1, 2, FieldRef(holder, "f", rect))
        iget(1, 0, FieldRef(owner, "d", durations))
        iget(2, 1, FieldRef(durations, "d", "J"))
        cmpLong(2, 2, 13)
        ifEqz(2, 4)
        iput(13, 1, FieldRef(durations, "d", "J"))
        returnVoid()
    }

    private fun progress(branchGap: Int = 1) = buildInstructions {
        scalePrefix(branchGap)
        copyAndDuration()
    }

    private fun seamOf(code: List<Instruction>) = findProgressSeam(code, owner)

    @Test
    fun progressUpdateOfYouTube2139IsFoundWithItsRolesInOrder() {
        val code = progress()
        val seam = seamOf(code)!!

        assertEquals("V", seam.boundsField.name)
        assertEquals("L", seam.playedTimeGetter.name)
        assertEquals("gY", seam.draggedGetter.name)
        assertEquals("d", seam.durationHolder.name)
        assertEquals(owner, seam.durationHolder.definingClass)
        assertEquals(durations, seam.duration.definingClass)
        // The copy of the played part is the store after the constructor of the copy.
        assertEquals("f", code[seam.copyStore].fieldRef!!.name)
    }

    @Test
    fun branchThatVideoInformationHooksPushedThreeInstructionsAwayIsStillFound() {
        assertNotNull(seamOf(progress(branchGap = 3)))
    }

    @Test
    fun branchFurtherAwayThanTheHooksCanPushItIsNotTheUpdate() {
        assertNull(seamOf(progress(branchGap = 6)))
    }

    @Test
    fun methodThatCopiesNothingIsNotTheUpdate() {
        val code = buildInstructions {
            scalePrefix()
            iget(1, 0, FieldRef(owner, "d", durations))
            iget(2, 1, FieldRef(durations, "d", "J"))
            cmpLong(2, 2, 13)
            ifEqz(2, 4)
            iput(13, 1, FieldRef(durations, "d", "J"))
            returnVoid()
        }

        assertNull(seamOf(code))
    }

    @Test
    fun methodThatDoesNotScaleTheProgressIsNotTheUpdate() {
        val code = buildInstructions {
            copyAndDuration()
        }

        assertNull(seamOf(code))
    }

    @Test
    fun fieldsOfAnotherClassAreNotTheSeekbarState() {
        assertNull(findProgressSeam(progress(), "LOther;"))
    }

    private fun draw(max: Boolean = true) = buildInstructions {
        invokeVirtual("Landroid/view/View;", "isLayoutRequested", "()Z", 0)
        moveResult(2, "Z")
        ifEqz(2, 2)
        returnVoid()
        invokeVirtual("Landroid/graphics/Canvas;", "save", "()I", 1)
        iget(3, 0, FieldRef(owner, "w", "I"))
        invokeStatic("Ljava/lang/Math;", "max", "(II)I", 3, 4)
        moveResult(3, "I")
        if (max) invokeStatic("Ljava/lang/Math;", "min", "(II)I", 3, 5) else constInt(6, 0)
        returnVoid()
    }

    @Test
    fun drawingStartsAtTheSaveOfTheCanvasAndLoadsTheThumbBeforeTheClamp() {
        val seam = findThumbSeam(draw(), owner)!!

        assertEquals(4, seam.draw)
        assertEquals(5, seam.thumbLoad)
    }

    @Test
    fun loadThatIsNotClampedBetweenTheEndsIsNotTheThumb() {
        assertNull(findThumbSeam(draw(max = false), owner))
        assertNull(findThumbSeam(draw(), "LOther;"))
    }

    private fun playbackRestart(distance: Int, callOwner: String = "LPlayer;") = buildInstructions {
        invokeVirtual(callOwner, "q", "()J", 0)
        moveResult(2, "J")
        repeat(distance - 1) { constInt(4, 0) }
        constInt(6, 69)
        returnVoid()
    }

    @Test
    fun playbackClockIsTheGetterThatTheRestartReadsBeforeItsConstant() {
        val getter = findPlaybackTimeGetter(playbackRestart(distance = 4), "LPlayer;")!!

        assertEquals("q", getter.name)
        assertEquals("LPlayer;", getter.definingClass)
    }

    @Test
    fun clockOfAnotherClassOrFarFromTheConstantIsNotThePlaybackClock() {
        assertNull(findPlaybackTimeGetter(playbackRestart(distance = 4, callOwner = "LOther;"), "LPlayer;"))
        assertNull(findPlaybackTimeGetter(playbackRestart(distance = 9), "LPlayer;"))
    }

    @Test
    fun supportsOnlyTheTracedVersions() {
        listOf("20.05.46", "21.13.164", "21.39.525", "21.45.90", "21.49.128").forEach {
            assertTrue(it, isSmoothSeekbarVersionSupported(it))
        }
    }

    @Test
    fun rejectsNeighbouringAndMissingVersions() {
        listOf(
            "20.05.45", "21.13.163", "21.13.1640", "21.39.52", "21.45.9", "21.45.91", "21.49.127", "21.49.1280", "",
            " 21.39.525",
        )
            .forEach { assertFalse(it, isSmoothSeekbarVersionSupported(it)) }
        assertFalse(isSmoothSeekbarVersionSupported(null))
    }
}
