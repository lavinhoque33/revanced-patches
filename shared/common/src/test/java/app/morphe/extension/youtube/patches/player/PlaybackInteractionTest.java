/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-17.
 */
package app.morphe.extension.youtube.patches.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.ListView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.util.ReflectionHelpers;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.swipe.SwipeControlsPatch;
import app.morphe.extension.youtube.patches.video.CustomPlaybackSpeedPatch;
import app.morphe.extension.youtube.patches.video.PlaybackSpeedPatch;
import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.youtube.settings.FeedVideoActionsSettings;
import app.morphe.extension.youtube.settings.PlayerSettings;
import app.morphe.extension.youtube.settings.PlaylistsSettings;
import app.morphe.extension.youtube.settings.PlayerSeekbarSettings;
import app.morphe.extension.youtube.settings.SwipeControlsSettings;
import app.morphe.extension.youtube.settings.VideoPlaybackSpeedSettings;
import app.morphe.extension.youtube.settings.VideoQualitySettings;
import app.reseam.runtime.Reseam;
import app.morphe.extension.youtube.shared.ShortsPlayerState;
import app.morphe.extension.youtube.shared.VideoInformation;
import app.morphe.extension.youtube.utils.VideoUtils;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
@LooperMode(LooperMode.Mode.PAUSED)
public class PlaybackInteractionTest {
    private final List<Float> appliedSpeeds = new ArrayList<>();
    private View timeBar;
    private static int setUpCount;
    private Object previousReseamContext;

    @Before
    public void setUp() throws Exception {
        var application = RuntimeEnvironment.getApplication();
        PackageInfo packageInfo = new PackageInfo();
        packageInfo.packageName = application.getPackageName();
        packageInfo.versionName = "21.39.525";
        packageInfo.applicationInfo = application.getApplicationInfo();
        Shadows.shadowOf(application.getPackageManager()).installPackage(packageInfo);

        SettingsMigrationTest.installSettingsAssets(application);
        // Reseam keeps the first context it gets, so this test gives it its own and puts the earlier one back.
        previousReseamContext = ReflectionHelpers.getStaticField(Reseam.class, "app");
        ReflectionHelpers.setStaticField(Reseam.class, "app", null);
        Reseam.init(application);
        Utils.setContext(application);
        VideoPlaybackSpeedSettings.rememberPlaybackSpeedLastSelected.setValue(false);
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(false);
        VideoQualitySettings.disableDefaultPlaybackSpeedMusic.setValue(false);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("-1.0");
        VideoPlaybackSpeedSettings.defaultPlaybackAudioPitch.setValue("1.25");
        VideoPlaybackSpeedSettings.playbackAudioTimeStretching.setValue(true);
        SwipeControlsSettings.disableFullscreenZoomGesture.setValue(false);
        PlayerSettings.disableChapterSkipDoubleTap.setValue(false);
        PlayerSeekbarSettings.enableSeekbarTapping.setValue(true);
        PlayerSettings.speedOverlayValue.setValue(3.0);
        // A regular video of its own, so that a speed kept for a live stream of an earlier test is gone.
        PlaybackSpeedPatch.newVideoStarted("", "", "set-up-video-" + setUpCount++, "", 1000, false);
        PlaybackSpeedPatch.newPlayerStarted();
        timeBar = new View(application);
    }

    @After
    public void tearDown() {
        ReflectionHelpers.setStaticField(Reseam.class, "app", previousReseamContext);
    }

    @Test
    public void legacySpeedSheetUsesTheCurrentSpeedAndAppliesTheChosenRowWithoutNativeSheet() {
        var activity = Robolectric.buildActivity(Activity.class).setup().get();
        useCustomSpeeds("0.25\n0.5\n0.75\n1.0\n1.25\n1.5\n1.75\n2.0\n2.25\n2.5");
        FeedVideoActionsSettings.overlayButtonSpeedDialogType.setValue("YOUTUBE_LEGACY");
        openVideo("legacy-speed-video", false);
        VideoInformation.setPlaybackSpeed(1.25f);
        appliedSpeeds.clear();

        VideoUtils.showPlaybackSpeedDialog(activity, FeedVideoActionsSettings.overlayButtonSpeedDialogType);
        var dialog = ShadowDialog.getLatestDialog();
        ListView list = dialog.findViewById(android.R.id.list);
        assertNotNull(list);
        assertEquals("1.25x", list.getItemAtPosition(list.getCheckedItemPosition()));

        int fasterRow = list.getCount() - 1;
        assertEquals("2.5x", list.getItemAtPosition(fasterRow));
        list.performItemClick(null, fasterRow, list.getItemIdAtPosition(fasterRow));

        assertEquals(List.of(2.5f), appliedSpeeds);
        assertEquals(2.5f, VideoInformation.getPlaybackSpeed(), 0);
    }

