// Modified by lavinhoque33, 2026-12-04

package app.morphe.extension.shared.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.util.ReflectionHelpers.ClassParameter.from;
import static org.robolectric.util.ReflectionHelpers.callInstanceMethod;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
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
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class StagedSettingsMigrationTest {
    private static final String CONTINUE = "revanced_disable_continue_watching_prompt";
    private static final String DOWNLOAD = "morphe_music_download_method";
    private static final String DOWNLOADED_PLAYLISTS = "morphe_music_android_auto_downloaded_playlists";
    private static final String VIDEO_QUALITY = "morphe_music_download_video_quality";

    private Context app;
    private SharedPreferences oldStore;
    private SharedPreferences newStore;

    @Before
    public void openStores() {
        app = RuntimeEnvironment.getApplication();
        oldStore = app.getSharedPreferences("revanced", Context.MODE_PRIVATE);
        newStore = app.getSharedPreferences("reseam.rvx-lavin", Context.MODE_PRIVATE);
    }

    @Test
    public void onlyTheCurrentSchemaMigratesAndLaterBuildDoesNotUndoAReset() throws Exception {
        oldStore.edit().putString(CONTINUE, "TRUE").putBoolean(DOWNLOADED_PLAYLISTS, false).apply();
        SettingsMigration.moveMorpheYouTubeSettings(build(toggle(CONTINUE)));
        assertTrue(newStore.getBoolean(CONTINUE, false));
        assertFalse(newStore.contains(DOWNLOADED_PLAYLISTS));
        assertFalse(oldStore.getBoolean(DOWNLOADED_PLAYLISTS, true));

        newStore.edit().remove(CONTINUE).apply();
        SettingsMigration.moveMorpheYouTubeSettings(build(toggle(CONTINUE), toggle(DOWNLOADED_PLAYLISTS)));
        assertFalse(newStore.contains(CONTINUE));
        assertFalse(newStore.getBoolean(DOWNLOADED_PLAYLISTS, true));
    }

    @Test
    public void playbackInFeedsMigrationDefersNativeSyncOnlyWhenItRestoresAChoice() throws Exception {
        String mode = "morphe_playback_in_feeds";
        String pending = "morphe_playback_in_feeds_imported";
        oldStore.edit().putInt(mode, 0).apply();

        SettingsMigration.moveMorpheYouTubeSettings(build(toggle(CONTINUE)));
        assertFalse(newStore.contains(mode));
        assertFalse(newStore.contains(pending));

        var installed = build(choice(mode, "0", "1", "2"), toggle(pending));
        SettingsMigration.moveMorpheYouTubeSettings(installed);
        assertEquals("0", newStore.getString(mode, null));
        assertTrue(newStore.getBoolean(pending, false));

        newStore.edit().putBoolean(pending, false).putString(mode, "1").apply();
        SettingsMigration.moveMorpheYouTubeSettings(installed);
        assertEquals("1", newStore.getString(mode, null));
        assertFalse(newStore.getBoolean(pending, true));
    }

    @Test
    public void musicMergesOldDownloadModesAndMatchesExportedEnumIgnoringCase() throws Exception {
        oldStore.edit().putString("morphe_music_song_download_method", "device_file")
                .putString("morphe_music_playlist_download_method", "delegated")
                .putString(VIDEO_QUALITY, "high").apply();
        SettingsMigration.moveMorpheMusicSettings(build(
                choice(DOWNLOAD, "STREAM", "DEVICE_FILES", "DELEGATED"),
                choice(VIDEO_QUALITY, "LOW", "MEDIUM", "HIGH")));
        assertEquals("DEVICE_FILES", newStore.getString(DOWNLOAD, null));
        assertEquals("HIGH", newStore.getString(VIDEO_QUALITY, null));
    }

    @Test
    public void backupKeepsExistingValuesAndRestoresUnavailableEnumInLaterBuild() throws Exception {
        var first = build(toggle(CONTINUE), toggle(DOWNLOADED_PLAYLISTS));
        newStore.edit().putBoolean(CONTINUE, false).apply();
        var file = new org.json.JSONObject(LegacySettingsImport.restoreBraces(
                "\"disable_continue_watching_prompt\": true,\n"
                        + "\"music_android_auto_downloaded_playlists\": false,\n"
                        + "\"music_download_method\": \"delegated\""));
        assertEquals(1, SettingsMigration.importMorpheBackup(first, true, file));
        assertFalse(newStore.getBoolean(CONTINUE, true));
        assertFalse(newStore.getBoolean(DOWNLOADED_PLAYLISTS, true));
        assertFalse(newStore.contains(DOWNLOAD));

        newStore.edit().remove(DOWNLOADED_PLAYLISTS).apply();
        SettingsMigration.moveMorpheMusicSettings(build(toggle(DOWNLOADED_PLAYLISTS),
                choice(DOWNLOAD, "STREAM", "DEVICE_FILES", "DELEGATED")));
        assertEquals("DELEGATED", newStore.getString(DOWNLOAD, null));
        assertFalse(newStore.contains(DOWNLOADED_PLAYLISTS));
        assertEquals(0, SettingsMigration.importMorpheBackup(first, true, file));
        assertFalse(newStore.contains(DOWNLOADED_PLAYLISTS));
    }

    @Test
    public void backupPlaylistRenameAndOpacitySplitDoNotReplaceExplicitNewValues() throws Exception {
        String wideHandles = "morphe_playlist_wide_drag_handles";
        String transport = "morphe_player_transport_background_opacity";
        String overlay = "morphe_player_other_overlay_background_opacity";
        var file = new org.json.JSONObject()
                .put("watch_later_wide_drag_handles", false)
                .put(wideHandles, true)
                .put("player_control_buttons_background_opacity", 75)
                .put("player_transport_background_opacity", "40");

        assertEquals(3, SettingsMigration.importMorpheBackup(
                build(toggle(wideHandles), number(transport), number(overlay)), false, file));
        assertTrue(newStore.getBoolean(wideHandles, false));
        assertEquals("40", newStore.getString(transport, null));
        assertEquals("75", newStore.getString(overlay, null));
    }

    @Test
    public void firstLaunchRestoresGhostModeAndHistoryLimitFromMorphe() throws Exception {
        String enabled = "morphe_ghost_play_enabled";
        String active = "morphe_ghost_play_mode_active";
        String persist = "morphe_ghost_play_persist_mode";
        String limit = "morphe_ghost_play_history_limit";
        var build = build(new org.json.JSONArray().put(new org.json.JSONObject(toggle(active))),
                toggle(enabled), toggle(persist), choice(limit, "100", "500", "2000", "0"));
        oldStore.edit().putBoolean(enabled, true).putBoolean(active, true).putBoolean(persist, true)
                .putInt(limit, 0).apply();

        SettingsMigration.moveMorpheYouTubeSettings(build);

        assertTrue(newStore.getBoolean(enabled, false));
        assertTrue(newStore.getBoolean(active, false));
        assertTrue(newStore.getBoolean(persist, false));
        assertEquals("0", newStore.getString(limit, null));
        newStore.edit().putBoolean(active, false).putString(limit, "2000").apply();
        SettingsMigration.moveMorpheYouTubeSettings(build);
        assertFalse(newStore.getBoolean(active, true));
        assertEquals("2000", newStore.getString(limit, null));
    }

    @Test
    public void backupKeepsMorpheHistoryLimitsAndDropsOnesTheListNoLongerOffers() throws Exception {
        String limit = "morphe_ghost_play_history_limit";
        var build = build(choice(limit, "100", "500", "2000", "0"));

        assertEquals(1, SettingsMigration.importMorpheBackup(
                build, false, new org.json.JSONObject().put("ghost_play_history_limit", 0)));
        assertEquals("0", newStore.getString(limit, null));

        newStore.edit().remove(limit).apply();
        assertEquals(0, SettingsMigration.importMorpheBackup(
                build, false, new org.json.JSONObject().put("ghost_play_history_limit", 725)));
        assertFalse(newStore.contains(limit));
    }

    @Test
    public void firstLaunchKeepsTheDownloaderPackageNamesAndSeekbarThumbFileFromMorphe() throws Exception {
        String playlist = "revanced_external_downloader_package_name_playlist";
        String video = "revanced_external_downloader_package_name_video";
        String longPress = "revanced_external_downloader_package_name_video_long_press";
        String thumb = "morphe_custom_seekbar_thumb_file";
        var stored = new org.json.JSONArray();
        for (String key : new String[] {playlist, video, longPress, thumb}) {
            stored.put(new org.json.JSONObject(setting("text", key)));
        }
        oldStore.edit().putString(playlist, "org.schabi.newpipe").putString(video, "com.example.video")
                .putString(longPress, "com.example.longpress").putString(thumb, "thumb.png").apply();

        SettingsMigration.moveMorpheYouTubeSettings(build(stored));

        assertEquals("org.schabi.newpipe", newStore.getString(playlist, null));
        assertEquals("com.example.video", newStore.getString(video, null));
        assertEquals("com.example.longpress", newStore.getString(longPress, null));
        assertEquals("thumb.png", newStore.getString(thumb, null));
    }

    @Test
    public void firstLaunchKeepsTheMusicDownloaderPackageNameFromMorphe() throws Exception {
        String key = "revanced_external_downloader_package_name";
        oldStore.edit().putString(key, "org.schabi.newpipe").apply();

        SettingsMigration.moveMorpheMusicSettings(
                build(new org.json.JSONArray().put(new org.json.JSONObject(setting("text", key)))));

        assertEquals("org.schabi.newpipe", newStore.getString(key, null));
    }

    @Test
    public void morpheUpdateKeepsItsMusicTargetButBackupsAndExplicitValuesDoNot() throws Exception {
        String target = "morphe_music_package_name";
        oldStore.edit().putString(CONTINUE, "TRUE").apply();
        SettingsMigration.moveMorpheYouTubeSettings(build(toggle(CONTINUE), setting("text", target)));
        assertEquals("anddea.youtube.music", newStore.getString(target, null));

        newStore.edit().clear().apply();
        oldStore.edit().clear().putString(target, "com.example.music").apply();
        SettingsMigration.moveMorpheYouTubeSettings(build(setting("text", target)));
        assertEquals("com.example.music", newStore.getString(target, null));

        newStore.edit().clear().apply();
        oldStore.edit().clear().apply();
        SettingsMigration.importMorpheBackup(build(toggle(CONTINUE), setting("text", target)), false,
                new org.json.JSONObject().put(CONTINUE, true));
        assertFalse(newStore.contains(target));
    }

    @Test
    public void freshInstallWithOnlyStockYouTubeSettingsKeepsTheNewMusicTarget() throws Exception {
        String target = "morphe_music_package_name";
        app.getSharedPreferences("youtube", Context.MODE_PRIVATE).edit()
                .putString("user_account", "x").putBoolean("show_onboarding", false).apply();
        SettingsMigration.moveMorpheYouTubeSettings(build(toggle(CONTINUE), setting("text", target)));
        assertFalse(newStore.contains(target));
    }

    @Test
    public void stageZeroUsersKeepResetsAndWrongPrimitiveTypesBecomeReadable() throws Exception {
        oldStore.edit().putBoolean("reseam_settings_moved", true).putBoolean(CONTINUE, true)
                .putString(DOWNLOADED_PLAYLISTS, "False").apply();
        newStore.edit().putString(DOWNLOADED_PLAYLISTS, "False").apply();

        SettingsMigration.moveMorpheYouTubeSettings(build(toggle(CONTINUE), toggle(DOWNLOADED_PLAYLISTS)));

        assertFalse(newStore.contains(CONTINUE));
        assertFalse(newStore.getBoolean(DOWNLOADED_PLAYLISTS, true));
        assertTrue(oldStore.getBoolean(CONTINUE, false));
    }

    @Test
    public void previewKeyOfTheAdditionalSettingsRowMovesToMorpheKeyAndNeverOverridesANewValue() throws Exception {
        String previewKey = "revanced_hide_player_flyout_menu_additional_settings";
        String key = "morphe_hide_player_flyout_additional_settings";
        newStore.edit().putBoolean(previewKey, true).apply();

        SettingsMigration.moveMorpheYouTubeSettings(build(toggle(key)));
        assertTrue(newStore.getBoolean(key, false));
        assertFalse(newStore.contains(previewKey));

        newStore.edit().putBoolean(key, false).putBoolean(previewKey, true).apply();
        SettingsMigration.moveMorpheYouTubeSettings(build(toggle(key)));
        assertFalse(newStore.getBoolean(key, true));
        assertFalse(newStore.contains(previewKey));
    }

    @Test
    public void savedOpacityInTheOldYouTubeStoreSurvivesUntilBothSlidersExist() throws Exception {
        String transport = "morphe_player_transport_background_opacity";
        String overlay = "morphe_player_other_overlay_background_opacity";
        var oldestStore = app.getSharedPreferences("youtube", Context.MODE_PRIVATE);
        oldestStore.edit().putString("morphe_player_control_buttons_background_opacity", "53").apply();
        SettingsMigration.moveMorpheYouTubeSettings(build(number(transport)));
        assertEquals("53", newStore.getString(transport, null));
        assertFalse(newStore.contains(overlay));
        newStore.edit().putString(transport, "19").apply();
        SettingsMigration.moveMorpheYouTubeSettings(build(number(transport), number(overlay)));
        assertEquals("19", newStore.getString(transport, null));
        assertEquals("53", newStore.getString(overlay, null));
    }

    @Test
    public void invalidLegacySliderDoesNotPoisonLaterBackupRestore() throws Exception {
        String opacity = "morphe_player_transport_background_opacity";
        var build = build(number(opacity));
        oldStore.edit().putString("morphe_player_control_buttons_background_opacity", "101").apply();
        SettingsMigration.moveMorpheYouTubeSettings(build);
        assertFalse(newStore.contains(opacity));
        assertEquals(1, SettingsMigration.importMorpheBackup(
                build, false, new org.json.JSONObject().put(opacity, 42)));
        assertEquals("42", newStore.getString(opacity, null));
    }

    @Test
    public void legacyMusicFileSwitchOnlySetsTheNewDownloadMode() throws Exception {
        String oldFiles = "morphe_music_in_app_downloads";
        String nativeDownloads = "morphe_music_native_downloads";
        String mark = "morphe_music_downloads_mark";
        oldStore.edit().putBoolean(oldFiles, true).putBoolean(nativeDownloads, true).putBoolean(mark, true).apply();
        var schema = build(toggle(oldFiles), toggle(nativeDownloads), toggle(mark),
                choice(DOWNLOAD, "STREAM", "DEVICE_FILES", "DELEGATED"));
        SettingsMigration.moveMorpheMusicSettings(schema);

        assertEquals("DEVICE_FILES", newStore.getString(DOWNLOAD, null));
        assertFalse(newStore.contains(oldFiles));
        assertFalse(newStore.contains(nativeDownloads));
        assertFalse(newStore.contains(mark));
        assertEquals(0, SettingsMigration.importMorpheBackup(schema, true,
                new org.json.JSONObject().put(oldFiles, true).put(nativeDownloads, true).put(mark, true)));
        assertFalse(newStore.contains(oldFiles));
        assertFalse(newStore.contains(nativeDownloads));
        assertFalse(newStore.contains(mark));
    }

    @Test
    public void malformedSponsorBlockColorDoesNotBlockOtherBackupValues() throws Exception {
        String color = "sb_sponsor_color";
        var file = new org.json.JSONObject().put(color, "#F").put(CONTINUE, true);

        assertEquals(1, SettingsMigration.importMorpheBackup(build(setting("color", color), toggle(CONTINUE)),
                false, file));
        assertTrue(newStore.getBoolean(CONTINUE, false));
        assertFalse(newStore.contains(color));
    }

    private static String setting(String type, String key) throws org.json.JSONException {
        return new org.json.JSONObject().put("type", type).put("key", key).toString();
    }

    private static String number(String key) throws org.json.JSONException {
        var slider = new org.json.JSONObject().put("min", 0).put("max", 100);
        return new org.json.JSONObject().put("type", "number").put("key", key).put("slider", slider).toString();
    }

    private static String toggle(String key) throws org.json.JSONException {
        return setting("toggle", key);
    }

    private static String choice(String key, String... values) throws org.json.JSONException {
        var choices = new org.json.JSONArray();
        for (String value : values) choices.put(new org.json.JSONObject().put("value", value));
        return new org.json.JSONObject().put("type", "choice").put("key", key).put("choices", choices).toString();
    }

    private Context build(String... settings) throws Exception {
        return build(new org.json.JSONArray(), settings);
    }

    private Context build(org.json.JSONArray stored, String... settings) throws Exception {
        Path archive = Files.createTempFile(app.getCacheDir().toPath(), "staged-schema", ".zip");
        try (var zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("assets/reseam/rvx-lavin/settings.json"));
            var rows = new org.json.JSONArray();
            for (String setting : settings) rows.put(new org.json.JSONObject(setting));
            var section = new org.json.JSONObject().put("settings", rows);
            var schema = new org.json.JSONObject().put("stored", stored)
                    .put("sections", new org.json.JSONArray().put(section));
            zip.write(schema.toString().getBytes(StandardCharsets.UTF_8));
        }
        AssetManager assets = ReflectionHelpers.callConstructor(AssetManager.class);
        int cookie = callInstanceMethod(assets, "addAssetPath", from(String.class, archive.toString()));
        assertTrue(cookie > 0);
        return new ContextWrapper(app) {
            @Override public AssetManager getAssets() { return assets; }
        };
    }
}
