/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.youtube.player.descriptions

import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.types.MethodRef
import org.junit.Assert.assertEquals
import org.junit.Test

class RollingNumberSetTextTest {
    private val text = "Landroid/widget/TextView;"
    private val span = "Landroid/text/style/ImageSpan;"
    private val ryd = MethodRef("LRyd;", "updateRollingNumber", "($text" + "Ljava/lang/CharSequence;)V")

    @Test
    fun skipsTheTextOnlyBranchBeforeTheImageSpan() {
        val code = buildInstructions {
            invokeVirtual(text, "setText", "(Ljava/lang/CharSequence;)V", 7, 6)
            returnVoid()
            newInstance(2, span)
            invokeVirtual(text, "getContext", "()Landroid/content/Context;", 7)
            invokeVirtual(text, "setText", "(Ljava/lang/CharSequence;)V", 7, 0)
            returnVoid()
        }
        assertEquals(4, indexOfRollingNumberSpanSetText(code, 2, ryd))
    }

    @Test
    fun acceptsTheAlreadyRedirectedSetterAndTheOnlyNativeSetter() {
        val redirected = buildInstructions {
            newInstance(2, span)
            invokeStatic(ryd.definingClass, ryd.name, ryd.proto, 7, 0)
            returnVoid()
        }
        val native = buildInstructions {
            newInstance(2, span)
            invokeVirtual(text, "setText", "(Ljava/lang/CharSequence;)V", 7, 0)
            returnVoid()
        }
        assertEquals(1, indexOfRollingNumberSpanSetText(redirected, 0, ryd))
        assertEquals(1, indexOfRollingNumberSpanSetText(native, 0, ryd))
    }
}
