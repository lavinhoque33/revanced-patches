/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

import app.morphe.extension.assistant.AssistantCatalog.SettingEntry;
import app.morphe.extension.shared.settings.SettingsAssistantBridge.Entry;
import app.morphe.extension.shared.settings.SettingsAssistantBridge.Reference;

public class AssistantCatalogTest {
    private static Entry entry(String page, String key, String title, String summary, List<String> options,
                               String section, String needs) {
        return new Entry(new Reference(page, key, 0), title, "Player \u203a Buttons", summary, options,
                title + "\n" + summary, List.of("root", page), section, needs);
    }

    @Test
    public void entriesKeepPageGroupOptionsAndTheTitleOfTheSettingThatTurnsThemOn() {
        List<SettingEntry> entries = AssistantCatalog.load(List.of(
                entry("buttons", "hide_shorts", "Hide Shorts", "Removes the Shorts shelf.", List.of(),
                        "Feed|shelves", null),
                entry("buttons", "shorts_style", "Shorts style", "", List.of("Round", "Square"), "", "hide_shorts")));

        SettingEntry first = entries.get(0);
        assertEquals("buttons", first.pageId);
        assertEquals("buttons/Feed shelves", first.groupId);
        assertEquals("Player > Buttons", first.pagePath);

        SettingEntry second = entries.get(1);
        assertNull(second.groupId);
        assertEquals("Round, Square", second.optionsText);
        assertEquals("Hide Shorts", second.parentTitle);
        assertTrue(AssistantCatalog.getSettingDetail(second, entries, "YouTube")
                .contains("needs: Hide Shorts turned on"));
    }

    @Test
    public void duplicateKeysAndUntitledSettingsAreLeftOut() {
        List<SettingEntry> entries = AssistantCatalog.load(List.of(
                entry("a", "k", "First", "", List.of(), "", null),
                entry("b", "k", "Second", "", List.of(), "", null),
                entry("a", "untitled", " ", "", List.of(), "", null)));

        assertEquals(1, entries.size());
        assertEquals("First", entries.get(0).title);
    }
}
