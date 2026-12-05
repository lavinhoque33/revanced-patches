/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.youtube.patches;

/**
 * Lets a video be started while the YouTube activity is stopped, for example with the app in the background.
 * <p>
 * YouTube runs a watch request only while its main activity is started. A request that arrives earlier, as when
 * another app opens a video and the activity is about to start, is parked and played by the next start of the
 * activity. The queue hands the request to the stopped activity itself, so no start would ever follow and the
 * video would never play. The patched request dispatcher asks {@link #isDeliveringIntent()} and plays the
 * request at once while the extension delivers it.
 */
@SuppressWarnings("unused")
public final class BackgroundVideoStartPatch {

    /**
     * Only read and written on the main thread, where the activity handles the intent.
     */
    private static boolean deliveringIntent;

    /**
     * @return If the patch found the request dispatcher of the player, so a video can start in the background.
     */
    public static boolean isPatchIncluded() {
        return false; // Modified during patching.
    }

    /**
     * Injection point.
     *
     * @return If the watch request being dispatched must start now, even though the activity is not started.
     */
    public static boolean isDeliveringIntent() {
        return deliveringIntent;
    }

    /**
     * Runs the delivery of a watch intent to the main activity, so the request starts without waiting for the
     * activity to be started.
     */
    static void deliverIntent(Runnable delivery) {
        deliveringIntent = true;
        try {
            delivery.run();
        } finally {
            deliveringIntent = false;
        }
    }

    private BackgroundVideoStartPatch() {
    }
}
