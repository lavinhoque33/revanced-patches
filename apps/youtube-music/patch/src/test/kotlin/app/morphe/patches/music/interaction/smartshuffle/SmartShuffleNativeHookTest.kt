/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.patches.music.interaction.smartshuffle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SmartShuffleNativeHookTest {
    private val events = mutableListOf<String>()

    private fun prerequisite(name: String, failure: String? = null): () -> (() -> Unit) = {
        events += "resolve $name"
        if (failure != null) error(failure)
        val install: () -> Unit = { events += "install $name" }
        install
    }

    @Test
    fun installsNothingUntilEveryPrerequisiteResolved() {
        val install = preflightSmartShuffle(prerequisite("native"), prerequisite("keep"), prerequisite("auto"),
            prerequisite("ui"))

        assertEquals(listOf("resolve native", "resolve keep", "resolve auto", "resolve ui"), events)
        install()
        assertEquals(events.takeLast(4), listOf("install native", "install keep", "install auto", "install ui"))
    }

    @Test
    fun aFailingPrerequisiteLeavesEveryInstallerUnrun() {
        val failure = assertThrows(IllegalStateException::class.java) {
            preflightSmartShuffle(prerequisite("native"), prerequisite("keep", "keep shape changed"), prerequisite("auto"))
        }

        assertEquals("keep shape changed", failure.message)
        assertEquals(listOf("resolve native", "resolve keep"), events)
    }
}
