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
 * after the title was written, which is what YouTube does while it switches videos, is written again.
 */
final class MinimalTitleText {
    private MinimalTitleText() {
    }

    /**
     * @param title      The title of the current video.
     * @param shownTitle The title last written to the view, or null if none was.
     * @param viewText   What the view shows now.
     */
    static boolean needsWrite(String title, @Nullable String shownTitle, @Nullable CharSequence viewText) {
        if (!title.equals(shownTitle)) return true;

        return !title.isEmpty() && (viewText == null || viewText.length() == 0);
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
