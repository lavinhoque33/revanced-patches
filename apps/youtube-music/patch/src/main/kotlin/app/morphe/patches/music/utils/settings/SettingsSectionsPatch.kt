/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.utils.settings

import app.morphe.extension.shared.settings.SharedSettingsStrings as Strings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.shared.SharedPatchStrings
import app.morphe.patches.shared.settings.SETTINGS_BACKUP
import app.morphe.patches.shared.settings.SETTINGS_CAPTIONS
import app.morphe.patches.shared.settings.SETTINGS_DOWNLOADS
import app.morphe.patches.shared.settings.SETTINGS_PRIVACY
import app.morphe.patches.shared.settings.SETTINGS_SCREEN_PREFIX
import app.morphe.patches.shared.settings.SettingsSections
import app.morphe.patches.shared.settings.registerSettingsSections
import app.reseam.patch.patch

@Suppress("unused")
val settingsSectionsPatch = patch(SharedPatchStrings.settingsSections) {
    description(SharedPatchStrings.settingsSectionsDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(settingsPatch)

    execute { registerSettingsSections { arrangeMusic() } }
}

private fun SettingsSections.arrangeMusic() = with(MusicSettingsPages) {
    screen(SETTINGS_DOWNLOADS, Strings.rvxSettingsScreenDownloads, "morphe_music_download_method_selector")
    screen(SETTINGS_DOWNLOADS, Strings.rvxSettingsScreenDownloads, "revanced_external_downloader_action")
    move(
        misc.id, SETTINGS_DOWNLOADS,
        "morphe_music_download_method_selector", "morphe_music_download_quality",
        "morphe_music_download_video_quality", "revanced_external_downloader_action",
        "revanced_external_downloader_package_name_dialog", "revanced_external_downloader_flyout_menu",
        "morphe_music_downloaded_checkmarks", "morphe_music_start_downloaded_in_audio",
        "morphe_music_open_downloads", "morphe_music_export_device_files", "morphe_music_stream_downloads",
    )
    promote("morphe_music_downloads_category", SETTINGS_DOWNLOADS)

    screen(SETTINGS_CAPTIONS, Strings.rvxSettingsScreenCaptions, "revanced_disable_auto_captions")
    move(general.id, SETTINGS_CAPTIONS, "revanced_disable_auto_captions")
    move(general.id, player.id, "morphe_force_original_audio")
    move(
        misc.id, player.id, "revanced_disable_music_video_in_album",
        "revanced_disable_music_video_in_album_redirect_type", "morphe_music_play_album_songs",
    )

    // The Reseam theme page already contains the branding and theme controls as native chapters.
    screen(themeSettings.id, Strings.rvxSettingsScreenAppearance, themeSettings.id)
    promote("morphe_glass_menus_screen", themeSettings.id)
    screen(navigation.id, Strings.rvxSettingsScreenNavigation, navigation.id)
    move(general.id, navigation.id, "revanced_change_start_page")

    screen(SETTINGS_PRIVACY, Strings.rvxSettingsScreenPrivacyLinks, "revanced_watch_history_type")
    move(
        misc.id, SETTINGS_PRIVACY, "revanced_watch_history_type", "morphe_sanitize_sharing_links",
        "morphe_replace_music_with_youtube", "revanced_change_share_sheet",
    )

    screen(SETTINGS_BACKUP, Strings.rvxSettingsScreenBackup, "revanced_default_app_settings")
    move(themeSettings.id, SETTINGS_BACKUP, "morphe_settings_name")
    move(general.id, SETTINGS_BACKUP, "revanced_settings_shortcut")
    move(
        misc.id, SETTINGS_BACKUP, "revanced_settings_import_export", "morphe_settings_new_indicator_days",
        "revanced_translations", "revanced_patches_update_notice", "revanced_patches_update_check",
        "revanced_default_app_settings", "revanced_app_info",
    )
    move(misc.id, SETTINGS_BACKUP, "revanced_settings_search_history", "revanced_settings_show_slider_summaries",
        heading = Strings.rvxSettingsSearch)
    screen(misc.id, Strings.rvxSettingsScreenAdvanced, misc.id)

    group(Strings.rvxSettingsSectionContent, ads.id, feed.id, SETTINGS_DOWNLOADS)
    group(Strings.rvxSettingsSectionPlayback, player.id, video.id, lyrics.id, SETTINGS_CAPTIONS)
    group(Strings.rvxSettingsSectionIntegrations, sponsorBlock.id, returnYoutubeDislike.id, returnYoutubeUsername.id,
        "${SETTINGS_SCREEN_PREFIX}scrobbling", "${SETTINGS_SCREEN_PREFIX}discord_rpc")
    group(Strings.rvxSettingsSectionApp, general.id, themeSettings.id, account.id, navigation.id, actionBar.id,
        flyout.id, SETTINGS_PRIVACY)
    group(Strings.rvxSettingsSectionMiscellaneous, SETTINGS_BACKUP, misc.id)
}
