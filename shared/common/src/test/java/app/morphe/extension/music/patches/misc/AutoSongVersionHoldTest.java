/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.music.patches.misc;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class AutoSongVersionHoldTest {
    @Test
    public void aStalledCounterpartLookupCannotBlockPlaybackIndefinitely() throws Exception {
        var worker = Executors.newSingleThreadExecutor();
        try {
            var result = worker.submit(() -> AutoSongVersionPatch.awaitCounterpart(new CountDownLatch(1)));
            assertFalse(result.get(4, TimeUnit.SECONDS));
        } finally {
            worker.shutdownNow();
        }
    }

    @Test
    public void completedLookupCanProceedImmediately() {
        assertTrue(AutoSongVersionPatch.awaitCounterpart(new CountDownLatch(0)));
    }
}
