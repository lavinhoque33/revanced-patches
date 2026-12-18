/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-20.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.extension.youtube.patches.queue;

import app.reseam.runtime.Export;

import app.morphe.extension.youtube.patches.CastingPatch;
import app.morphe.extension.youtube.settings.VideoNativePlaybackSettings;

public final class CastPlayQueuePatch {
    private CastPlayQueuePatch() {
    }

    /** A route that casts on its own does not support the native queue. */
    @Export
    public static boolean disablePlayQueueDialog(boolean original) {
        return CastingPatch.isDirectRouteConnected() || useStockCastRestriction(original);
    }

    /** Called only on the remote video selection path. */
    @Export
    public static boolean useStockCastRestriction(boolean original) {
        return original && !VideoNativePlaybackSettings.restoreCastPlayQueue.getValue();
    }
}
