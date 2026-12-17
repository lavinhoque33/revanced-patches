// Modified by lavinhoque33, 2026-12-04

package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.toggle

object ShortsPlayerComponentsActionButtonsSettings : SettingsGroup(YouTubeSettingsStrings) {
    val hideShortsLikeButton by
        toggle(
            default = false,
            key = "revanced_hide_shorts_like_button",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_quick_actions_like_button"),
        )
    val hideShortsCommentsButton by
        toggle(
            default = false,
            key = "revanced_hide_shorts_comments_button",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_quick_actions_comment_button"),
        )
    val hideShortsSaveButton by
        toggle(
            default = false,
            key = "revanced_hide_shorts_save_button",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_playlist_button"),
        )
    val hideShortsRemixButton by
        toggle(
            default = false,
            key = "revanced_hide_shorts_remix_button",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_shorts_remix_button"),
        )
    val hideShortsShareButton by
        toggle(
            default = false,
            key = "revanced_hide_shorts_share_button",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_shorts_share_button"),
        )
    val hideShortsSoundButton by
        toggle(
            default = false,
            key = "revanced_hide_shorts_sound_button",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_shorts_sound_button"),
        )
    val shortsClearScreenButton by
        toggle(
            default = false,
            key = "revanced_shorts_clear_screen_button",
            icon = PreferenceIcons.icon("revanced_preference_screen_fullscreen"),
        )
    val shortsDownloadButton by
        toggle(
            default = false,
            key = "revanced_shorts_download_button",
            icon = PreferenceIcons.icon("revanced_overlay_button_external_downloader"),
        )
    val shortsDescriptionButton by
        toggle(
            default = false,
            key = "revanced_shorts_description_button",
            icon = PreferenceIcons.icon("revanced_preference_screen_video_description"),
        )
    val shortsQualityButton by
        toggle(
            default = false,
            key = "revanced_shorts_quality_button",
            icon = PreferenceIcons.icon("video_quality_settings_key"),
        )
}
