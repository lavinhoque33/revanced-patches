/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-30.
 */

package app.morphe.extension.shared.patches.glassmenus;

import android.view.View;

/**
 * Keeps a floating menu invisible while the first copy of the window behind it is in flight, so the menu appears
 * together with its blur. Without the hold it shows its unblurred glass tint for those frames, which reads as a
 * transparent panel that turns to blur a moment later.
 *
 * <p>The hold is bounded by {@link #LIMIT_MS}, ends for good once a backdrop has been ready, and gives back only
 * the alpha that it set itself.
 */
final class SnapshotHold {
    /** A copy usually lands within a few frames; a menu is never kept hidden longer than this. */
    static final long LIMIT_MS = 200;

    private final View view;
    private boolean held;
    private boolean finished;
    private float stockAlpha = 1f;
    private long startedAt;

    SnapshotHold(View view) {
        this.view = view;
    }

    /**
     * @param copyInFlight  the first copy of the backdrop has been requested and has not landed
     * @param backdropReady a backdrop is ready to draw
     * @return true while the view is held hidden
     */
    boolean update(boolean copyInFlight, boolean backdropReady, long now) {
        if (backdropReady) {
            giveUp();
            return false;
        }

        if (finished) return false;

        if (!copyInFlight || (startedAt != 0 && isExpired(now, startedAt))) {
            giveUp();
            return false;
        }

        if (!held) hold(now);
        return true;
    }

    static boolean isExpired(long now, long startedAt) {
        return now - startedAt >= LIMIT_MS;
    }

    private void hold(long now) {
        if (startedAt == 0) startedAt = now;

        held = true;
        stockAlpha = view.getAlpha();
        view.setAlpha(0f);
        // The copy's own callback redraws the menu; this wakes the hold up if the copy never lands.
        view.postInvalidateDelayed(LIMIT_MS);
    }

    /** Shows the view again and never holds it again until the next {@link #reset()}. */
    void giveUp() {
        finished = true;
        release();
    }

    /** Shows the view again; a later {@link #update} may hold it once more while its time lasts. */
    void release() {
        if (!held) return;

        held = false;
        // A different alpha means the app has taken the property over meanwhile.
        if (view.getAlpha() == 0f) view.setAlpha(stockAlpha);
    }

    /** A menu that is shown again starts with a fresh hold. */
    void reset() {
        release();
        finished = false;
        startedAt = 0;
    }
}
