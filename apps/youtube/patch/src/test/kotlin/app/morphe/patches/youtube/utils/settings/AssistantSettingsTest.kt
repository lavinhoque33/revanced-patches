/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.settings

import app.morphe.extension.youtube.settings.PreferenceIcons
import app.morphe.extension.shared.settings.AssistantSettings
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * The strings of a setting are named after its property, and the icons patch shows only the keys of its map.
 * A row without either is dropped, or drawn without an icon and at the card margin.
 */
class AssistantSettingsTest {
    @Test
    fun theTypeRowHasItsStringsAndItsIcon() {
        val type = AssistantSettings.settingsAiSearchType

        assertNotNull("title: needs the settings_ai_search_type string", type.title)
        assertNotNull("summary: needs the settings_ai_search_type_summary string", type.summary)
        assertNotNull(PreferenceIcons.icon(type.key))
    }

    @Test
    fun theManageModelRowHasItsTitleAndItsIcon() {
        val manage = AssistantSettings.settingsAssistantManageModel

        assertNotNull("title: needs the settings_assistant_manage_model string", manage.title)
        assertNotNull(PreferenceIcons.icon(manage.key))
    }
}
