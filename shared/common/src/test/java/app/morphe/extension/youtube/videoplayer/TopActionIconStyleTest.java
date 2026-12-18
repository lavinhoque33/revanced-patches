/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-15.
 */
package app.morphe.extension.youtube.videoplayer;

import static org.junit.Assert.assertEquals;

import android.content.ContextWrapper;
import android.content.pm.PackageInfo;
import android.content.res.Resources;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.swipecontrols.SwipeOverlayTestSupport;
import app.reseam.runtime.Reseam;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class TopActionIconStyleTest {
    private static final String DELAY = "morphe_video_delay_button";
    private static final String QUEUE = "morphe_add_to_queue_button";
    private static final String THIN_QUEUE = "yt_outline_list_add_black_24";
    private static final String BOLD_QUEUE = "yt_outline_experimental_playlist_add_vd_theme_24";
    private static final int THIN_DELAY_ID = 0x7f080001;
    private static final int BOLD_DELAY_ID = 0x7f080002;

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

        var base = app.getResources();
        var resources = new Resources(base.getAssets(), base.getDisplayMetrics(), base.getConfiguration()) {
            @Override
            public int getIdentifier(String name, String type, String packageName) {
                if ("drawable".equals(type)) {
                    if (DELAY.equals(name)) return THIN_DELAY_ID;
                    if ((DELAY + "_bold").equals(name)) return BOLD_DELAY_ID;
                }
                return super.getIdentifier(name, type, packageName);
            }
        };
        Utils.setContext(new ContextWrapper(app) {
            @Override
            public Resources getResources() {
                return resources;
            }
        });
    }

    @After
    public void tearDown() {
        SwipeOverlayTestSupport.useIconStyle(PlayerIcons.Style.AUTO);
        // Robolectric keeps static state between the test classes of a sandbox, so put the real context back.
        Utils.setContext(RuntimeEnvironment.getApplication());
    }

    @Test
    public void explicitThinStyleKeepsTheThinTopActions() {
        SwipeOverlayTestSupport.useIconStyle(PlayerIcons.Style.REGULAR);

        assertEquals(THIN_DELAY_ID, PlayerIcons.topActionId(DELAY));
        assertEquals(THIN_QUEUE, PlayerIcons.topActionName(QUEUE, THIN_QUEUE, BOLD_QUEUE));
    }

    @Test
    public void explicitBoldStyleKeepsTheBoldTopActions() {
        SwipeOverlayTestSupport.useIconStyle(PlayerIcons.Style.BOLD);

        assertEquals(BOLD_DELAY_ID, PlayerIcons.topActionId(DELAY));
        assertEquals(BOLD_QUEUE, PlayerIcons.topActionName(QUEUE, THIN_QUEUE, BOLD_QUEUE));
    }
}
