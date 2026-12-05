/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-05.
 * Written by lavinhoque33, 2026-11-20.
 */
package app.morphe.extension.youtube.patches.video;

import static app.morphe.extension.youtube.patches.video.VideoQualityPatch.AUTOMATIC_VIDEO_QUALITY_VALUE;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ListView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.util.ReflectionHelpers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import app.morphe.extension.shared.patches.glassmenus.GlassMenusPatch;
import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.ResourceType;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.overlaybutton.VideoQualityDialogButton;
import app.morphe.extension.youtube.patches.overlaybutton.VideoQualityLabelButton;
import app.morphe.extension.youtube.patches.utils.PatchStatus;
import app.morphe.extension.youtube.patches.video.VideoQualityPatch.AutomaticVideoQualityMenu;
import app.morphe.extension.youtube.patches.video.VideoQualityPatch.VideoQualityInterface;
import app.morphe.extension.youtube.patches.video.VideoQualityPatch.VideoQualityMenuInterface;
import app.morphe.extension.youtube.settings.FeedVideoActionsSettings;
import app.morphe.extension.youtube.settings.VideoQualitySettings;
import app.morphe.extension.youtube.shared.PlayerType;
import app.morphe.extension.youtube.shared.VideoInformation;
import app.morphe.extension.youtube.utils.VideoUtils;
import app.reseam.runtime.Reseam;

/**
 * The quality button of the player controls and the picker it opens, on the Reseam extension build.
 * <p>
 * The picker is the RVX dialog of {@link VideoUtils#showOverlayVideoQualityDialog(Context)}. It is not the stock
 * advanced quality sheet that the gear menu opens, which lists resolutions only and has no Auto row.
 */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 34, shadows = {
        OverlayVideoQualityTest.PatchedVideoPlayback.class, OverlayVideoQualityTest.OverlayIds.class
})
public class OverlayVideoQualityTest {
    private static final int QUALITY_BUTTON_ID = 0x7f010001;
    private static final int QUALITY_PLACEHOLDER_ID = 0x7f010002;

    private final VideoQualityInterface auto = new Quality("Auto", AUTOMATIC_VIDEO_QUALITY_VALUE);
    private final VideoQualityInterface hd = new Quality("1080p", 1080);
    private final VideoQualityInterface sd = new Quality("480p", 480);
    private final VideoQualityInterface[] qualities = {auto, hd, sd};
    private final List<VideoQualityInterface> nativeSelections = new ArrayList<>();
    private final RecordingMenu nativeMenu = new RecordingMenu();

