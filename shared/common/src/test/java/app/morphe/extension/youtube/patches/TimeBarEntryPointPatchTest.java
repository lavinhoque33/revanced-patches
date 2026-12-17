/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.extension.youtube.patches;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.pm.PackageInfo;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.settings.PlayerSeekbarSettings;
import app.reseam.runtime.Reseam;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class TimeBarEntryPointPatchTest {
    @Before
    public void setUp() throws Exception {
        var app = RuntimeEnvironment.getApplication();
        var info = new PackageInfo();
        info.packageName = app.getPackageName();
        info.applicationInfo = app.getApplicationInfo();
        info.versionName = "21.45.90";
        Shadows.shadowOf(app.getPackageManager()).installPackage(info);

        SettingsMigrationTest.installSettingsAssets(app);
        Reseam.init(app);
        Utils.setContext(app);
    }

    @Test
    public void bothSwitchesAreOffByDefault() {
        assertFalse(PlayerSeekbarSettings.hideChaptersButton.getDefault());
        assertFalse(PlayerSeekbarSettings.hideInThisVideoButton.getDefault());
    }

    @Test
    public void offKeepsWhatTheAppDecidesForBothKindsOfButton() {
        for (boolean isChapter : new boolean[]{true, false}) {
            assertTrue(TimeBarEntryPointPatch.showEntryPoint(true, isChapter, false, false));
            assertFalse(TimeBarEntryPointPatch.showEntryPoint(false, isChapter, false, false));
        }
    }

    @Test
    public void hidingChaptersLeavesInThisVideoShown() {
        assertFalse(TimeBarEntryPointPatch.showEntryPoint(true, true, true, false));
        assertTrue(TimeBarEntryPointPatch.showEntryPoint(true, false, true, false));
    }

    @Test
    public void hidingInThisVideoLeavesChaptersShown() {
        assertTrue(TimeBarEntryPointPatch.showEntryPoint(true, true, false, true));
        assertFalse(TimeBarEntryPointPatch.showEntryPoint(true, false, false, true));
    }

    @Test
    public void hidingBothHidesEveryButton() {
        assertFalse(TimeBarEntryPointPatch.showEntryPoint(true, true, true, true));
        assertFalse(TimeBarEntryPointPatch.showEntryPoint(true, false, true, true));
    }

    @Test
    public void aButtonTheAppHidesStaysHiddenWhateverTheSwitches() {
        for (boolean hideChapters : new boolean[]{true, false}) {
            for (boolean hideInThisVideo : new boolean[]{true, false}) {
                assertFalse(TimeBarEntryPointPatch.showEntryPoint(false, true, hideChapters, hideInThisVideo));
                assertFalse(TimeBarEntryPointPatch.showEntryPoint(false, false, hideChapters, hideInThisVideo));
            }
        }
    }

    @Test
    public void aSeparateTextIsHiddenOnlyByItsOwnSwitch() {
        assertTrue(TimeBarEntryPointPatch.showText(true, false));
        assertFalse(TimeBarEntryPointPatch.showText(true, true));
    }

    @Test
    public void aSeparateTextTheAppHidesStaysHiddenWhateverItsSwitch() {
        assertFalse(TimeBarEntryPointPatch.showText(false, false));
        assertFalse(TimeBarEntryPointPatch.showText(false, true));
    }
}
