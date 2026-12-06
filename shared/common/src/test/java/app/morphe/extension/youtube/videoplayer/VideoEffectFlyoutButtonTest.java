/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.youtube.videoplayer;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import android.app.Activity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Reseam;

// A link can restart the app activity while the player flyout keeps its rows, which hold the old activity.
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class VideoEffectFlyoutButtonTest {

    @Before
    public void setUp() throws Exception {
        var app = RuntimeEnvironment.getApplication();
        SettingsMigrationTest.installSettingsAssets(app);
        Reseam.init(app);
        Utils.setContext(app);
    }

    @Test
    public void dialogUsesTheActivityThatReplacedADestroyedOne() {
        Activity oldActivity = Robolectric.buildActivity(Activity.class).setup().get();
        Utils.setActivity(oldActivity);
        assertSame(oldActivity, VideoEffectFlyoutButton.getLiveActivity());

        oldActivity.finish();
        // Until the restarted activity is known, there is no activity that can show the dialog.
        assertNull(VideoEffectFlyoutButton.getLiveActivity());

        Activity newActivity = Robolectric.buildActivity(Activity.class).setup().get();
        Utils.setActivity(newActivity);
        assertSame(newActivity, VideoEffectFlyoutButton.getLiveActivity());
    }

    @Test
    public void noActivityGivesNoDialog() {
        Utils.setActivity(null);

        assertNull(VideoEffectFlyoutButton.getLiveActivity());
    }
}
