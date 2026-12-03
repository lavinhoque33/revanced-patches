/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-03.
 */
package app.morphe.extension.music.patches.androidauto;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import java.io.IOException;

import static org.junit.Assert.*;

/** The songs of a playlist as its watch-next queue lists them. */
public class AndroidAutoQueuePlaylistTest {
    private static String song(String videoId, String title, int index) {
        return """
                {"playlistPanelVideoRenderer":{
                  "title":{"runs":[{"text":"%2$s"}]},
                  "shortBylineText":{"runs":[{"text":"Artist"}]},
                  "thumbnail":{"thumbnails":[{"url":"https://small/%1$s"},{"url":"https://large/%1$s"}]},
                  "navigationEndpoint":{"watchEndpoint":{"videoId":"%1$s","playlistId":"PLmine","index":%3$d}},
                  "videoId":"%1$s"}}""".formatted(videoId, title, index);
    }

    private static JSONObject firstPage(String panelFields, String... items) throws JSONException {
        return new JSONObject("""
                {"contents":{"singleColumnMusicWatchNextResultsRenderer":{"tabbedRenderer":{
                  "watchNextTabbedResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"musicQueueRenderer":{
                  "content":{"playlistPanelRenderer":{"playlistId":"PLmine",%s"contents":[%s]}}}}}}]}}}}}"""
                .formatted(panelFields, String.join(",", items)));
    }

    private static JSONObject continuationPage(String panelFields, String... items) throws JSONException {
        return new JSONObject("""
                {"continuationContents":{"playlistPanelContinuation":{%s"contents":[%s]}}}"""
                .formatted(panelFields, String.join(",", items)));
    }

    @Test public void theQueueOfAPublicPlaylistListsItsPlayableSongs() throws Exception {
        JSONObject response;
        try (var input = getClass().getResourceAsStream("/androidauto/queue-public-playlist-9.45.51.json")) {
            response = new JSONObject(new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        }

        var page = AndroidAutoQueuePlaylist.read(response, 0);

        assertEquals("PLUi3Pl8_ZtqM", page.playlistId());
        assertEquals(7, page.tracks().size());
        assertEquals("_-ywSPWu3K8", page.tracks().get(0).videoId());
        assertEquals("You Suffer", page.tracks().get(0).title());
        assertEquals("Napalm Death", page.tracks().get(0).artist());
        assertTrue(page.tracks().get(0).artwork().startsWith("https://"));
        assertEquals("Ngn2nnqtkj0", page.tracks().get(3).videoId());
        assertEquals("X39g1IC5las", page.tracks().get(4).videoId());
        assertEquals("", page.continuation());
    }

    @Test public void aSongTheQueueLeavesOutKeepsItsPlace() throws Exception {
        var page = AndroidAutoQueuePlaylist.read(firstPage("", song("idA", "First", 0), song("idC", "Third", 2)), 0);

        assertEquals(3, page.tracks().size());
        assertEquals("", page.tracks().get(1).videoId());
        assertEquals("idC", page.tracks().get(2).videoId());
    }

    @Test public void aContinuationPageNumbersItsSongsAfterThoseAlreadyRead() throws Exception {
        String more = "\"continuations\":[{\"nextContinuationData\":{\"continuation\":\"third\"}}],";

        var page = AndroidAutoQueuePlaylist.read(
                continuationPage(more, song("idD", "Fourth", 3), song("idE", "Fifth", 4)), 3);

        assertEquals(2, page.tracks().size());
        assertEquals("idD", page.tracks().get(0).videoId());
        assertEquals("third", page.continuation());
        assertEquals("", page.playlistId());
    }

    @Test public void theNextPageOfAPlaylistIsItsOwnTokenNeverTheRadiosOne() throws Exception {
        String radio = "\"continuations\":[{\"nextRadioContinuationData\":{\"continuation\":\"radio\"}}],";

        var page = AndroidAutoQueuePlaylist.read(firstPage(radio, song("idA", "First", 0)), 0);

        assertEquals("", page.continuation());
    }

    @Test public void aSongAndVideoPairListsItsPrimarySong() throws Exception {
        String pair = """
                {"playlistPanelVideoWrapperRenderer":{"primaryRenderer":%s,
                  "counterpart":[{"counterpartRenderer":%s}]}}"""
                .formatted(song("song", "Song side", 0), song("video", "Video side", 0));

        var page = AndroidAutoQueuePlaylist.read(firstPage("", pair), 0);

        assertEquals(1, page.tracks().size());
        assertEquals("song", page.tracks().get(0).videoId());
    }

    @Test public void theAutomixPreviewIsNotASong() throws Exception {
        String automix = "{\"automixPreviewVideoRenderer\":{}}";

        var page = AndroidAutoQueuePlaylist.read(firstPage("", song("idA", "First", 0), automix), 0);

        assertEquals(1, page.tracks().size());
    }

    @Test public void aResponseWithoutAQueueIsRejectedWithItsKeys() throws Exception {
        JSONObject related = new JSONObject("{\"continuationContents\":{\"sectionListContinuation\":{\"contents\":[]}}}");

        IOException failure = assertThrows(IOException.class, () -> AndroidAutoQueuePlaylist.read(related, 0));

        assertTrue(failure.getMessage().contains("sectionListContinuation"));
    }

    @Test public void theFirstRequestNamesOnlyThePlaylistAndALaterOneOnlyItsToken() throws Exception {
        JSONObject first = AndroidAutoQueuePlaylist.request("PLmine", "");
        JSONObject later = AndroidAutoQueuePlaylist.request("PLmine", "token");

        assertEquals("{\"playlistId\":\"PLmine\"}", first.toString());
        assertEquals("{\"continuation\":\"token\"}", later.toString());
    }
}
