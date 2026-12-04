/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3580
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-03
 */

package app.morphe.extension.youtube.patches;

import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.youtube.settings.PlayerSettings;
import app.reseam.runtime.Export;

public final class DisableContinueWatchingPromptPatch {
    private DisableContinueWatchingPromptPatch() {}

    /** The comparison is negative while the elapsed idle time is below the autoplay limit. */
    @Export
    public static int adjustInactivityComparison(int comparison) {
        if (!PlayerSettings.disableContinueWatchingPrompt.getValue()) return comparison;
        Logger.printDebug(() -> "Continue watching inactivity check, comparison: " + comparison + " forced to -1");
        return -1;
    }

    @Export
    public static boolean disableConfirmDialog() {
        if (!PlayerSettings.disableContinueWatchingPrompt.getValue()) return false;
        Logger.printDebug(() -> "Suppressing 'Continue watching?' confirm dialog");
        return true;
    }
}
