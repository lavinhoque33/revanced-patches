/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.music.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.Verbatim
import app.reseam.patch.settings.action
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.note
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

/**
 * Discord Rich Presence. The login of the user is not a setting: it lives in a private store of the extension,
 * so no settings export carries it.
 */
object DiscordSettings : SettingsGroup(MusicSettingsStrings) {
    val discordRpcEnabled by
        toggle(
            default = false,
            key = "morphe_music_discord_rpc_enabled",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val discordRpcAccount by action(key = "morphe_music_discord_rpc_account")
    val discordRpcShowTimestamps by
        toggle(
            default = true,
            key = "morphe_music_discord_rpc_show_timestamps",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val discordRpcShowAlbum by
        toggle(
            default = false,
            key = "morphe_music_discord_rpc_show_album",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val discordRpcShowButtons by
        toggle(
            default = true,
            key = "morphe_music_discord_rpc_show_buttons",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val discordRpcHideWhenPaused by
        toggle(
            default = true,
            key = "morphe_music_discord_rpc_hide_when_paused",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val discordRpcMetadataCleanup by
        toggle(
            default = true,
            key = "morphe_music_discord_rpc_metadata_cleanup",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val discordRpcActivityName by
        choice(
            default = "YOUTUBE_MUSIC",
            key = "morphe_music_discord_rpc_activity_name",
            takesEffect = TakesEffect.IMMEDIATELY,
            choices = listOf(
                Choice("YOUTUBE_MUSIC", Verbatim("YouTube Music")),
                Choice("YOUTUBE_MUSIC_RVX", Verbatim("YouTube Music RVX")),
                Choice("YT_MUSIC", Verbatim("YT Music")),
                Choice("YT_MUSIC_RVX", Verbatim("YT Music RVX")),
                Choice("ARTIST", MusicSettingsStrings.discordRpcActivityNameArtist),
                Choice("SONG_TITLE", MusicSettingsStrings.discordRpcActivityNameSongTitle),
            ),
        )
    val discordRpcDetailsTemplate by
        text(
            default = "{song.name}",
            key = "morphe_music_discord_rpc_details_template",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val discordRpcStateTemplate by
        text(
            default = "{artist.name}",
            key = "morphe_music_discord_rpc_state_template",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val discordRpcButtonLabel by
        text(
            default = "Listen on YouTube Music",
            key = "morphe_music_discord_rpc_button_label",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val discordRpcAbout by note(key = "morphe_music_discord_rpc_about")
}
