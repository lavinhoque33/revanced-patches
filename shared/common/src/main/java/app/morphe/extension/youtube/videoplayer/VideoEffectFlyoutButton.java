/*
 * Copyright 2026 Morphe.
 * Copyright (C) 2026 lavinhoque33
 * https://github.com/MorpheApp/morphe-patches/pull/5137
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.extension.youtube.videoplayer;

import android.app.Activity;
import android.net.Uri;

import androidx.annotation.Nullable;

import app.morphe.extension.shared.ui.SheetBottomDialog;
import app.morphe.extension.shared.utils.BaseThemeUtils;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.shorts.ShortsPatch;
import app.morphe.extension.youtube.patches.utils.FlyoutUtils;
import app.morphe.extension.youtube.settings.VideoEffectsSettings;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import app.morphe.extension.youtube.shared.PipDismissHelper;
import app.morphe.extension.youtube.shared.RootView;
import app.morphe.extension.youtube.shared.VideoInformation;
import app.morphe.extension.youtube.utils.VideoUtils;

/**
 * Player flyout menu item that opens the list of video effects.
 */
@SuppressWarnings("unused")
public class VideoEffectFlyoutButton {

    private static final int DIALOG_ANIMATION_DURATION = ResourceUtils.getInteger("fade_duration_fast");

    /**
     * Adds a menu item to the player settings flyout menu.
     */
    public static int addFlyoutButton(Object flyoutPanel, int nextButtonIndex, boolean isTopFlyout) {
        if (VideoEffectsSettings.videoEffectButtonFlyout.getValue() && isTopFlyout) {
            nextButtonIndex = FlyoutUtils.addFlyoutButton(
                    flyoutPanel,
                    ResourceUtils.getDrawable("morphe_ic_video_effect"),
                    YouTubeSettingsStrings.INSTANCE.getVideoEffectDialog(),
                    v -> {
                        FlyoutUtils.dismissFlyout();
                        showDialog();
                    },
                    nextButtonIndex
            );
        }
        return nextButtonIndex;
    }

    /**
     * The flyout keeps its rows when a link restarts the app activity, so the context of a row can belong
     * to an activity that is gone, and a dialog of that context fails with an invalid window token.
     *
     * @return The activity of the app that shows now, or null if there is none.
     */
    @Nullable
    static Activity getLiveActivity() {
        Activity activity = Utils.getActivity();
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return null;

        return activity;
    }

    private static void showDialog() {
        try {
            Activity activity = getLiveActivity();
            if (activity == null) {
                Logger.printException(() -> "Could not open the video effect dialog, the activity is not available");
                return;
            }

            SheetBottomDialog.SlideDialog dialog = VideoEffectDialog.create(
                    activity,
                    BaseThemeUtils.getDialogBackgroundColor(),
                    DIALOG_ANIMATION_DURATION,
                    VideoEffectFlyoutButton::reloadWithEffect
            );
            PipDismissHelper.dismissOnPip(dialog);
            dialog.show();
        } catch (Exception ex) {
            Logger.printException(() -> "showDialog failure", ex);
        }
    }

    @SuppressWarnings("deprecation")
    private static void reloadWithEffect(SheetBottomDialog.SlideDialog dialog) {
        Activity activity = getLiveActivity();
        // A Short opened in the regular player must stay in that player.
        boolean shorts = RootView.isShortsActive();
        String videoId = shorts ? VideoInformation.getVideoId() : VideoInformation.getStartingOrPlayingVideoId();
        if (activity == null || videoId.isEmpty()) {
            Utils.showToastShort(YouTubeSettingsStrings.INSTANCE.getRevancedDismissPlayerNotAvailableToast());
            return;
        }

        // Capture the position and playlist before dismissing the current player.
        Uri destination = reloadUri(videoId, VideoInformation.getPlaylistId(),
                VideoInformation.getVideoTimeInSeconds(), shorts);
        dialog.dismissWithoutAnimation();
        if (shorts) {
            // Close the reel itself so opening the same Short creates a renderer with the new effect.
            activity.onBackPressed();
        } else {
            VideoUtils.dismissPlayer();
        }

        String packageName = activity.getPackageName();
        Utils.runOnMainThreadDelayed(() -> {
            if (shorts) {
                ShortsPatch.keepEffectsReloadInShorts(videoId);
            }
            VideoUtils.launchView(destination.toString(), packageName);
        }, 500);
    }

    static Uri reloadUri(String videoId, String playlistId, long positionSeconds, boolean shorts) {
        // A youtu.be (watch) link always opens a regular player, even for a Short.
        if (shorts) {
            return new Uri.Builder().scheme("https").authority("www.youtube.com")
                    .appendPath("shorts").appendPath(videoId).build();
        }

        Uri.Builder watch = new Uri.Builder().scheme("https").authority("www.youtube.com")
                .appendPath("watch").appendQueryParameter("v", videoId);
        if (!playlistId.isEmpty()) {
            watch.appendQueryParameter("list", playlistId);
        }
        if (positionSeconds > 0) {
            watch.appendQueryParameter("t", Long.toString(positionSeconds));
        }
        return watch.build();
    }
}
