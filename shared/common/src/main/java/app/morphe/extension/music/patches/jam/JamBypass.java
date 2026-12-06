/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.music.patches.jam;

import app.reseam.runtime.Export;

/**
 * Lets a method the patch added call a hooked stock method without that hook acting on the call.
 * The caller marks the next call with {@link #next()}; the hook, which runs first in the stock
 * method, consumes the mark with {@link #take()} and skips its own work.
 */
public final class JamBypass {

    private static final ThreadLocal<Boolean> marked = new ThreadLocal<>();

    private JamBypass() {}

    /** Marks the next hooked stock call on this thread as the extension's own. */
    @Export
    public static void next() {
        marked.set(Boolean.TRUE);
    }

    /** True once for each call marked by {@link #next()}. */
    @Export
    public static boolean take() {
        if (marked.get() == null) return false;

        marked.remove();
        return true;
    }
}
