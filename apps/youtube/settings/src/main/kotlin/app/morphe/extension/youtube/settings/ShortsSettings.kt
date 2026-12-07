// Modified by lavinhoque33, 2026-12-04

package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.Slider
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.number
import app.reseam.patch.settings.toggle

object ShortsSettings : SettingsGroup(YouTubeSettingsStrings) {
    val hideShortsDimming by
        toggle(
            default = false,
            key = "revanced_hide_shorts_dimming",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_swipe_overlay_progress_brightness_color"),
        )
    val shortsOverlayOpacity by
        number(
            default = 100.0,
            key = "revanced_shorts_overlay_opacity",
            slider = Slider(0.0, 100.0, 1.0, "%"),
            icon = PreferenceIcons.icon("revanced_swipe_overlay_background_opacity"),
        )
    val shortsImmersiveStatusBar by
        toggle(
            default = false,
            key = "revanced_shorts_immersive_status_bar",
            icon = PreferenceIcons.icon("revanced_hide_status_bar"),
        )
    val shortsAmbientMode by
        toggle(
            default = false,
            key = "revanced_shorts_ambient_mode",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_preference_screen_ambient_mode"),
        )
    val disableResumingShortsPlayer by
        toggle(
            default = true,
            key = "revanced_disable_resuming_shorts_player",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_disable_resuming_miniplayer"),
        )
    val disableShortsBackgroundPlayback by
        toggle(
            default = false,
            key = "revanced_disable_shorts_background_playback",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("offline_key"),
        )
    val enableShortsIncognitoScrolling by
        toggle(
            default = false,
            key = "morphe_enable_shorts_incognito_scrolling",
            icon = PreferenceIcons.icon("morphe_enable_shorts_incognito_scrolling"),
        )
    val skipLiveShorts by
        toggle(
            default = false,
            key = "morphe_skip_live_shorts",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("morphe_skip_live_shorts"),
        )
    val hideShortsFloatingButton by
        toggle(
            default = true,
            key = "revanced_hide_shorts_floating_button",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_floating_button"),
        )
    val hideShortsShelf by
        toggle(
            default = false,
            key = "revanced_hide_shorts_shelf",
            icon = PreferenceIcons.icon("revanced_preference_screen_shorts"),
        )
    val hideShortsShelfChannel by
        toggle(
            default = false,
            key = "revanced_hide_shorts_shelf_channel",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("account_switcher_key"),
        )
    val hideShortsShelfHomeRelatedVideos by
        toggle(
            default = true,
            key = "revanced_hide_shorts_shelf_home_related_videos",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_navigation_home_button"),
        )
    val hideShortsShelfSearch by
        toggle(
            default = true,
            key = "revanced_hide_shorts_shelf_search",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_shorts_shelf_search"),
        )
    val hideShortsShelfSubscriptions by
        toggle(
            default = true,
            key = "revanced_hide_shorts_shelf_subscriptions",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_navigation_subscriptions_button"),
        )
    val hideShortsShelfVideoDescription by
        toggle(
            default = true,
            key = "revanced_hide_shorts_shelf_video_description",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_preference_screen_video_description"),
        )
    val hideShortsShelfHistory by
        toggle(
            default = false,
            key = "revanced_hide_shorts_shelf_history",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("history_key"),
        )
    val shortsAutoplay by
        toggle(
            default = false,
            key = "revanced_shorts_autoplay",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_shorts_autoplay"),
        )
    val shortsAutoplayBackground by
        toggle(
            default = true,
            key = "revanced_shorts_autoplay_background",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val shortsPlayerType by
        choice(
            default = "SHORTS_PLAYER",
            choices =
                listOf(
                    Choice("SHORTS_PLAYER", YouTubeSettingsStrings.shortsPlayerTypeShortsPlayer),
                    Choice("REGULAR_PLAYER", YouTubeSettingsStrings.shortsPlayerTypeRegularPlayer),
                    Choice("REGULAR_PLAYER_FULLSCREEN", YouTubeSettingsStrings.shortsPlayerTypeRegularPlayerFullscreen),
                ),
            key = "revanced_shorts_player_type",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_preference_screen_player"),
        )
    val shortsIconStyle by
        choice(
            default = "AUTO",
            choices =
                listOf(
                    Choice("AUTO", YouTubeSettingsStrings.morpheAppRefreshRateDefault),
                    Choice("ORIGINAL", YouTubeSettingsStrings.morpheShortsIconStyleEntryOriginal),
                    Choice("CAIRO", YouTubeSettingsStrings.morpheShortsIconStyleEntryCairo),
                    Choice("OUTLINE", YouTubeSettingsStrings.morpheShortsIconStyleEntryOutline),
                    Choice("OUTLINE_CIRCLE", YouTubeSettingsStrings.morpheShortsIconStyleEntryOutlineCircle),
                    Choice("ROUND", YouTubeSettingsStrings.morpheShortsIconStyleEntryRound),
                    Choice("YOUTUBE_OUTLINE", YouTubeSettingsStrings.morpheShortsIconStyleEntryYoutubeOutline),
                    Choice("FLUENT", YouTubeSettingsStrings.morpheShortsIconStyleEntryFluent),
                    Choice("PHOSPHOR", YouTubeSettingsStrings.morpheShortsIconStyleEntryPhosphor),
                    Choice("PHOSPHOR_LIGHT", YouTubeSettingsStrings.morpheShortsIconStyleEntryPhosphorLight),
                    Choice("PHOSPHOR_DUOTONE", YouTubeSettingsStrings.morpheShortsIconStyleEntryPhosphorDuotone),
                    Choice("IONICONS", YouTubeSettingsStrings.morpheShortsIconStyleEntryIonicons),
                    Choice("SHARP", YouTubeSettingsStrings.morpheShortsIconStyleEntrySharp),
                ),
            key = "morphe_shorts_icon_style",
            icon = PreferenceIcons.icon("revanced_preference_screen_shorts"),
        )
}
