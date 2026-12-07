/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-04.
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
import app.morphe.extension.youtube.settings.PlaylistsSettings;
import app.reseam.runtime.Reseam;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class RestoreOldPlaylistButtonTest {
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
    public void settingIsOffByDefault() {
        assertFalse(PlaylistsSettings.restoreOldPlaylistButton.getDefault());
        assertFalse(PlaylistsSettings.restoreOldPlaylistButton.getValue());
    }

    @Test
    public void offKeepsWhatTheAppDecides() {
        assertTrue(PlaylistPatch.useRoundButton(true, false));
        assertFalse(PlaylistPatch.useRoundButton(false, false));
    }

    @Test
    public void onForcesTheOldButtonAndNeverTheRoundOneForAccountsThatDoNotHaveIt() {
        assertFalse(PlaylistPatch.useRoundButton(true, true));
        assertFalse(PlaylistPatch.useRoundButton(false, true));
    }
}
