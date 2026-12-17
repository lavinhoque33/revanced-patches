/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.smartshuffle

import app.reseam.patch.dex.buildInstructions
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartShuffleHookTest {
    private val view = "Landroid/view/View;"
    private val group = "Landroid/view/ViewGroup;"

    private fun attach(proto: String) = buildInstructions {
        invokeStatic("Lfixture/Binder;", "attach", proto, 0, 1, 2, 3)
        returnVoid()
    }.first()

    @Test
    fun headerAttachIsTheStaticViewBuilderOfObjectContainerAndTwoModels() {
        assertTrue(attach("(Ljava/lang/Object;${group}Lfixture/A;Lfixture/B;)$view").isSmartShuffleHeaderAttach())
    }

    @Test
    fun headerAttachRejectsOtherShapes() {
        assertFalse(attach("(Ljava/lang/Object;${group}Lfixture/A;)$view").isSmartShuffleHeaderAttach())
        assertFalse(attach("(Ljava/lang/Object;${group}Lfixture/A;Lfixture/B;)V").isSmartShuffleHeaderAttach())
        assertFalse(attach("(Lfixture/A;${group}Lfixture/A;Lfixture/B;)$view").isSmartShuffleHeaderAttach())
        assertFalse(attach("(Ljava/lang/Object;Landroid/view/View;Lfixture/A;Lfixture/B;)$view")
            .isSmartShuffleHeaderAttach())
        val instance = buildInstructions {
            invokeVirtual("Lfixture/Binder;", "attach", "(Ljava/lang/Object;${group}Lfixture/A;Lfixture/B;)$view", 0, 1, 2, 3)
        }.first()
        assertFalse(instance.isSmartShuffleHeaderAttach())
    }

    @Test
    fun onlyTheFourSmartShuffleVersionsAreSupported() {
        for (version in listOf("9.15.51", "9.40.51", "9.45.51", "9.50.51")) {
            assertTrue(version, supportsSmartShuffle(version))
        }
        for (version in listOf(null, "", "6.20.51", "8.12.54", "9.15.50", "9.40.52", "9.45.52", "9.50.52", "10.0.0")) {
            assertFalse(version.toString(), supportsSmartShuffle(version))
        }
    }
}
