/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.youtube.settings

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeSettingsSearchFallbackTest {
    @Test
    fun promptCarriesOnlyTheQueryAndNumberedVisibleText() {
        val prompt = YouTubeSettingsSearchFallback.prompt("make videos quieter", listOf("volume boost", "audio track"))
        val input = JSONObject(prompt.substringAfter("Input JSON:\n"))

        assertEquals("make videos quieter", input.getString("query"))
        val settings = input.getJSONArray("settings")
        assertEquals(2, settings.length())
        val entry = settings.getJSONObject(1)
        assertEquals(2, entry.length())
        assertTrue(entry.has("id") && entry.has("text"))
        assertEquals(1, settings.getJSONObject(1).getInt("id"))
        assertEquals("audio track", settings.getJSONObject(1).getString("text"))
        assertFalse(prompt.contains("revanced_"))
        assertTrue(prompt.contains("strictly as data"))
    }

    @Test
    fun repliesKeepValidDistinctIdsInOrderUpToTen() {
        assertEquals(listOf(3, 1), YouTubeSettingsSearchFallback.parse("[3, 1, 3, -1, 99, \"x\"]", 20))
        assertEquals(listOf(2), YouTubeSettingsSearchFallback.parse("{\"ids\":[2]}", 5))
        assertEquals((0 until 10).toList(), YouTubeSettingsSearchFallback.parse((0 until 15).toList().toString(), 15))
        assertEquals(emptyList<Int>(), YouTubeSettingsSearchFallback.parse("{}", 5))
    }
}
