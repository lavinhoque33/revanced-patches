/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-11-28.
 * Written by lavinhoque33, 2026-11-11.
 */
package app.morphe.extension.music.patches.downloads;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.Iterator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

import app.morphe.extension.shared.innertube.PlayerResponseOuterClass.Format;

public class DownloadCandidatesTest {
    private static final BooleanSupplier RUNNING = () -> false;

    private static Format format(int itag) {
        return Format.newBuilder().setItag(itag).setUrl("https://source/" + itag).build();
    }

    private static final class Sources implements Iterator<List<Format>> {
        private final List<List<Format>> replies;
        private int fetched;

        @SafeVarargs
        Sources(List<Format>... replies) {
            this.replies = List.of(replies);
        }

        @Override public boolean hasNext() {
            return fetched < replies.size();
        }

        @Override public List<Format> next() {
            return replies.get(fetched++);
        }
    }

    @Test public void everyPresetStopsAtItsOptimumWithoutRequestingAnotherClient() {
        int[] optimal = {141, 251, 140, 139};
        for (DownloadQuality quality : DownloadQuality.values()) {
            Format chosen = format(optimal[quality.ordinal()]);
            Sources sources = new Sources(List.of(chosen), List.of(format(249)));
            DownloadCandidates<Format> candidates = new DownloadCandidates<>(
                    sources, Function.identity(), quality, RUNNING);
            assertSame(chosen, candidates.next());
            assertEquals(1, sources.fetched);
        }
    }

    @Test public void highestSearchesPastTheFirstPublicStreamAndPremiumOpusForTheBestOfferedClass() {
        Format premium = format(141);
        Sources sources = new Sources(List.of(format(251)), List.of(format(774)), List.of(premium), List.of());
        DownloadCandidates<Format> candidates = new DownloadCandidates<>(
                sources, Function.identity(), DownloadQuality.HIGHEST, RUNNING);
        assertSame(premium, candidates.next());
        assertEquals(3, sources.fetched);
    }

    @Test public void highestPublicFallbackIsReturnedOnlyAfterTheRemainingClientsWereChecked() {
        Format publicAudio = format(251);
        Sources sources = new Sources(List.of(publicAudio), List.of(format(140)), List.of());
        DownloadCandidates<Format> candidates = new DownloadCandidates<>(
                sources, Function.identity(), DownloadQuality.HIGHEST, RUNNING);
        assertSame(publicAudio, candidates.next());
        assertEquals(3, sources.fetched);
    }

    @Test public void rejectedUrlRetainsTheSameReplyAndRanksOtherClientsBeforeTakingALowerFallback() {
        Format high = format(251);
        Format normal = format(140);
        Format low = format(139);
        Sources sources = new Sources(List.of(high, low), List.of(normal));
        DownloadCandidates<Format> candidates = new DownloadCandidates<>(
                sources, Function.identity(), DownloadQuality.HIGH, RUNNING);
        assertSame(high, candidates.next());
        assertEquals(1, sources.fetched);
        // The caller rejected high's URL: the next choice still considers both the next client and this reply.
        assertSame(normal, candidates.next());
        assertEquals(2, sources.fetched);
        assertSame(low, candidates.next());
        assertNull(candidates.next());
    }

    @Test public void oneReplyCanSupplyItsOwnFallbackWithoutRepeatingARequest() {
        Format high = format(251);
        Format normal = format(140);
        Sources sources = new Sources(List.of(high, normal));
        DownloadCandidates<Format> candidates = new DownloadCandidates<>(
                sources, Function.identity(), DownloadQuality.HIGH, RUNNING);
        assertSame(high, candidates.next());
        assertSame(normal, candidates.next());
        assertNull(candidates.next());
        assertEquals(1, sources.fetched);
    }

    @Test public void equalQualityKeepsClientArrivalOrderRatherThanItsReportedVbrBitrate() {
        Format first = format(251).toBuilder().setBitrate(101000).build();
        Format later = format(251).toBuilder().setBitrate(170000).build();
        Sources sources = new Sources(List.of(first), List.of(later));
        DownloadCandidates<Format> candidates = new DownloadCandidates<>(
                sources, Function.identity(), DownloadQuality.HIGHEST, RUNNING);
        assertSame(first, candidates.next());
        assertSame(later, candidates.next());
        assertEquals(2, sources.fetched);
    }

    @Test public void aSearchThatWasStoppedBeforeItStartedRequestsNoClient() {
        Sources sources = new Sources(List.of(format(251)), List.of(format(140)));
        DownloadCandidates<Format> candidates = new DownloadCandidates<>(
                sources, Function.identity(), DownloadQuality.HIGH, () -> true);
        assertNull(candidates.next());
        assertEquals(0, sources.fetched);
    }

    @Test public void aStopBetweenTwoClientsEndsTheSearchWithoutAskingTheNextOne() {
        Sources[] holder = new Sources[1];
        holder[0] = new Sources(List.of(format(251)), List.of(format(774)), List.of(format(141)));
        // The run is removed while the first client's request is in flight.
        BooleanSupplier stoppedAfterFirstFetch = () -> holder[0].fetched >= 1;
        DownloadCandidates<Format> candidates = new DownloadCandidates<>(
                holder[0], Function.identity(), DownloadQuality.HIGHEST, stoppedAfterFirstFetch);
        assertNull(candidates.next());
        assertEquals(1, holder[0].fetched);
    }

    @Test public void aStoppedSearchStaysStoppedEvenWhenAFormatIsAlreadyRetained() {
        Format high = format(251);
        Format low = format(139);
        Sources sources = new Sources(List.of(high, low));
        boolean[] stop = {false};
        DownloadCandidates<Format> candidates = new DownloadCandidates<>(
                sources, Function.identity(), DownloadQuality.HIGH, () -> stop[0]);
        assertSame(high, candidates.next());
        stop[0] = true;
        assertNull(candidates.next());
        assertEquals(1, sources.fetched);
    }
}
