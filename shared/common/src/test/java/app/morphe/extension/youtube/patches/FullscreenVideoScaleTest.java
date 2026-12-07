/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-20.
 */
package app.morphe.extension.youtube.patches;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.view.View;
import android.widget.FrameLayout;

import java.util.HashSet;
import java.util.List;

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
import org.robolectric.annotation.GraphicsMode;

import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.FullscreenVideoScalePatch.CustomScaleTarget;
import app.morphe.extension.youtube.patches.FullscreenVideoScalePatch.VideoScaleMode;
import app.morphe.extension.youtube.settings.FeedVideoActionsSettings;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.reseam.runtime.Reseam;
import app.morphe.extension.youtube.shared.PlayerType;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FullscreenVideoScaleTest {
    // The video content rectangle inside the 320x180 player view, as left, top, right and bottom.
    private static final float[] WIDESCREEN = {0f, 0f, 320f, 180f};
    private static final float[] FOUR_BY_THREE = {40f, 0f, 280f, 180f};

    private ActivityController<Activity> activity;
    private FrameLayout root;
    private View player;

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

        activity = Robolectric.buildActivity(Activity.class).setup().visible();
        Utils.setActivity(activity.get());
        root = new FrameLayout(activity.get());
        player = new View(activity.get());
        root.addView(player, 320, 180);
        activity.get().setContentView(root);
        activity.get().getWindow().getDecorView().layout(0, 0, 800, 480);
        root.layout(0, 0, 800, 480);
        player.layout(0, 0, 320, 180);
        resetCustomScale();
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.DEFAULT.name());
        PlayerType.setFromString("WATCH_WHILE_FULLSCREEN");
    }

    @After
    public void tearDown() {
        resetCustomScale();
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.DEFAULT.name());
        PlayerType.setFromString("NONE");
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        Utils.setActivity(null);
        activity.close();
    }

    /** The settings refuse such a value, so it can only come from imported or hand edited data. */
    private static void storeBeyondSlider(String key, int value) {
        RuntimeEnvironment.getApplication().getSharedPreferences("reseam.rvx-lavin", Context.MODE_PRIVATE)
                .edit().putString(key, String.valueOf(value)).apply();
    }

    private static void resetCustomScale() {
        FeedVideoActionsSettings.fullscreenVideoScaleCustomTarget.setValue(CustomScaleTarget.PERCENT.name());
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleWidth, 0);
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleHeight, 0);
        FullscreenVideoScalePatch.setVideoSize(16, 9);
    }

    private float landedX(float contentX) {
        View decor = activity.get().getWindow().getDecorView();
        float origin = 0f;
        for (View view = player; view != decor; view = (View) view.getParent()) {
            origin += view.getLeft();
        }

        return origin + player.getPivotX() + (contentX - player.getPivotX()) * player.getScaleX()
                + player.getTranslationX();
    }

    private float landedY(float contentY) {
        View decor = activity.get().getWindow().getDecorView();
        float origin = 0f;
        for (View view = player; view != decor; view = (View) view.getParent()) {
            origin += view.getTop();
        }

        return origin + player.getPivotY() + (contentY - player.getPivotY()) * player.getScaleY()
                + player.getTranslationY();
    }

    /** Where the video content ends up in the window, which is what the user sees. */
    private void assertPicture(float[] content, float left, float top, float right, float bottom) {
        assertEquals("left", left, landedX(content[0]), 0.05f);
        assertEquals("top", top, landedY(content[1]), 0.05f);
        assertEquals("right", right, landedX(content[2]), 0.05f);
        assertEquals("bottom", bottom, landedY(content[3]), 0.05f);
    }

    @Test
    public void defaultLeavesAnOngoingNativeAnimationAlone() {
        player.setPivotX(7f);
        player.setPivotY(11f);
        player.setScaleX(0.8f);
        player.setScaleY(0.9f);
        player.setTranslationX(19f);
        player.setTranslationY(-6f);

        FullscreenVideoScalePatch.onPlayerViewLayout(player);

        assertEquals(7f, player.getPivotX(), 0f);
        assertEquals(11f, player.getPivotY(), 0f);
        assertEquals(0.8f, player.getScaleX(), 0f);
        assertEquals(0.9f, player.getScaleY(), 0f);
        assertEquals(19f, player.getTranslationX(), 0f);
        assertEquals(-6f, player.getTranslationY(), 0f);
    }

    @Test
    public void leavingStretchRestoresItsWorkButKeepsNewNativeTranslation() {
        player.setScaleX(0.8f);
        root.setClipChildren(true);
        assertFalse(player.isPivotSet());
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.STRETCH.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertTrue(player.getScaleX() > 1f);
        assertFalse(root.getClipChildren());

        // The host has started its exit animation before its player-type callback reaches RVX.
        player.setTranslationX(27f);
        PlayerType.setFromString("WATCH_WHILE_SLIDING_MAXIMIZED_FULLSCREEN");
        FullscreenVideoScalePatch.onPlayerViewLayout(player);

        assertEquals(27f, player.getTranslationX(), 0f);
        assertEquals(0.8f, player.getScaleX(), 0f);
        assertFalse(player.isPivotSet());
        assertTrue(root.getClipChildren());
    }

    @Test
    public void returningFromZoomToDefaultReleasesTheHostView() {
        player.setPivotX(33f);
        player.setPivotY(17f);
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.ZOOM.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertTrue(player.getScaleX() > 1f);
        assertEquals(player.getScaleX(), player.getScaleY(), 0.001f);

        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.DEFAULT.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertEquals(1f, player.getScaleX(), 0f);
        assertEquals(1f, player.getScaleY(), 0f);
        assertEquals(33f, player.getPivotX(), 0f);
        assertEquals(17f, player.getPivotY(), 0f);

        player.setTranslationY(22f);
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertEquals(22f, player.getTranslationY(), 0f);
    }

    @Test
    public void defaultRestoresThePreviousTargetNotItsReplacement() {
        player.setScaleX(0.75f);
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.STRETCH.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertTrue(player.getScaleX() > 1f);

        View replacement = new View(activity.get());
        root.addView(replacement, 320, 180);
        replacement.layout(0, 0, 320, 180);
        replacement.setScaleX(0.6f);
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.DEFAULT.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(replacement);

        assertEquals(0.75f, player.getScaleX(), 0f);
        assertEquals(0.6f, replacement.getScaleX(), 0f);
    }

    @Test
    public void zoomFollowsTheWindowWhenAndroidMovesItDuringATransition() {
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.ZOOM.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        float left = player.getTranslationX();
        float top = player.getTranslationY();

        View decor = activity.get().getWindow().getDecorView();
        decor.setTranslationX(37f);
        decor.setTranslationY(23f);
        FullscreenVideoScalePatch.onPlayerViewLayout(player);

        assertEquals(left, player.getTranslationX(), 0f);
        assertEquals(top, player.getTranslationY(), 0f);
    }

    @Test
    public void legacyStretchAndZoomIgnoreTheCustomSettings() {
        FeedVideoActionsSettings.fullscreenVideoScaleCustomTarget.setValue(CustomScaleTarget.RATIO_3_2.name());
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleWidth, 40);
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleHeight, 60);

        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.STRETCH.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertEquals(800f / 320f, player.getScaleX(), 0.001f);
        assertEquals(480f / 180f, player.getScaleY(), 0.001f);
        assertPicture(WIDESCREEN, 0f, 0f, 800f, 480f);

        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.ZOOM.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertEquals(480f / 180f, player.getScaleX(), 0.001f);
        assertEquals(player.getScaleX(), player.getScaleY(), 0.001f);
        assertEquals(400f, landedX(160f), 0.05f);
        assertEquals(240f, landedY(90f), 0.05f);
    }

    @Test
    public void customWithoutPercentagesIsTheFittedPicture() {
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.CUSTOM.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);

        // 16:9 fills the 800 pixel width of the window and leaves 15 pixels above and below.
        assertEquals(2.5f, player.getScaleX(), 0.001f);
        assertEquals(2.5f, player.getScaleY(), 0.001f);
        assertPicture(WIDESCREEN, 0f, 15f, 800f, 465f);
    }

    @Test
    public void customAtFullPercentagesMatchesStretch() {
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.STRETCH.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        float stretchScaleX = player.getScaleX();
        float stretchScaleY = player.getScaleY();
        float stretchTranslationX = player.getTranslationX();
        float stretchTranslationY = player.getTranslationY();

        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.CUSTOM.name());
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleWidth, 100);
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleHeight, 100);
        FullscreenVideoScalePatch.onPlayerViewLayout(player);

        assertEquals(stretchScaleX, player.getScaleX(), 0.001f);
        assertEquals(stretchScaleY, player.getScaleY(), 0.001f);
        assertEquals(stretchTranslationX, player.getTranslationX(), 0.01f);
        assertEquals(stretchTranslationY, player.getTranslationY(), 0.01f);
        assertPicture(WIDESCREEN, 0f, 0f, 800f, 480f);
    }

    @Test
    public void customHeightGrowsOnlyTheAxisThatHasRoom() {
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.CUSTOM.name());
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleHeight, 50);
        FullscreenVideoScalePatch.onPlayerViewLayout(player);

        // The 16:9 picture is already as wide as the window, so only the height goes from 450 to 465.
        assertPicture(WIDESCREEN, 0f, 7.5f, 800f, 472.5f);

        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleWidth, 100);
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertPicture(WIDESCREEN, 0f, 7.5f, 800f, 472.5f);
    }

    @Test
    public void customWidthAndHeightAreIndependentForANarrowVideo() {
        FullscreenVideoScalePatch.setVideoSize(640, 480);
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.CUSTOM.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);

        // A 4:3 picture is as tall as the window, 640 wide and centered.
        assertPicture(FOUR_BY_THREE, 80f, 0f, 720f, 480f);

        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleWidth, 50);
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertPicture(FOUR_BY_THREE, 40f, 0f, 760f, 480f);

        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleHeight, 100);
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertPicture(FOUR_BY_THREE, 40f, 0f, 760f, 480f);

        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleWidth, 100);
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertPicture(FOUR_BY_THREE, 0f, 0f, 800f, 480f);
    }

    @Test
    public void customNeverZoomsPastTheWindow() {
        FullscreenVideoScalePatch.setVideoSize(640, 480);
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.CUSTOM.name());
        // Stored values beyond the slider range read as the default of the setting, never as a zoom.
        storeBeyondSlider(FeedVideoActionsSettings.fullscreenVideoScaleWidth.getKey(), 250);
        storeBeyondSlider(FeedVideoActionsSettings.fullscreenVideoScaleHeight.getKey(), -30);
        FullscreenVideoScalePatch.onPlayerViewLayout(player);

        assertPicture(FOUR_BY_THREE, 80f, 0f, 720f, 480f);
    }

    @Test
    public void presetsFillTheLargestCenteredAreaWhateverThePercentages() {
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.CUSTOM.name());
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleWidth, 100);
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleHeight, 100);

        FeedVideoActionsSettings.fullscreenVideoScaleCustomTarget.setValue(CustomScaleTarget.RATIO_16_10.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        // The window is wider than 16:10, so the area is as tall as the window with bars at the sides.
        assertPicture(WIDESCREEN, 16f, 0f, 784f, 480f);

        FeedVideoActionsSettings.fullscreenVideoScaleCustomTarget.setValue(CustomScaleTarget.RATIO_3_2.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertPicture(WIDESCREEN, 40f, 0f, 760f, 480f);

        // The whole video fills the area even when its own shape differs, so nothing is cropped.
        FullscreenVideoScalePatch.setVideoSize(640, 480);
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertPicture(FOUR_BY_THREE, 40f, 0f, 760f, 480f);
    }

    @Test
    public void changingTheSettingsMovesThePictureOnTheNextDrawWithoutALayout() {
        FullscreenVideoScalePatch.setVideoSize(640, 480);
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.CUSTOM.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertPicture(FOUR_BY_THREE, 80f, 0f, 720f, 480f);

        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleWidth, 100);
        player.getViewTreeObserver().dispatchOnPreDraw();
        assertPicture(FOUR_BY_THREE, 0f, 0f, 800f, 480f);

        FeedVideoActionsSettings.fullscreenVideoScaleCustomTarget.setValue(CustomScaleTarget.RATIO_3_2.name());
        player.getViewTreeObserver().dispatchOnPreDraw();
        assertPicture(FOUR_BY_THREE, 40f, 0f, 760f, 480f);
    }

    @Test
    public void leavingCustomOrFullscreenReleasesTheHostView() {
        player.setScaleX(0.8f);
        player.setTranslationY(5f);
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.CUSTOM.name());
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleHeight, 100);
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertTrue(player.getScaleX() > 1f);
        assertFalse(root.getClipChildren());

        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.DEFAULT.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertEquals(0.8f, player.getScaleX(), 0f);
        assertEquals(5f, player.getTranslationY(), 0f);
        assertFalse(player.isPivotSet());

        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.CUSTOM.name());
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertTrue(player.getScaleX() > 1f);

        PlayerType.setFromString("WATCH_WHILE_MAXIMIZED");
        FullscreenVideoScalePatch.onPlayerViewLayout(player);
        assertEquals(0.8f, player.getScaleX(), 0f);
        assertEquals(5f, player.getTranslationY(), 0f);
        assertTrue(root.getClipChildren());
    }

    @Test
    public void customDoesNotScaleTheTabletWatchPane() {
        PlayerType.setFromString("WATCH_WHILE_MAXIMIZED");
        FeedVideoActionsSettings.fullscreenVideoScale.setValue(VideoScaleMode.CUSTOM.name());
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleWidth, 100);
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleHeight, 100);

        FullscreenVideoScalePatch.onPlayerViewLayout(player);

        assertEquals(1f, player.getScaleX(), 0f);
        assertEquals(1f, player.getScaleY(), 0f);
        assertEquals(0f, player.getTranslationX(), 0f);
        assertEquals(0f, player.getTranslationY(), 0f);
    }

    @Test
    public void customIsOnlyConfiguredOnceItDiffersFromFit() {
        assertFalse(FullscreenVideoScalePatch.isCustomScaleConfigured());

        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleWidth, 1);
        assertTrue(FullscreenVideoScalePatch.isCustomScaleConfigured());
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleWidth, 0);

        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleHeight, 1);
        assertTrue(FullscreenVideoScalePatch.isCustomScaleConfigured());
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleHeight, 0);

        FeedVideoActionsSettings.fullscreenVideoScaleCustomTarget.setValue(CustomScaleTarget.RATIO_16_10.name());
        assertTrue(FullscreenVideoScalePatch.isCustomScaleConfigured());
        FeedVideoActionsSettings.fullscreenVideoScaleCustomTarget.setValue(CustomScaleTarget.PERCENT.name());
        assertFalse(FullscreenVideoScalePatch.isCustomScaleConfigured());
    }

    @Test
    public void everyCustomSettingChangesTheKeyThatRefreshesCaptions() {
        int initial = FullscreenVideoScalePatch.customScaleKey();

        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleWidth, 7);
        int width = FullscreenVideoScalePatch.customScaleKey();
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleWidth, 0);
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleHeight, 7);
        int height = FullscreenVideoScalePatch.customScaleKey();
        SettingValues.save(FeedVideoActionsSettings.fullscreenVideoScaleHeight, 0);
        FeedVideoActionsSettings.fullscreenVideoScaleCustomTarget.setValue(CustomScaleTarget.RATIO_3_2.name());
        int target = FullscreenVideoScalePatch.customScaleKey();
        FeedVideoActionsSettings.fullscreenVideoScaleCustomTarget.setValue(CustomScaleTarget.PERCENT.name());

        assertEquals(initial, FullscreenVideoScalePatch.customScaleKey());
        assertEquals(4, new HashSet<>(List.of(initial, width, height, target)).size());
    }
}
