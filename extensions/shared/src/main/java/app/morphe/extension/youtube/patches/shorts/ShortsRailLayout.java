/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-10.
 */

package app.morphe.extension.youtube.patches.shorts;

import android.view.View;

/**
 * Decides when the added buttons of the Shorts action buttons are shown, and how many of them fit.
 */
final class ShortsRailLayout {

    private ShortsRailLayout() {
    }

    /**
     * The buttons follow the footer that holds the action buttons.
     * They are hidden while the footer is not shown, as before the page has loaded and while the app hides it,
     * and while the app is in the clear mode, when the action buttons are hidden by the app as Litho components.
     */
    static boolean shouldShow(int footerVisibility, int footerHeight, float footerAlpha, boolean clearMode) {
        return footerVisibility == View.VISIBLE && footerHeight > 0 && footerAlpha > 0 && !clearMode;
    }

    /**
     * The buttons are stacked right above the footer, so the space for them ends at its top edge.
     * The topmost buttons are the first to go when the space is short, as with the comments open or on a
     * small screen, so that the Clear screen button, which is closest to the Like button, stays.
     *
     * @param footerTop   Top edge of the footer in the overlay.
     * @param buttonSize  Height of one button.
     * @param reservedTop Height at the top of the overlay that the buttons must not reach, which has the
     *                    progress bar and the icons above the Shorts player.
     * @param enabled     Number of buttons that are turned on.
     * @return The number of buttons to show, from the bottom of the stack.
     */
    static int visibleCount(int footerTop, int buttonSize, int reservedTop, int enabled) {
        if (buttonSize <= 0 || enabled <= 0) return 0;

        int fitting = (footerTop - reservedTop) / buttonSize;
        return Math.max(0, Math.min(enabled, fitting));
    }

    /**
     * @return Distance from the top of the overlay to the top of the stack, which ends at the footer.
     */
    static int stackTop(int footerTop, int stackHeight) {
        return Math.max(0, footerTop - stackHeight);
    }
}
