/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.youtube.patches;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;

import app.morphe.extension.youtube.patches.LocalQueuePatch.Item;

public class QueuedStartCheckTest {
    private static final String QUEUED = "AbCd-_01234";
    private static final String OTHER = "Zyxwv987654";

    private final AtomicInteger notStartedCount = new AtomicInteger();
    private final QueuedStartCheck check = new QueuedStartCheck(QUEUED, notStartedCount::incrementAndGet);

    @Test
    public void videoTheStartedPlayerLoadedStaysOutOfTheQueue() {
        assertTrue(check.onPlayerResponse(QUEUED));

        assertFalse(check.finish());
        assertEquals(0, notStartedCount.get());
    }

    @Test
    public void videoThePlayerNeverLoadedIsHandedBackOnce() {
        assertTrue(check.finish());
        assertFalse(check.finish());

        assertEquals(1, notStartedCount.get());
    }

    @Test
    public void responseOfAnotherVideoIsNotTheProof() {
        assertFalse(check.onPlayerResponse(OTHER));

        assertTrue(check.finish());
        assertEquals(1, notStartedCount.get());
    }

    @Test
    public void responseIsCountedOnlyTheFirstTime() {
        assertTrue(check.onPlayerResponse(QUEUED));
        assertFalse(check.onPlayerResponse(QUEUED));
    }

    @Test
    public void handedBackVideoGoesToTheStartOfTheQueue() {
        List<Item> queue = new ArrayList<>(List.of(new Item(OTHER, null, null)));
        Item item = new Item(QUEUED, "title", null);

        assertTrue(LocalQueuePatch.putBackAtHead(queue, item));

        assertEquals(2, queue.size());
        assertSame(item, queue.get(0));
    }

    @Test
    public void handedBackVideoIsNotQueuedTwice() {
        Item queued = new Item(QUEUED, null, null);
        List<Item> queue = new ArrayList<>(List.of(new Item(OTHER, null, null), queued));

        assertFalse(LocalQueuePatch.putBackAtHead(queue, new Item(QUEUED, "title", null)));

        assertEquals(2, queue.size());
        assertSame(queued, queue.get(1));
    }
}
