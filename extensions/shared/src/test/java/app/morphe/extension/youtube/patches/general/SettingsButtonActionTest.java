/*
 * Copyright (C) 2027 lavin33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavin33, 2027-01-01.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.extension.youtube.patches.general;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Intent;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ImageView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;

import app.morphe.extension.youtube.settings.Settings;
import app.morphe.extension.youtube.shared.NavigationBar.NavigationButton;
import app.morphe.extension.youtube.testing.YouTubeTestApp;

@RunWith(RobolectricTestRunner.class)
// NavigationButtonsPatch snapshots both choices when the class loads, just as it does at app startup.
@Config(manifest = Config.NONE, sdk = 28, instrumentedPackages = "navigation.fixture.settings")
public class SettingsButtonActionTest {
    private ActivityController<Activity> activity;
    private FrameLayout bar;
    private View tab;
    private long downTime;

    @Before
    public void setUp() {
        YouTubeTestApp.install();
        Settings.SHOW_SETTINGS_BUTTON.save(true);
        Settings.SHOW_SETTINGS_BUTTON_TYPE.save(false);
        Settings.SHOW_TOOLBAR_SETTINGS_BUTTON.save(true);
        Settings.SHOW_TOOLBAR_SETTINGS_BUTTON_TYPE.save(true);
        activity = Robolectric.buildActivity(Activity.class).setup();
        bar = new FrameLayout(activity.get());
        tab = new View(activity.get());
        bar.addView(tab, 100, 100);
        activity.get().setContentView(bar);
        NavigationButtonsPatch.navigationTabCreated(NavigationButton.SETTINGS, tab);
        shadowOf(Looper.getMainLooper()).idle();
        activity.windowFocusChanged(true);
        // Robolectric attaches the decor but does not deliver WindowManager's visibility to AttachInfo.
        View decor = activity.get().getWindow().getDecorView();
        Object window = ReflectionHelpers.getField(decor, "mAttachInfo");
        ReflectionHelpers.setField(window, "mWindowVisibility", View.VISIBLE);
    }

    @After
    public void tearDown() {
        activity.close();
    }

    @Test
    public void tapAndHoldOpenOppositeScreensForBothChoices() {
        assertTrue(tab.performClick());
        assertDestination(false);
        assertTrue(tab.performLongClick());
        assertDestination(true);

        View reversed = new View(activity.get());
        bar.addView(reversed);
        NavigationButtonsPatch.bindSettingsButton(reversed, true, true);
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(reversed.performClick());
        assertDestination(true);
        assertTrue(reversed.performLongClick());
        assertDestination(false);
    }

    @Test
    public void toolbarAndNavigationKeepIndependentChoicesAfterRebinding() {
        FrameLayout toolbar = new FrameLayout(activity.get());
        ImageView icon = new ImageView(activity.get());
        toolbar.addView(icon);
        NavigationButtonsPatch.setToolbarSettingsOnClickListener("SETTINGS_CAIRO", toolbar);
        NavigationButtonsPatch.navigationTabCreated(NavigationButton.SETTINGS, tab);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(150));

        assertTrue(icon.performClick());
        assertDestination(true);
        assertTrue(icon.performLongClick());
        assertDestination(false);
        assertTrue(tab.performClick());
        assertDestination(false);
        assertTrue(tab.performLongClick());
        assertDestination(true);
    }

    @Test
    public void heldSettingsOwnsTheGestureEvenWithTheYouShortcutOff() {
        assertFalse(touch(MotionEvent.ACTION_DOWN));
        waitForHold();
        assertTrue(touch(MotionEvent.ACTION_UP));
        assertTrue(NavigationButtonsPatch.handleHostTabLongClick(tab));
        assertDestination(true);
    }

    @Test
    public void cancelledHoldAndRecycledTabDoNotOpenSettings() {
        assertFalse(touch(MotionEvent.ACTION_DOWN));
        assertFalse(touch(MotionEvent.ACTION_CANCEL));
        waitForHold();
        assertNull(shadowOf(activity.get()).getNextStartedActivity());

        assertFalse(touch(MotionEvent.ACTION_DOWN));
        NavigationButtonsPatch.navigationTabCreated(NavigationButton.HOME, tab);
        waitForHold();
        assertFalse(touch(MotionEvent.ACTION_UP));
        assertFalse(tab.isLongClickable());
        tab.performClick();
        assertNull(shadowOf(activity.get()).getNextStartedActivity());
    }

    private void waitForHold() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ViewConfiguration.getLongPressTimeout() + 1));
    }

    private boolean touch(int action) {
        int[] origin = new int[2];
        tab.getLocationOnScreen(origin);
        long now = SystemClock.uptimeMillis();
        if (action == MotionEvent.ACTION_DOWN) downTime = now;
        MotionEvent event = MotionEvent.obtain(downTime, now, action, origin[0] + 40, origin[1] + 40, 0);
        try {
            if (action == MotionEvent.ACTION_DOWN) assertTrue(NavigationButtonsPatch.hasTabLongPress(bar, event));
            return NavigationButtonsPatch.handleTabTouch(bar, event);
        } finally {
            event.recycle();
        }
    }

    private void assertDestination(boolean rvx) {
        Intent intent = shadowOf(activity.get()).getNextStartedActivity();
        assertNotNull(intent);
        assertEquals(rvx ? "com.google.android.libraries.social.licenses.LicenseActivity"
                        : "com.google.android.apps.youtube.app.application.Shell_SettingsActivity",
                intent.getComponent().getClassName());
        assertEquals(rvx ? "revanced_settings_intent" : null, intent.getDataString());
        assertNull(shadowOf(activity.get()).getNextStartedActivity());
    }
}
