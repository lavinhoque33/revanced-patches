/*
 * Copyright 2026 Morphe.
 * Copyright (C) 2026 lavinhoque33
 * https://github.com/MorpheApp/morphe-patches/pull/5137
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.youtube.videoplayer;

import android.app.Activity;

import androidx.annotation.Nullable;

import app.morphe.extension.shared.ui.SheetBottomDialog;
import app.morphe.extension.shared.utils.BaseThemeUtils;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.utils.FlyoutUtils;
import app.morphe.extension.youtube.settings.VideoEffectsSettings;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import app.morphe.extension.youtube.shared.PipDismissHelper;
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
                    effectDialog -> {
                        effectDialog.dismiss();
                        VideoUtils.reloadVideo();
                    }
            );
            PipDismissHelper.dismissOnPip(dialog);
            dialog.show();
        } catch (Exception ex) {
            Logger.printException(() -> "showDialog failure", ex);
        }
    }
}
