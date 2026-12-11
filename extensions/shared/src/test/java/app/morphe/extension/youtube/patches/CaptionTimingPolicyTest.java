package app.morphe.extension.youtube.patches;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CaptionTimingPolicyTest {
    @Test
    public void zeroOffsetKeepsEveryTime() {
        assertEquals(1234, CaptionTimingPolicy.shiftStart(1234, 0));
        assertEquals(5678, CaptionTimingPolicy.shiftEnd(5678, 0));
        assertEquals(4321, CaptionTimingPolicy.toSourceTime(4321, 0));
    }

    @Test
    public void positiveOffsetShowsCuesLaterAndNegativeEarlier() {
        assertEquals(11_500, CaptionTimingPolicy.shiftStart(11_000, 500));
        assertEquals(12_500, CaptionTimingPolicy.shiftEnd(12_000, 500));
        assertEquals(10_500, CaptionTimingPolicy.shiftStart(11_000, -500));
        assertEquals(11_500, CaptionTimingPolicy.shiftEnd(12_000, -500));
    }

    @Test
    public void offsetIsClampedToTheSettingRange() {
        assertEquals(CaptionTimingPolicy.MAX_OFFSET_MS, CaptionTimingPolicy.clampOffset(Integer.MAX_VALUE));
        assertEquals(CaptionTimingPolicy.MIN_OFFSET_MS, CaptionTimingPolicy.clampOffset(Integer.MIN_VALUE));
        assertEquals(300, CaptionTimingPolicy.clampOffset(300));

        // A corrupt stored value never moves cues more than the slider allows.
        assertEquals(12_000, CaptionTimingPolicy.shiftStart(10_000, 90_000));
        assertEquals(8_000, CaptionTimingPolicy.shiftStart(10_000, -90_000));
        assertEquals(8_000, CaptionTimingPolicy.toSourceTime(10_000, 90_000));
    }

    @Test
    public void cueNeverStartsBeforeTheVideoStart() {
        assertEquals(0, CaptionTimingPolicy.shiftStart(300, -1000));
        assertEquals(0, CaptionTimingPolicy.shiftEnd(300, -1000));
        assertEquals(0, CaptionTimingPolicy.toSourceTime(300, 1000));
    }

    @Test
    public void openEndOfTheLastCueStaysOpen() {
        long open = CaptionTimingPolicy.OPEN_END_MS;
        assertEquals(open, CaptionTimingPolicy.shiftEnd(open, 700));
        assertEquals(open, CaptionTimingPolicy.shiftEnd(open, -700));
    }

    @Test
    public void unknownClockStaysUnknown() {
        assertEquals(-1, CaptionTimingPolicy.toSourceTime(-1, 500));
        assertEquals(-1, CaptionTimingPolicy.toSourceTime(-1, -500));
    }

    @Test
    public void cuesStayBackToBackAndKeepTheirLength() {
        long[] boundaries = {0, 400, 1_800, 4_000, 9_500};
        for (int offset = CaptionTimingPolicy.MIN_OFFSET_MS; offset <= CaptionTimingPolicy.MAX_OFFSET_MS;
             offset += CaptionTimingPolicy.OFFSET_STEP_MS) {
            for (int i = 1; i < boundaries.length; i++) {
                // The end of a cue is the start of the next cue, so no gap or overlap appears.
                assertEquals(CaptionTimingPolicy.shiftStart(boundaries[i], offset),
                        CaptionTimingPolicy.shiftEnd(boundaries[i], offset));

                // Cues that are not cut by the video start keep their length.
                if (boundaries[i - 1] + offset >= 0) {
                    assertEquals(boundaries[i] - boundaries[i - 1],
                            CaptionTimingPolicy.shiftEnd(boundaries[i], offset)
                                    - CaptionTimingPolicy.shiftStart(boundaries[i - 1], offset));
                }
            }
        }
    }

    /**
     * A cue is on screen at a playback time, like the native schedule decides it, exactly if the mapped source
     * time is inside the source cue. Seeking to any time is the same as playing to it.
     */
    @Test
    public void scheduleAndSourceClockAgreeAtEveryPositionAfterSeeking() {
        long sourceStart = 20_000, sourceEnd = 23_000;
        for (int offset : new int[]{-2000, -500, 0, 500, 2000}) {
            long shownFrom = CaptionTimingPolicy.shiftStart(sourceStart, offset);
            long shownUntil = CaptionTimingPolicy.shiftEnd(sourceEnd, offset);

            // Seek back and forth over the cue and its edges.
            long[] seekPositions = {0, 19_000, shownFrom - 1, shownFrom, shownFrom + 1, 21_500,
                    shownUntil - 1, shownUntil, shownUntil + 1, 40_000, 5_000, shownFrom};
            for (long position : seekPositions) {
                boolean scheduled = position >= shownFrom && position < shownUntil;
                long source = CaptionTimingPolicy.toSourceTime(position, offset);
                boolean fromSource = source >= sourceStart && source < sourceEnd;
                assertEquals("offset " + offset + " position " + position, scheduled, fromSource);
            }
        }
    }
}
