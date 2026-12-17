/*
 * Copyright 2026 lavinhoque33.
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
 * Written by lavinhoque33, 2026-12-11
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.extension.youtube.patches;

import androidx.annotation.Nullable;

import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.youtube.settings.CoreSettings;
import app.reseam.runtime.Export;

/**
 * Shifts when caption cues are shown. The cue schedule of the native player is shifted, so stable caption
 * blocks and bilingual captions move with it.
 * <p>
 * The offset applies to automatic caption tracks and their translations. The cues that a creator uploaded keep
 * their authored timing, unless the user applies the offset to all captions.
 */
@SuppressWarnings("unused")
public final class CaptionTimingPatch {
    // The player schedules cues on worker threads long after the parser returns. Only player selection
    // changes this value, not a late response or a background fetch of a secondary language.
    @Nullable
    private static volatile Boolean selectedAutomatic;

    private CaptionTimingPatch() {}

    static void selectTrack(@Nullable String vssId) {
        selectedAutomatic = CaptionTimingPolicy.automaticTrack(vssId);
    }

    /**
     * Injection point.
     * Called with the start of each cue of the native caption schedule.
     */
    @Export
    public static long shiftStart(long sourceStartMs) {
        return CaptionTimingPolicy.shiftStart(sourceStartMs, trackOffset(selectedAutomatic));
    }

    /**
     * Injection point.
     * Called with the end of each cue of the native caption schedule.
     */
    @Export
    public static long shiftEnd(long sourceEndMs) {
        return CaptionTimingPolicy.shiftEnd(sourceEndMs, trackOffset(selectedAutomatic));
    }

    /**
     * Injection point.
     * Called with the playback clock when the native cue cache loads the cues around the clock, which
     * includes a seek. The cache is indexed by the time of the caption source, while the schedule of its
     * cues is shifted.
     *
     * @return The time of the caption source that is on screen at the clock.
     */
    @Export
    public static long sourceClock(long playbackMs) {
        return CaptionTimingPolicy.toSourceTime(playbackMs, trackOffset(selectedAutomatic));
    }

    /**
     * Injection point.
     * Called with the playback clock when the native player takes the cues on screen at once, instead of
     * waiting for its schedule: after a seek, also while the video is paused, and after a speed change.
     *
     * @return The time of the caption source to take the cues from.
     */
    @Export
    public static long sourceSampleClock(long playbackMs) {
        return CaptionTimingPolicy.toSampleSourceTime(playbackMs, trackOffset(selectedAutomatic));
    }

    /**
     * @param playbackMs     The video time, or a negative value if unknown.
     * @param automaticTrack If the caption source is an automatic track, otherwise its cues are uploaded.
     * @return The time of the caption source that is on screen at the video time.
     */
    static long sourceTime(long playbackMs, boolean automaticTrack) {
        return CaptionTimingPolicy.toSourceTime(playbackMs, trackOffset(automaticTrack));
    }

    static boolean hasSeparateAuthoredClock() {
        return trackOffset(false) != trackOffset(true);
    }

    static long sampleTime(long playbackMs, boolean automaticTrack) {
        return CaptionTimingPolicy.toSampleSourceTime(playbackMs, trackOffset(automaticTrack));
    }

    static long playbackTime(long sourceMs, boolean automaticTrack) {
        return CaptionTimingPolicy.shiftEnd(sourceMs, trackOffset(automaticTrack));
    }

    private static int trackOffset(@Nullable Boolean automaticTrack) {
        return CaptionTimingPolicy.effectiveOffset(
                SettingValues.intValue(CoreSettings.captionTimingOffset),
                automaticTrack,
                CoreSettings.captionTimingApplyAll.getValue());
    }
}
