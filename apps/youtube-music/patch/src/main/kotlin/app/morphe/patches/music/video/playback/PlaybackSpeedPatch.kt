/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3471
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.video.playback

import app.morphe.extension.music.patches.video.bindings.PlaybackSpeedPatch
import app.morphe.extension.music.settings.VideoSettings
import app.morphe.patches.music.utils.playservice.is_7_25_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.video.information.videoInformationPatch
import app.morphe.patches.music.video.information.videoTimeHook
import app.morphe.patches.shared.exactFlags
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methodTarget
import app.reseam.patch.patch

private const val PLAYER_ABI = "Lapp/morphe/extension/music/patches/video/SpeedParametersPlayer;"
private const val EXO = "Landroidx/media3/exoplayer/ExoPlayer;"
private val rows = SettingsRows()

private val playbackParameters = method("MusicPlaybackParametersToString") {
    name("toString")
    strings("PlaybackParameters(speed=%.2f, pitch=%.2f)")
    returns("Ljava/lang/String;")
}

internal val playbackSpeedPatch = patch {
    dependsOn(videoInformationPatch, versionCheckPatch)
    settings(musicSettings) { rows.sections() }

    execute {
        if (!is_7_25_or_greater) {
            log.warn("Playback speed slider and pitch control require YouTube Music 7.25 or newer; skipping.")
            return@execute
        }
        val type = playbackParameters.owner
        val (speed, pitch) = playbackParameters.method.instructions.mapNotNull {
            it.fieldRef?.takeIf { ref -> it.opcode == Opcode.IGET && ref.definingClass == type && ref.fieldType == "F" }
        }.distinct()
        val setter = method("Music native playback parameter setter") {
            exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
            params(type)
            returns("V")
            custom { EXO in classDef.interfaces }
        }
        val player = klass(setter.owner)
        val constructors = player.classDef.methods.filter { it.name == "<init>" }
        player.classDef.addInterface(PLAYER_ABI)
        setter.before {
            val parameters = param(0)
            val stockSpeed = parameters.field(speed)
            val selectedSpeed = PlaybackSpeedPatch.overridePlaybackSpeed(stockSpeed)
            val selectedPitch = PlaybackSpeedPatch.overridePlaybackPitch(stockSpeed, parameters.field(pitch))
            parameters.assign(newInstance(type, "(FF)V", selectedSpeed, selectedPitch))
        }
        constructors.forEach { constructor ->
            methodTarget("native Music player constructor") { constructor }.after {
                PlaybackSpeedPatch.initializeExoPlayer(thisObject)
            }
        }
        player.addMethod("patch_setPlaybackParameters", "(FF)V") {
            thisObject.call(setter, newInstance(type, "(FF)V", param(0), param(1)))
            returnVoid()
        }
        videoTimeHook(PlaybackSpeedPatch.setVideoTime)
        rows.show(CategoryType.VIDEO, VideoSettings.playbackSpeedChangePitch)
        rows.show(CategoryType.VIDEO, VideoSettings.playbackSpeed)
    }
}
