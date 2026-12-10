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
        assertTrue(MinimalTitleText.needsWrite("Next video", null, ""));
        assertTrue(MinimalTitleText.needsWrite("Next video", "Previous video", "Previous video"));
    }

    @Test
    public void titleThatYouTubeEmptiedAfterItWasWrittenIsWrittenAgain() {
        assertTrue(MinimalTitleText.needsWrite("Next video", "Next video", ""));
        assertTrue(MinimalTitleText.needsWrite("Next video", "Next video", null));
    }

    @Test
    public void titleThatIsShownIsNotWrittenAgain() {
        assertFalse(MinimalTitleText.needsWrite("Next video", "Next video", "Next video"));
    }

    @Test
    public void replacedTitleIsNotFoughtOver() {
        // RestoreOriginalTitlesPatch and DeArrow change what the view shows after it was written.
        assertFalse(MinimalTitleText.needsWrite("Translated title", "Translated title", "Original title"));
    }

    @Test
    public void unknownTitleDoesNotRewriteAnEmptyView() {
        assertFalse(MinimalTitleText.needsWrite("", "", ""));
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
