/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.music.patches.utils.queue;

import java.util.function.Supplier;

import app.reseam.runtime.Export;

/**
 * Marks the calling thread while it runs a native song menu lookup without touching the live queue.
 * Both callers suppress the shared queue observer and use raw transport. Smart Shuffle omits queue context;
 * opening a song menu keeps the live context required by its actions.
 */
public final class IsolatedMenuLookup {
    private enum ContextPolicy { OMIT, KEEP }

    private static final ThreadLocal<ContextPolicy> POLICY = new ThreadLocal<>();

    private IsolatedMenuLookup() {}

    /** True while this thread is running either isolated lookup. */
    @Export
    public static boolean isolating() {
        return POLICY.get() != null;
    }

    @Export
    public static boolean omitContext() {
        return POLICY.get() == ContextPolicy.OMIT;
    }

    public static <T> T isolated(Supplier<T> lookup) {
        return run(ContextPolicy.OMIT, lookup);
    }

    public static <T> T forSongMenu(Supplier<T> lookup) {
        return run(ContextPolicy.KEEP, lookup);
    }

    private static <T> T run(ContextPolicy policy, Supplier<T> lookup) {
        ContextPolicy previous = POLICY.get();
        POLICY.set(policy);
        try {
            return lookup.get();
        } finally {
            if (previous == null) POLICY.remove();
            else POLICY.set(previous);
        }
    }
}
