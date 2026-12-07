/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.youtube.patches;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import android.content.pm.PackageInfo;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;

import app.morphe.extension.shared.settings.BaseAppSettings;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.settings.VideoPlaybackSpeedSettings;
import app.reseam.runtime.Reseam;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class VideoDelayPatchTest {
    private static final long POSITION_US = 10_000_000L;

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

        BaseAppSettings.debug.setValue(false);
        setDelay(0);
        VideoPlaybackSpeedSettings.videoDelayBluetoothOnly.setValue(false);
    }

    @After
    public void tearDown() throws ReflectiveOperationException {
        setDelay(0);
        VideoPlaybackSpeedSettings.videoDelayBluetoothOnly.setValue(false);
        setBluetoothAudioConnected(false);
    }

    @Test
    public void positiveDelayHoldsTheVideoBack() {
        setDelay(250);

        assertEquals(POSITION_US - 250_000L, VideoDelayPatch.delayPositionUs(POSITION_US));
    }

    @Test
    public void negativeDelayAdvancesTheVideoByTheSameAmount() {
        setDelay(-250);

        assertEquals(POSITION_US + 250_000L, VideoDelayPatch.delayPositionUs(POSITION_US));
    }

    @Test
    public void zeroDelayAndMissingPositionPassThrough() {
        assertEquals(POSITION_US, VideoDelayPatch.delayPositionUs(POSITION_US));

        setDelay(-5000);
        assertEquals(Long.MIN_VALUE, VideoDelayPatch.delayPositionUs(Long.MIN_VALUE));
        setDelay(5000);
        assertEquals(Long.MIN_VALUE, VideoDelayPatch.delayPositionUs(Long.MIN_VALUE));
    }

    @Test
    public void bothEndsOfTheRangeAreHonored() {
        setDelay(-5000);
        assertEquals(POSITION_US + 5_000_000L, VideoDelayPatch.delayPositionUs(POSITION_US));

        setDelay(5000);
        assertEquals(POSITION_US - 5_000_000L, VideoDelayPatch.delayPositionUs(POSITION_US));
    }

    /**
     * The settings refuse a delay outside the slider, so such a value can only come from imported or hand edited
     * data. The runtime reads it as the default, so it never moves the video by more than the slider allows.
     */
    @Test
    public void storedValuesOutsideTheRangeNeverMoveTheVideoPastTheSlider() {
        storeRaw("-9999");
        assertEquals(POSITION_US, VideoDelayPatch.delayPositionUs(POSITION_US));

        storeRaw("9999");
        assertEquals(POSITION_US, VideoDelayPatch.delayPositionUs(POSITION_US));
    }

    @Test
    public void delayDoesNotOverflowNearTheLimitsOfThePosition() {
        setDelay(-5000);
        assertEquals(Long.MAX_VALUE - 4_999_999L, VideoDelayPatch.delayPositionUs(Long.MAX_VALUE - 9_999_999L));

        setDelay(5000);
        assertEquals(-4_999_999L, VideoDelayPatch.delayPositionUs(1L));
    }

    @Test
    public void bluetoothOnlyLeavesThePositionAloneWithoutBluetoothForBothSigns() throws ReflectiveOperationException {
        VideoPlaybackSpeedSettings.videoDelayBluetoothOnly.setValue(true);
        setBluetoothAudioConnected(false);

        setDelay(-250);
        assertEquals(POSITION_US, VideoDelayPatch.delayPositionUs(POSITION_US));

        setDelay(250);
        assertEquals(POSITION_US, VideoDelayPatch.delayPositionUs(POSITION_US));
    }

    @Test
    public void bluetoothOnlyAppliesBothSignsWhileBluetoothAudioIsConnected() throws ReflectiveOperationException {
        VideoPlaybackSpeedSettings.videoDelayBluetoothOnly.setValue(true);
        setBluetoothAudioConnected(true);

        setDelay(-250);
        assertEquals(POSITION_US + 250_000L, VideoDelayPatch.delayPositionUs(POSITION_US));

        setDelay(250);
        assertEquals(POSITION_US - 250_000L, VideoDelayPatch.delayPositionUs(POSITION_US));
    }

    @Test
    public void delayWithoutTheBluetoothRestrictionIgnoresTheConnectedDevices() throws ReflectiveOperationException {
        setBluetoothAudioConnected(false);
        setDelay(-100);

        assertEquals(POSITION_US + 100_000L, VideoDelayPatch.delayPositionUs(POSITION_US));
    }

    private static void setDelay(int delayMs) {
        SettingValues.save(VideoPlaybackSpeedSettings.videoDelay, delayMs);
    }

    private static void storeRaw(String value) {
        RuntimeEnvironment.getApplication().getSharedPreferences("reseam.rvx-lavin", Context.MODE_PRIVATE)
                .edit().putString(VideoPlaybackSpeedSettings.videoDelay.getKey(), value).apply();
    }

    /**
     * Sets the state the audio device callback keeps, and marks the callback registered so that the
     * test never depends on the audio devices of the test environment.
     */
    private static void setBluetoothAudioConnected(boolean connected) throws ReflectiveOperationException {
        Field registered = VideoDelayPatch.class.getDeclaredField("deviceCallbackRegistered");
        registered.setAccessible(true);
        registered.setBoolean(null, true);

        Field state = VideoDelayPatch.class.getDeclaredField("bluetoothAudioConnected");
        state.setAccessible(true);
        state.setBoolean(null, connected);
    }
}
