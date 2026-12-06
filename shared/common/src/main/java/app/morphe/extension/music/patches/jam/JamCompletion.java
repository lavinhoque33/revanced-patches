/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3014
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.music.patches.jam;

import app.reseam.runtime.Export;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;

/** Correlates each native async callback to its originating bridge command. */
public final class JamCompletion {

    public static final class Ticket {

        final CompletableFuture<Set<String>> result = new CompletableFuture<>();
    }

    private static final ThreadLocal<Ticket> dispatch = new ThreadLocal<>();
    private static final Map<Object, Ticket> callbacks =
        Collections.synchronizedMap(new WeakHashMap<>());

    static Ticket begin() {
        Ticket ticket = new Ticket();
        dispatch.set(ticket);
        return ticket;
    }

    static void end() {
        dispatch.remove();
    }

    @SuppressWarnings("unused")
    @Export
    public static void attach(Object callback) {
        Ticket ticket = dispatch.get();
        if (ticket != null) callbacks.put(callback, ticket);
    }

    @SuppressWarnings("unused")
    @Export
    public static void succeeded(
        Object callback,
        List<?> items,
        YouTubeMusicBridge.QueueAccess access
    ) {
        Ticket ticket = callbacks.remove(callback);
        if (ticket == null) return;
        try {
            Set<String> ids = new HashSet<>();
            for (Object item : items)
                if (item != null) ids.add(
                    Long.toString(access.patch_jamItemId(item))
                );
            ticket.result.complete(ids);
        } catch (Exception e) {
            ticket.result.completeExceptionally(e);
        }
    }

    @Export
    public static void failed(Object callback) {
        Ticket ticket = callbacks.remove(callback);
        if (ticket != null) ticket.result.completeExceptionally(
            new IllegalStateException(
                "YouTube Music could not resolve that track"
            )
        );
    }
}
