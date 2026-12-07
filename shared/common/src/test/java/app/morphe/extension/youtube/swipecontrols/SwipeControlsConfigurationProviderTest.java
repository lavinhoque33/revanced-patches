/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.youtube.swipecontrols;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.pm.PackageInfo;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.io.IOException;

import app.reseam.runtime.ChoiceValue;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.settings.SwipeControlsSettings;
import app.morphe.extension.youtube.swipecontrols.SwipeControlsConfigurationProvider.SwipeSurface;
import app.morphe.extension.youtube.swipecontrols.SwipeControlsConfigurationProvider.SwipeZoneAction;
import app.reseam.runtime.Reseam;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 34)
public class SwipeControlsConfigurationProviderTest {
    /** Not a field: reading settings before the test has a context fails. */
    private static ChoiceValue[] zoneSettings() {
        return new ChoiceValue[]{
                SwipeControlsSettings.swipeLeftZone,
                SwipeControlsSettings.swipeRightZone,
                SwipeControlsSettings.swipeTopZone,
                SwipeControlsSettings.swipeBottomZone,
                SwipeControlsSettings.swipeShortsTopZone,
                SwipeControlsSettings.swipeShortsBottomZone,
        };
    }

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
    }

    private static void clearReseamContext() {
        // Reseam retains its first application and cached bundle across this Robolectric sandbox.
        java.util.Map<?, ?> bundles = ReflectionHelpers.getStaticField(Reseam.class, "bundles");
        bundles.clear();
        ReflectionHelpers.setStaticField(Reseam.class, "app", null);
    }

    @After
    public void resetPreferences() {
        for (ChoiceValue setting : zoneSettings()) setting.reset();
        SwipeControlsSettings.swipeHorizontalZone.reset();
        SwipeControlsSettings.swipeShortsHorizontalZone.reset();
    }

    private static SwipeControlsConfigurationProvider configOn(SwipeSurface surface) {
        SwipeControlsConfigurationProvider config = new SwipeControlsConfigurationProvider();
        config.setSurface(surface);
        return config;
    }

    @Test
    public void shortsGesturesAreOffUntilTheUserAssignsThem() {
        SwipeControlsConfigurationProvider shorts = configOn(SwipeSurface.SHORTS);
        assertEquals(SwipeZoneAction.OFF, shorts.getTopZoneAction());
        assertEquals(SwipeZoneAction.OFF, shorts.getBottomZoneAction());
    }

    @Test
    public void shortsOnlyUsesItsOwnTopAndBottomZones() {
        SettingValues.save(SwipeControlsSettings.swipeLeftZone, SwipeZoneAction.VOLUME);
        SettingValues.save(SwipeControlsSettings.swipeRightZone, SwipeZoneAction.BRIGHTNESS);
        SettingValues.save(SwipeControlsSettings.swipeTopZone, SwipeZoneAction.SEEK);
        SettingValues.save(SwipeControlsSettings.swipeBottomZone, SwipeZoneAction.SPEED);
        SettingValues.save(SwipeControlsSettings.swipeShortsTopZone, SwipeZoneAction.BRIGHTNESS);

        SwipeControlsConfigurationProvider shorts = configOn(SwipeSurface.SHORTS);
        assertEquals(SwipeZoneAction.OFF, shorts.getLeftZoneAction());
        assertEquals(SwipeZoneAction.OFF, shorts.getRightZoneAction());
        assertEquals(SwipeZoneAction.BRIGHTNESS, shorts.getTopZoneAction());
        assertEquals(SwipeZoneAction.OFF, shorts.getBottomZoneAction());

        SwipeControlsConfigurationProvider player = configOn(SwipeSurface.PLAYER);
        assertEquals(SwipeZoneAction.VOLUME, player.getLeftZoneAction());
        assertEquals(SwipeZoneAction.BRIGHTNESS, player.getRightZoneAction());
        assertEquals(SwipeZoneAction.SEEK, player.getTopZoneAction());
        assertEquals(SwipeZoneAction.SPEED, player.getBottomZoneAction());
    }

    @Test
    public void aShortsAssignmentDoesNotEnableTheActionOnTheWatchPlayer() {
        SettingValues.save(SwipeControlsSettings.swipeLeftZone, SwipeZoneAction.OFF);
        SettingValues.save(SwipeControlsSettings.swipeRightZone, SwipeZoneAction.OFF);
        SettingValues.save(SwipeControlsSettings.swipeTopZone, SwipeZoneAction.OFF);
        SettingValues.save(SwipeControlsSettings.swipeBottomZone, SwipeZoneAction.OFF);
        SettingValues.save(SwipeControlsSettings.swipeShortsBottomZone, SwipeZoneAction.VOLUME);

        assertTrue(configOn(SwipeSurface.SHORTS).getEnableVolumeControls());
        assertFalse(configOn(SwipeSurface.PLAYER).getEnableVolumeControls());
        assertFalse(configOn(SwipeSurface.PLAYER).getOverwriteVolumeKeyControls());
    }

    @Test
    public void shortsSeekIsLeftToTheNativePlayerWhenTheSeekbarIsNotHooked() {
        SettingValues.save(SwipeControlsSettings.swipeShortsTopZone, SwipeZoneAction.SEEK);
        SettingValues.save(SwipeControlsSettings.swipeShortsBottomZone, SwipeZoneAction.SPEED);

        SwipeControlsConfigurationProvider shorts = configOn(SwipeSurface.SHORTS);
        assertEquals(SwipeZoneAction.OFF, shorts.getTopZoneAction());
        assertEquals(SwipeZoneAction.SPEED, shorts.getBottomZoneAction());
    }

    @Test
    public void shortsHasItsOwnHorizontalAreaAndInlineTouchHandling() {
        SettingValues.save(SwipeControlsSettings.swipeHorizontalZone, 10);
        SettingValues.save(SwipeControlsSettings.swipeShortsHorizontalZone, 30);

        SwipeControlsConfigurationProvider shorts = configOn(SwipeSurface.SHORTS);
        assertEquals(30, shorts.getHorizontalSwipeZoneSize());
        assertTrue(shorts.getUsesInlineGestures());
        assertTrue(shorts.getHorizontalDominance() > 1f);

        SwipeControlsConfigurationProvider player = configOn(SwipeSurface.PLAYER);
        assertEquals(10, player.getHorizontalSwipeZoneSize());
        assertFalse(player.getUsesInlineGestures());
        assertEquals(1f, player.getHorizontalDominance(), 0f);
    }
}
