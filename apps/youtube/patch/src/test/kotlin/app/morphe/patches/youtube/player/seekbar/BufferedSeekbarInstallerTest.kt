/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.patches.youtube.player.seekbar

import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.regA
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The played Paint of the flat painter of YouTube 20.05.46 (`hdc.b`): the draw state, its Paint holder and the Paint
 * are read in a row right before the bar is drawn, and the switch payload of the method follows later. Once the
 * holder read became the three-unit call, the engine pads the payload with a `nop` right after the call.
 */
class BufferedSeekbarInstallerTest {
    private val paint = "Landroid/graphics/Paint;"
    private val drawState = "Lhdg;"
    private val paintOwner = FieldRef(drawState, "c", "Lhcx;")
    private val playedPaint = FieldRef("Lhcx;", "i", paint)
    private val paintField = "Lhcx;->i:$paint"
    private val resolver = MethodRef(drawState, "patch_hiddenPortraitPlayedPaint", "($drawState)$paint")
    private val ownerRead = 2

    /** The site after the holder read was replaced by the call, with the `nop` the engine adds if [padded]. */
    private fun legacyFlatSite(padded: Boolean) = buildInstructions {
        iget(1, 12, FieldRef("Lhdc;", "a", drawState))
        iget(2, 1, FieldRef(drawState, "k", "Landroid/graphics/Rect;"))
        invoke(Opcode.INVOKE_STATIC, resolver, listOf(1))
        if (padded) nop()
        iget(1, 1, playedPaint)
        invokeVirtual("Landroid/graphics/Canvas;", "drawRect", "(Landroid/graphics/Rect;$paint)V", 13, 2, 1)
        returnVoid()
    }

    /** The rest of the edit: the Paint read is removed and the result is inserted right after the call. */
    private fun List<Instruction>.finished(): List<Instruction> {
        val paintRead = paintReadAfter(this, ownerRead, paintField)
        val withoutRead = take(paintRead) + drop(paintRead + 1)
        val result = buildInstructions { moveResult(1, paint) }

        return withoutRead.take(ownerRead + 1) + result + withoutRead.drop(ownerRead + 1)
    }

    @Test
    fun `the Paint read is found past the nop that aligns the switch payload`() {
        assertEquals(4, paintReadAfter(legacyFlatSite(padded = true), ownerRead, paintField))
        assertEquals(3, paintReadAfter(legacyFlatSite(padded = false), ownerRead, paintField))
    }

    @Test
    fun `the draw call reads the Paint the resolver returns and no stale field read is left`() {
        for (padded in listOf(true, false)) {
            val patched = legacyFlatSite(padded).finished()

            assertEquals(resolver, patched[ownerRead].methodRef)
            assertEquals(listOf(1), patched[ownerRead].invokeRegisters)
            assertEquals(Opcode.MOVE_RESULT_OBJECT, patched[ownerRead + 1].opcode)
            assertEquals(1, patched[ownerRead + 1].regA)
            val draw = patched.first { it.methodRef?.name == "drawRect" }
            assertEquals(1, draw.invokeRegisters?.last())
            assertTrue(patched.none { it.fieldRef == playedPaint || it.fieldRef == paintOwner })
        }
    }

    @Test
    fun `a site whose Paint read is gone is rejected instead of edited`() {
        val code = legacyFlatSite(padded = false).filterNot { it.fieldRef == playedPaint }

        assertThrows(IllegalStateException::class.java) { paintReadAfter(code, ownerRead, paintField) }
    }
}
