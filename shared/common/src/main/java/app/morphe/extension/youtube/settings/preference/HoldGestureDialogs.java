/*
 * Copyright (C) 2026 lavinhoque33
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 *
 * Ported from Morphe's "Hold gesture" (HoldGestureSwitchPreference, PressToSwipeSwitchPreference):
 * Copyright 2026 Morphe. https://github.com/MorpheApp/morphe-patches/pull/5099
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.extension.youtube.settings.preference;

import android.app.Activity;

import androidx.annotation.Nullable;

import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.youtube.holdgesture.HoldGestureController;
import app.morphe.extension.youtube.settings.HoldGestureSettings;
import app.morphe.extension.youtube.settings.SwipeControlsSettings;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import app.reseam.runtime.Export;
import app.reseam.runtime.ToggleValue;

/**
 * The hold gesture and "press to swipe" of the swipe controls both start with a long press, so only one of
 * them can be on. Turning one on while the other is on asks which one to keep. If both are on anyway, such
 * as after an import, the summary of the hold gesture says that it is not used, and changing it asks again.
 */
public final class HoldGestureDialogs {

    private static final ToggleValue HOLD_GESTURE = HoldGestureSettings.holdGesture;
    private static final ToggleValue PRESS_TO_SWIPE = SwipeControlsSettings.swipePressToEngage;

    private HoldGestureDialogs() {
    }

    /**
     * Called after the user changed the hold gesture switch.
     */
    @Export
    public static void holdGestureChanged(Activity activity, String previous) {
        final boolean checked = HOLD_GESTURE.getValue();
        if (checked == Boolean.parseBoolean(previous) || !HoldGestureController.isPressToSwipeOn()) return;

        // Keep the value from before the change until the user picks a gesture.
        HOLD_GESTURE.setValue(!checked);
        final Runnable turnOffPressToSwipe = () -> {
            PRESS_TO_SWIPE.setValue(false);
            HOLD_GESTURE.setValue(true);
        };
        final YouTubeSettingsStrings strings = YouTubeSettingsStrings.INSTANCE;
        if (checked) {
            askWhichGestureToKeep(activity, strings.getMorpheHoldGesturePressToSwipeDialogTitle(),
                    strings.getMorpheHoldGesturePressToSwipeDialogTurnOff(), turnOffPressToSwipe, null, null);
        } else {
            // Both are on. Turning off this one, as asked, is one way out, and the other one is offered too.
            askWhichGestureToKeep(activity, strings.getMorpheHoldGesturePressToSwipeDialogTitle(),
                    strings.getMorpheHoldGesturePressToSwipeDialogTurnOff(), turnOffPressToSwipe,
                    strings.getMorpheHoldGestureDialogTurnOff(), () -> HOLD_GESTURE.setValue(false));
        }
    }

    /**
     * Called after the user changed the press to swipe switch.
     */
    @Export
    public static void pressToSwipeChanged(Activity activity, String previous) {
        if (!PRESS_TO_SWIPE.getValue() || Boolean.parseBoolean(previous) || !HOLD_GESTURE.getValue()) return;

        PRESS_TO_SWIPE.setValue(false);
        final YouTubeSettingsStrings strings = YouTubeSettingsStrings.INSTANCE;
        askWhichGestureToKeep(activity, strings.getMorpheHoldGestureDialogTitle(),
                strings.getMorpheHoldGestureDialogTurnOff(),
                () -> {
                    HOLD_GESTURE.setValue(false);
                    PRESS_TO_SWIPE.setValue(true);
                }, null, null);
    }

    /**
     * @return The summary of the hold gesture switch, which says when press to swipe keeps it from being used.
     */
    @Export
    public static String holdGestureSummary() {
        final YouTubeSettingsStrings strings = YouTubeSettingsStrings.INSTANCE;
        if (HOLD_GESTURE.getValue() && HoldGestureController.isPressToSwipeOn()) {
            return strings.getMorpheHoldGesturePressToSwipeSummary();
        }
        return strings.getHoldGestureSummary();
    }

    /**
     * Says that the hold gesture and press to swipe cannot both be on, and offers to turn one off.
     * Cancel keeps the settings as they are.
     */
    private static void askWhichGestureToKeep(Activity activity, String title, String turnOff, Runnable onTurnOff,
                                              @Nullable String turnOffOther, @Nullable Runnable onTurnOffOther) {
        try {
            CustomDialog.create(
                    activity,
                    title,
                    YouTubeSettingsStrings.INSTANCE.getMorpheHoldGesturePressToSwipeDialogMessage(),
                    null,
                    turnOff,
                    onTurnOff,
                    () -> {},
                    turnOffOther,
                    onTurnOffOther,
                    true
            ).first.show();
        } catch (Exception ex) {
            Logger.printException(() -> "askWhichGestureToKeep failure", ex);
        }
    }
}
