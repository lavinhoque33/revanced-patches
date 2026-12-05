/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-28.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.music.patches.player;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public final class WarmStartQueueGuardTest {
    @Test
    public void skipsAnEmptyServerQueue() {
        assertTrue(WarmStartQueueGuard.shouldSkipRestore(true));
    }

    @Test
    public void restoresAServerQueueWithEntries() {
        assertFalse(WarmStartQueueGuard.shouldSkipRestore(false));
    }
}