    @Before
    public void bindPlayer() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        PackageInfo info = new PackageInfo();
        info.packageName = app.getPackageName();
        info.versionName = "21.45.90";
        info.applicationInfo = app.getApplicationInfo();
        Shadows.shadowOf(app.getPackageManager()).installPackage(info);
        SettingsMigrationTest.installSettingsAssets(app);
        Reseam.init(app);
        Utils.setContext(app);
        VideoQualityPatch.newVideoStarted();
        VideoQualityPatch.onVideoIntentLoaded(Map.of(), "unrelated-video");
        VideoInformation.setVideoId("first-video");
        VideoQualityPatch.setVideoQuality(qualities, nativeMenu, 1);
        VideoQualitySettings.rememberVideoQualityLastSelected.setValue(false);
        VideoQualitySettings.rememberVideoQualityLastSelectedToast.setValue(false);
    }

    @Test
    public void manualAndAutoPicksTrackTheChoiceWithoutChangingTheEffectiveQuality() {
        assertTrue(VideoQualityPatch.applyOverlayQuality("first-video", qualities, nativeMenu, 2));
        assertEquals(List.of(sd), nativeSelections);
        assertSame(sd, VideoQualityPatch.getOverlayQualityChoice());
        assertSame(hd, VideoQualityPatch.getEffectiveQuality());

        assertTrue(VideoQualityPatch.applyOverlayQuality("first-video", qualities, nativeMenu, 0));
        assertEquals(List.of(sd), nativeSelections);
        assertEquals(1, nativeMenu.autoCalls);
        assertSame(auto, VideoQualityPatch.getOverlayQualityChoice());
        assertSame(hd, VideoQualityPatch.getEffectiveQuality());

        VideoQualityPatch.setVideoQuality(qualities, nativeMenu, 2);
        assertSame(sd, VideoQualityPatch.getEffectiveQuality());
        assertSame(auto, VideoQualityPatch.getOverlayQualityChoice());

        VideoQualityPatch.onVideoIntentLoaded(Map.of(), "next-video");
        VideoInformation.setVideoId("next-video");
        assertNull(VideoQualityPatch.getOverlayQualityChoice());
    }

    @Test
    public void nativeReturnWithoutPresetDispatchKeepsThePriorSelection() {
        assertTrue(VideoQualityPatch.applyOverlayQuality("first-video", qualities, nativeMenu, 2));
        nativeMenu.dispatchAuto = false;

        assertFalse(VideoQualityPatch.applyOverlayQuality("first-video", qualities, nativeMenu, 0));
        assertEquals(1, nativeMenu.autoCalls);
        assertSame(sd, VideoQualityPatch.getOverlayQualityChoice());
    }

    @Test
    public void overlayPickerListsAutoFirstWhenTheNativeMenuHasTheAutomaticBridge() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();

        VideoUtils.showOverlayVideoQualityDialog(activity);

        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull("The overlay quality picker did not open", dialog);
        ListView list = dialog.findViewById(android.R.id.list);
        assertNotNull(list);
        assertEquals(3, list.getCount());
        assertEquals("video_quality_quick_menu_auto_toast", list.getItemAtPosition(0).toString());
        assertEquals("1080p", list.getItemAtPosition(1));
        assertEquals("480p", list.getItemAtPosition(2));
        dialog.dismiss();
    }

    @Test
    public void pickingAutoInTheOverlayPickerDispatchesTheNativePreset() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        VideoUtils.showOverlayVideoQualityDialog(activity);
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        ListView list = dialog.findViewById(android.R.id.list);

        list.performItemClick(null, 0, list.getItemIdAtPosition(0));

        assertEquals(1, nativeMenu.autoCalls);
        assertTrue(nativeSelections.isEmpty());
        assertSame(auto, VideoQualityPatch.getOverlayQualityChoice());
        assertFalse(dialog.isShowing());
    }

    @Test
    public void reopenedPickerExposesAutoAsCheckedInsteadOfTheEffectiveResolution() {
        assertTrue(VideoQualityPatch.applyOverlayQuality("first-video", qualities, nativeMenu, 0));
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        VideoUtils.showOverlayVideoQualityDialog(activity);

        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        ListView list = dialog.findViewById(android.R.id.list);
        assertNotNull(list);
        assertEquals(0, list.getCheckedItemPosition());
        int width = View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY);
        int height = View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY);
        list.measure(width, height);
        list.layout(0, 0, 600, 600);
        View autoRow = list.getChildAt(0);
        assertTrue(autoRow.createAccessibilityNodeInfo().isCheckable());
        assertTrue(autoRow.createAccessibilityNodeInfo().isChecked());
        assertFalse(list.getChildAt(1).createAccessibilityNodeInfo().isChecked());
        assertSame(hd, VideoQualityPatch.getEffectiveQuality());
        dialog.dismiss();
    }

    @Test
    @Config(shadows = PatchedGlassMenus.class)
    public void bothQualityMenusPassTheirInnerPanelToGlassBeforeShow() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PatchedGlassMenus.included = true;
        PatchedGlassMenus.panel = null;
        VideoUtils.showOverlayVideoQualityDialog(activity);

        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        assertSame(dialog, PatchedGlassMenus.dialog);
        assertFalse(PatchedGlassMenus.wasShowing);
        ListView list = dialog.findViewById(android.R.id.list);
        assertSame(list.getParent(), PatchedGlassMenus.panel);
        assertEquals(3, list.getCount());
        list.performItemClick(null, 2, list.getItemIdAtPosition(2));
        assertEquals(List.of(sd), nativeSelections);
        assertFalse(dialog.isShowing());

        PatchedGlassMenus.panel = null;
        PatchedGlassMenus.dialog = null;
        VideoUtils.showCustomVideoQualityFlyoutMenu(activity);
        Dialog timestampDialog = ShadowDialog.getLatestDialog();
        assertSame(timestampDialog, PatchedGlassMenus.dialog);
        assertFalse(PatchedGlassMenus.wasShowing);
        ViewGroup timestampPanel = (ViewGroup) PatchedGlassMenus.panel;
        assertNotNull(timestampPanel);
        assertTrue(hasListChild(timestampPanel));
        timestampDialog.dismiss();

        PatchedGlassMenus.included = false;
        PatchedGlassMenus.panel = null;
        VideoUtils.showOverlayVideoQualityDialog(activity);
        assertNull(PatchedGlassMenus.panel);
        ShadowDialog.getLatestDialog().dismiss();

        VideoUtils.showCustomVideoQualityFlyoutMenu(activity);
        assertNull(PatchedGlassMenus.panel);
        ShadowDialog.getLatestDialog().dismiss();
    }

    @Test
    public void noAdaptiveBridgeLeavesOnlyUsableManualRows() {
        VideoQualityMenuInterface manualOnlyMenu = nativeSelections::add;
        VideoQualityPatch.setVideoQuality(qualities, manualOnlyMenu, 1);
        assertFalse(VideoQualityPatch.applyOverlayQuality("first-video", qualities, manualOnlyMenu, 0));

        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        VideoUtils.showOverlayVideoQualityDialog(activity);
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        ListView list = dialog.findViewById(android.R.id.list);
        assertEquals(2, list.getCount());
        assertEquals("1080p", list.getItemAtPosition(0));
        list.performItemClick(null, 1, list.getItemIdAtPosition(1));
        assertEquals(List.of(sd), nativeSelections);
        assertSame(sd, VideoQualityPatch.getOverlayQualityChoice());
    }

    @Test
    public void openedDialogCannotChangeAReplacementVideoOrController() {
        VideoInformation.setVideoId("next-video");
        assertFalse(VideoQualityPatch.applyOverlayQuality("first-video", qualities, nativeMenu, 0));
        assertEquals(0, nativeMenu.autoCalls);
        assertTrue(nativeSelections.isEmpty());

        List<VideoQualityInterface> nextSelections = new ArrayList<>();
        VideoQualityMenuInterface nextMenu = nextSelections::add;
        VideoQualityPatch.setVideoQuality(qualities, nextMenu, 1);
        assertFalse(VideoQualityPatch.applyOverlayQuality("next-video", qualities, nativeMenu, 0));
        assertEquals(0, nativeMenu.autoCalls);
        assertTrue(nativeSelections.isEmpty());
        assertTrue(nextSelections.isEmpty());

        VideoQualityPatch.applyOverlayQuality("next-video", qualities, nextMenu, 2);
        assertEquals(List.of(sd), nextSelections);
    }

    @Test
    public void aReplacedQualityListInvalidatesTheOldIndex() {
        VideoQualityInterface[] replacement = {auto, hd, new Quality("360p", 360)};
        VideoQualityPatch.setVideoQuality(replacement, nativeMenu, 1);
        assertFalse(VideoQualityPatch.applyOverlayQuality("first-video", qualities, nativeMenu, 0));
        assertFalse(VideoQualityPatch.applyOverlayQuality("first-video", qualities, nativeMenu, 2));
        assertEquals(0, nativeMenu.autoCalls);
        assertTrue(nativeSelections.isEmpty());
    }

    @Test
    public void resettingPlayerStateInvalidatesThePreviousDialog() {
        VideoQualityPatch.newVideoStarted();
        assertFalse(VideoQualityPatch.applyOverlayQuality("first-video", qualities, nativeMenu, 2));
        assertTrue(nativeSelections.isEmpty());
    }

    @Test
    public void tappingTheQualityButtonOpensThePickerAndTheLabelFollowsTheNativeQuality() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout controls = new FrameLayout(activity);
        activity.setContentView(controls);
        VideoQualityLabelButton button = installOverlay(controls);
        ReflectionHelpers.setStaticField(VideoInformation.class, "videoIsLiveStream", true);

        assertLabel("FHD", button);
        assertTrue(VideoQualityPatch.applyOverlayQuality("first-video", qualities, nativeMenu, 2));
        assertLabel("FHD", button);
        assertTrue(VideoQualityPatch.applyOverlayQuality("first-video", qualities, nativeMenu, 0));
        VideoQualityPatch.setVideoQuality(qualities, nativeMenu, 0);
        assertLabel("FHD", button);

        VideoQualityPatch.setVideoQuality(qualities, nativeMenu, 2);
        assertLabel("SD", button);
        FeedVideoActionsSettings.overlayButtonVideoQualityResolution.setValue(true);
        VideoQualityDialogButton.setVisibility(true, true);
        assertLabel("480", button);
        assertTrue(button.createAccessibilityNodeInfo().isClickable());
        assertTrue(button.performClick());
        assertNotNull("Tapping the quality button did not open the picker", ShadowDialog.getLatestDialog());
        ShadowDialog.getLatestDialog().dismiss();

        VideoQualityPatch.newVideoStarted();
        assertLabel("—", button);
        VideoQualityPatch.setVideoQuality(qualities, nativeMenu, -1);
        assertLabel("—", button);
    }

    @Test
    public void qualityButtonOpensTheAutoPickerWhileTheControlsAreVisible() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout controls = new FrameLayout(activity);
        activity.setContentView(controls);
        VideoQualityLabelButton button = installOverlay(controls);
        VideoQualityDialogButton.setVisibility(true, true);
        int dialogsBefore = ShadowDialog.getShownDialogs().size();

        assertTrue(button.isShown());
        assertTrue(button.performClick());

        assertEquals(dialogsBefore + 1, ShadowDialog.getShownDialogs().size());
        ListView list = ShadowDialog.getLatestDialog().findViewById(android.R.id.list);
        assertEquals(3, list.getCount());
        ShadowDialog.getLatestDialog().dismiss();
    }

    @Test
    public void labelsUseTheRequestedTiersAndKeepAnUncommonResolutionNumeric() {
        FrameLayout controls = new FrameLayout(RuntimeEnvironment.getApplication());
        VideoQualityLabelButton button = installOverlay(controls);
        int[] resolutions = {144, 240, 360, 480, 720, 1080, 1440, 2160, 4320};
        String[] labels = {"LQ", "LQ", "SD", "SD", "HD", "FHD", "2K", "4K", "4320"};
        for (int index = 0; index < resolutions.length; index++) {
            int resolution = resolutions[index];
            VideoQualityInterface[] reported = {auto, new Quality(resolution + "p", resolution)};
            VideoQualityPatch.setVideoQuality(reported, nativeMenu, 1);
            assertLabel(labels[index], button);
        }
    }

    private static boolean hasListChild(ViewGroup panel) {
        for (int index = 0; index < panel.getChildCount(); index++) {
            if (panel.getChildAt(index) instanceof ListView) return true;
        }
        return false;
    }

    private static VideoQualityLabelButton installOverlay(FrameLayout controls) {
        FeedVideoActionsSettings.overlayButtonVideoQuality.setValue(true);
        FeedVideoActionsSettings.overlayButtonVideoQualityResolution.setValue(false);
        PlayerType.setFromString("WATCH_WHILE_MAXIMIZED");
        VideoQualityLabelButton button = new VideoQualityLabelButton(controls.getContext());
        button.setId(QUALITY_BUTTON_ID);
        controls.addView(button);
        View placeholder = new View(controls.getContext());
        placeholder.setId(QUALITY_PLACEHOLDER_ID);
        controls.addView(placeholder);
        VideoQualityDialogButton.initializeButton(controls);
        return button;
    }

    private static void assertLabel(String expected, VideoQualityLabelButton button) {
        assertEquals(expected, ReflectionHelpers.getField(button, "label"));
    }

    @Implements(value = ResourceUtils.class, isInAndroidSdk = false)
    public static class OverlayIds {
        @Implementation
        protected static int getIdIdentifier(String name) {
            return switch (name) {
                case "revanced_video_quality_dialog_button" -> QUALITY_BUTTON_ID;
                case "revanced_video_quality_dialog_button_placeholder" -> QUALITY_PLACEHOLDER_ID;
                default -> ResourceUtils.getIdentifier(name, ResourceType.ID);
            };
        }
    }

    private final class RecordingMenu implements AutomaticVideoQualityMenu {
        private boolean dispatchAuto = true;
        private int autoCalls;

        @Override
        public void patch_setQuality(VideoQualityInterface quality) {
            nativeSelections.add(quality);
        }

        @Override
        public void patch_setAutomaticQuality() {
            autoCalls++;
            if (dispatchAuto) VideoQualityPatch.onAutomaticQualityDispatched();
        }
    }

    @Implements(value = GlassMenusPatch.class, isInAndroidSdk = false)
    public static class PatchedGlassMenus {
        private static boolean included;
        private static Dialog dialog;
        private static View panel;
        private static boolean wasShowing;

        @Implementation
        protected static boolean isPatchIncluded() {
            return included;
        }

        @Implementation
        protected static void onSlideDialog(Dialog receiver, View mainLayout, Context context) {
            dialog = receiver;
            panel = mainLayout;
            wasShowing = receiver.isShowing();
        }
    }

    @Implements(value = PatchStatus.class, isInAndroidSdk = false)
    public static class PatchedVideoPlayback {
        @Implementation
        protected static boolean VideoPlayback() {
            return true;
        }
    }

    private record Quality(String patch_getQualityName, int patch_getResolution) implements VideoQualityInterface {}
}
