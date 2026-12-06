/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.music.patches.jam;

import androidx.annotation.Nullable;

import app.reseam.runtime.Export;

import java.lang.ref.WeakReference;

import app.morphe.extension.music.patches.jam.YouTubeMusicBridge.QueueAccess;

/**
 * The hooks the native queue bridge patch puts on the stock queue operations.
 *
 * <p>The hooks never read a setting. While no owner is registered every hook passes through, so the
 * stock queue behaves exactly as without the bridge. A feature that routes the queue, such as Jam,
 * registers an {@link Owner} once it is enabled. Its own calls into the stock operations go through
 * {@link #beginLocal()} and {@link #endLocal()}, which let the next stock operation run unclaimed.
 */
public final class NativeQueueHooks {

    /** A feature that may take a queue operation instead of the stock queue. */
    public interface Owner {
        /** True if the owner took the enqueue command, so the stock operation must not run. */
        boolean offer(QueueAccess access, byte[] command);

        /** True if the owner took the removal of the item, so the stock operation must not run. */
        boolean removes(Object item);
    }

    @Nullable
    private static volatile Owner owner;

    private static volatile WeakReference<QueueAccess> manager = new WeakReference<>(null);

    /** Marks the stock operation the current thread is about to run as the owner's own. */
    private static final ThreadLocal<Boolean> localOperation = new ThreadLocal<>();

    private NativeQueueHooks() {}

    /** Registers the feature that routes the queue; the bridge hooks pass through until then. */
    public static void own(Owner newOwner) {
        owner = newOwner;
    }

    /** Whether an owner may take the enqueue about to run, which is checked before it is serialized. */
    @Export
    public static boolean claims() {
        return !consumeLocal() && owner != null;
    }

    /** Offers the enqueue command to the owner. True means the owner took it. */
    @Export
    public static boolean offer(QueueAccess access, byte[] command) {
        Owner current = owner;
        return current != null && current.offer(access, command);
    }

    /** Offers the removal to the owner. True means the owner took it. */
    @Export
    public static boolean removes(Object item) {
        Owner current = owner;
        return !consumeLocal() && current != null && current.removes(item);
    }

    /** The next stock queue operation on this thread runs unclaimed. */
    @Export
    public static void beginLocal() {
        localOperation.set(Boolean.TRUE);
    }

    /** Ends {@link #beginLocal()}, also when the stock operation did not run. */
    @Export
    public static void endLocal() {
        localOperation.remove();
    }

    /** Remembers the queue manager the stock constructor just built. */
    @Export
    public static void captured(QueueAccess access) {
        manager = new WeakReference<>(access);
    }

    /** The captured queue manager, or null before the stock constructor ran. */
    @Nullable
    public static QueueAccess current() {
        return manager.get();
    }

    private static boolean consumeLocal() {
        if (localOperation.get() == null) return false;

        localOperation.remove();
        return true;
    }
}
