// Modified by lavinhoque33, 2026-12-04.
package app.morphe.extension.music.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.Slider
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.number
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

object VideoSettings : SettingsGroup(MusicSettingsStrings) {
    val customPlaybackSpeeds by
        text(
            default = "0.5\n0.8\n1.0\n1.2\n1.5\n1.8\n2.0",
            multiline = true,
            key = "revanced_custom_playback_speeds",
            showValue = false,
        )
    val rememberPlaybackSpeedLastSelected by
        toggle(
            default = true,
            key = "revanced_remember_playback_speed_last_selected",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_remember_playback_speed_last_selected"),
        )
    val rememberPlaybackSpeedLastSelectedToast by
        toggle(
            default = true,
            key = "revanced_remember_playback_speed_last_selected_toast",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val rememberVideoQualityLastSelected by
        toggle(
            default = true,
            key = "revanced_remember_video_quality_last_selected",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_remember_video_quality_last_selected"),
        )
    val rememberVideoQualityLastSelectedToast by
        toggle(
            default = true,
            key = "revanced_remember_video_quality_last_selected_toast",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val defaultPlaybackSpeed by
        text(
            default = "1.0",
            key = "revanced_default_playback_speed",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val defaultVideoQualityMobile by
        text(
            default = "-2",
            key = "revanced_default_video_quality_mobile",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val defaultVideoQualityWifi by
        text(
            default = "-2",
            key = "revanced_default_video_quality_wifi",
            takesEffect = TakesEffect.IMMEDIATELY,
        )

    val videoEffectMenu by toggle(
        default = true,
        key = "morphe_music_video_effect_menu",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_music_video_effect_menu"),
    )

    // Playback rate and track dynamics.
    val playbackSpeedChangePitch by toggle(
        default = false,
        key = "morphe_music_playback_speed_change_pitch",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_music_playback_speed"),
    )
    val playbackSpeed by number(
        default = 100.0,
        key = "morphe_music_playback_speed",
        slider = Slider(25.0, 300.0, 5.0, "%"),
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_music_playback_speed"),
    )
    val preferOriginalAudioStream by toggle(
        default = false,
        key = "morphe_music_prefer_original_audio_stream",
        icon = PreferenceIcons.icon("morphe_music_prefer_original_audio_stream"),
    )
}
