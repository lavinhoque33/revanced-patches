/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.extension.music.patches.downloads;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import app.morphe.extension.music.patches.downloads.VideoPairingLogic.Decision;
import app.morphe.extension.music.patches.downloads.VideoPairingLogic.Lookup;
import app.morphe.extension.music.patches.downloads.VideoPairingLogic.Pair;
import app.morphe.extension.music.patches.downloads.VideoPairingLogic.Result;
import app.morphe.extension.music.patches.downloads.VideoPairingLogic.Song;
import app.morphe.extension.music.patches.downloads.WatchQueueLogic.NextItem;

public class VideoPairingLogicTest {
    private static final String LEVITATING = "OsfAnsMY21M";
    private static final String TEARS = "RmYCOm4ehKs";
    private static final String BEAT_IT = "kOn-HdEg6AQ";
    private static final String BEAT_IT_VIDEO = "oRdxUFDoQe0";
    private static final String VIDEO_ROW = "CWZGaxgd-Rw";

    private static Song song(String id, long seconds) {
        return new Song(id, seconds, "", "");
    }

    private static NextItem item(int index, String id, String type, String length) {
        return new NextItem(index, "plain", id, type, "", "", length, "", "", "", "");
    }

    private static NextItem withVideo(int index, String id, String videoId, String length) {
        return new NextItem(index, "wrapper", id, "ATV", "", "", "3:00", videoId, "OMV", length, "");
    }

    private static Result paired(List<Song> songs, List<NextItem> queue) {
        return VideoPairingLogic.pair(songs, queue, id -> false);
    }

    private static List<String> asked(List<Song> songs, Result queued, VideoPairingLogic.VideoLookup lookup,
                                      boolean[] stopped, Result[] out) throws Exception {
        List<String> ids = new ArrayList<>();
        out[0] = VideoPairingLogic.complete(queued, songs, song -> {
            ids.add(song.videoId());
            return lookup.find(song);
        }, () -> stopped[0]);
        return ids;
    }

    private static Decision decisionOf(Result result, String songId) {
        for (Decision decision : result.decisions()) if (decision.songId().equals(songId)) return decision;
        throw new AssertionError("no decision for " + songId);
    }

    @Test public void aCounterpartTheQueueNamesIsPairedAndNeverLookedUp() throws Exception {
        List<Song> songs = List.of(song(LEVITATING, 203));
        Result queued = paired(songs, List.of(withVideo(0, LEVITATING, "dddddddddd1", "3:24")));
        Result[] out = new Result[1];

        List<String> asked = asked(songs, queued, s -> { throw new AssertionError("asked"); }, new boolean[1], out);

        assertTrue(asked.isEmpty());
        assertEquals(List.of(new Pair(LEVITATING, "dddddddddd1")), out[0].pairs());
        assertEquals(VideoPairingLogic.BY_COUNTERPART, decisionOf(out[0], LEVITATING).by());
    }

    @Test public void aSongTheQueueNamesNoVideoForGetsItsOfficialVideoFromTheLookup() throws Exception {
        List<Song> songs = List.of(song(LEVITATING, 203), song(VIDEO_ROW, 202), song(BEAT_IT, 258));
        Result queued = paired(songs, List.of(item(0, LEVITATING, "ATV", "3:23"), item(1, VIDEO_ROW, "OMV", "3:22"),
                item(2, BEAT_IT, "ATV", "4:18")));
        assertEquals(1, queued.pairs().size());
        Result[] out = new Result[1];

        List<String> asked = asked(songs, queued, s -> BEAT_IT.equals(s.videoId())
                ? new Lookup(BEAT_IT_VIDEO, 259, "linked") : Lookup.none("the search found no video of the song"),
                new boolean[1], out);

        assertEquals(List.of(LEVITATING, BEAT_IT), asked);
        assertEquals(List.of(new Pair(VIDEO_ROW, VIDEO_ROW), new Pair(BEAT_IT, BEAT_IT_VIDEO)), out[0].pairs());
        Decision found = decisionOf(out[0], BEAT_IT);
        assertEquals("lookup-linked", found.by());
        assertTrue(found.paired());
        assertEquals(BEAT_IT_VIDEO, found.videoId());
        assertEquals(259, found.videoSeconds());
        assertNull(found.reason());
        Decision none = decisionOf(out[0], LEVITATING);
        assertFalse(none.paired());
        assertEquals(LEVITATING, none.videoId());
        assertTrue(none.reason().contains("no official video: the search found no video of the song"));
    }

