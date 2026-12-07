/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.settings

import app.morphe.extension.shared.settings.SharedSettingsStrings as Strings
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.patches.shared.SharedPatchStrings
import app.morphe.patches.shared.settings.SETTINGS_BACKUP
import app.morphe.patches.shared.settings.SETTINGS_DOWNLOADS
import app.morphe.patches.shared.settings.SETTINGS_PRIVACY
import app.morphe.patches.shared.settings.SettingsSections
import app.morphe.patches.shared.settings.registerSettingsSections
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.reseam.patch.patch

@Suppress("unused")
val settingsSectionsPatch = patch(SharedPatchStrings.settingsSections) {
    description(SharedPatchStrings.settingsSectionsDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(settingsPatch)

    execute { registerSettingsSections { arrangeYouTube() } }
}

internal fun SettingsSections.arrangeYouTube() = with(YouTubeSettingsPages) {
    experimentalFlags(YouTubeSettingsStrings.sectionRevancedPreferenceCategoryExperimentalFlag)

    screen(comments.id, comments.title, "morphe_copy_comments")
    move(general.id, comments.id, "morphe_copy_comments")
    move(player.id, comments.id, "morphe_copy_comments")

    screen(captionsScreen.id, captionsScreen.title, "morphe_preferred_caption_language_dialog")
    move(
        general.id, captionsScreen.id, "morphe_preferred_caption_language_dialog", "revanced_auto_captions_style",
        "revanced_disable_auto_captions", "morphe_auto_translate_additional_languages",
    )
    move(player.id, captionsScreen.id, "revanced_sanitize_video_subtitle")

    screen(SETTINGS_DOWNLOADS, Strings.rvxSettingsScreenDownloads, "revanced_override_video_download_button")
    move(
        hookButtons.id, SETTINGS_DOWNLOADS,
        "revanced_override_playlist_download_button", "revanced_external_downloader_package_name_playlist_dialog",
        "revanced_override_video_download_button", "revanced_external_downloader_package_name_video_dialog",
        "morphe_external_downloader_quick_menu", "revanced_override_video_download_button_queue_manager",
        "morphe_feed_download_flyout_button",
        "revanced_in_app_downloader", "revanced_replace_downloads_page", "revanced_open_offline_library",
        "revanced_offline_use_youtube_player", "revanced_show_offline_library_button",
    )
    promote(offlineDownloadOptions.id, SETTINGS_DOWNLOADS)

    screen(themeSettings.id, Strings.rvxSettingsScreenAppearance, themeSettings.id)
    promote(snackBar.id, themeSettings.id)
    promote("morphe_glass_menus_screen", themeSettings.id)
    move(
        general.id, themeSettings.id, "revanced_enable_gradient_loading_screen", "revanced_hide_visual_spacer",
        "revanced_settings_disable_bold_icons", "revanced_force_system_font", "morphe_force_animations",
        "revanced_hide_status_bar", "morphe_fix_status_bar_layout", "revanced_fix_hype_button_icon",
        "revanced_change_form_factor",
    )
    move(navigationBar.id, themeSettings.id, "revanced_hide_status_bar", "morphe_fix_status_bar_layout")

    screen(navigationBar.id, Strings.rvxSettingsScreenNavigation, navigationBar.id)
    promote(exploreMenu.id, navigationBar.id)
    promote(toolbar.id, navigationBar.id)
    move(general.id, navigationBar.id, "revanced_change_start_page", "revanced_change_start_page_type")
    move(misc.id, navigationBar.id, "revanced_back_button_always_exits_feed")

    screen(SETTINGS_PRIVACY, Strings.rvxSettingsScreenPrivacyLinks, watchHistory.id)
    promote(watchHistory.id, SETTINGS_PRIVACY)
    // Change share sheet is an experimental flag: it stays in Advanced, under the Experimental flags title.
    move(
        misc.id, SETTINGS_PRIVACY, "revanced_bypass_url_redirects", "revanced_open_links_externally",
        "morphe_sanitize_sharing_links", "morphe_replace_links_with_shortener",
    )

    screen(SETTINGS_BACKUP, Strings.rvxSettingsScreenBackup, patchInformation.id)
    promote(patchInformation.id, SETTINGS_BACKUP)
    moveChapter(misc.id, SETTINGS_BACKUP, YouTubeSettingsStrings.sectionRevancedSearchSettingsCategoryTitle)
    move(
        misc.id, SETTINGS_BACKUP, "revanced_language", "revanced_translations", "morphe_settings_new_indicator_days",
        "revanced_patches_update_notice", "revanced_patches_update_check", "revanced_default_app_settings",
        prepend = true,
    )
    move(themeSettings.id, SETTINGS_BACKUP, "morphe_settings_name", prepend = true)
    screen(misc.id, Strings.rvxSettingsScreenAdvanced, misc.id)
    screen(swipeControls.id, Strings.rvxSettingsScreenGestures, swipeControls.id)

    group(Strings.rvxSettingsSectionContent, ads.id, feed.id, shorts.id, comments.id, SETTINGS_DOWNLOADS)
    group(Strings.rvxSettingsSectionPlayback, player.id, video.id, swipeControls.id, captionsScreen.id)
    group(Strings.rvxSettingsSectionIntegrations, sb.id, altThumbnails.id, ryd.id, returnYoutubeUsername.id,
        gemini.id, vot.id)
    group(Strings.rvxSettingsSectionApp, general.id, themeSettings.id, navigationBar.id, SETTINGS_PRIVACY)
    group(Strings.rvxSettingsSectionMiscellaneous, SETTINGS_BACKUP, misc.id)
}
