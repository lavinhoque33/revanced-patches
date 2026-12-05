/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */

package app.morphe.patches.shared.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import app.morphe.extension.shared.settings.SharedSettingsStrings;

public class RvxSettingsSectionsTest {
    @Test
    public void promotedControlKeepsItsOriginalKeyDependenciesAndAction() {
        var schema = schema("""
                {"pages":[
                   {"id":"general"}, {"id":"player"}, {"id":"captions", "parent":"player", "after":"anchor"}
                 ], "sections":[
                   {"page":"general", "settings":[{"key":"untouched"},
                     {"key":"captions_language", "enabledBy":"captions_enabled", "code":["action"]}]},
                   {"page":"captions", "settings":[{"key":"captions_enabled"}]}
                 ]}
                """);
        var language = at(schema, "sections", 0).getAsJsonArray("settings").get(1);
        var layout = new SettingsSections(schema);
        var strings = SharedSettingsStrings.INSTANCE;
        layout.promote("captions", null);
        layout.move("general", "captions", new String[]{"captions_language"}, null, false);
        layout.group(strings.getRvxSettingsSectionPlayback(), "player", "captions");
        layout.group(strings.getRvxSettingsSectionApp(), "general");
        layout.finish();

        var captions = at(schema, "pages", 0);
        assertEquals("captions", captions.get("id").getAsString());
        assertFalse(captions.has("after"));
        assertEquals("rvx_settings_section_playback", captions.getAsJsonObject("heading").get("name").getAsString());
        var moved = at(schema, "sections", 2);
        assertEquals("captions", moved.get("page").getAsString());
        assertSame(language, moved.getAsJsonArray("settings").get(0));
        assertEquals(1, at(schema, "sections", 0).getAsJsonArray("settings").size());
    }

    @Test
    public void absentDownloadControlsDoNotLeaveAnEmptyScreenOrSection() {
        var schema = schema("""
                {"pages":[{"id":"advanced"}, {"id":"plugins"}], "sections":[
                   {"page":"advanced", "settings":[{"key":"debug"}]},
                   {"page":"plugins", "settings":[{"key":"third_party"}]}
                 ]}
                """);
        var strings = SharedSettingsStrings.INSTANCE;
        var layout = new SettingsSections(schema);
        layout.screen("downloads", strings.getRvxSettingsScreenDownloads(), "download_action", null);
        layout.move("advanced", "downloads", new String[]{"download_action"}, null, false);
        layout.group(strings.getRvxSettingsSectionContent(), "downloads");
        layout.group(strings.getRvxSettingsSectionMiscellaneous(), "advanced");
        layout.finish();

        assertEquals(2, schema.getAsJsonArray("pages").size());
        var advanced = at(schema, "pages", 0);
        assertEquals("rvx_settings_section_miscellaneous", advanced.getAsJsonObject("heading").get("name")
                .getAsString());
        var plugins = at(schema, "pages", 1);
        assertEquals("plugins", plugins.get("id").getAsString());
        assertFalse(plugins.has("heading"));
    }

    @Test
    public void externalDownloaderKeepsDownloadsReachableWithoutTheDownloadsPatch() {
        var schema = schema("""
                {"pages":[{"id":"advanced"}], "sections":[
                   {"page":"advanced", "settings":[{"key":"external_download", "code":["action"]}]}
                 ]}
                """);
        var strings = SharedSettingsStrings.INSTANCE;
        var layout = new SettingsSections(schema);
        layout.screen("downloads", strings.getRvxSettingsScreenDownloads(), "external_download", null);
        layout.move("advanced", "downloads", new String[]{"external_download"}, null, false);
        layout.group(strings.getRvxSettingsSectionContent(), "downloads");
        layout.group(strings.getRvxSettingsSectionMiscellaneous(), "advanced");
        layout.finish();

        assertEquals(1, schema.getAsJsonArray("pages").size());
        assertEquals("downloads", at(schema, "pages", 0).get("id").getAsString());
        var downloads = at(schema, "sections", 0);
        assertEquals("downloads", downloads.get("page").getAsString());
        assertEquals("external_download", at(downloads, "settings", 0).get("key").getAsString());
    }

    private static JsonObject schema(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static JsonObject at(JsonObject schema, String key, int index) {
        return schema.getAsJsonArray(key).get(index).getAsJsonObject();
    }
}
