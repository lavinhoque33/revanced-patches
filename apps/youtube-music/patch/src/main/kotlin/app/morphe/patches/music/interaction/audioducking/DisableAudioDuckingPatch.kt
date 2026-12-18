/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/4618
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-03
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.music.interaction.audioducking

import app.morphe.extension.music.patches.bindings.DisableAudioDuckingPatch
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.patch.PatchList.DISABLE_AUDIO_DUCKING
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.reseam.patch.before
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point

private const val AUDIO_FOCUS_LISTENER = $$"Landroid/media/AudioManager$OnAudioFocusChangeListener;"
private const val HANDLER = "Landroid/os/Handler;"
private const val AUDIO_ATTRIBUTES_COMPAT = "Landroidx/media/AudioAttributesCompat;"

/** The index of the last constructor argument of an instance call, counting the object first. */
private const val WILL_PAUSE_WHEN_DUCKED_ARGUMENT = 4

/** Requests the audio focus; the last parameter of the AudioFocusRequestCompat it builds is "will pause when ducked". */
private val AudioFocusRequestFingerprint = method("AudioFocusRequestFingerprint") {
    returns("V")
    params()
    strings("AudioFocus Requested")
    calls {
        name("<init>")
        params(AUDIO_FOCUS_LISTENER, HANDLER, AUDIO_ATTRIBUTES_COMPAT, "Z")
    }
}

/** Receives the focus changes the system sends to the app. */
internal val AudioFocusChangeFingerprint = method("AudioFocusChangeFingerprint") {
    name("onAudioFocusChange")
    returns("V")
    params("I")
    strings("AudioFocus DUCK")
}

private val rows = SettingsRows()

@Suppress("unused")
val disableAudioDuckingPatch = patch(DISABLE_AUDIO_DUCKING.title) {
    description(DISABLE_AUDIO_DUCKING.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    dependsOn(settingsPatch)

    settings(musicSettings) { rows.sections() }

    execute {
        // Resolve both hooks before changing anything. Older focus implementations are skipped, not failed.
        val requestCall = runCatching {
            AudioFocusChangeFingerprint.method
            AudioFocusRequestFingerprint.point {
                invokeDirect {
                    name("<init>")
                    params(AUDIO_FOCUS_LISTENER, HANDLER, AUDIO_ATTRIBUTES_COMPAT, "Z")
                }
            }.also { it.index }
        }.getOrElse {
            log.warn(
                "Disable audio ducking: incompatible audio focus implementation. " +
                    "Skipping this Music version: ${it.message}"
            )
            return@execute
        }

        // Android ducks the app itself, unless the request declares that the app pauses when ducked.
        requestCall.captureArgumentAs("willPause", WILL_PAUSE_WHEN_DUCKED_ARGUMENT, "Z").before {
            capture("willPause").assign(DisableAudioDuckingPatch.willPauseWhenDucked(capture("willPause")))
        }

        // The app is then told to duck, and would lower the volume itself.
        AudioFocusChangeFingerprint.before {
            whenTrue(DisableAudioDuckingPatch.ignoreAudioFocusChange(param(0))) { returnVoid() }
        }

        rows.addSwitchPreference(CategoryType.PLAYER, "morphe_music_disable_audio_ducking")

        DISABLE_AUDIO_DUCKING.markIncluded()
    }
}
