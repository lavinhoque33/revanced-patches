/*
 * Copyright (C) 2026 lavinhoque33.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.extension.youtube.patches.ghostplay;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class GhostHistoryStoreLimitTest {
    private static List<GhostHistoryStore.Entry> history(int size) {
        List<GhostHistoryStore.Entry> entries = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            entries.add(new GhostHistoryStore.Entry("video" + i, "Title", "Channel", 0L, 0L, i));
        }
        return entries;
    }

    private static int trimmedSize(int size, String limitChoice) {
        List<GhostHistoryStore.Entry> entries = history(size);
        GhostHistoryStore.trimToLimit(entries, Integer.parseInt(limitChoice));
        return entries.size();
    }

    @Test
    public void unlimitedNeverTrimsHistory() {
        assertEquals(10_000, trimmedSize(10_000, "0"));
    }

    @Test
    public void listedLimitsKeepTheNewestEntries() {
        assertEquals(100, trimmedSize(3_000, "100"));
        assertEquals(500, trimmedSize(3_000, "500"));
        assertEquals(2_000, trimmedSize(3_000, "2000"));

        List<GhostHistoryStore.Entry> entries = history(300);
        GhostHistoryStore.trimToLimit(entries, 100);
        assertEquals("video99", entries.get(entries.size() - 1).videoId());
    }

    @Test
    public void aLimitTheListDoesNotOfferFallsBackToFiveHundred() {
        assertEquals(500, trimmedSize(3_000, "725"));
    }
}
