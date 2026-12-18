/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.extension.music.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.Slider
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.action
import app.reseam.patch.settings.note
import app.reseam.patch.settings.number
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

private val minSongDurationSlider = Slider(10.0, 60.0, 5.0, "s")
private val delayPercentSlider = Slider(30.0, 95.0, 5.0, "%")
private val delaySecondsSlider = Slider(30.0, 360.0, 10.0, "s")

/**
 * Last.fm and ListenBrainz scrobbling. The session key, user name and token leave the device only in an export
 * the user ticked them for.
 */
object ScrobblingSettings : SettingsGroup(MusicSettingsStrings) {
    val listenbrainzEnabled by
        toggle(
            default = false,
            key = "morphe_music_listenbrainz_enabled",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val listenbrainzToken by
        text(
            default = "",
            key = "morphe_music_listenbrainz_token",
            takesEffect = TakesEffect.IMMEDIATELY,
            showValue = false,
        )
    val listenbrainzAccount by action(key = "morphe_music_listenbrainz_account")
    val listenbrainzNowPlaying by
        toggle(
            default = false,
            key = "morphe_music_listenbrainz_now_playing",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val listenbrainzMinSongDuration by
        number(
            default = 30.0,
            key = "morphe_music_listenbrainz_min_song_duration",
            slider = minSongDurationSlider,
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val listenbrainzDelayPercent by
        number(
            default = 50.0,
            key = "morphe_music_listenbrainz_delay_percent",
            slider = delayPercentSlider,
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val listenbrainzDelaySeconds by
        number(
            default = 180.0,
            key = "morphe_music_listenbrainz_delay_seconds",
            slider = delaySecondsSlider,
            takesEffect = TakesEffect.IMMEDIATELY,
        )

    val lastfmEnabled by
        toggle(
            default = false,
            key = "morphe_music_lastfm_enabled",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val lastfmSessionKey by
        text(
            default = "",
            key = "morphe_music_lastfm_session_key",
            takesEffect = TakesEffect.IMMEDIATELY,
            showValue = false,
        )
    val lastfmUsername by
        text(
            default = "",
            key = "morphe_music_lastfm_username",
            takesEffect = TakesEffect.IMMEDIATELY,
            showValue = false,
        )
    val lastfmAccount by action(key = "morphe_music_lastfm_account")
    val lastfmNowPlaying by
        toggle(
            default = false,
            key = "morphe_music_lastfm_now_playing",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val lastfmLoveOnLike by
        toggle(
            default = false,
            key = "morphe_music_lastfm_love_on_like",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val lastfmMinSongDuration by
        number(
            default = 30.0,
            key = "morphe_music_lastfm_min_song_duration",
            slider = minSongDurationSlider,
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val lastfmDelayPercent by
        number(
            default = 50.0,
            key = "morphe_music_lastfm_delay_percent",
            slider = delayPercentSlider,
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val lastfmDelaySeconds by
        number(
            default = 180.0,
            key = "morphe_music_lastfm_delay_seconds",
            slider = delaySecondsSlider,
            takesEffect = TakesEffect.IMMEDIATELY,
        )

    val scrobblingMetadataCleanup by
        toggle(
            default = true,
            key = "morphe_music_scrobbling_metadata_cleanup",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val scrobblingCustomRegex by
        text(
            default = "",
            key = "morphe_music_scrobbling_custom_regex",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val scrobblingParseTitle by
        toggle(
            default = false,
            key = "morphe_music_scrobbling_parse_title",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val scrobblingGuessAlbum by
        toggle(
            default = false,
            key = "morphe_music_scrobbling_guess_album",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val scrobblingAbout by note(key = "morphe_music_scrobbling_about")
}
