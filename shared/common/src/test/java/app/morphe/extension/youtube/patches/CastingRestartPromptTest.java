/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavin33, 2026-12-04.
 * Written by lavin33, 2026-12-18
 */

package app.morphe.extension.youtube.patches;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

import app.morphe.extension.youtube.settings.CastingSettings;
import app.morphe.extension.youtube.testing.YouTubeTestApp;
import app.reseam.runtime.Reseam;

/** Runs the real settings panel: the Casting row must be stored at once and offer a restart when the panel closes. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 34)
public class CastingRestartPromptTest {
    @Before
    public void install() throws Exception {
        YouTubeTestApp.install();
        CastingSettings.restoreOldCastBehavior.reset();
    }

    @After
    public void uninstall() {
        CastingSettings.restoreOldCastBehavior.reset();
        YouTubeTestApp.uninstall();
    }

    @Test
    public void theToggleIsStoredAtOnceAndClosingThePanelOffersARestart() {
        Robolectric.buildActivity(Activity.class).setup();
        Reseam.openSettings("rvx-lavin");
        ShadowLooper.idleMainLooper();
        Dialog panel = ShadowDialog.getLatestDialog();
        assertNotNull(panel);
        assertTrue(panel.isShowing());

        CastingSettings.restoreOldCastBehavior.setValue(true);
        assertTrue(CastingSettings.restoreOldCastBehavior.getValue());
        panel.dismiss();
        ShadowLooper.idleMainLooper();

        Dialog prompt = ShadowDialog.getLatestDialog();
        assertTrue(prompt != panel);
        assertTrue(prompt.isShowing());
    }

    @Test
    public void closingThePanelWithoutAChangeOffersNoRestart() {
        Robolectric.buildActivity(Activity.class).setup();
        Reseam.openSettings("rvx-lavin");
        ShadowLooper.idleMainLooper();
        Dialog panel = ShadowDialog.getLatestDialog();

        panel.dismiss();
        ShadowLooper.idleMainLooper();

        assertSame(panel, ShadowDialog.getLatestDialog());
        assertEquals(false, CastingSettings.restoreOldCastBehavior.getValue());
    }
}
