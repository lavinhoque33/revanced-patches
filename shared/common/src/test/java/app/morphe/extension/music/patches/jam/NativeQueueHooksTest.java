/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.music.patches.jam;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import app.morphe.extension.music.patches.jam.YouTubeMusicBridge.QueueAccess;

/** The native queue hooks must stay invisible until a feature owns the queue, and must honor the local token. */
public class NativeQueueHooksTest {
    private static final QueueAccess NO_ACCESS = null;
    private static final byte[] COMMAND = {1};

    private static final class RecordingOwner implements NativeQueueHooks.Owner {
        private final boolean takes;
        int offered;
        int removed;

        RecordingOwner(boolean takes) {
            this.takes = takes;
        }

        @Override
        public boolean offer(QueueAccess access, byte[] command) {
            offered++;
            return takes;
        }

        @Override
        public boolean removes(Object item) {
            removed++;
            return takes;
        }
    }

    @After
    public void reset() {
        NativeQueueHooks.own(null);
        NativeQueueHooks.endLocal();
    }

    @Test
    public void everyHookPassesThroughWithoutAnOwner() {
        assertFalse(NativeQueueHooks.claims());
        assertFalse(NativeQueueHooks.offer(NO_ACCESS, COMMAND));
        assertFalse(NativeQueueHooks.removes(new Object()));
    }

    @Test
    public void anOwnerSeesTheOperationsItTakes() {
        RecordingOwner owner = new RecordingOwner(true);
        NativeQueueHooks.own(owner);

        assertTrue(NativeQueueHooks.claims());
        assertTrue(NativeQueueHooks.offer(NO_ACCESS, COMMAND));
        assertTrue(NativeQueueHooks.removes(new Object()));
        assertTrue(owner.offered == 1 && owner.removed == 1);
    }

    @Test
    public void anOwnerThatDeclinesLetsTheStockOperationRun() {
        NativeQueueHooks.own(new RecordingOwner(false));

        assertFalse(NativeQueueHooks.offer(NO_ACCESS, COMMAND));
        assertFalse(NativeQueueHooks.removes(new Object()));
    }

    @Test
    public void theLocalTokenLetsExactlyOneStockEnqueueRunUnclaimed() {
        NativeQueueHooks.own(new RecordingOwner(true));
        NativeQueueHooks.beginLocal();

        assertFalse(NativeQueueHooks.claims());
        assertTrue(NativeQueueHooks.claims());
    }

    @Test
    public void theLocalTokenLetsExactlyOneStockRemovalRunUnclaimed() {
        RecordingOwner owner = new RecordingOwner(true);
        NativeQueueHooks.own(owner);
        NativeQueueHooks.beginLocal();

        assertFalse(NativeQueueHooks.removes(new Object()));
        assertTrue(owner.removed == 0);
        assertTrue(NativeQueueHooks.removes(new Object()));
    }

    @Test
    public void anUnusedLocalTokenDoesNotLeakIntoTheNextOperation() {
        NativeQueueHooks.own(new RecordingOwner(true));
        NativeQueueHooks.beginLocal();
        NativeQueueHooks.endLocal();

        assertTrue(NativeQueueHooks.claims());
    }

    @Test
    public void theLocalTokenIsConsumedEvenWithoutAnOwner() {
        NativeQueueHooks.beginLocal();
        assertFalse(NativeQueueHooks.claims());

        NativeQueueHooks.own(new RecordingOwner(true));
        assertTrue(NativeQueueHooks.claims());
    }
}
