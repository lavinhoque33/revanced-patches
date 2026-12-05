/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.youtube.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SeekBar;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowDialog;

import app.morphe.extension.shared.patches.glassmenus.GlassMenusPatch;
import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.ui.SheetBottomDialog;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.settings.VideoPlaybackSpeedSettings;
import app.reseam.runtime.Reseam;

/**
 * The playback speed sheet is the fork's own plain {@link Dialog}, not the stock player sheet, so it only turns
 * to glass when the code that builds it hands the dialog to the glass renderer before it is shown.
 */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 34, shadows = PlaybackSpeedSheetGlassTest.PatchedGlassMenus.class)
public class PlaybackSpeedSheetGlassTest {
    @Before
    public void installSettings() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        PackageInfo info = new PackageInfo();
        info.packageName = app.getPackageName();
        info.versionName = "21.45.90";
        info.applicationInfo = app.getApplicationInfo();
        Shadows.shadowOf(app.getPackageManager()).installPackage(info);
        SettingsMigrationTest.installSettingsAssets(app);
        Reseam.init(app);
        Utils.setContext(app);
        PatchedGlassMenus.reset();
    }

    @Test
    public void modernSpeedSheetIsGlassBeforeItsFirstFrame() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PatchedGlassMenus.included = true;

        VideoUtils.showPlaybackSpeedDialog(activity, VideoPlaybackSpeedSettings.customPlaybackSpeedMenuType);

        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull("The speed sheet did not open", dialog);
        assertSame(dialog, PatchedGlassMenus.dialog);
        assertFalse("Glass was attached after the first frame", PatchedGlassMenus.wasShowing);
        assertTrue(dialog.isShowing());

        View panel = PatchedGlassMenus.panel;
        assertTrue(panel instanceof SheetBottomDialog.DraggableLinearLayout);
        assertSame(dialog.getWindow().getDecorView(), panel.getRootView());
        assertTrue("The glass panel is not the sheet that holds the speed slider", hasSeekBar(panel));
        dialog.dismiss();
    }

    @Test
    public void speedSheetKeepsItsSolidFillWhenTheGlassPatchIsNotInTheBuild() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PatchedGlassMenus.included = false;

        VideoUtils.showPlaybackSpeedDialog(activity, VideoPlaybackSpeedSettings.customPlaybackSpeedMenuType);

        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull("The speed sheet did not open", dialog);
        assertNull(PatchedGlassMenus.panel);
        dialog.dismiss();
    }

    private static boolean hasSeekBar(View view) {
        if (view instanceof SeekBar) return true;
        if (!(view instanceof ViewGroup group)) return false;

        for (int i = 0; i < group.getChildCount(); i++) {
            if (hasSeekBar(group.getChildAt(i))) return true;
        }
        return false;
    }

    @Implements(value = GlassMenusPatch.class, isInAndroidSdk = false)
    public static class PatchedGlassMenus {
        private static boolean included;
        private static Dialog dialog;
        private static View panel;
        private static boolean wasShowing;

        static void reset() {
            included = false;
            dialog = null;
            panel = null;
            wasShowing = false;
        }

        @Implementation
        protected static boolean isPatchIncluded() {
            return included;
        }

        @Implementation
        protected static void onSlideDialog(Dialog receiver, View mainLayout, Context context) {
            dialog = receiver;
            panel = mainLayout;
            wasShowing = receiver.isShowing();
        }
    }
}
