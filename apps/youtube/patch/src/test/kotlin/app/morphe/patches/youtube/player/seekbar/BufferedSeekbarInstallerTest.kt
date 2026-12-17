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
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The played Paint of the flat painter of YouTube 20.05.46 (`hdc.b`): the draw state, its Paint holder and the Paint
 * are read in a row right before the bar is drawn, and the switch payload of the method follows later.
 */
class BufferedSeekbarInstallerTest {
    private val paint = "Landroid/graphics/Paint;"
    private val drawState = "Lhdg;"
    private val paintOwner = FieldRef(drawState, "c", "Lhcx;")
    private val playedPaint = FieldRef("Lhcx;", "i", paint)
    private val resolver = MethodRef(drawState, "patch_hiddenPortraitPlayedPaint", "($drawState)$paint")
    private val drawRect = "(Landroid/graphics/Rect;$paint)V"

    private fun legacyFlatSite() = buildInstructions {
        iget(1, 12, FieldRef("Lhdc;", "a", drawState))
        iget(2, 1, FieldRef(drawState, "k", "Landroid/graphics/Rect;"))
        iget(1, 1, paintOwner)
        iget(1, 1, playedPaint)
        invokeVirtual("Landroid/graphics/Canvas;", "drawRect", drawRect, 13, 2, 1)
        returnVoid()
    }

    private fun List<Instruction>.applied(edit: ChainedReadEdit) =
        take(edit.range.first) + edit.block + drop(edit.range.last + 1)

    @Test
    fun `the owner read and the Paint read are replaced as one range`() {
        val code = legacyFlatSite()
        val edit = chainedReadEdit(code, 3, resolver)

        assertEquals(2..3, edit.range)
        assertEquals(edit.range.count(), edit.block.size)
    }

    @Test
    fun `the draw call reads the Paint the resolver returns and no stale field read is left`() {
        val patched = legacyFlatSite().applied(chainedReadEdit(legacyFlatSite(), 3, resolver))

        val call = patched[2]
        assertEquals(Opcode.INVOKE_STATIC, call.opcode)
        assertEquals(resolver, call.methodRef)
        assertEquals(listOf(1), call.invokeRegisters)
        assertEquals(Opcode.MOVE_RESULT_OBJECT, patched[3].opcode)
        assertEquals(1, patched[3].regA)
        assertEquals("drawRect", patched[4].methodRef?.name)
        assertEquals(1, patched[4].invokeRegisters?.last())
        assertTrue(patched.none { it.fieldRef == playedPaint || it.fieldRef == paintOwner })
    }
}
