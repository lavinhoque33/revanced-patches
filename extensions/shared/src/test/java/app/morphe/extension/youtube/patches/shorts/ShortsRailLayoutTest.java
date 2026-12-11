/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavinhoque33, 2026-12-10.
 */
package app.morphe.extension.youtube.patches.shorts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;

import org.junit.Test;

public class ShortsRailLayoutTest {
    private static long readVarint(byte[] data, int[] position) {
        long value = 0;
        for (int shift = 0; ; shift += 7) {
            byte next = data[position[0]++];
            value |= (long) (next & 0x7F) << shift;
            if ((next & 0x80) == 0) return value;
        }
    }

    @Test
    public void commandIsTheClearModeExtensionWithTheActiveState() {
        byte[] command = ShortsRailButtons.CLEAR_MODE_COMMAND;
        int[] position = {0};

        long tag = readVarint(command, position);
        assertEquals(2011, tag >>> 3);
        assertEquals(2, tag & 7);

        long length = readVarint(command, position);
        assertEquals(command.length - position[0], length);

        long stateTag = readVarint(command, position);
        assertEquals(1, stateTag >>> 3);
        assertEquals(0, stateTag & 7);
        assertEquals("ACTIVE", 2, readVarint(command, position));
        assertEquals(command.length, position[0]);
    }

    @Test
    public void buttonFollowsTheShownFooter() {
        assertTrue(ShortsRailLayout.shouldShow(View.VISIBLE, 900, 1f, false));
        assertTrue(ShortsRailLayout.shouldShow(View.VISIBLE, 900, 0.3f, false));
    }

    @Test
    public void buttonIsHiddenWhileTheFooterIsNotShown() {
        assertFalse(ShortsRailLayout.shouldShow(View.GONE, 900, 1f, false));
        assertFalse(ShortsRailLayout.shouldShow(View.INVISIBLE, 900, 1f, false));
        // Not laid out yet.
        assertFalse(ShortsRailLayout.shouldShow(View.VISIBLE, 0, 1f, false));
        // Faded out while a Short is played at 2x.
        assertFalse(ShortsRailLayout.shouldShow(View.VISIBLE, 900, 0f, false));
    }

    @Test
    public void buttonIsHiddenInTheClearModeWhileTheFooterStaysShown() {
        assertFalse(ShortsRailLayout.shouldShow(View.VISIBLE, 900, 1f, true));
    }

    @Test
    public void everyEnabledButtonIsShownWhenThereIsRoom() {
        // A phone: the footer starts 600 dp below the top, and a button is 60 dp.
        assertEquals(4, ShortsRailLayout.visibleCount(600, 60, 112, 4));
        assertEquals(1, ShortsRailLayout.visibleCount(600, 60, 112, 1));
    }

    @Test
    public void theTopmostButtonsGoFirstWhenTheFooterIsHigh() {
        // With the comments open the footer is near the top, so only some of the buttons fit.
        assertEquals(2, ShortsRailLayout.visibleCount(250, 60, 112, 4));
        // The space is not enough for a whole button, so the partial one is dropped.
        assertEquals(1, ShortsRailLayout.visibleCount(231, 60, 112, 4));
        assertEquals(0, ShortsRailLayout.visibleCount(171, 60, 112, 4));
    }

    @Test
    public void noButtonIsShownWithoutSpaceOrWithoutEnabledButtons() {
        // The footer is above the reserved top.
        assertEquals(0, ShortsRailLayout.visibleCount(50, 60, 112, 4));
        assertEquals(0, ShortsRailLayout.visibleCount(600, 60, 112, 0));
        assertEquals(0, ShortsRailLayout.visibleCount(600, 0, 112, 4));
    }

    @Test
    public void theStackEndsAtTheFooterAndNeverLeavesTheOverlay() {
        assertEquals(360, ShortsRailLayout.stackTop(600, 240));
        assertEquals(0, ShortsRailLayout.stackTop(100, 240));
    }
}
