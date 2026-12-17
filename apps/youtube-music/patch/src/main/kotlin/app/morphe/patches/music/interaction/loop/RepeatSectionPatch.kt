/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.loop

import app.morphe.extension.music.patches.loop.bindings.RepeatSection
import app.morphe.extension.music.settings.PlayerSettings
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.playservice.is_8_51_or_greater
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.video.information.ModernVideoEndFingerprint
import app.morphe.patches.music.video.information.videoEndFingerprint
import app.morphe.patches.music.video.information.videoIdHook
import app.morphe.patches.music.video.information.videoInformationPatch
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.ref
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.settings.onChange

private const val PLAYBACK = $$"Lapp/morphe/extension/music/patches/loop/RepeatSection$Playback;"
private const val TIME_BAR = "Lcom/google/android/apps/youtube/music/watchpage/MusicPlaybackControlsTimeBar;"
private const val EXO = "Landroidx/media3/exoplayer/ExoPlayer;"

private data class ClockAbi(val position: String, val duration: String, val playing: String)
private val clockAbis = mapOf(
    "8.12.54" to ClockAbi("r", "s", "h"),
    "8.28.54" to ClockAbi("s", "t", "i"),
    "8.30.54" to ClockAbi("s", "t", "i"),
    "9.15.51" to ClockAbi("v", "w", "k"),
    "9.40.51" to ClockAbi("r", "s", "g"),
    "9.45.51" to ClockAbi("r", "s", "g"),
    "9.50.51" to ClockAbi("r", "s", "g"),
)
private val next = method("A–B repeat gapless advance") { returns("V"); params(); strings("gapless.seek.next") }
private val load = method("A–B repeat load") { returns("V"); stringsStartingWith("MedialibPlayer.loadVideo(") }
private val stop = method("A–B repeat stop") {
    stringsStartingWith("MedialibPlayer.stopVideo()")
}
private val skip = method("A–B repeat skip") {
    stringsStartingWith("MedialibPlayer.playNextInQueue()")
}
private val rows = SettingsRows()

val repeatSectionPatch = patch(MusicPatchStrings.abRepeat) {
    description(MusicPatchStrings.abRepeatDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(videoInformationPatch)
    settings(musicSettings) { rows.sections() }

    execute {
        val abi = clockAbis[manifest.versionName]
        if (abi == null) {
            log.warn("A–B repeat: no native playback clock for this Music version. Skipping.")
            return@execute
        }
        val coordinator = klass(next.owner)
        val player = coordinator.classDef.fields.single { it.fieldType == EXO }.ref
        val constructor = coordinator.method("<init>")
        val timeBar = klass(TIME_BAR).method("<init>") {
            params("Landroid/content/Context;", "Landroid/util/AttributeSet;")
        }
        val seek = if (is_8_51_or_greater) ModernVideoEndFingerprint else videoEndFingerprint

        coordinator.classDef.addInterface(PLAYBACK)
        listOf(
            Triple("rvxRepeatPosition", abi.position, "J"),
            Triple("rvxRepeatDuration", abi.duration, "J"),
            Triple("rvxRepeatPlaying", abi.playing, "Z"),
        ).forEach { (bridge, nativeName, type) ->
            coordinator.addMethod(bridge, "()$type") {
                val exo = thisObject.field(player)
                whenNull(exo) { returnValue(if (type == "Z") bool(false) else long(-1)) }
                returnValue(exo.callInterface(EXO, nativeName, "()$type"))
            }
        }
        constructor.after { RepeatSection.onPlaybackCreated(thisObject) }
        timeBar.after { RepeatSection.bindTimeBar(thisObject) }
        listOf(load, stop, skip, next).forEach { method -> method.before { RepeatSection.onPlaybackBoundary() } }
        seek.before { RepeatSection.onSeek(param(0)) }
        videoIdHook(RepeatSection.onVideoId)
        rows.show(CategoryType.PLAYER, PlayerSettings.abRepeat)
        onChange(PlayerSettings.abRepeat) { RepeatSection.refreshPreference() }
    }
}
