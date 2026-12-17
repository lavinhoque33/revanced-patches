// Modified by lavinhoque33, 2026-12-04.
// Modified by lavin33, 2026-12-04.

package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.Slider
import app.reseam.patch.settings.number
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.action
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

object VideoPlaybackSpeedSettings : SettingsGroup(YouTubeSettingsStrings) {
    val videoDelay by number(
        default = 0.0, key = "morphe_video_delay", slider = Slider(-5000.0, 5000.0, 25.0, "ms"),
        takesEffect = TakesEffect.IMMEDIATELY,
    )
    val videoDelayBluetoothOnly by toggle(
        default = true, key = "morphe_video_delay_bluetooth_only", takesEffect = TakesEffect.IMMEDIATELY,
    )
    val defaultPlaybackSpeed by
        text(default = "-2.0", key = "revanced_default_playback_speed", takesEffect = TakesEffect.IMMEDIATELY)
    val defaultPlaybackSpeedDialog by action(key = "revanced_default_playback_speed_dialog", icon = PreferenceIcons.icon("revanced_overlay_button_speed_dialog"))
    val keepPlaybackSpeedOnLiveStreams by
        toggle(
            default = false,
            key = "revanced_keep_playback_speed_on_live_streams",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_overlay_button_speed_dialog"),
        )
    val defaultPlaybackAudioPitch by
        text(default = "-2.0", key = "revanced_default_playback_audio_pitch", takesEffect = TakesEffect.IMMEDIATELY)
    val defaultPlaybackAudioPitchDialog by action(key = "revanced_default_playback_audio_pitch_dialog", icon = PreferenceIcons.icon("revanced_default_playback_audio_pitch"))
    val rememberPlaybackSpeedLastSelected by
        toggle(
            default = true,
            key = "revanced_remember_playback_speed_last_selected",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val rememberPlaybackSpeedLastSelectedToast by
        toggle(
            default = true,
            key = "revanced_remember_playback_speed_last_selected_toast",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val defaultPlaybackSpeedShorts by
        text(default = "-2.0", key = "revanced_default_playback_speed_shorts", takesEffect = TakesEffect.IMMEDIATELY)
    val defaultPlaybackSpeedShortsDialog by action(key = "revanced_default_playback_speed_shorts_dialog", icon = PreferenceIcons.icon("revanced_default_playback_speed_shorts"))
    val rememberPlaybackSpeedShortsLastSelected by
        toggle(
            default = true,
            key = "revanced_remember_playback_speed_shorts_last_selected",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val rememberPlaybackSpeedShortsLastSelectedToast by
        toggle(
            default = true,
            key = "revanced_remember_playback_speed_shorts_last_selected_toast",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val enableCustomPlaybackSpeed by
        toggle(default = true, key = "revanced_enable_custom_playback_speed")
    val enablePlaybackAudioPitch by
        toggle(
            default = false,
            key = "revanced_enable_playback_audio_pitch_controls",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val playbackAudioTimeStretching by
        toggle(
            default = true,
            key = "revanced_playback_audio_time_stretching",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val customPlaybackSpeedMenuType by
        choice(
            default = "CUSTOM_MODERN",
            choices =
                listOf(
                    Choice("YOUTUBE_LEGACY", YouTubeSettingsStrings.customPlaybackSpeedMenuTypeYoutubeLegacy),
                    Choice("CUSTOM_NO_THEME", YouTubeSettingsStrings.customPlaybackSpeedMenuTypeCustomNoTheme),
                    Choice("CUSTOM_LEGACY", YouTubeSettingsStrings.customPlaybackSpeedMenuTypeCustomLegacy),
                    Choice("CUSTOM_MODERN", YouTubeSettingsStrings.customPlaybackSpeedMenuTypeCustomModern),
                ),
            key = "revanced_custom_playback_speed_menu_type",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val customPlaybackSpeeds by
        text(
            default = "0.25\n0.5\n0.75\n1.0\n1.25\n1.5\n1.75\n2.0\n2.25\n2.5",
            multiline = true,
            key = "revanced_custom_playback_speeds",
            showValue = false,
        )
    val customPlaybackAudioPitches by
        text(
            default = "",
            key = "revanced_custom_playback_audio_pitches",
            showValue = false,
        )
}
