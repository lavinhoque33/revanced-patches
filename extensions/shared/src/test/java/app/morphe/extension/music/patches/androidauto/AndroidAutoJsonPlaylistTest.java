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

/** The JSON browse layout of a playlist page, with the row shapes of a playlist you created. */
public class AndroidAutoJsonPlaylistTest {
    private static final String ADD_SONG = """
            {"musicTwoColumnItemRenderer":{"title":{"runs":[{"text":"Add a song"}]},
              "navigationEndpoint":{"searchEndpoint":{}}}}""";

    private static String song(String videoId, String title, String artist, int index) {
        return """
                {"musicTwoColumnItemRenderer":{
                  "thumbnail":{"musicThumbnailRenderer":{"thumbnail":{"thumbnails":[
                    {"url":"https://small/%1$s","width":60},{"url":"https://large/%1$s","width":226}]}}},
                  "title":{"runs":[{"text":"%2$s"}]},
                  "subtitle":{"runs":[{"text":"%3$s"},{"text":" \\u2022 "},{"text":"An album"}]},
                  "playlistItemData":{"videoId":"%1$s","playlistSetVideoId":"set%4$d"},
                  "navigationEndpoint":{"watchEndpoint":{"videoId":"%1$s","playlistId":"PLmine","index":%4$d}}}}"""
                .formatted(videoId, title, artist, index);
    }

    private static JSONObject singleColumn(String shelfBody) throws JSONException {
        return new JSONObject("""
                {"header":{"musicEditablePlaylistDetailHeaderRenderer":{"title":{"runs":[{"text":"Mine"}]}}},
                 "contents":{"singleColumnBrowseResultsRenderer":{"tabs":[{"tabRenderer":{"content":{
                   "sectionListRenderer":{"contents":[%s]}}}}]}}}""".formatted(shelfBody));
    }

    private static String playlistShelf(String rows, String continuations) {
        return """
                {"musicPlaylistShelfRenderer":{"playlistId":"PLmine","contents":[%s]%s}}"""
                .formatted(rows, continuations);
    }

    @Test public void songsKeepTheirOrderAndTheAddSongRowIsNotOne() throws Exception {
        String rows = String.join(",", ADD_SONG, song("idA", "First", "Artist A", 0), song("idB", "Second", "B", 1));

        var page = AndroidAutoJsonPlaylist.read(singleColumn(playlistShelf(rows, "")));

        assertEquals("PLmine", page.playlistId());
        assertEquals(2, page.tracks().size());
        assertEquals("idA", page.tracks().get(0).videoId());
        assertEquals("First", page.tracks().get(0).title());
        assertEquals("Artist A \u2022 An album", page.tracks().get(0).artist());
        assertEquals("https://large/idA", page.tracks().get(0).artwork());
        assertEquals("idB", page.tracks().get(1).videoId());
        assertEquals("", page.continuation());
    }

    @Test public void anUnavailableSongKeepsItsPosition() throws Exception {
        String unavailable = """
                {"musicTwoColumnItemRenderer":{"title":{"runs":[{"text":"Deleted video"}]},
                  "playlistItemData":{"playlistSetVideoId":"setX"}}}""";
        String rows = String.join(",", song("idA", "First", "A", 0), unavailable, song("idC", "Third", "C", 2));

        var page = AndroidAutoJsonPlaylist.read(singleColumn(playlistShelf(rows, "")));

        assertEquals(3, page.tracks().size());
        assertEquals("", page.tracks().get(1).videoId());
        assertEquals("Deleted video", page.tracks().get(1).title());
        assertEquals("idC", page.tracks().get(2).videoId());
    }

    @Test public void theShelfTokenIsTheNextPage() throws Exception {
        String continuations = ",\"continuations\":[{\"nextContinuationData\":{\"continuation\":\"next-page\"}}]";

        var page = AndroidAutoJsonPlaylist.read(singleColumn(
                playlistShelf(song("idA", "First", "A", 0), continuations)));

        assertEquals("next-page", page.continuation());
    }

    @Test public void listItemRowsReadTheirColumns() throws Exception {
        String row = """
                {"musicResponsiveListItemRenderer":{
                  "flexColumns":[
                    {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Column title"}]}}},
                    {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Column artist"}]}}}],
                  "playlistItemData":{"videoId":"idA"},
                  "navigationEndpoint":{"watchEndpoint":{"videoId":"idA","playlistId":"PLmine"}}}}""";

        var page = AndroidAutoJsonPlaylist.read(singleColumn(playlistShelf(row, "")));

        assertEquals("Column title", page.tracks().get(0).title());
        assertEquals("Column artist", page.tracks().get(0).artist());
        assertEquals("idA", page.tracks().get(0).videoId());
    }

    @Test public void aContinuationResponseListsTheNextSongs() throws Exception {
        JSONObject response = new JSONObject("""
                {"continuationContents":{"musicPlaylistShelfContinuation":{"contents":[%s],
                  "continuations":[{"nextContinuationData":{"continuation":"third-page"}}]}}}"""
                .formatted(song("idD", "Fourth", "D", 3)));

        var page = AndroidAutoJsonPlaylist.read(response);

        assertEquals("idD", page.tracks().get(0).videoId());
        assertEquals("third-page", page.continuation());
    }

    @Test public void appendedItemsEndWithTheContinuationItem() throws Exception {
        JSONObject response = new JSONObject("""
                {"onResponseReceivedActions":[{"appendContinuationItemsAction":{"continuationItems":[%s,
                  {"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":
                    {"token":"appended-token"}}}}]}}]}""".formatted(song("idE", "Fifth", "E", 4)));

        var page = AndroidAutoJsonPlaylist.read(response);

        assertEquals(1, page.tracks().size());
        assertEquals("appended-token", page.continuation());
    }

    @Test public void suggestionsAndCarouselsAreNeverTheSongs() throws Exception {
        String suggestions = """
                {"musicShelfRenderer":{"title":{"runs":[{"text":"Suggestions"}]},"contents":[%s]}}"""
                .formatted(song("idS", "Suggested", "S", 0));
        String related = """
                {"musicCarouselShelfRenderer":{"contents":[%s]}}""".formatted(song("idR", "Related", "R", 0));
        String ownRows = song("idA", "First", "A", 0);

        var page = AndroidAutoJsonPlaylist.read(singleColumn(
                String.join(",", suggestions, related, playlistShelf(ownRows, ""))));

        assertEquals(1, page.tracks().size());
        assertEquals("idA", page.tracks().get(0).videoId());
    }

    @Test public void aPageWithoutAPlaylistShelfIsRejected() throws Exception {
        String suggestions = """
                {"musicShelfRenderer":{"contents":[%s]}}""".formatted(song("idS", "Suggested", "S", 0));

        IOException failure = assertThrows(IOException.class,
                () -> AndroidAutoJsonPlaylist.read(singleColumn(suggestions)));

        assertTrue(failure.getMessage().contains("musicShelfRenderer"));
    }

    @Test public void anEmptyPlaylistIsAnEmptyPage() throws Exception {
        var page = AndroidAutoJsonPlaylist.read(singleColumn(playlistShelf(ADD_SONG, "")));

        assertTrue(page.tracks().isEmpty());
        assertEquals("", page.continuation());
    }
}
