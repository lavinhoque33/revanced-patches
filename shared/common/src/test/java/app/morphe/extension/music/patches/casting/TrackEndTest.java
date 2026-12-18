/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavin33, 2026-12-04
 * Written by lavin33, 2026-12-18
 */
package app.morphe.extension.music.patches.casting;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TrackEndTest {
    private static final long DURATION = 230_000;

    @Test
    public void aTrackPlayingBeyondItsEndNeedsTheQueueAdvanced() {
        assertTrue(TrackEnd.isPlayingPastEnd(true, DURATION, DURATION + TrackEnd.OVERRUN_MILLIS));
        assertTrue(TrackEnd.isPlayingPastEnd(true, DURATION, 270_000));
    }

    @Test
    public void aPlayerEndingNormallyIsGivenTimeToMoveOn() {
        assertFalse(TrackEnd.isPlayingPastEnd(true, DURATION, DURATION - 1));
        assertFalse(TrackEnd.isPlayingPastEnd(true, DURATION, DURATION));
        assertFalse(TrackEnd.isPlayingPastEnd(true, DURATION, DURATION + TrackEnd.OVERRUN_MILLIS - 1));
    }

    @Test
    public void aPausedTrackIsNotAdvanced() {
        assertFalse(TrackEnd.isPlayingPastEnd(false, DURATION, 270_000));
    }

    @Test
    public void aTrackWithoutDurationIsNeverAdvanced() {
        assertFalse(TrackEnd.isPlayingPastEnd(true, 0, 270_000));
        assertFalse(TrackEnd.isPlayingPastEnd(true, -1, 270_000));
    }

    @Test
    public void thePositionKeepsRunningAtTheSpeedOfTheSessionSinceTheLastReport() {
        assertEquals(10_000 + 4_000, TrackEnd.extrapolate(10_000, 1_000, 5_000, 1f));
        assertEquals(10_000 + 8_000, TrackEnd.extrapolate(10_000, 1_000, 5_000, 2f));
        assertEquals(10_000, TrackEnd.extrapolate(10_000, 5_000, 1_000, 1f));
    }
}