    @Test
    public void shortsLegacySpeedRowAppliesToTheActiveShort() {
        var activity = Robolectric.buildActivity(Activity.class).setup().get();
        useCustomSpeeds("0.25\n0.5\n0.75\n1.0\n1.25\n1.5\n1.75\n2.0\n2.25\n2.5");
        VideoPlaybackSpeedSettings.defaultPlaybackSpeedShorts.setValue("-2.0");
        PlaylistsSettings.shortsCustomActionsSpeedDialogType.setValue("YOUTUBE_LEGACY");
        VideoInformation.setPlaybackSpeedMenu(appliedSpeeds::add);
        ShortsPlayerState.set(ShortsPlayerState.OPEN);

        try {
            VideoUtils.showPlaybackSpeedDialog(activity, PlaylistsSettings.shortsCustomActionsSpeedDialogType);
            ListView list = ShadowDialog.getLatestDialog().findViewById(android.R.id.list);
            assertNotNull(list);

            int slowRow = 2;
            assertEquals("0.75x", list.getItemAtPosition(slowRow));
            list.performItemClick(null, slowRow, list.getItemIdAtPosition(slowRow));

            assertEquals(List.of(0.75f), appliedSpeeds);
            assertEquals(0.75f, PlaybackSpeedPatch.getShortsPlaybackSpeed(1.0f), 0);
        } finally {
            ShortsPlayerState.set(ShortsPlayerState.CLOSED);
        }
    }

    @Test
    public void autoSpeedResetsAtTheNextPlayer() {
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(1.75f);
        PlaybackSpeedPatch.newPlayerStarted();
        PlaybackSpeedPatch.setDefaultPlaybackSpeed(appliedSpeeds::add);

        assertEquals(List.of(1.0f), appliedSpeeds);
    }

    @Test
    public void autoSpeedResetsAtTheNextVideo() {
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(1.75f);
        PlaybackSpeedPatch.newVideoStarted("", "", "nextVideo", "", 1000, false);
        PlaybackSpeedPatch.setDefaultPlaybackSpeed(appliedSpeeds::add);

        assertEquals(List.of(1.0f), appliedSpeeds);
    }

    @Test
    public void rememberedAutoSpeedSurvivesNewPlayer() {
        VideoPlaybackSpeedSettings.rememberPlaybackSpeedLastSelected.setValue(true);
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(1.75f);
        PlaybackSpeedPatch.newPlayerStarted();
        PlaybackSpeedPatch.setDefaultPlaybackSpeed(appliedSpeeds::add);

        assertEquals(List.of(1.75f), appliedSpeeds);
    }

    @Test
    public void normalDefaultWritesThroughThePlayerSetter() {
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.0");
        VideoInformation.setPlaybackSpeed(2.0f);
        PlaybackSpeedPatch.setDefaultPlaybackSpeed(appliedSpeeds::add);

        assertEquals(List.of(1.0f), appliedSpeeds);
    }

    @Test
    public void manualSpeedWithinTheSameVideoIsNotOverridden() {
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(1.75f);
        PlaybackSpeedPatch.setDefaultPlaybackSpeed(appliedSpeeds::add);

        assertTrue(appliedSpeeds.isEmpty());
    }

    @Test
    public void liveStreamIsResetToNormalSpeedByDefault() {
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("2.0");

        openVideo("live-reset", true);
        assertEquals(1.0f, lastAppliedSpeed(), 0);

        appliedSpeeds.clear();
        openVideo("live-reset", true);
        assertEquals(List.of(1.0f), appliedSpeeds);
    }

    @Test
    public void keptLiveStreamStartsAtTheConfiguredDefault() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("2.0");

