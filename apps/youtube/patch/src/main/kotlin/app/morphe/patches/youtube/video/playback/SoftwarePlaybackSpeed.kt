/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.video.playback

import app.morphe.extension.youtube.patches.video.bindings.CustomPlaybackSpeedPatch
import app.morphe.patches.shared.paramsLike
import app.morphe.patches.youtube.utils.playservice.is_21_04_or_greater
import app.reseam.patch.PatchRuntime
import app.reseam.patch.before
import app.reseam.patch.callee
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.redirectTo

/** Permit custom sub-0.1× rates in software; leave the host's pitch clamp in place. */
internal fun PatchRuntime.hookSoftwarePlaybackSpeed() {
    val platformSetter = methods("platform audio playback parameters") {
        params()
        returns("V")
        strings(if (is_21_04_or_greater) "AudioTrackAudioOutput" else "DefaultAudioSink")
        calls { owner("Landroid/media/AudioTrack;"); name("setPlaybackParams") }
    }.all.singleOrNull()
    val setter = platformSetter?.let { platform ->
        klass(platform.owner).methods("software audio speed and pitch") {
            paramsLike("L")
            returns("V")
            literals(0.1f.toRawBits().toLong(), 8f.toRawBits().toLong())
            calls { params("F", "F", "F"); returns("F") }
        }.all.singleOrNull()
    }
    val clamps = setter?.points { invokeStatic { params("F", "F", "F"); returns("F") } }?.all.orEmpty()
    if (setter == null || clamps.size != 2 || clamps[0].instruction.methodRef != clamps[1].instruction.methodRef) {
        log.warn("Custom playback speed: software audio path is unavailable")
        return
    }
    val gate = setter.point { invoke(Opcode.INVOKE_DIRECT) { owner(setter.owner); params(); returns("Z") } }.callee()
    clamps[0].redirectTo(CustomPlaybackSpeedPatch.limitSoftwareSpeed)
    for (returnPoint in gate.points { opcode(Opcode.RETURN) }.all) {
        returnPoint.captureAs("platformRate", "Z").before {
            val supported = capture("platformRate")
            supported.assign(CustomPlaybackSpeedPatch.usePlatformPlaybackRate(supported))
        }
    }
}
