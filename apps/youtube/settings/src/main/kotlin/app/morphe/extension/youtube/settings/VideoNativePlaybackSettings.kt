// Modified by lavinhoque33, 2026-12-04.

package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.toggle

object VideoNativePlaybackSettings : SettingsGroup(YouTubeSettingsStrings) {
    val restoreCastPlayQueue by toggle(
        default = false, key = "morphe_restore_cast_play_queue", takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("revanced_hide_player_cast_button"),
    )
    val pauseOnAudioInterrupt by toggle(
        default = false, key = "morphe_pause_on_audio_interrupt",
        icon = PreferenceIcons.icon("playback_key"),
    )
}
