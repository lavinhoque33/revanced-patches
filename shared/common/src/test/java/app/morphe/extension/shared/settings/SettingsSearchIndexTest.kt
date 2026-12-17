/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.shared.settings

import app.morphe.extension.shared.settings.SettingsSearchIndex.Page
import app.morphe.extension.shared.settings.SettingsSearchIndex.Placement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchIndexTest {
    private val pages = listOf(
        Page("player", null, "Player", "", emptyList()),
        Page("captions", "player", "Captions", "", listOf("Caption style")),
        Page("appearance", "captions", "Appearance", "Colors and fonts", emptyList()),
        Page("feed", null, "Feed", "", emptyList()),
        Page("translation", "player", "Übersetzung", "Live chat translation", emptyList()),
    )

    private fun placement(key: String, page: String, section: Int, title: String, vararg more: String) =
        Placement(key, page, section, "", title, listOf(title, *more))

    @Test
    fun exactPageThenDescendantsMoveAheadOfGloballyOrderedMatchesExceptAtRoot() {
        val remote = placement("remote", "feed", 0, "Other label")
        val deep = placement("deep", "appearance", 1, "Deep label")
        val firstLocal = placement("first", "player", 2, "First label")
        val child = placement("child", "captions", 3, "Child label")
        val root = placement("root", "", 4, "Home label")
        val secondLocal = placement("second", "player", 5, "Second label")
        val index = SettingsSearchIndex(pages, listOf(remote, deep, firstLocal, child, root, secondLocal))

        assertEquals(listOf(firstLocal, secondLocal, deep, child, remote, root), index.search("label", "player"))
        assertEquals(listOf(remote, deep, firstLocal, child, root, secondLocal), index.search("label", ""))
    }

    @Test
    fun repeatedKeysOnAPageGetTheirOwnPlacementAndResolveByOrdinal() {
        val first = placement("speed", "player", 0, "Playback speed")
        val second = placement("speed", "player", 1, "Playback speed")
        val elsewhere = placement("speed", "feed", 2, "Playback speed")
        val index = SettingsSearchIndex(pages, listOf(first, second, elsewhere))

        assertEquals(listOf(0, 1, 0), index.search("speed", "").map(Placement::ordinal))
        assertEquals(second, index.placement("player", "speed", 1))
        // A reference to a placement that no longer exists falls back to the last one still on that page.
        assertEquals(second, index.placement("player", "speed", 5))
        assertEquals(null, index.placement("captions", "speed"))
    }

    @Test
    fun translatedTextMatchesWithoutAccentsOrCaseAndAllWordsAreRequired() {
        val toggle = placement("chat", "translation", 0, "Chat-Übersetzung", "Übersetzt Nachrichten")
        val choice = placement("style", "captions", 1, "Caption style", "Outline", "Drop shadow")
        val index = SettingsSearchIndex(pages, listOf(toggle, choice))

        assertEquals(listOf(toggle), index.search("UBERSETZUNG", ""))
        assertEquals(listOf(toggle), index.search("  ubersetzt   nachrichten ", ""))
        assertEquals(listOf(choice), index.search("shadow", ""))
        assertTrue(index.search("shadow outline missing", "").isEmpty())
        assertTrue(index.search("   ", "").isEmpty())
    }

    @Test
    fun pagesMatchByTitleSummaryOrSectionTitleButNotThroughTheirParents() {
        val index = SettingsSearchIndex(pages, emptyList())

        assertEquals(listOf("translation"), index.searchPages("live chat").map(Page::id))
        assertEquals(listOf("translation"), index.searchPages("ubersetzung").map(Page::id))
        assertEquals(listOf("captions"), index.searchPages("caption style").map(Page::id))
        assertEquals(listOf("player"), index.searchPages("player").map(Page::id))
        assertEquals("Player › Captions › Appearance", index.path("appearance"))
    }

    @Test
    fun stackOpensTheRootAndEveryAncestorAndSurvivesAParentCycle() {
        val cyclic = pages + listOf(Page("a", "b", "A", "", emptyList()), Page("b", "a", "B", "", emptyList()))
        val index = SettingsSearchIndex(cyclic, emptyList())

        assertEquals(listOf("", "player", "captions", "appearance"), index.stackFor("appearance"))
        assertEquals(listOf(""), index.stackFor(""))
        assertEquals(listOf("", "b", "a"), index.stackFor("a"))
        assertEquals(0, index.priority("feed", ""))
        assertEquals(1, index.priority("appearance", "player"))
        assertEquals(2, index.priority("player", "appearance"))
    }

    @Test
    fun resultsStopAtFiftyAndCatalogKeepsOneVisibleTextPerKeyWithoutKeys() {
        val many = (0 until 60).map { placement("secret_key_$it", "feed", it, "Item $it") }
        val repeated = placement("secret_key_0", "player", 60, "Item 0")
        val index = SettingsSearchIndex(pages, many + repeated)

        assertEquals(SettingsSearchIndex.MAX_RESULTS, index.search("item", "").size)
        val catalog = index.catalog()
        assertEquals(60, catalog.size)
        val text = index.describe(catalog.first())
        assertEquals("item 0 feed", text)
        assertFalse(catalog.any { index.describe(it).contains("secret") })
    }
}
