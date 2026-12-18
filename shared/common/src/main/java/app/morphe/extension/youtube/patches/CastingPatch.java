/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5441
 * https://github.com/MorpheApp/morphe-patches/pull/5484
 *
 * Modified by lavin33, 2026-12-04
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.extension.youtube.patches;

import java.util.function.BooleanSupplier;

import app.morphe.extension.youtube.settings.CastingSettings;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import app.reseam.runtime.Export;

/**
 * Keeps the native Cast session of the app connected where newer versions of the app end it.
 * All three decisions are the original ones unless the user restores the old Cast behavior.
 */
@SuppressWarnings("unused")
public final class CastingPatch {
    /** The native decisions the patch overrides, as bits of {@link #installedDecisions()}. */
    private static final int VIDEO_SELECT = 1;
    private static final int PLAYER_CLOSE = 1 << 1;

    private static final class RestoreOldCastBehavior {
        // Read once, the setting takes effect after a restart.
        static final boolean ENABLED = CastingSettings.restoreOldCastBehavior.getValue();
    }

    /** True while a Cast route of this patch, which is not the native one, owns the TV. */
    private static volatile BooleanSupplier directRouteConnected = () -> false;

    private CastingPatch() {
    }

    /**
     * Registered by a route that casts on its own, such as the one without ads. While it is connected the
     * app has to send a newly selected video to the TV and cannot offer the Play/Queue prompt of the native
     * session, which the route does not have.
     */
    public static void registerDirectRoute(BooleanSupplier connected) {
        directRouteConnected = connected;
    }

    /** Whether a route that casts on its own is connected. */
    public static boolean isDirectRouteConnected() {
        return directRouteConnected.getAsBoolean();
    }

    /**
     * Patched to return the decisions that were overridden: bit 0 video selection, bit 1 closing or
     * minimizing the player and bit 2 swiping the player down, which has no summary of its own.
     */
    @Export
    public static int installedDecisions() {
        return 0;
    }

    /**
     * Injection point.
     *
     * The flag is always off while a direct route is connected, so the app sends the newly selected video
     * to the device instead of playing it on the phone.
     *
     * @param original If the app disconnects the Cast session and plays a newly selected video on the phone.
     */
    @Export
    public static boolean disconnectCastOnVideoSelect(boolean original) {
        return original && !RestoreOldCastBehavior.ENABLED && !isDirectRouteConnected();
    }

    /**
     * Injection point.
     *
     * @param original If the app disconnects the Cast session when the player is closed or minimized.
     */
    @Export
    public static boolean disconnectCastOnPlayerClose(boolean original) {
        return original && !RestoreOldCastBehavior.ENABLED;
    }

    /**
     * Injection point.
     *
     * @param original If swiping down the player while casting dismisses it, instead of minimizing it.
     */
    @Export
    public static boolean dismissPlayerOnSwipeWhileCasting(boolean original) {
        return original && !RestoreOldCastBehavior.ENABLED;
    }

    /** The summary of the Restore old Cast behavior switch, which names what it restores in this build. */
    @Export
    public static String restoreOldCastBehaviorSummary() {
        return summary(installedDecisions(), YouTubeSettingsStrings.INSTANCE);
    }

    static String summary(int installed, YouTubeSettingsStrings strings) {
        boolean videoSelect = (installed & VIDEO_SELECT) != 0;
        boolean playerClose = (installed & PLAYER_CLOSE) != 0;
        if (videoSelect && playerClose) return strings.getRestoreOldCastBehaviorSummary();
        if (videoSelect) return strings.getRestoreOldCastBehaviorSummaryVideoSelect();
        if (playerClose) return strings.getRestoreOldCastBehaviorSummaryPlayerClose();
        return strings.getRestoreOldCastBehaviorSummarySwipe();
    }
}
