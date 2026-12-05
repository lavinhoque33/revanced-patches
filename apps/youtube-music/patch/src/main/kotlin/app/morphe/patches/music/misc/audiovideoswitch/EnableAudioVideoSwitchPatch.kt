/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3471
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.misc.audiovideoswitch

import app.morphe.extension.music.patches.misc.bindings.AutoSongVersionPatch
import app.morphe.extension.music.patches.misc.bindings.EnableAudioVideoSwitchPatch
import app.morphe.extension.music.settings.PlayerSettings
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.misc.album.SharedPreferencesGetBooleanFingerprint
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.mediasession.musicMediaSessionPatch
import app.morphe.patches.music.utils.playservice.is_9_00_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.queue.installQueueConstructorCapture
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.video.information.videoInformationPatch
import app.morphe.patches.music.video.playerresponse.Hook
import app.morphe.patches.music.video.playerresponse.addPlayerResponseMethodHook
import app.morphe.patches.music.video.playerresponse.playerResponseMethodHookPatch
import app.reseam.patch.patch
import app.reseam.patch.settings.onEnabled

private val rows = SettingsRows()

val enableAudioVideoSwitchPatch = patch(MusicPatchStrings.enableAudioVideoSwitch) {
    description(MusicPatchStrings.enableAudioVideoSwitchDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(versionCheckPatch, videoInformationPatch, musicMediaSessionPatch, playerResponseMethodHookPatch)
    settings(musicSettings) { rows.sections() }

    execute {
        if (!is_9_00_or_greater) {
            log.warn("Enable audio/video switch requires YouTube Music 9.00 or newer. Skipping.")
            return@execute
        }

        val preferences = SharedPreferencesGetBooleanFingerprint.method.classDef.methods.single { it.name == "<init>" }
        val queue = resolveAudioVideoQueue()
        val installMode = prepareSongVideoMode()
        installAudioVideoSwitchQueue(queue)
        installMode()
        installQueueConstructorCapture(preferences) { AutoSongVersionPatch.setAccountPreferences(thisObject) }
        AutoSongVersionPatch.supported.implement { returnTrue() }
        addPlayerResponseMethodHook(Hook.VideoIdAndPlaylistId(AutoSongVersionPatch.trackPlaylist))

        rows.show(CategoryType.PLAYER, PlayerSettings.enableAudioVideoSwitch)
        onEnabled(PlayerSettings.enableAudioVideoSwitch) {
            returnValue(EnableAudioVideoSwitchPatch.pillVisible())
        }
        rows.show(CategoryType.PLAYER, PlayerSettings.autoSongVersion)
    }
}
