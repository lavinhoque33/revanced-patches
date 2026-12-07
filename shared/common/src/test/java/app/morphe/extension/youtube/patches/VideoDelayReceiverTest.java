/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.youtube.patches;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import android.content.Intent;
import android.content.pm.PackageInfo;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.settings.VideoPlaybackSpeedSettings;
import app.reseam.runtime.Reseam;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class VideoDelayReceiverTest {
    private final VideoDelayReceiver receiver = new VideoDelayReceiver();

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

        setDelay(0);
    }

    @After
    public void tearDown() {
        setDelay(0);
    }

    @Test
    public void negativeDelayOfAnyExtraTypeIsSaved() {
        send(new Intent(VideoDelayReceiver.ACTION_SET_VIDEO_DELAY).putExtra(VideoDelayReceiver.EXTRA_DELAY_MS, -250));
        assertEquals(-250, delay());

        send(delayIntent("-4975"));
        assertEquals(-4975, delay());

        send(new Intent(VideoDelayReceiver.ACTION_SET_VIDEO_DELAY).putExtra(VideoDelayReceiver.EXTRA_DELAY_MS, -75L));
        assertEquals(-75, delay());
    }

    @Test
    public void textWithSurroundingSpacesAndPlusSignIsAccepted() {
        send(delayIntent("  -250 "));
        assertEquals(-250, delay());

        send(delayIntent("+300"));
        assertEquals(300, delay());
    }

    @Test
    public void valuesOutsideTheRangeAreSavedAtTheNearestEnd() {
        send(delayIntent("-9999"));
        assertEquals(-5000, delay());

        send(delayIntent("9999"));
        assertEquals(5000, delay());
    }

    @Test
    public void valuesTooLargeForAnIntAreSavedAtTheNearestEnd() {
        send(delayIntent("-99999999999"));
        assertEquals(-5000, delay());

        send(delayIntent("99999999999"));
        assertEquals(5000, delay());
    }

    @Test
    public void zeroResetsAnExistingNegativeDelay() {
        setDelay(-1200);

        send(delayIntent("0"));

        assertEquals(0, delay());
    }

    @Test
    public void broadcastsThatAreNotAWholeNumberKeepTheDelay() {
        setDelay(-300);

        for (String invalid : new String[]{"", "-", "abc", "250.5", "--250", "2 50", "\u2212250"}) {
            send(delayIntent(invalid));
            assertEquals("Delay after " + invalid, -300, delay());
        }
    }

    @Test
    public void broadcastsWithoutTheDelayOrWithAnotherActionKeepTheDelay() {
        setDelay(-300);

        send(new Intent(VideoDelayReceiver.ACTION_SET_VIDEO_DELAY));
        assertEquals(-300, delay());

        send(new Intent("app.morphe.extension.youtube.OTHER").putExtra(VideoDelayReceiver.EXTRA_DELAY_MS, "100"));
        assertEquals(-300, delay());
    }

    @Test
    public void parseKeepsTheSignAndStopsAtTheSliderEnds() {
        assertEquals(-5000, VideoDelayReceiver.parseDelayMs("-5000"));
        assertEquals(5000, VideoDelayReceiver.parseDelayMs(5000));
        assertEquals(-5000, VideoDelayReceiver.parseDelayMs(Long.MIN_VALUE));
        assertEquals(5000, VideoDelayReceiver.parseDelayMs(Long.MAX_VALUE));
        assertThrows(NumberFormatException.class, () -> VideoDelayReceiver.parseDelayMs("9223372036854775808"));
    }

    private void send(Intent intent) {
        receiver.onReceive(RuntimeEnvironment.getApplication(), intent);
    }

    private static int delay() {
        return SettingValues.intValue(VideoPlaybackSpeedSettings.videoDelay);
    }

    private static void setDelay(int delayMs) {
        SettingValues.save(VideoPlaybackSpeedSettings.videoDelay, delayMs);
    }

    private static Intent delayIntent(String delay) {
        return new Intent(VideoDelayReceiver.ACTION_SET_VIDEO_DELAY).putExtra(VideoDelayReceiver.EXTRA_DELAY_MS, delay);
    }
}
