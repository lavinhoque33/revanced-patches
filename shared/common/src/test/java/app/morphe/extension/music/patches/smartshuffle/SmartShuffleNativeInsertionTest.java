/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.music.patches.smartshuffle;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * The insertion index that {@link SmartShuffleNative#commit} arms. The patched native success asks
 * {@link SmartShuffleNative#insertionIndex} for the index it commits at, which must differ from native
 * only for the one callback that {@code commit} runs.
 */
public class SmartShuffleNativeInsertionTest {
    /** A native callback whose success commits at whatever index the patched code asks for. */
    private static final class QueueCallback implements SmartShuffleNative.Callback {
        final int nativeIndex;
        final List<Integer> committedAt = new ArrayList<>();
        final List<Object> responses = new ArrayList<>();

        QueueCallback(int nativeIndex) {
            this.nativeIndex = nativeIndex;
        }

        @Override
        public void smartSuccess(Object response) {
            responses.add(response);
            committedAt.add(SmartShuffleNative.insertionIndex(this, nativeIndex));
        }
    }

    @Test
    public void armedCallbackCommitsAtTheRequestedIndexWithTheResponse() {
        QueueCallback callback = new QueueCallback(1);
        Object response = new Object();

        SmartShuffleNative.commit(callback, response, 7);

        assertEquals(List.of(7), callback.committedAt);
        assertSame(response, callback.responses.get(0));
    }

    @Test
    public void callbackRunNormallyAfterTheCommitKeepsTheNativeIndex() {
        QueueCallback callback = new QueueCallback(3);
        SmartShuffleNative.commit(callback, new Object(), 9);

        assertEquals(3, SmartShuffleNative.insertionIndex(callback, 3));
        callback.smartSuccess(new Object());

        assertEquals(List.of(9, 3), callback.committedAt);
    }

    @Test
    public void anotherNativeCallbackDuringTheCommitKeepsItsOwnIndex() {
        QueueCallback other = new QueueCallback(4);
        SmartShuffleNative.Callback armed = response -> other.smartSuccess(response);

        SmartShuffleNative.commit(armed, new Object(), 8);

        assertEquals("A callback that commit did not arm is never moved", List.of(4), other.committedAt);
    }

    @Test
    public void armingIsClearedWhenTheNativeSuccessThrows() {
        QueueCallback callback = new QueueCallback(2);
        SmartShuffleNative.Callback failing = response -> {
            throw new IllegalStateException("native success failed");
        };

        assertThrows(IllegalStateException.class, () -> SmartShuffleNative.commit(failing, new Object(), 6));

        assertEquals(2, SmartShuffleNative.insertionIndex(failing, 2));
        assertEquals(5, SmartShuffleNative.insertionIndex(callback, 5));
    }
}
