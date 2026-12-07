/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.shared.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

import app.morphe.extension.shared.settings.SharedSettingsStrings;
import app.reseam.patch.settings.StringRef;

public class RvxSettingsSectionsTest {
    /** Any string can stand in for the title of the experimental flags. */
    private static final StringRef FLAGS = SharedSettingsStrings.INSTANCE.getRvxSettingsSectionApp();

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

    @Test
    public void rootPagesHaveNoSummaryButNestedPagesKeepTheirs() {
        var schema = schema("""
                {"pages":[
                   {"id":"player", "summary":{"text":"Player summary"}},
                   {"id":"comments", "parent":"player", "summary":{"text":"Comments summary"}},
                   {"id":"miniplayer", "parent":"player", "summary":{"text":"Miniplayer summary"}},
                   {"id":"misc", "summary":{"text":"Misc summary"}}
                 ], "sections":[
                   {"page":"player", "settings":[{"key":"play"}]},
                   {"page":"comments", "settings":[{"key":"copy"}]},
                   {"page":"miniplayer", "settings":[{"key":"mini"}]},
                   {"page":"misc", "settings":[{"key":"debug"}]}
                 ]}
                """);
        var strings = SharedSettingsStrings.INSTANCE;
        var layout = new SettingsSections(schema);
        layout.promote("comments", null);
        layout.group(strings.getRvxSettingsSectionPlayback(), "player", "comments");
        layout.group(strings.getRvxSettingsSectionMiscellaneous(), "misc");
        layout.finish();

        assertFalse(page(schema, "player").has("summary"));
        assertFalse(page(schema, "comments").has("summary"));
        assertFalse(page(schema, "misc").has("summary"));
        assertTrue(page(schema, "miniplayer").has("summary"));
    }

    @Test
    public void movedFlagsKeepTheirTitleAndOtherMovedRowsStayAboveTheFlagsOfTheirPage() {
        var schema = schema("""
                {"pages":[{"id":"general"}, {"id":"theme"}, {"id":"navigation"}], "sections":[
                   {"page":"theme", "settings":[{"key":"theme_control"}]},
                   {"page":"navigation", "settings":[{"key":"navigation_control"}]},
                   {"page":"navigation", "title":%1$s, "settings":[{"key":"navigation_flag"}]},
                   {"page":"general", "settings":[{"key":"gradient"}, {"key":"start_page"}]},
                   {"page":"general", "title":%1$s, "settings":[{"key":"force_font"}, {"key":"animations"},
                     {"key":"layout_updates"}, {"key":"hype_icon"}]}
                 ]}
                """.formatted(titleJson(FLAGS)));
        var layout = new SettingsSections(schema);
        layout.experimentalFlags(FLAGS);
        layout.move("general", "theme", new String[]{"gradient", "force_font", "animations"}, null, false);
        layout.move("general", "navigation", new String[]{"start_page", "hype_icon"}, null, false);
        layout.finish();

        assertEquals(List.of("-: theme_control, gradient", "flags: force_font, animations"), groups(schema, "theme"));
        assertEquals(List.of("-: navigation_control, start_page", "flags: navigation_flag, hype_icon"),
                groups(schema, "navigation"));
        assertEquals(List.of("flags: layout_updates"), groups(schema, "general"));
    }

    @Test
    public void flagsTitleLeftWithoutRowsIsNotShownAlone() {
        var schema = schema("""
                {"pages":[{"id":"general"}, {"id":"theme"}], "sections":[
                   {"page":"theme", "settings":[{"key":"theme_control"}]},
                   {"page":"general", "settings":[{"key":"general_control"}]},
                   {"page":"general", "title":%s, "settings":[{"key":"flag"}]}
                 ]}
                """.formatted(titleJson(FLAGS)));
        var layout = new SettingsSections(schema);
        layout.experimentalFlags(FLAGS);
        layout.move("general", "theme", new String[]{"flag"}, null, false);
        layout.finish();

        assertEquals(List.of("-: general_control"), groups(schema, "general"));
        assertEquals(List.of("-: theme_control", "flags: flag"), groups(schema, "theme"));
    }

    private static JsonObject schema(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static JsonObject at(JsonObject schema, String key, int index) {
        return schema.getAsJsonArray(key).get(index).getAsJsonObject();
    }

    private static JsonObject page(JsonObject schema, String id) {
        for (var page : schema.getAsJsonArray("pages")) {
            if (page.getAsJsonObject().get("id").getAsString().equals(id)) return page.getAsJsonObject();
        }
        throw new AssertionError("No page " + id);
    }

    private static String titleJson(StringRef title) {
        return "{\"table\":\"" + title.getTable().getId() + "\",\"name\":\"" + title.getName() + "\"}";
    }

    /** The groups Reseam shows on a page: a section without a title is shown under the title before it. */
    private static List<String> groups(JsonObject schema, String page) {
        var titles = new ArrayList<String>();
        var rows = new ArrayList<List<String>>();
        for (var element : schema.getAsJsonArray("sections")) {
            var section = element.getAsJsonObject();
            if (!section.get("page").getAsString().equals(page)) continue;

            if (section.has("title") || titles.isEmpty()) {
                var name = section.has("title") ? section.getAsJsonObject("title").get("name").getAsString() : "-";
                titles.add(name.equals(FLAGS.getName()) ? "flags" : name);
                rows.add(new ArrayList<>());
            }
            for (var setting : section.getAsJsonArray("settings")) {
                rows.get(rows.size() - 1).add(setting.getAsJsonObject().get("key").getAsString());
            }
        }
        var groups = new ArrayList<String>();
        for (int index = 0; index < titles.size(); index++) {
            groups.add(titles.get(index) + ": " + String.join(", ", rows.get(index)));
        }
        return groups;
    }
}
