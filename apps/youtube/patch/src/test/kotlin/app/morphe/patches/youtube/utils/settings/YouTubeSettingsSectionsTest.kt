/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.settings

import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.patches.shared.settings.SETTINGS_PRIVACY
import app.morphe.patches.shared.settings.SettingsSections
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeSettingsSectionsTest {
    private val flags = YouTubeSettingsStrings.sectionRevancedPreferenceCategoryExperimentalFlag

    @Test
    fun changeShareSheetStaysInAdvancedUnderTheExperimentalFlagsTitle() {
        val misc = YouTubeSettingsPages.misc.id
        val schema = arrange(
            section(misc, "misc_control", "revanced_bypass_url_redirects"),
            section(misc, "revanced_change_share_sheet", flagsTitle = true),
        )

        assertEquals(
            listOf("-: misc_control", "flags: revanced_change_share_sheet"),
            groups(schema, misc),
        )
        assertEquals(listOf("-: revanced_bypass_url_redirects"), groups(schema, SETTINGS_PRIVACY))
    }

    @Test
    fun movedFlagsKeepTheirTitleAndMovedRowsStayAboveTheFlagsOfTheirScreen() {
        val general = YouTubeSettingsPages.general.id
        val appearance = YouTubeSettingsPages.themeSettings.id
        val navigation = YouTubeSettingsPages.navigationBar.id
        val schema = arrange(
            section(appearance, "theme_control"),
            section(navigation, "navigation_control"),
            section(navigation, "navigation_flag", flagsTitle = true),
            section(general, "revanced_enable_gradient_loading_screen", "revanced_change_start_page"),
            section(
                general, "revanced_force_system_font", "morphe_force_animations", "revanced_disable_layout_updates",
                flagsTitle = true,
            ),
        )

        assertEquals(
            listOf(
                "-: theme_control, revanced_enable_gradient_loading_screen",
                "flags: revanced_force_system_font, morphe_force_animations",
            ),
            groups(schema, appearance),
        )
        assertEquals(
            listOf("-: navigation_control, revanced_change_start_page", "flags: navigation_flag"),
            groups(schema, navigation),
        )
        assertEquals(listOf("flags: revanced_disable_layout_updates"), groups(schema, general))
    }

    @Test
    fun everyCairoVersionNamesItsCategoryClass() {
        listOf(
            "PreferenceCategory",
            // YouTube 21.45 and newer inflate their own category class, which is not a PreferenceCategory.
            "com.google.android.apps.youtube.app.settings.SettingsSectionHeaderCategory",
        ).forEach { categoryTag ->
            val rows = listOf("Preference" to "@layout/row", categoryTag to "@layout/heading")

            assertEquals(categoryTag, "@layout/heading", cairoCategoryLayout(rows))
        }
    }

    @Test
    fun withoutACategoryLayoutTheNativeEntryStaysUnchanged() {
        val rows = listOf("Preference" to "@layout/row", "PreferenceCategory" to null)

        assertNull(cairoCategoryLayout(rows))
    }

    private fun section(page: String, vararg keys: String, flagsTitle: Boolean = false): String {
        val title = if (flagsTitle) "\"title\":{\"table\":\"${flags.table.id}\",\"name\":\"${flags.name}\"}," else ""
        return """{"page":"$page",$title"settings":[${keys.joinToString { """{"key":"$it"}""" }}]}"""
    }

    private fun arrange(vararg sections: String): JsonObject {
        val schema = JsonParser.parseString("""{"pages":[],"sections":[${sections.joinToString()}]}""").asJsonObject
        SettingsSections(schema).apply { arrangeYouTube() }.finish()
        return schema
    }

    /** The groups Reseam shows on a page: a section without a title is shown under the title before it. */
    private fun groups(schema: JsonObject, page: String): List<String> {
        val groups = mutableListOf<Pair<String, MutableList<String>>>()
        for (section in schema.getAsJsonArray("sections").map { it.asJsonObject }) {
            if (section.get("page").asString != page) continue

            if (section.has("title") || groups.isEmpty()) {
                val title = if (section.has("title")) "flags" else "-"
                groups += title to mutableListOf()
            }
            section.getAsJsonArray("settings").forEach { groups.last().second += it.asJsonObject.get("key").asString }
        }
        return groups.map { (title, keys) -> "$title: ${keys.joinToString()}" }
    }
}
