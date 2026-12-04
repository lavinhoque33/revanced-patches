/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3291
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Ported to RVX by lavinhoque33, 2026-10-16.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.extension.music.patches.general;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.pm.ActivityInfo;

import app.morphe.extension.music.settings.GeneralSettings;
import app.morphe.extension.shared.utils.Logger;
import app.reseam.runtime.Export;

@SuppressWarnings("unused")
public class ForcePortraitOrientationPatch {

    /**
     * Injection point.
     */
    @Export
    @SuppressLint("SourceLockedOrientationActivity")
    public static void setRequestedOrientation(Activity activity) {
        try {
            if (GeneralSettings.forcePortraitOrientation.getValue()) {
                activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            }
        } catch (Exception ex) {
            Logger.printException(() -> "setRequestedOrientation failure", ex);
        }
    }
}
