/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-10.
 */

package app.morphe.extension.youtube.patches.player;

import android.view.View;

import androidx.annotation.Nullable;

/**
 * Decides what the title view of the Minimal bar has to be given, so the bar keeps showing the title of the
 * current video while YouTube writes to the same view.
 * <p>
 * The title view is also written by YouTube's own pipeline and, when titles are replaced, by
 * {@code RestoreOriginalTitlesPatch}, so it can legitimately hold another text than the title of the video.
 * A text that is there is therefore left alone, and a new title is written once. Only a view that was emptied
 * after the title was written, which is what YouTube does while it switches videos, is written again, and so is
 * a title whose video was not known when it was written.
 */
final class MinimalTitleText {
    private MinimalTitleText() {
    }

    /**
     * @param title        The title of the current video.
     * @param videoId      The id of the current video, or empty if not known.
     * @param shownTitle   The title last written to the view, or null if none was.
     * @param shownVideoId The id of the video the shown title was written for, or null if none was.
     * @param viewText     What the view shows now.
     */
    static boolean needsWrite(String title, String videoId, @Nullable String shownTitle,
                              @Nullable String shownVideoId, @Nullable CharSequence viewText) {
        if (!title.equals(shownTitle)) return true;

        if (title.isEmpty()) return false;

        // The title is written again for the video it belongs to, as the title replacing it is the one of that video.
        final boolean videoChanged = !videoId.isEmpty() && !videoId.equals(shownVideoId);

        return videoChanged || viewText == null || viewText.length() == 0;
    }

    /**
     * Shorts overwrite the video information of the video that keeps playing in the bar, and it stays
     * overwritten when the Short is closed, until a regular video is loaded again.
     *
     * @param shortsOpen        If the Shorts player is open.
     * @param lastLoadedIsShort If the last video that was opened is a Short.
     * @return If the video information is of the video that plays in the bar, so the bar can take it.
     */
    static boolean isVideoInformationOfBarVideo(boolean shortsOpen, boolean lastLoadedIsShort) {
        return !shortsOpen && !lastLoadedIsShort;
    }

    /**
     * @param hidden  If the title is hidden by the settings, which also keeps YouTube from showing it again.
     * @param title   The title of the current video.
     * @param current The visibility of the view now.
     * @return The visibility the view has to have. A title that is not known does not change it.
     */
    static int visibilityFor(boolean hidden, String title, int current) {
        if (hidden) return View.GONE;

        return title.isEmpty() ? current : View.VISIBLE;
    }
}
