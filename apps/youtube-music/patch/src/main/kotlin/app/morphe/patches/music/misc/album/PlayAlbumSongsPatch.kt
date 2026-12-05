/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3471
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.misc.album

import app.morphe.extension.music.patches.album.bindings.PlayAlbumSongsPatch
import app.morphe.extension.music.settings.MiscellaneousSettings
import app.morphe.extension.shared.settings.YouTubeSharedSettings
import app.morphe.extension.shared.spoof.bindings.SpoofVideoStreamsPatch
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.fix.streamingdata.spoofStreamingDataPatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.video.playerresponse.Hook
import app.morphe.patches.music.video.playerresponse.addPlayerResponseMethodHook
import app.morphe.patches.music.video.playerresponse.playerResponseMethodHookPatch
import app.morphe.patches.shared.misc.spoof.CreateStreamingDataFingerprintMatch5
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.ref
import app.reseam.patch.patch
import app.reseam.patch.settings.enabledWhile
import app.reseam.patch.types.FieldRef

private val rows = SettingsRows()

val playAlbumSongsPatch = patch(MusicPatchStrings.playAlbumSongs) {
    description(MusicPatchStrings.playAlbumSongsDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(playerResponseMethodHookPatch, spoofStreamingDataPatch)
    settings(musicSettings) { rows.sections() }
    execute {
        val details = CreateStreamingDataFingerprintMatch5.field()
        val length = bytecode.findClass(details.type)?.fields?.singleOrNull { it.fieldType == "J" }?.ref
        if (length == null) {
            log.warn("Play albums songs: no video-details duration field on this Music version. Skipping.")
            return@execute
        }
        val id = FieldRef(details.type, "c", "Ljava/lang/String;")
        // Run after the spoof dispatcher has waited on the replacement streams and resolved the song duration.
        CreateStreamingDataFingerprintMatch5.next {
            invokeStatic {
                name("setStreamingData")
                owner("Lapp/morphe/extension/shared/spoof/SpoofVideoStreamsPatch;")
            }
        }.after {
            val video = thisObject.field(details)
            whenNotNull(video) {
                video.set(length, SpoofVideoStreamsPatch.resolvePlaybackLength(video.field(id), video.field(length)))
            }
        }
        SharedPreferencesGetBooleanFingerprint.before {
            whenTrue(PlayAlbumSongsPatch.ignoreDontPlayMusicVideoSetting(param(0))) { returnFalse() }
        }
        addPlayerResponseMethodHook(Hook.VideoIdAndPlaylistId(PlayAlbumSongsPatch.newPlayerResponse))
        rows.show(CategoryType.MISC, MiscellaneousSettings.playAlbumSongs)
        enabledWhile(MiscellaneousSettings.playAlbumSongs, YouTubeSharedSettings.spoofVideoStreams)
    }
}
