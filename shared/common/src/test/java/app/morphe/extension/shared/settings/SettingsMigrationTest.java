// Modified by lavinhoque33, 2026-12-04.

// Modified by lavinhoque33, 2026-12-05.
// Modified by lavinhoque33, 2026-12-04.

package app.morphe.extension.shared.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.util.ReflectionHelpers.ClassParameter.from;
import static org.robolectric.util.ReflectionHelpers.callInstanceMethod;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import app.reseam.runtime.Reseam;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class SettingsMigrationTest {
    private static final String CONTINUE_WATCHING = "revanced_disable_continue_watching_prompt";
    private static final String SHORTS_DIMMING = "revanced_hide_shorts_dimming";
    private static final String MUSIC_SHORTCUT = "revanced_settings_shortcut";
    private static final String MUSIC_DUCKING = "morphe_music_disable_audio_ducking";
    private static final String HIDE_STATUS_BAR = "revanced_hide_status_bar";

    private Context context;
    private SharedPreferences oldStore;
    private SharedPreferences newStore;

    @Before
    public void openPreferenceStores() throws IOException {
        context = RuntimeEnvironment.getApplication();
        installSettingsAssets(context);
        Reseam.init(context);
        oldStore = context.getSharedPreferences("revanced", Context.MODE_PRIVATE);
        newStore = context.getSharedPreferences("reseam.rvx-lavin", Context.MODE_PRIVATE);
        oldStore.edit().clear().apply();
        newStore.edit().clear().apply();
    }

    public static void installSettingsAssets(Context context) throws IOException {
        String schema = "reseam/rvx-lavin/settings.json";
        Path assetArchive = Files.createTempFile(context.getCacheDir().toPath(), "reseam-assets", ".zip");
        try (var zip = new ZipOutputStream(Files.newOutputStream(assetArchive))) {
            zip.putNextEntry(new ZipEntry("assets/" + schema));
            Files.copy(Path.of("build/reseam/test/settings", schema), zip);
            String strings = "/strings/SharedSettingsStrings/default.json";
            zip.putNextEntry(new ZipEntry("assets/reseam/rvx-lavin" + strings));
            Files.copy(Path.of("settings/build/generated/reseam/strings/json/reseam" + strings), zip);
            String youtubeStrings = "/strings/YouTubeSettingsStrings/default.json";
            zip.putNextEntry(new ZipEntry("assets/reseam/rvx-lavin" + youtubeStrings));
            Files.copy(Path.of("../../apps/youtube/settings/build/generated/reseam/strings/json/reseam" + youtubeStrings), zip);
            zip.putNextEntry(new ZipEntry("assets/reseam/runtime/strings/default.json"));
            try (var runtimeStrings = SettingsMigrationTest.class.getResourceAsStream("/reseam-runtime-strings.json")) {
                zip.write(runtimeStrings.readAllBytes());
            }
        }
        int cookie = callInstanceMethod(context.getAssets(), "addAssetPath",
                from(String.class, assetArchive.toString()));
        assertTrue("Generated Reseam settings assets could not be loaded", cookie > 0);
    }

    @Test
    public void visitTheCommunityMigratesBothFeedFiltersOnlyOnce() {
        String key = "morphe_hide_comments_visit_the_community_section";
        oldStore.edit().putBoolean("revanced_hide_community_posts_subscriptions", true).apply();

        SettingsMigration.moveMorpheYouTubeSettings(context);

        assertTrue(newStore.getBoolean(key, false));
        newStore.edit().putBoolean(key, false).apply();
        SettingsMigration.moveMorpheYouTubeSettings(context);
        assertFalse(newStore.getBoolean(key, true));
    }

    @Test
    public void visitTheCommunityStaysVisibleWhenOnlyHomeIsHidden() {
        String key = "morphe_hide_comments_visit_the_community_section";
        oldStore.edit().putBoolean("revanced_hide_community_posts_home_related_videos", true).apply();

        SettingsMigration.moveMorpheYouTubeSettings(context);

        assertFalse(newStore.getBoolean(key, false));
    }

    @Test
    public void youtubePreservesStoredTypesAndDoesNotImportTwice() {
        oldStore.edit().putBoolean(CONTINUE_WATCHING, true).putBoolean(SHORTS_DIMMING, false).apply();

        SettingsMigration.moveMorpheYouTubeSettings(context);

        assertTrue(newStore.getBoolean(CONTINUE_WATCHING, false));
        assertFalse(newStore.getBoolean(SHORTS_DIMMING, true));
        newStore.edit().remove(SHORTS_DIMMING).putBoolean(CONTINUE_WATCHING, false).apply();
        oldStore.edit().putBoolean(SHORTS_DIMMING, true).apply();

        SettingsMigration.moveMorpheYouTubeSettings(context);

        assertFalse(newStore.getBoolean(CONTINUE_WATCHING, true));
        assertFalse(newStore.contains(SHORTS_DIMMING));
    }

    @Test
    public void musicImportsTextToggleButDoesNotReplaceNewValue() {
        oldStore.edit().putString(MUSIC_SHORTCUT, "true").putBoolean(MUSIC_DUCKING, false).apply();
        newStore.edit().putBoolean(MUSIC_DUCKING, true).apply();

        SettingsMigration.moveMorpheMusicSettings(context);

        assertTrue(newStore.getBoolean(MUSIC_SHORTCUT, false));
        assertTrue(newStore.getBoolean(MUSIC_DUCKING, false));
        assertFalse(newStore.contains(SHORTS_DIMMING));
    }

    @Test
    public void musicImportsLyricsProvidersLanguagesAndSwitches() {
        oldStore.edit()
                .putString("morphe_music_lyrics_source", "LRCLIB,-Apple")
                .putString("morphe_music_lyrics_translation_provider", "google,-embedded")
                .putString("morphe_music_lyrics_romanization_provider", "icu,-google")
                .putString("morphe_music_lyrics_translation_language", "fr")
                .putString("morphe_music_lyrics_romanize_language", "ja")
                .putBoolean("morphe_music_lyrics_translate", true)
                .putBoolean("morphe_music_lyrics_romanize_only", true)
                .putBoolean("morphe_music_lyrics_use_embedded", false)
                .apply();

        SettingsMigration.moveMorpheMusicSettings(context);

        assertEquals("LRCLIB,-Apple", newStore.getString("morphe_music_lyrics_source", null));
        assertEquals("google,-embedded", newStore.getString("morphe_music_lyrics_translation_provider", null));
        assertEquals("icu,-google", newStore.getString("morphe_music_lyrics_romanization_provider", null));
        assertEquals("fr", newStore.getString("morphe_music_lyrics_translation_language", null));
        assertEquals("ja", newStore.getString("morphe_music_lyrics_romanize_language", null));
        assertTrue(newStore.getBoolean("morphe_music_lyrics_translate", false));
        assertTrue(newStore.getBoolean("morphe_music_lyrics_romanize_only", false));
        assertFalse(newStore.getBoolean("morphe_music_lyrics_use_embedded", true));
    }

    @Test
    public void musicImportsHiddenSettingsMenuKeys() {
        oldStore.edit()
                .putString("morphe_settings_menu_filter_keys", "settings_header_playback\n!pref_key_parent_tools")
                .apply();

        SettingsMigration.moveMorpheMusicSettings(context);

        assertEquals("settings_header_playback\n!pref_key_parent_tools",
                newStore.getString("morphe_settings_menu_filter_keys", null));
    }

    @Test
    public void musicLightBackupSurvivesWhileUnavailableAndReadsAsDefault() throws Exception {
        var theme = app.morphe.extension.music.settings.GeneralSettings.darkTheme;
        assertEquals(1, SettingsMigration.importMorpheBackup(context, true,
                new org.json.JSONObject().put("dark_theme", "light")));
        assertEquals(theme.getDefault(), theme.getValue());
        assertEquals("light", newStore.getString(theme.getKey(), null));
    }

    @Test
    public void youtubeHideStatusBarKeepsTheForkKey() {
        oldStore.edit().putBoolean(HIDE_STATUS_BAR, true).apply();

        SettingsMigration.moveMorpheYouTubeSettings(context);

        assertTrue(newStore.getBoolean(HIDE_STATUS_BAR, false));
        assertFalse(newStore.contains("morphe_hide_status_bar"));
    }

    @Test
    public void absentYoutubeSettingKeepsDefault() {
        oldStore.edit().putString(CONTINUE_WATCHING, "false").apply();

        SettingsMigration.moveMorpheYouTubeSettings(context);

        assertFalse(newStore.getBoolean(CONTINUE_WATCHING, true));
        assertFalse(newStore.contains(SHORTS_DIMMING));
        assertFalse(newStore.getBoolean(SHORTS_DIMMING, false));
    }
}
