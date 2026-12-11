/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-10.
 */

package app.morphe.extension.youtube.patches.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;

import org.junit.Test;

public class MinimalTitleTextTest {
    @Test
    public void newTitleIsWritten() {
        assertTrue(MinimalTitleText.needsWrite("Next video", "next", null, null, ""));
        assertTrue(MinimalTitleText.needsWrite("Next video", "next", "Previous video", "previous", "Previous video"));
    }

    @Test
    public void titleThatYouTubeEmptiedAfterItWasWrittenIsWrittenAgain() {
        assertTrue(MinimalTitleText.needsWrite("Next video", "next", "Next video", "next", ""));
        assertTrue(MinimalTitleText.needsWrite("Next video", "next", "Next video", "next", null));
    }

    @Test
    public void titleThatIsShownIsNotWrittenAgain() {
        assertFalse(MinimalTitleText.needsWrite("Next video", "next", "Next video", "next", "Next video"));
    }

    @Test
    public void replacedTitleIsNotFoughtOver() {
        // RestoreOriginalTitlesPatch and DeArrow change what the view shows after it was written.
        assertFalse(MinimalTitleText.needsWrite(
                "Translated title", "next", "Translated title", "next", "Original title"));
    }

    @Test
    public void unknownTitleDoesNotRewriteAnEmptyView() {
        assertFalse(MinimalTitleText.needsWrite("", "", "", "", ""));
    }

    @Test
    public void titleWrittenForTheWrongVideoIsWrittenAgainForTheRightOne() {
        // The title replacing it is the one of the video it was written for: the video that ended while the
        // next one started, if it was not known yet.
        assertTrue(MinimalTitleText.needsWrite("Next video", "next", "Next video", "previous", "Previous video"));
        assertTrue(MinimalTitleText.needsWrite("Next video", "next", "Next video", null, "Next video"));
    }

    @Test
    public void titleStaysWhenOnlyTheVideoBecameUnknown() {
        assertFalse(MinimalTitleText.needsWrite("Next video", "", "Next video", "next", "Original title"));
    }

    @Test
    public void shortOverwritesVideoInformationOfBarVideo() {
        assertFalse(MinimalTitleText.isVideoInformationOfBarVideo(true, true));
        // The Short that was closed leaves its information behind, as the video keeps playing in the bar.
        assertFalse(MinimalTitleText.isVideoInformationOfBarVideo(false, true));
        // The Shorts player opens before the information of the Short arrives.
        assertFalse(MinimalTitleText.isVideoInformationOfBarVideo(true, false));
    }

    @Test
    public void videoInformationOfRegularVideoIsTaken() {
        assertTrue(MinimalTitleText.isVideoInformationOfBarVideo(false, false));
    }

    @Test
    public void hiddenTitleStaysHidden() {
        assertEquals(View.GONE, MinimalTitleText.visibilityFor(true, "Next video", View.VISIBLE));
        assertEquals(View.GONE, MinimalTitleText.visibilityFor(true, "", View.GONE));
    }

    @Test
    public void titleThatYouTubeHidThroughVisibilityIsShown() {
        assertEquals(View.VISIBLE, MinimalTitleText.visibilityFor(false, "Next video", View.INVISIBLE));
        assertEquals(View.VISIBLE, MinimalTitleText.visibilityFor(false, "Next video", View.GONE));
    }

    @Test
    public void unknownTitleLeavesVisibilityAlone() {
        assertEquals(View.INVISIBLE, MinimalTitleText.visibilityFor(false, "", View.INVISIBLE));
    }
}
