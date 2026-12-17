/*
 * Copyright 2026 lavinhoque33.
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
 * Written by lavinhoque33, 2026-12-11
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.youtube.general.autocaptions

import app.morphe.extension.youtube.patches.bindings.CaptionTimingPatch
import app.morphe.patches.youtube.utils.playservice.is_20_21_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_13_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.reseam.patch.ExtMethod
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.before
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.patch

private const val DURATION_CLASS = "Lj\$/time/Duration;"

/**
 * The cue schedule is shifted where the cues are created, but the cache of the cues is indexed by the time
 * of the caption source, and the player takes the cues on screen at a clock from the cache at once. Both
 * get the playback clock, so the clock is mapped to the source of the cues at the start of both methods.
 * Without it a seek, which a paused video shows at once, loads and shows the cues of the unshifted clock.
 */
private fun MethodTarget.mapClockToSource(hook: ExtMethod) = before {
    param(0).assign(call(hook, param(0)))
}

/**
 * The same for a clock that is a duration. Converts with the desugared duration class of the app.
 */
private fun MethodTarget.mapDurationClockToSource(hook: ExtMethod) = before {
    val sourceMs = call(hook, param(0).callVirtual(DURATION_CLASS, "toMillis", "()J"))
    param(0).assign(callStatic(DURATION_CLASS, "ofMillis", "(J)$DURATION_CLASS", sourceMs))
}

private fun PatchRuntime.immediateSampler(cache: String, vararg parameters: String) =
    methods("Caption cue cache immediate sampler") {
        inClass(klass(cache))
        name("d")
        returns("V")
        params(*parameters)
    }.all.singleOrNull()

private fun PatchRuntime.hookCueCacheClock() {
    val load = CaptionCueCacheLoadFingerprint.all.singleOrNull()
    if (load == null) {
        log.warn(
            "Caption timing offset: the cue cache of the player was not found, " +
                "so a seek shows the unshifted captions."
        )
        return
    }
    load.mapClockToSource(CaptionTimingPatch.sourceClock)

    // The immediate sampler takes milliseconds and speed, or a Duration on YouTube 21.13.
    // Look only in the matched cache: older versions can lack both overloads.
    val sampler = immediateSampler(load.owner, "J", "F")
    if (sampler != null) {
        sampler.mapClockToSource(CaptionTimingPatch.sourceSampleClock)
        return
    }

    val durationSampler = immediateSampler(load.owner, DURATION_CLASS)
    if (durationSampler != null) {
        durationSampler.mapDurationClockToSource(CaptionTimingPatch.sourceSampleClock)
        return
    }

    // The older versions have no immediate sampling, the captions of a seek come from the cue cache.
    if (is_21_13_or_greater) {
        log.warn(
            "Caption timing offset: the sampling of the captions on screen was not found, " +
                "so a paused video can show the unshifted caption after a seek."
        )
    }
}

/**
 * Shifts when caption cues are shown by a number of milliseconds.
 */
internal val captionTimingOffsetPatch = patch {
    dependsOn(versionCheckPatch, preferredCaptionLanguagePatch)

    execute {
        val constructor = CaptionScheduledCueConstructorFingerprint.all.singleOrNull()
        if (constructor == null) {
            log.warn("Caption timing offset is not supported in this version.")
            return@execute
        }

        // The cue constructor takes the start and the end of the cue.
        // Every caption cue of the player is scheduled with the shifted times, with stable blocks too.
        constructor.before {
            param(0).assign(CaptionTimingPatch.shiftStart(param(0)))
            param(1).assign(CaptionTimingPatch.shiftEnd(param(1)))
        }

        hookCueCacheClock()
        captionRows.addPreference(arrayOf("SETTINGS: CAPTION_TIMING_OFFSET"))

        // The preferred language hook reports the track selected by the player.
        if (is_20_21_or_greater) {
            captionRows.addPreference(arrayOf("SETTINGS: CAPTION_TIMING_APPLY_ALL"))
        } else {
            log.warn(
                "Caption timing offset moves uploaded captions too before YouTube 20.21: " +
                    "the kind of the caption track is not known, so the apply to all captions option is hidden."
            )
        }
    }
}
