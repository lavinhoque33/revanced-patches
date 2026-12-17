/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.extension.youtube.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class LegacySpeedSelectionTest {
    // Custom speeds are typed by the user, so the same speed can be written in several ways and in any order.
    private static final String[] VALUES = {"2.0", "0.5", "1.50", "1", "0.75", "not a speed"};

    @Test
    public void theCurrentSpeedIsFoundHoweverItIsWritten() {
        assertEquals(0, VideoUtils.indexOfSpeed(VALUES, 2.0f));
        assertEquals(1, VideoUtils.indexOfSpeed(VALUES, 0.5f));
        assertEquals(2, VideoUtils.indexOfSpeed(VALUES, 1.5f));
        assertEquals(3, VideoUtils.indexOfSpeed(VALUES, 1.0f));
        assertEquals(4, VideoUtils.indexOfSpeed(VALUES, 0.75f));
    }

    @Test
    public void aSpeedThatIsNotListedSelectsNothing() {
        assertEquals(-1, VideoUtils.indexOfSpeed(VALUES, 1.25f));
        assertEquals(-1, VideoUtils.indexOfSpeed(new String[0], 1.0f));
    }
}
