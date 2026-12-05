/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.youtube.patches;

/**
 * Checks that a queued video the app started in the background was really loaded by the player.
 * <p>
 * The player response of the video, which the player requests as soon as it loads the video, is the proof:
 * it arrives even when no video is on screen. If it does not arrive in time, the request was dropped and
 * the queued video must go back to the queue instead of being lost.
 */
final class QueuedStartCheck {

    /**
     * Time the player has to load the video. A player response normally arrives in a second.
     */
    static final long TIMEOUT_MILLISECONDS = 10000;

    private final String videoId;
    private final Runnable onNotStarted;

    private volatile boolean started;
    private boolean finished;

    QueuedStartCheck(String videoId, Runnable onNotStarted) {
        this.videoId = videoId;
        this.onNotStarted = onNotStarted;
    }

    /**
     * Called for every player response, off the main thread.
     *
     * @return If the response is the first one of the checked video.
     */
    boolean onPlayerResponse(String responseVideoId) {
        if (started || !videoId.equals(responseVideoId)) {
            return false;
        }

        started = true;
        return true;
    }

    /**
     * Called on the main thread when the time to load the video is over.
     *
     * @return If the player did not load the video, in which case the video was handed back.
     */
    boolean finish() {
        if (finished) {
            return false;
        }
        finished = true;

        if (started) {
            return false;
        }

        onNotStarted.run();
        return true;
    }
}
