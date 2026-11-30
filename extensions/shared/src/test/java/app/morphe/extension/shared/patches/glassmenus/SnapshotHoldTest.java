/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-30.
 */

package app.morphe.extension.shared.patches.glassmenus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 34)
public class SnapshotHoldTest {
    private static final long START = 10_000;

    @Test
    public void menuIsHiddenWhileTheFirstCopyIsInFlightAndShownTheMomentABackdropIsReady() {
        View menu = new View(RuntimeEnvironment.getApplication());
        SnapshotHold hold = new SnapshotHold(menu);

        assertTrue(hold.update(true, false, START));
        assertEquals(0f, menu.getAlpha(), 0f);
        assertTrue(hold.update(true, false, START + 16));
        assertEquals(0f, menu.getAlpha(), 0f);

        assertFalse(hold.update(false, true, START + 40));
        assertEquals(1f, menu.getAlpha(), 0f);
    }

    @Test
    public void holdEndsForGoodWhenItsTimeRunsOutSoASlowCopyCannotKeepTheMenuHidden() {
        View menu = new View(RuntimeEnvironment.getApplication());
        SnapshotHold hold = new SnapshotHold(menu);

        assertTrue(hold.update(true, false, START));
        assertTrue(hold.update(true, false, START + SnapshotHold.LIMIT_MS - 1));
        assertFalse(hold.update(true, false, START + SnapshotHold.LIMIT_MS));
        assertEquals(1f, menu.getAlpha(), 0f);

        assertFalse(hold.update(true, false, START + SnapshotHold.LIMIT_MS + 20));
        assertEquals(1f, menu.getAlpha(), 0f);
    }

    @Test
    public void lostCopyReleasesTheMenuAndAReadyBackdropNeverHoldsItAgain() {
        View lost = new View(RuntimeEnvironment.getApplication());
        SnapshotHold lostHold = new SnapshotHold(lost);
        assertTrue(lostHold.update(true, false, START));
        assertFalse(lostHold.update(false, false, START + 30));
        assertEquals(1f, lost.getAlpha(), 0f);
        assertFalse(lostHold.update(true, false, START + 60));

        View shown = new View(RuntimeEnvironment.getApplication());
        SnapshotHold shownHold = new SnapshotHold(shown);
        assertFalse(shownHold.update(false, true, START));
        // A later re-copy (for example the window changed size) must not hide a menu that is already on screen.
        assertFalse(shownHold.update(true, false, START + 500));
        assertEquals(1f, shown.getAlpha(), 0f);
    }

    @Test
    public void releaseGivesBackTheAlphaItSetAndNeverOverwritesAValueTheAppSetMeanwhile() {
        Context context = RuntimeEnvironment.getApplication();
        View dimmed = new View(context);
        dimmed.setAlpha(0.6f);
        SnapshotHold dimmedHold = new SnapshotHold(dimmed);
        assertTrue(dimmedHold.update(true, false, START));
        dimmedHold.release();
        assertEquals(0.6f, dimmed.getAlpha(), 0f);

        // Released by a restore, the menu can be held again while its time lasts.
        assertTrue(dimmedHold.update(true, false, START + 20));
        assertEquals(0f, dimmed.getAlpha(), 0f);

        View taken = new View(context);
        SnapshotHold takenHold = new SnapshotHold(taken);
        assertTrue(takenHold.update(true, false, START));
        taken.setAlpha(0.3f);
        takenHold.release();
        assertEquals(0.3f, taken.getAlpha(), 0f);
    }

    @Test
    public void menuThatIsShownAgainStartsWithAFreshHold() {
        View menu = new View(RuntimeEnvironment.getApplication());
        SnapshotHold hold = new SnapshotHold(menu);
        assertFalse(hold.update(false, true, START));

        hold.reset();
        assertTrue(hold.update(true, false, START + 5_000));
        assertEquals(0f, menu.getAlpha(), 0f);

        hold.reset();
        assertEquals(1f, menu.getAlpha(), 0f);
    }
}
