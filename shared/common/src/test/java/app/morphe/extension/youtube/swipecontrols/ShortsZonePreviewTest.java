/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-08.
 */

package app.morphe.extension.youtube.swipecontrols;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.graphics.Point;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.io.IOException;

import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.youtube.settings.SwipeControlsSettings;
import app.reseam.runtime.Reseam;
import app.morphe.extension.youtube.swipecontrols.SwipeControlsConfigurationProvider.SwipeSurface;
import app.morphe.extension.youtube.swipecontrols.SwipeControlsConfigurationProvider.SwipeZoneAction;
import app.morphe.extension.youtube.swipecontrols.controller.SwipeZonesController;
import app.morphe.extension.youtube.swipecontrols.misc.Rectangle;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 34, qualifiers = "mdpi")
public class ShortsZonePreviewTest {
    private static final int WIDTH = 400;
    private static final int HEIGHT = 900;

    private ActivityController<Activity> controller;
    private Activity activity;

    @Before
    public void setUp() throws IOException {
        Application application = RuntimeEnvironment.getApplication();
        PackageInfo appInfo = new PackageInfo();
        appInfo.packageName = application.getPackageName();
        appInfo.applicationInfo = application.getApplicationInfo();
        appInfo.versionName = "21.45.90";
        Shadows.shadowOf(application.getPackageManager()).installPackage(appInfo);
        Utils.setContext(application);
        SettingsMigrationTest.installSettingsAssets(application);
        clearReseamContext();
        Reseam.init(application);

        controller = Robolectric.buildActivity(Activity.class).setup();
        activity = controller.get();
    }

    @After
    public void resetPreferences() {
        SwipeControlsSettings.swipeShortsTopZone.reset();
        SwipeControlsSettings.swipeShortsBottomZone.reset();
        SwipeControlsSettings.swipeShortsHorizontalZone.reset();
        controller.close();
    }

    private static void clearReseamContext() {
        // Reseam retains its first application and cached bundle across this Robolectric sandbox.
        java.util.Map<?, ?> bundles = ReflectionHelpers.getStaticField(Reseam.class, "bundles");
        bundles.clear();
        ReflectionHelpers.setStaticField(Reseam.class, "app", null);
    }

    private static ShortsZonePreview previewOfAScreen(int width, int height) {
        return ShortsZonePreview.current(width, height, dip -> Utils.dipToPixels(dip));
    }

    /** A Short that is wholly visible, at the given place in the window. */
    private static final class VisibleShort extends View {
        private final Rect bounds;

        VisibleShort(Context context, Rect bounds) {
            super(context);
            this.bounds = bounds;
        }

        @Override
        public boolean isShown() {
            return true;
        }

        @Override
        public boolean getGlobalVisibleRect(Rect rect, Point globalOffset) {
            rect.set(0, 0, bounds.width(), bounds.height());
            if (globalOffset != null) globalOffset.set(0, 0);
            return true;
        }

        @Override
        public void getLocationInWindow(int[] location) {
            location[0] = bounds.left;
            location[1] = bounds.top;
        }
    }

