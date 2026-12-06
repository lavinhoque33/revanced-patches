/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.music.patches.utils.queue;

import java.util.function.Supplier;

import app.reseam.runtime.Export;

/**
 * Marks the calling thread while it runs the native menu lookup for one song, which resolves a song's metadata
 * without touching the live queue. The patched lookup reads the mark: it sends an empty queue context, does not
 * register the reply observer that would write the shared queue context, and uses the raw transport.
 */
public final class IsolatedMenuLookup {
    private static final ThreadLocal<Boolean> ISOLATING = new ThreadLocal<>();

    private IsolatedMenuLookup() {}

    /** True while this thread is inside [isolated]. */
    @Export
    public static boolean isolating() {
        return Boolean.TRUE.equals(ISOLATING.get());
    }

    /** Runs [lookup] with the mark set on this thread; the mark never outlives the call. */
    public static <T> T isolated(Supplier<T> lookup) {
        ISOLATING.set(Boolean.TRUE);
        try {
            return lookup.get();
        } finally {
            ISOLATING.remove();
        }
    }
}
