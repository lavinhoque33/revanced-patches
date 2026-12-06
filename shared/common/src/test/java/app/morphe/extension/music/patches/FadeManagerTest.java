/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04
 */
package app.morphe.extension.music.patches;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;
import static org.robolectric.util.ReflectionHelpers.getStaticField;
import static org.robolectric.util.ReflectionHelpers.setStaticField;

import android.os.Handler;
import android.os.Looper;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

import app.morphe.extension.music.settings.PlayerSettings;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
@LooperMode(LooperMode.Mode.PAUSED)
public final class FadeManagerTest {
    private static final float DELTA = 0.0001f;
    private static final float NORMALIZED = 0.64f;

    @Before
    public void setUp() throws IOException {
        MusicTestEnv.install(RuntimeEnvironment.getApplication());
        PlayerSettings.crossfadeEnabled.reset();
        PlayerSettings.crossfadeCurve.reset();
        PlayerSettings.fadeInEnabled.reset();
        PlayerSettings.fadeOutEnabled.reset();
        PlayerSettings.fadeInDuration.reset();
        PlayerSettings.fadeOutDuration.reset();
    }

    @After
    public void stopFadeTicker() {
        // Robolectric clears queued callbacks between tests, but the application's static scheduler survives.
        Handler handler = getStaticField(FadeManager.class, "handler");
        handler.removeCallbacksAndMessages(null);
        Map<?, ?> players = getStaticField(FadeManager.class, "players");
        players.clear();
        setStaticField(FadeManager.class, "scheduled", false);
    }

    @Test
    public void openingAndClosingEdgesCanBeEnabledSeparately() {
        var player = new NativePlayer(10_000);
        PlayerSettings.fadeInEnabled.setValue(true);
        assertEquals(0.32f, player.setVolumeAt(1_000, NORMALIZED), DELTA);
        assertEquals(NORMALIZED, player.setVolumeAt(9_000, NORMALIZED), DELTA);

        PlayerSettings.fadeInEnabled.setValue(false);
        PlayerSettings.fadeOutEnabled.setValue(true);
        assertEquals(NORMALIZED, player.setVolumeAt(1_000, NORMALIZED), DELTA);
        assertEquals(0.32f, player.setVolumeAt(9_000, NORMALIZED), DELTA);
    }

    @Test
    public void shortTrackKeepsProportionalEdgesWithUnityAtTheirBoundary() {
        PlayerSettings.fadeInEnabled.setValue(true);
        PlayerSettings.fadeOutEnabled.setValue(true);
        PlayerSettings.fadeOutDuration.setValue(9.0);
        var player = new NativePlayer(4_000);

        // The configured 3:9 second split becomes 1:3 seconds on this track.
        assertEquals(0f, player.setVolumeAt(0, NORMALIZED), DELTA);
        assertEquals(NORMALIZED, player.setVolumeAt(1_000, NORMALIZED), DELTA);
        assertEquals(0.32f, player.setVolumeAt(3_000, NORMALIZED), DELTA);
        assertEquals(0f, player.setVolumeAt(4_000, NORMALIZED), DELTA);
    }

    @Test
    public void unknownDurationDisablesOnlyTheClosingEdge() {
        PlayerSettings.fadeInEnabled.setValue(true);
        PlayerSettings.fadeOutEnabled.setValue(true);
        var live = new NativePlayer(-9223372036854775807L);

        assertEquals(0.32f, live.setVolumeAt(1_000, NORMALIZED), DELTA);
        assertEquals(NORMALIZED, live.setVolumeAt(10_000, NORMALIZED), DELTA);
    }

    @Test
    public void repeatedNativeUpdatesDoNotReplaceTheNormalizedBaseVolume() {
        PlayerSettings.fadeInEnabled.setValue(true);
        var player = new NativePlayer(10_000);
        player.setVolumeAt(0, NORMALIZED);
        player.position = 1_000;
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(0.32f, player.outputVolume, DELTA);

        PlayerSettings.fadeInEnabled.setValue(false);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(25));
        assertEquals(NORMALIZED, player.outputVolume, DELTA);
    }

    @Test
    public void savedCrossfadeToggleWithoutItsPatchDoesNotDisableStandaloneFades() {
        PlayerSettings.crossfadeEnabled.setValue(true);
        PlayerSettings.fadeInEnabled.setValue(true);
        var player = new NativePlayer(10_000);

        assertEquals(0.32f, player.setVolumeAt(1_000, NORMALIZED), DELTA);
    }

    private static final class NativePlayer implements FadePlayer {
        final long duration;
        long position;
        float outputVolume;

        NativePlayer(long duration) {
            this.duration = duration;
            FadeManager.initializeExoPlayer(this);
        }

        float setVolumeAt(long position, float volume) {
            this.position = position;
            patch_setFadeVolume(volume);
            return outputVolume;
        }

        @Override
        public void patch_setFadeVolume(float volume) {
            outputVolume = FadeManager.onSetVolume(this, volume);
        }

        @Override
        public long patch_getDurationMs() {
            return duration;
        }

        @Override
        public long patch_getPositionMs() {
            return position;
        }
    }
}