    @Test public void aLookupThatFailsLeavesThatSongAudioOnlyAndAsksTheNext() throws Exception {
        List<Song> songs = List.of(song(LEVITATING, 203), song(BEAT_IT, 258));
        Result queued = paired(songs, List.of(item(0, LEVITATING, "ATV", "3:23"), item(1, BEAT_IT, "ATV", "4:18")));
        Result[] out = new Result[1];

        asked(songs, queued, s -> {
            if (LEVITATING.equals(s.videoId())) throw new IOException("offline");
            return new Lookup(BEAT_IT_VIDEO, 259, "search");
        }, new boolean[1], out);

        assertEquals(List.of(new Pair(BEAT_IT, BEAT_IT_VIDEO)), out[0].pairs());
        assertTrue(decisionOf(out[0], LEVITATING).reason().contains("lookup failed"));
        assertEquals("lookup-search", decisionOf(out[0], BEAT_IT).by());
    }

    @Test public void aVideoIsNeverClaimedTwiceOrFromAnotherRowOfTheList() throws Exception {
        List<Song> songs = List.of(song(LEVITATING, 203), song(TEARS, 215), song(VIDEO_ROW, 202));
        Result queued = paired(songs, List.of(item(0, LEVITATING, "ATV", "3:23"), item(1, TEARS, "ATV", "3:35"),
                item(2, VIDEO_ROW, "OMV", "3:22")));
        Result[] out = new Result[1];

        asked(songs, queued, s -> LEVITATING.equals(s.videoId()) ? new Lookup(BEAT_IT_VIDEO, 259, "linked")
                : TEARS.equals(s.videoId()) ? new Lookup(BEAT_IT_VIDEO, 259, "linked")
                : new Lookup(VIDEO_ROW, 202, "linked"), new boolean[1], out);

        assertEquals(List.of(new Pair(VIDEO_ROW, VIDEO_ROW), new Pair(LEVITATING, BEAT_IT_VIDEO)), out[0].pairs());
        assertTrue(decisionOf(out[0], TEARS).reason().contains("belongs to another row"));
    }

    @Test public void onlyAudioRowsAreAskedAndNothingAfterTheStop() throws Exception {
        List<Song> songs = List.of(song(LEVITATING, 203), song(TEARS, 215), song(BEAT_IT, 258));
        Result queued = paired(songs, List.of(item(0, LEVITATING, "PODCAST_EPISODE", "3:23"),
                item(1, TEARS, "ATV", "3:35"), item(2, BEAT_IT, "ATV", "4:18")));
        boolean[] stopped = new boolean[1];
        Result[] out = new Result[1];

        List<String> asked = asked(songs, queued, s -> {
            stopped[0] = true;
            return Lookup.none("no");
        }, stopped, out);

        assertEquals(List.of(TEARS), asked);
        assertFalse(decisionOf(out[0], BEAT_IT).reason().contains("no official video"));
    }

    @Test public void aSkippedPairingStaysSkipped() throws Exception {
        List<Song> songs = List.of(song(LEVITATING, 203));
        Result queued = paired(songs, List.of());
        assertNotNull(queued.skipReason());

        Result completed = VideoPairingLogic.complete(queued, songs, s -> {
            throw new AssertionError("asked");
        }, () -> false);

        assertEquals(queued, completed);
    }
}