        openVideo("live-kept-default", true);

        assertEquals(List.of(2.0f), appliedSpeeds);
    }

    @Test
    public void keptLiveStreamStartsAtTheRememberedSpeedWithAutoDefault() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.rememberPlaybackSpeedLastSelected.setValue(true);
        openVideo("video-before-live-auto", false);
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(1.75f);

        openVideo("live-kept-auto", true);

        assertEquals(1.75f, lastAppliedSpeed(), 0);
    }

    @Test
    public void manualLiveStreamSpeedSurvivesTheSameStreamReloadingWithoutRemembering() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("2.0");
        openVideo("live-kept-manual", true);
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(1.5f);

        appliedSpeeds.clear();
        openVideo("live-kept-manual", true);
        openVideo("live-kept-manual", true);

        assertEquals(List.of(1.5f, 1.5f), appliedSpeeds);
    }

    @Test
    public void manualLiveStreamSpeedBeatsAutoThatForgetsAtTheNextPlayer() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        openVideo("live-kept-manual-auto", true);
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(1.5f);

        appliedSpeeds.clear();
        openVideo("live-kept-manual-auto", true);

        assertEquals(List.of(1.5f), appliedSpeeds);
    }

    @Test
    public void manualLiveStreamSpeedIsReturnedToThePlayerHookOfOlderVersions() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.0");
        openVideo("live-kept-hook", true);
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(1.5f);
        openVideo("live-kept-hook", true);

        assertEquals(1.5f, PlaybackSpeedPatch.getPlaybackSpeed(1.0f), 0);
    }

    @Test
    public void manualLiveStreamSpeedDoesNotLeakToAnotherVideo() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("2.0");
        openVideo("live-kept-leak", true);
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(1.5f);

        openVideo("live-kept-other", true);
        assertEquals(2.0f, lastAppliedSpeed(), 0);

        openVideo("video-after-live", false);
        assertEquals(2.0f, lastAppliedSpeed(), 0);

        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("-1.0");
        openVideo("live-kept-leak-auto", true);
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(1.5f);
        openVideo("live-kept-other-auto", true);
        assertEquals(1.0f, lastAppliedSpeed(), 0);
    }

    @Test
    public void keepingLiveStreamSpeedLeavesRegularVideosAlone() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.0");
        openVideo("video-kept-manual", false);
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(1.5f);

        appliedSpeeds.clear();
        openVideo("video-kept-manual", false);

        assertEquals(List.of(1.0f), appliedSpeeds);
    }

    @Test
    public void settingAppliesToLiveStreamsOpenedAfterChangingIt() {
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("2.0");
        openVideo("live-after-change", true);
        assertEquals(1.0f, lastAppliedSpeed(), 0);

        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        openVideo("live-after-change", true);
        assertEquals(1.0f, lastAppliedSpeed(), 0);

        // The stream was reset while the setting was off, so it is still in the ignored streams.
        openVideo("video-between-live", false);
        openVideo("live-after-change", true);
        assertEquals(2.0f, lastAppliedSpeed(), 0);
    }

    @Test
    public void speedLostBeforeThePlayerWasReadyIsSetOnceWhenItMovesForward() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.5");
        NativePlayer player = new NativePlayer();
        openVideo("live-early-speed", true, player);
        assertEquals(1.0f, player.speed, 0);

        // The first time only starts the wait, a time that stays is not progress.
        playerTimeIs(5000);
        playerTimeIs(5000);
        assertEquals(List.of(1.5f), player.requests);

        player.ready = true;
        playerTimeIs(5100);
        assertEquals(1.5f, player.speed, 0);
        assertEquals(List.of(1.5f, 1.5f), player.requests);

        // Not forced again, also not on a player that refuses the speed, for example at the live edge.
        player.speed = 1.0f;
        playerTimeIs(5200);
        playerTimeIs(5300);
        assertEquals(1.0f, player.speed, 0);
        assertEquals(List.of(1.5f, 1.5f), player.requests);
    }

    @Test
    public void speedIsNotSetWhileTheTimeStaysOrGoesBack() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.5");
        NativePlayer player = new NativePlayer();
        openVideo("live-time-not-moving", true, player);
        player.ready = true;

        playerTimeIs(5000);
        playerTimeIs(5000);
        playerTimeIs(4000);
        playerTimeIs(4000);
        assertEquals(List.of(1.5f), player.requests);

        playerTimeIs(4100);
        assertEquals(List.of(1.5f, 1.5f), player.requests);
    }

    @Test
    public void retainedLiveStreamSpeedIsSetAgainWhenTheReloadedPlayerMovesForward() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("2.0");
        openVideo("live-reloaded-speed", true);
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(1.5f);

        // The player of the same live stream is created again, nothing else tells that it changed.
        NativePlayer reloadedPlayer = new NativePlayer();
        openVideo("live-reloaded-speed", true, reloadedPlayer);
        assertEquals(1.0f, reloadedPlayer.speed, 0);

        reloadedPlayer.ready = true;
        playerTimeIs(9000);
        playerTimeIs(9100);
        assertEquals(1.5f, reloadedPlayer.speed, 0);
        assertEquals(List.of(1.5f, 1.5f), reloadedPlayer.requests);
    }

    @Test
    public void speedSetWhenThePlayerMovesForwardDoesNotOverwriteAManualChoice() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.5");
        NativePlayer pickedBeforeMoving = new NativePlayer();
        openVideo("live-picked-before-moving", true, pickedBeforeMoving);
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(2.0f);
        pickedBeforeMoving.ready = true;
        playerTimeIs(1000);
        playerTimeIs(1100);
        assertEquals(List.of(1.5f), pickedBeforeMoving.requests);

        // The choice comes after the time moved forward, before the queued speed is set.
        NativePlayer pickedWhileQueued = new NativePlayer();
        openVideo("live-picked-while-queued", true, pickedWhileQueued);
        pickedWhileQueued.ready = true;
        playerTimeIs(1000);
        PlaybackSpeedPatch.videoTimeChanged(1100);
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(2.0f);
        runQueuedWork();
        assertEquals(List.of(1.5f), pickedWhileQueued.requests);
    }

    @Test
    public void speedSetWhenThePlayerMovesForwardDoesNotReachAnotherLiveStream() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.5");
        NativePlayer replacedPlayer = new NativePlayer();
        openVideo("live-replaced", true, replacedPlayer);
        playerTimeIs(1000);

        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("2.0");
        NativePlayer nextPlayer = new NativePlayer();
        openVideo("live-replacing", true, nextPlayer);
        replacedPlayer.ready = true;
        nextPlayer.ready = true;

        // The time of the replaced player is not the start of the wait of the next one.
        playerTimeIs(1100);
        assertEquals(List.of(2.0f), nextPlayer.requests);
        playerTimeIs(1200);

        assertEquals(List.of(1.5f), replacedPlayer.requests);
        assertEquals(List.of(2.0f, 2.0f), nextPlayer.requests);
    }

    @Test
    public void speedQueuedForAPlayerIsDroppedWhenAnotherVideoOpens() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.5");
        NativePlayer queuedPlayer = new NativePlayer();
        openVideo("live-queued", true, queuedPlayer);
        playerTimeIs(1000);
        PlaybackSpeedPatch.videoTimeChanged(1100);

        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("2.0");
        NativePlayer nextPlayer = new NativePlayer();
        openVideo("video-after-queued", false, nextPlayer);
        runQueuedWork();

        assertEquals(List.of(1.5f), queuedPlayer.requests);
        assertEquals(List.of(2.0f), nextPlayer.requests);
    }

    @Test
    public void speedSetWhenThePlayerMovesForwardDoesNotReachARegularVideo() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.5");
        NativePlayer liveStreamPlayer = new NativePlayer();
        openVideo("live-then-video", true, liveStreamPlayer);

        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.25");
        NativePlayer videoPlayer = new NativePlayer();
        openVideo("video-after-live", false, videoPlayer);
        liveStreamPlayer.ready = true;
        videoPlayer.ready = true;
        playerTimeIs(1000);
        playerTimeIs(1100);

        assertEquals(List.of(1.5f), liveStreamPlayer.requests);
        assertEquals(List.of(1.25f), videoPlayer.requests);
    }

    @Test
    public void speedIsNotSetAgainForRegularVideosAndResetLiveStreams() {
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.5");
        NativePlayer video = new NativePlayer();
        openVideo("video-not-set-again", false, video);
        video.ready = true;
        playerTimeIs(1000);
        playerTimeIs(1100);
        assertEquals(List.of(1.5f), video.requests);

        NativePlayer resetLiveStream = new NativePlayer();
        openVideo("live-not-set-again", true, resetLiveStream);
        resetLiveStream.ready = true;
        playerTimeIs(2000);
        playerTimeIs(2100);
        assertEquals(List.of(1.0f, 1.0f), resetLiveStream.requests);
    }

    @Test
    public void fasterLiveStreamSpeedIsSetAgainWhenTheStreamIsSeekedBackAndMovesForward() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.5");
        NativePlayer player = new NativePlayer();
        player.ready = true;
        player.refusesFasterSpeed = true;
        openVideo("live-seeked-back", true, player);

        // A player that loads a live stream reports the time 0 until it is ready.
        playerTimeIs(0);
        playerTimeIs(0);
        playerTimeIs(0);
        playerTimeIs(458_711_597L);
        assertEquals(List.of(1.5f), player.requests);
        playerTimeIs(458_712_483L);
        assertEquals(List.of(1.5f, 1.5f), player.requests);
        assertEquals(1.0f, player.speed, 0);

        // Pausing and jitter are not a seek, and the speed is not forced at the live edge.
        playerTimeIs(458_712_483L);
        playerTimeIs(458_711_000L);
        playerTimeIs(458_712_600L);
        playerTimeIs(458_712_600L);
        assertEquals(List.of(1.5f, 1.5f), player.requests);

        // The stream is seeked back, where the player plays faster.
        player.refusesFasterSpeed = false;
        playerTimeIs(437_378_701L);
        playerTimeIs(437_378_701L);
        assertEquals(List.of(1.5f, 1.5f), player.requests);
        playerTimeIs(437_378_801L);
        assertEquals(List.of(1.5f, 1.5f, 1.5f), player.requests);
        assertEquals(1.5f, player.speed, 0);

        // It is set once after the stream was seeked back, not again.
        playerTimeIs(437_378_901L);
        playerTimeIs(300_000_000L);
        playerTimeIs(300_000_100L);
        assertEquals(3, player.requests.size());
    }

    @Test
    public void scrubbingFurtherBackSetsTheFasterSpeedOnceWhenTheStreamMovesForward() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.5");
        NativePlayer player = new NativePlayer();
        player.ready = true;
        openVideo("live-scrubbed-back", true, player);
        playerTimeIs(458_000_000L);
        playerTimeIs(458_000_100L);
        assertEquals(List.of(1.5f, 1.5f), player.requests);

        playerTimeIs(437_000_000L);
        playerTimeIs(430_000_000L);
        playerTimeIs(430_000_000L);
        assertEquals(List.of(1.5f, 1.5f), player.requests);
        playerTimeIs(430_000_100L);
        assertEquals(List.of(1.5f, 1.5f, 1.5f), player.requests);
    }

    @Test
    public void slowerLiveStreamSpeedIsNotSetAgainWhenTheStreamIsSeekedBack() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("0.75");
        NativePlayer player = new NativePlayer();
        player.ready = true;
        openVideo("live-slower-seeked-back", true, player);
        playerTimeIs(458_000_000L);
        playerTimeIs(458_000_100L);

        playerTimeIs(437_000_000L);
        playerTimeIs(437_000_100L);
        assertEquals(List.of(0.75f, 0.75f), player.requests);
    }

    @Test
    public void seekedBackLiveStreamIsNotSetAfterAManualChoice() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.5");
        NativePlayer pickedAfterStart = new NativePlayer();
        pickedAfterStart.ready = true;
        openVideo("live-picked-after-start", true, pickedAfterStart);
        playerTimeIs(458_000_000L);
        playerTimeIs(458_000_100L);
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(2.0f);
        playerTimeIs(437_000_000L);
        playerTimeIs(437_000_100L);
        assertEquals(List.of(1.5f, 1.5f), pickedAfterStart.requests);

        // The choice comes after the stream moved forward, before the queued speed is set.
        NativePlayer pickedWhileQueued = new NativePlayer();
        pickedWhileQueued.ready = true;
        openVideo("live-picked-while-seeked-back", true, pickedWhileQueued);
        playerTimeIs(458_000_000L);
        playerTimeIs(458_000_100L);
        playerTimeIs(437_000_000L);
        PlaybackSpeedPatch.videoTimeChanged(437_000_100L);
        PlaybackSpeedPatch.userSelectedPlaybackSpeed(2.0f);
        runQueuedWork();
        assertEquals(List.of(1.5f, 1.5f), pickedWhileQueued.requests);
    }

    @Test
    public void seekedBackLiveStreamSpeedDoesNotReachAnotherVideo() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.5");
        NativePlayer liveStreamPlayer = new NativePlayer();
        liveStreamPlayer.ready = true;
        openVideo("live-before-switch", true, liveStreamPlayer);
        playerTimeIs(458_000_000L);
        playerTimeIs(458_000_100L);

        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.25");
        NativePlayer videoPlayer = new NativePlayer();
        videoPlayer.ready = true;
        openVideo("video-after-seek", false, videoPlayer);
        playerTimeIs(437_000_000L);
        playerTimeIs(437_000_100L);
        assertEquals(List.of(1.5f, 1.5f), liveStreamPlayer.requests);
        assertEquals(List.of(1.25f), videoPlayer.requests);

        // Another live stream waits for its own time, and sets its own speed.
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("2.0");
        NativePlayer nextPlayer = new NativePlayer();
        nextPlayer.ready = true;
        openVideo("live-after-switch", true, nextPlayer);
        playerTimeIs(437_000_000L);
        playerTimeIs(437_000_100L);
        assertEquals(List.of(1.5f, 1.5f), liveStreamPlayer.requests);
        assertEquals(List.of(2.0f, 2.0f), nextPlayer.requests);
    }

    @Test
    public void liveStateThatComesAfterTheVideoStartedStillKeepsTheSpeed() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.5");
        NativePlayer player = new NativePlayer();

        // From YouTube 21.04 the first call for a video can carry the live state of the video before it.
        VideoInformation.setPlaybackSpeedMenu(player);
        PlaybackSpeedPatch.newPlayerStarted();
        PlaybackSpeedPatch.newVideoStarted("", "", "live-late-before-default", "", 1000, false);
        PlaybackSpeedPatch.newVideoStarted("", "", "live-late-before-default", "", 1000, true);
        PlaybackSpeedPatch.setDefaultPlaybackSpeed(player);
        assertEquals(List.of(1.5f), player.requests);

        player.ready = true;
        playerTimeIs(1000);
        playerTimeIs(1100);
        assertEquals(1.5f, player.speed, 0);
        assertEquals(List.of(1.5f, 1.5f), player.requests);
    }

    @Test
    public void liveStateThatComesAfterTheDefaultSpeedArmsTheKeptSpeed() {
        VideoPlaybackSpeedSettings.keepPlaybackSpeedOnLiveStreams.setValue(true);
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("1.5");
        NativePlayer player = new NativePlayer();
        openVideo("live-late-after-default", false, player);

        PlaybackSpeedPatch.newVideoStarted("", "", "live-late-after-default", "", 1000, true);
        player.ready = true;
        playerTimeIs(1000);
        playerTimeIs(1100);

        assertEquals(1.5f, player.speed, 0);
        assertEquals(List.of(1.5f, 1.5f, 1.5f), player.requests);
    }

    @Test
    public void liveStateThatComesLateResetsTheStreamWhenItsSpeedIsNotKept() {
        VideoPlaybackSpeedSettings.defaultPlaybackSpeed.setValue("2.0");
        openVideo("live-late-reset", false);
        assertEquals(2.0f, lastAppliedSpeed(), 0);

        PlaybackSpeedPatch.newVideoStarted("", "", "live-late-reset", "", 1000, true);
        assertEquals(1.0f, lastAppliedSpeed(), 0);

        appliedSpeeds.clear();
        openVideo("live-late-reset", true);
        assertEquals(List.of(1.0f), appliedSpeeds);
    }

    @Test
    public void newPlayerStillRearmsTheIndependentPitchDefault() {
        assertEquals(1.25f, PlaybackSpeedPatch.getPlaybackAudioPitchOverride(), 0);
        assertEquals(-2.0f, PlaybackSpeedPatch.getPlaybackAudioPitchOverride(), 0);
        PlaybackSpeedPatch.newPlayerStarted();
        assertEquals(1.25f, PlaybackSpeedPatch.getPlaybackAudioPitchOverride(), 0);
    }

    @Test
    public void chapterSkipAccountFlagsFollowThePreference() {
        assertTrue(PlayerPatch.enableDoubleTapChaptersConfig(false));
        assertFalse(PlayerPatch.disableDoubleTapChaptersFeatureFlag(true));
        assertTrue(PlayerPatch.disableDoubleTapChapters(true));

        PlayerSettings.disableChapterSkipDoubleTap.setValue(true);
        assertFalse(PlayerPatch.enableDoubleTapChaptersConfig(false));
        assertTrue(PlayerPatch.disableDoubleTapChaptersFeatureFlag(false));
        assertFalse(PlayerPatch.disableDoubleTapChapters(true));
    }

    @Test
    public void directionalDoubleTapSeekKeepsNativeDefaultsAndIndependentOverrides() {
        assertEquals(0, DoubleTapSeekPatch.getOverrideSeconds(1));
        assertEquals(0, DoubleTapSeekPatch.getOverrideSeconds(2));

        PlayerSettings.doubleTapSeekForward.setValue("30");
        assertEquals(30, DoubleTapSeekPatch.getOverrideSeconds(1));
        assertEquals(0, DoubleTapSeekPatch.getOverrideSeconds(2));

        PlayerSettings.doubleTapSeekBackward.setValue("5");
        PlayerSettings.disableChapterSkipDoubleTap.setValue(true);
        assertEquals(30, DoubleTapSeekPatch.getOverrideSeconds(1));
        assertEquals(-5, DoubleTapSeekPatch.getOverrideSeconds(2));
        assertEquals(0, DoubleTapSeekPatch.getOverrideSeconds(0));

        PlayerSettings.doubleTapSeekForward.setValue("0");
        assertEquals(0, DoubleTapSeekPatch.getOverrideSeconds(1));
        assertEquals(-5, DoubleTapSeekPatch.getOverrideSeconds(2));

        PlayerSettings.doubleTapSeekForward.setValue(Integer.toString(Integer.MAX_VALUE));
        PlayerSettings.doubleTapSeekBackward.setValue("-5");
        assertEquals(0, DoubleTapSeekPatch.getOverrideSeconds(1));
        assertEquals(0, DoubleTapSeekPatch.getOverrideSeconds(2));
    }

    @Test
    public void heldShortShowsAndUsesTheConfiguredSpeed() {
        assertEquals(3.0f, PlayerPatch.speedOverlayValue(2.0f), 0);
        assertEquals("3x", PlayerPatch.getShortsTapAndHoldText("2x"));
    }

    @Test
    public void disabledTimebarCompletesOnlyGestureEndWithTappingEnabled() {
        timeBar.setEnabled(false);
        assertTrue(completeScrub(MotionEvent.ACTION_UP));
        assertTrue(completeScrub(MotionEvent.ACTION_CANCEL));
        assertFalse(completeScrub(MotionEvent.ACTION_DOWN));
        assertFalse(completeScrub(MotionEvent.ACTION_MOVE));

        timeBar.setEnabled(true);
        assertFalse(completeScrub(MotionEvent.ACTION_UP));
        timeBar.setEnabled(false);
        PlayerSeekbarSettings.enableSeekbarTapping.setValue(false);
        assertFalse(completeScrub(MotionEvent.ACTION_UP));
    }

    @Test
    public void twoFingerTapDelaysZoomUntilMovementOrTimeout() throws Exception {
        var detector = new ScaleGestureDetector(timeBar.getContext(),
                new ScaleGestureDetector.SimpleOnScaleGestureListener());
        setField(SwipeControlsPatch.class, "zoomFirstPointerMoved", false);
        long now = detector.getEventTime();
        setField(SwipeControlsPatch.class, "zoomSecondPointerDownTime", now - 1);
        assertTrue(SwipeControlsPatch.disableZoomGestureBegin(detector));

        setField(SwipeControlsPatch.class, "zoomFirstPointerMoved", true);
        assertFalse(SwipeControlsPatch.disableZoomGestureBegin(detector));

        setField(SwipeControlsPatch.class, "zoomFirstPointerMoved", false);
        setField(SwipeControlsPatch.class, "zoomSecondPointerDownTime",
                now - ViewConfiguration.getDoubleTapTimeout());
        assertFalse(SwipeControlsPatch.disableZoomGestureBegin(detector));

        SwipeControlsSettings.disableFullscreenZoomGesture.setValue(true);
        assertTrue(SwipeControlsPatch.disableZoomGestureBegin(detector));
    }

    @Test
    public void newTouchClearsPreviousZoomTapState() throws Exception {
        setField(SwipeControlsPatch.class, "zoomFirstPointerMoved", true);
        setField(SwipeControlsPatch.class, "zoomSecondPointerDownTime", 5L);
        MotionEvent down = MotionEvent.obtain(10, 10, MotionEvent.ACTION_DOWN, 20, 30, 0);
        SwipeControlsPatch.onZoomTouchEvent(timeBar, down);
        down.recycle();

        var detector = new ScaleGestureDetector(timeBar.getContext(),
                new ScaleGestureDetector.SimpleOnScaleGestureListener());
        assertFalse(SwipeControlsPatch.disableZoomGestureBegin(detector));
    }

    /**
     * Opens a video the way the player does: the controller is created, both video information hooks
     * deliver the video, and then the speed menu is initialized. Opening the same video again
     * is the player reloading it.
     */
    private void openVideo(String videoId, boolean isLiveStream) {
        openVideo(videoId, isLiveStream, appliedSpeeds::add);
    }

    private void openVideo(String videoId, boolean isLiveStream, VideoInformation.PlaybackSpeedMenuInterface menu) {
        VideoInformation.setPlaybackSpeedMenu(menu);
        PlaybackSpeedPatch.newPlayerStarted();
        PlaybackSpeedPatch.newVideoStarted("", "", videoId, "", 1000, isLiveStream);
        PlaybackSpeedPatch.newVideoStarted("", "", videoId, "", 1000, isLiveStream);
        PlaybackSpeedPatch.setDefaultPlaybackSpeed(menu);
    }

    /**
     * The player reports the playback time, and runs what it queued on the main thread.
     */
    private void playerTimeIs(long time) {
        PlaybackSpeedPatch.videoTimeChanged(time);
        runQueuedWork();
    }

    private void runQueuedWork() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    /**
     * A player that loses a speed that is set before it is ready, as the one of YouTube does.
     * At the live edge of a live stream it can also refuse a speed that is faster than normal.
     */
    private static final class NativePlayer implements VideoInformation.PlaybackSpeedMenuInterface {
        final List<Float> requests = new ArrayList<>();
        boolean ready;
        boolean refusesFasterSpeed;
        float speed = 1.0f;

        @Override
        public void patch_setSpeed(float requestedSpeed) {
            requests.add(requestedSpeed);
            if (ready && !(refusesFasterSpeed && requestedSpeed > 1.0f)) {
                speed = requestedSpeed;
            }
        }
    }

    private float lastAppliedSpeed() {
        return appliedSpeeds.get(appliedSpeeds.size() - 1);
    }

    /**
     * The speed menus keep the speeds they loaded first, which an earlier test of the same sandbox may have
     * loaded from other settings, so they are loaded again from the given speeds.
     */
    private static void useCustomSpeeds(String speeds) {
        VideoPlaybackSpeedSettings.enableCustomPlaybackSpeed.setValue(true);
        VideoPlaybackSpeedSettings.customPlaybackSpeeds.setValue(speeds);
        for (String cache : List.of("customSpeedEntries", "customSpeedEntryValues",
                "playbackSpeedEntries", "playbackSpeedEntryValues")) {
            ReflectionHelpers.setStaticField(CustomPlaybackSpeedPatch.class, cache, null);
        }
        ReflectionHelpers.callStaticMethod(CustomPlaybackSpeedPatch.class, "loadCustomSpeeds");
    }

    private boolean completeScrub(int action) {
        MotionEvent event = MotionEvent.obtain(10, 20, action, 0, 0, 0);
        boolean complete = PlayerPatch.shouldCompleteScrub(timeBar, event);
        event.recycle();
        return complete;
    }

    private static void setField(Class<?> owner, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }
}
