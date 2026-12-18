/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavin33, 2026-12-04.
 * Written by lavin33, 2026-12-04
 */

package app.morphe.extension.youtube.patches;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import app.morphe.extension.youtube.patches.queue.CastPlayQueuePatch;
import app.morphe.extension.youtube.settings.CastingSettings;
import app.morphe.extension.youtube.settings.VideoNativePlaybackSettings;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import app.morphe.extension.youtube.testing.YouTubeTestApp;
import app.reseam.runtime.RestartPromptKt;
import app.reseam.runtime.Reseam;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 34)
public class CastingPatchTest {
    @Before
    public void install() throws Exception {
        YouTubeTestApp.install();
    }

    @After
    public void disconnectRoute() {
        CastingPatch.registerDirectRoute(() -> false);
        CastingSettings.restoreOldCastBehavior.reset();
        VideoNativePlaybackSettings.restoreCastPlayQueue.reset();
        YouTubeTestApp.uninstall();
    }

    @Test
    public void keepsTheAppDecisionsWhileNoRouteOwnsTheTv() {
        assertTrue(CastingPatch.disconnectCastOnVideoSelect(true));
        assertFalse(CastingPatch.disconnectCastOnVideoSelect(false));
        assertTrue(CastingPatch.disconnectCastOnPlayerClose(true));
        assertTrue(CastingPatch.dismissPlayerOnSwipeWhileCasting(true));
        assertFalse(CastingPatch.disconnectCastOnPlayerClose(false));
    }

    @Test
    public void aDirectRouteSendsTheSelectedVideoToTheTvAndSkipsThePlayQueuePrompt() {
        CastingPatch.registerDirectRoute(() -> true);

        assertFalse(CastingPatch.disconnectCastOnVideoSelect(true));
        assertTrue(CastPlayQueuePatch.disablePlayQueueDialog(false));
        assertFalse(CastPlayQueuePatch.useStockCastRestriction(false));
    }

    @Test
    public void thePlayQueuePromptIsUnchangedWithoutADirectRoute() {
        assertFalse(CastPlayQueuePatch.disablePlayQueueDialog(false));
        assertEquals(CastPlayQueuePatch.useStockCastRestriction(true), CastPlayQueuePatch.disablePlayQueueDialog(true));
    }

    @Test
    public void theSummaryNamesWhatThisBuildRestores() {
        YouTubeSettingsStrings strings = YouTubeSettingsStrings.INSTANCE;

        assertEquals(strings.getRestoreOldCastBehaviorSummary(), CastingPatch.summary(1 | 2 | 4, strings));
        assertEquals(strings.getRestoreOldCastBehaviorSummary(), CastingPatch.summary(1 | 2, strings));
        assertEquals(strings.getRestoreOldCastBehaviorSummaryVideoSelect(), CastingPatch.summary(1 | 4, strings));
        assertEquals(strings.getRestoreOldCastBehaviorSummaryPlayerClose(), CastingPatch.summary(2, strings));
        assertEquals(strings.getRestoreOldCastBehaviorSummarySwipe(), CastingPatch.summary(4, strings));
    }

    @Test
    public void restoringTheOldBehaviorAsksForARestartWhenTheSettingsCloseButTheQueueRowDoesNot() {
        var bundle = Reseam.bundle("rvx-lavin");
        var opened = RestartPromptKt.restartState(bundle);

        VideoNativePlaybackSettings.restoreCastPlayQueue.setValue(true);
        assertEquals(opened, RestartPromptKt.restartState(bundle));

        CastingSettings.restoreOldCastBehavior.setValue(true);
        assertNotEquals(opened, RestartPromptKt.restartState(bundle));
    }
}