    private static MotionEvent touchDownAt(int x, int y) {
        return MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, x, y, 0);
    }

    @Test
    public void thePreviewShowsTheZonesTheGestureIsCapturedIn() {
        SettingValues.save(SwipeControlsSettings.swipeShortsTopZone, SwipeZoneAction.SPEED);
        SettingValues.save(SwipeControlsSettings.swipeShortsBottomZone, SwipeZoneAction.VOLUME);
        SettingValues.save(SwipeControlsSettings.swipeShortsHorizontalZone, 20);

        SwipeControlsConfigurationProvider config = new SwipeControlsConfigurationProvider();
        config.setSurface(SwipeSurface.SHORTS);
        SwipeZonesController live = new SwipeZonesController(config, activity, () -> new Rectangle(0, 0, 1, 1));
        View shortsPlayer = new VisibleShort(activity, new Rect(0, 0, WIDTH, HEIGHT));
        assertTrue(live.prepareShortsTouch(shortsPlayer, touchDownAt(200, 100)));

        ShortsZonePreview preview = previewOfAScreen(WIDTH, HEIGHT);
        assertNotNull(preview);

        assertEquals(new Rectangle(60, 16, 280, 172), live.getTop());
        assertEquals(new Rectangle(60, 704, 280, 172), live.getBottom());
        assertEquals(live.getTop(), preview.getZones().getTop());
        assertEquals(live.getBottom(), preview.getZones().getBottom());
        assertEquals(config.getTopZoneAction(), preview.getTopAction());
        assertEquals(config.getBottomZoneAction(), preview.getBottomAction());
        assertEquals(config.getHorizontalSwipeZoneSize(), preview.getAreaPercent());
    }

    @Test
    public void aShortAwayFromTheOriginHasTheSameZonesInItsOwnPlace() {
        SettingValues.save(SwipeControlsSettings.swipeShortsTopZone, SwipeZoneAction.SPEED);

        SwipeControlsConfigurationProvider config = new SwipeControlsConfigurationProvider();
        config.setSurface(SwipeSurface.SHORTS);
        SwipeZonesController live = new SwipeZonesController(config, activity, () -> new Rectangle(0, 0, 1, 1));
        View shortsPlayer = new VisibleShort(activity, new Rect(10, 20, 10 + WIDTH, 20 + HEIGHT));
        assertTrue(live.prepareShortsTouch(shortsPlayer, touchDownAt(210, 120)));

        Rectangle top = previewOfAScreen(WIDTH, HEIGHT).getZones().getTop();
        assertEquals(new Rectangle(top.getLeft() + 10, top.getTop() + 20, top.getWidth(), top.getHeight()),
                live.getTop());
    }

    @Test
    public void thePreviewFollowsAChangedAreaAndChangedActionsWithoutARestart() {
        SettingValues.save(SwipeControlsSettings.swipeShortsTopZone, SwipeZoneAction.SPEED);
        SettingValues.save(SwipeControlsSettings.swipeShortsBottomZone, SwipeZoneAction.VOLUME);
        SettingValues.save(SwipeControlsSettings.swipeShortsHorizontalZone, 20);
        assertEquals(172, previewOfAScreen(WIDTH, HEIGHT).getZones().getTop().getHeight());

        SettingValues.save(SwipeControlsSettings.swipeShortsHorizontalZone, 35);
        SettingValues.save(SwipeControlsSettings.swipeShortsTopZone, SwipeZoneAction.BRIGHTNESS);
        SettingValues.save(SwipeControlsSettings.swipeShortsBottomZone, SwipeZoneAction.OFF);

        ShortsZonePreview preview = previewOfAScreen(WIDTH, HEIGHT);
        assertEquals(35, preview.getAreaPercent());
        assertEquals(301, preview.getZones().getTop().getHeight());
        assertEquals(301, preview.getZones().getBottom().getHeight());
        assertEquals(SwipeZoneAction.BRIGHTNESS, preview.getTopAction());
        assertEquals(SwipeZoneAction.OFF, preview.getBottomAction());
    }

    @Test
    public void thePreviewKeepsTheTopAndBottomLanesIndependent() {
        SettingValues.save(SwipeControlsSettings.swipeShortsTopZone, SwipeZoneAction.OFF);
        SettingValues.save(SwipeControlsSettings.swipeShortsBottomZone, SwipeZoneAction.SPEED);

        ShortsZonePreview onlyBottom = previewOfAScreen(WIDTH, HEIGHT);
        assertEquals(SwipeZoneAction.OFF, onlyBottom.getTopAction());
        assertEquals(SwipeZoneAction.SPEED, onlyBottom.getBottomAction());

        SettingValues.save(SwipeControlsSettings.swipeShortsTopZone, SwipeZoneAction.VOLUME);
        SettingValues.save(SwipeControlsSettings.swipeShortsBottomZone, SwipeZoneAction.OFF);

        ShortsZonePreview onlyTop = previewOfAScreen(WIDTH, HEIGHT);
        assertEquals(SwipeZoneAction.VOLUME, onlyTop.getTopAction());
        assertEquals(SwipeZoneAction.OFF, onlyTop.getBottomAction());
    }

    @Test
    public void aSeekThatTheGestureLeavesToTheNativePlayerShowsAsOff() {
        SettingValues.save(SwipeControlsSettings.swipeShortsTopZone, SwipeZoneAction.SEEK);
        SettingValues.save(SwipeControlsSettings.swipeShortsBottomZone, SwipeZoneAction.SPEED);

        SwipeControlsConfigurationProvider config = new SwipeControlsConfigurationProvider();
        config.setSurface(SwipeSurface.SHORTS);
        ShortsZonePreview preview = previewOfAScreen(WIDTH, HEIGHT);

        assertEquals(SwipeZoneAction.OFF, config.getTopZoneAction());
        assertEquals(config.getTopZoneAction(), preview.getTopAction());
        assertEquals(SwipeZoneAction.SPEED, preview.getBottomAction());
    }

    @Test
    public void aShortIsUprightEvenWhenTheScreenIsMeasuredSideways() {
        ShortsZonePreview upright = previewOfAScreen(WIDTH, HEIGHT);
        ShortsZonePreview sideways = previewOfAScreen(HEIGHT, WIDTH);

        assertEquals(new Rectangle(0, 0, WIDTH, HEIGHT), sideways.getPlayer());
        assertEquals(upright.getZones().getTop(), sideways.getZones().getTop());
    }

    @Test
    public void aScreenTooSmallForAnyZoneHasNoPreview() {
        assertNull(previewOfAScreen(30, 30));
    }
}
