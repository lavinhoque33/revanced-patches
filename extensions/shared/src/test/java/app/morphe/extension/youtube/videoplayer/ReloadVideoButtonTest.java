/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavin33, 2026-12-04
 * Written by lavinhoque33, 2026-12-30.
 */
package app.morphe.extension.youtube.videoplayer;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.content.ContextWrapper;
import android.content.pm.PackageInfo;
import android.content.res.Resources;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.time.Duration;

import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.settings.Settings;
import app.morphe.extension.youtube.shared.PlayerControlsVisibility;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 34)
@LooperMode(LooperMode.Mode.PAUSED)
public class ReloadVideoButtonTest {
    private ImageView reload;

    @Before
    @SuppressWarnings("deprecation")
    public void setUp() {
        var app = RuntimeEnvironment.getApplication();
        var info = new PackageInfo();
        info.packageName = app.getPackageName();
        info.applicationInfo = app.getApplicationInfo();
        info.versionName = "21.49.128";
        shadowOf(app.getPackageManager()).installPackage(info);

        var resources = app.getResources();
        var indexed = new Resources(resources.getAssets(), resources.getDisplayMetrics(),
                resources.getConfiguration()) {
            @Override
            public int getIdentifier(String name, String type, String pkg) {
                // PlayerIcons loads the settings activity's toolbar IDs when resolving the top action style.
                if ("id".equals(type)) {
                    if ("revanced_settings_fragments".equals(name)) return 0x7f010001;
                    if ("revanced_toolbar_parent".equals(name)) return 0x7f010002;
                }
                if ("layout".equals(type) && "revanced_settings_with_toolbar".equals(name)) return 0x7f020001;
                if (name.equals("morphe_reload_video_button")) return android.R.id.button1;
                if (name.startsWith("morphe_reload_video")) return android.R.drawable.ic_menu_rotate;
                if (name.startsWith("fade_duration_")) return android.R.integer.config_longAnimTime;
                if (name.startsWith("shadow_icon_")) return android.R.integer.config_shortAnimTime;
                return super.getIdentifier(name, type, pkg);
            }

            @Override
            public int getInteger(int id) {
                return id == android.R.integer.config_shortAnimTime ? 0 : super.getInteger(id);
            }
        };
        var context = new ContextWrapper(app) {
            @Override
            public Resources getResources() {
                return indexed;
            }
        };
        Utils.setContext(context);
        Settings.RELOAD_VIDEO.save(true);
        reload = new ImageView(context);
        reload.setId(android.R.id.button1);
        ReloadVideoButton.initializeButton(reload);
        PlayerControlsVisibility.setFromString("PLAYER_CONTROLS_VISIBILITY_SHOWN");
    }

    private void show() {
        ReloadVideoButton.setVisibilityImmediate(true);
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(View.VISIBLE, reload.getVisibility());
    }

    @Test
    public void hostHiddenFinishesScheduledFadeWithoutWaitingForFullscreenLayout() {
        show();
        ReloadVideoButton.setVisibility(false, true);
        PlayerControlsVisibility.setFromString("PLAYER_CONTROLS_VISIBILITY_HIDDEN");
        assertEquals(View.GONE, reload.getVisibility());

        PlayerControlsVisibility.setFromString("PLAYER_CONTROLS_VISIBILITY_SHOWN");
        show();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        assertEquals(View.VISIBLE, reload.getVisibility());
        assertEquals(1f, reload.getAlpha(), 0f);
    }

    @Test
    public void hideCancelsQueuedFullscreenShowEvenWhenAlreadyHidden() {
        ReloadVideoButton.setVisibilityImmediate(true);
        ReloadVideoButton.setVisibilityImmediate(false);
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(View.GONE, reload.getVisibility());
        show();
    }

    @Test
    public void immediateHideInterruptsFadeEvenWithoutVisibilityModelChange() {
        show();
        ReloadVideoButton.setVisibility(false, true);
        ReloadVideoButton.setVisibilityImmediate(false);
        assertEquals(View.GONE, reload.getVisibility());
    }
}
