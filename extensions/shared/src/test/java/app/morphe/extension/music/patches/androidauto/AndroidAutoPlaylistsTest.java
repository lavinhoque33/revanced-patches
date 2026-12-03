/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-03: Playlists and Downloaded playlists are composed apart.
 * Modified by lavinhoque33, 2026-11-14
 * Written by lavinhoque33, 2026-11-13.
 */
package app.morphe.extension.music.patches.androidauto;

import org.junit.Test;

import java.util.List;

import app.morphe.extension.music.patches.downloads.DownloadMethod;

import static app.morphe.extension.music.patches.androidauto.AndroidAutoPlaylists.*;
import static org.junit.Assert.*;

public class AndroidAutoPlaylistsTest {
    private static final String ACCOUNT = "a".repeat(64);
    private static final Labels LABELS = new Labels("Album",
            "Partially downloaded · %1$d of %2$d tracks available offline",
            count -> count == 1 ? "1 song" : count + " songs");

    private static Source source(String id, String canonical, int total, int ready, boolean album) {
        return new Source(id, canonical, "Download " + id, total, ready, album, "cover");
    }

    private static List<String> ids(List<DownloadedCard> cards) {
        return cards.stream().map(card -> card.source().id()).toList();
    }

    @Test public void downloadMethodPicksWhatTheFolderLists() {
        assertEquals(Listing.STREAM_COPIES, listing(true, true, DownloadMethod.STREAM, true));
        assertEquals(Listing.DEVICE_FILES, listing(true, true, DownloadMethod.DEVICE_FILES, true));
        assertEquals(Listing.DEVICE_FILES, listing(true, true, DownloadMethod.DEVICE_FILES, false));
        assertEquals(Listing.NONE, listing(true, true, DownloadMethod.DELEGATED, true));
    }

    @Test public void folderStaysHiddenWithoutTheSettingTheSupportOrTheReplay() {
        assertEquals(Listing.NONE, listing(true, false, DownloadMethod.STREAM, true));
        assertEquals(Listing.NONE, listing(true, false, DownloadMethod.DEVICE_FILES, true));
        assertEquals(Listing.NONE, listing(false, true, DownloadMethod.STREAM, true));
        assertEquals(Listing.NONE, listing(false, true, DownloadMethod.DEVICE_FILES, true));
        assertEquals(Listing.NONE, listing(true, true, DownloadMethod.STREAM, false));
    }

    @Test public void folderShowsWhenTheListedDownloadsHaveAnEntry() {
        assertTrue(showsDownloadedFolder(Listing.STREAM_COPIES, 1));
        assertTrue(showsDownloadedFolder(Listing.DEVICE_FILES, 3));
        assertFalse(showsDownloadedFolder(Listing.STREAM_COPIES, 0));
        assertFalse(showsDownloadedFolder(Listing.DEVICE_FILES, 0));
        assertFalse(showsDownloadedFolder(Listing.NONE, 5));
    }

    @Test public void downloadedListsKeepTheRecordedOrderAndNoPlaylistComesLast() {
        List<DownloadedCard> cards = downloadedCards(ACCOUNT, List.of(
                source("PLthree", "PLthree", 4, 4, false), source("OLAK5uy_album", "OLAK5uy_album", 8, 8, true),
                source("songs", "songs", 2, 2, false), source("PLone", "PLone", 10, 10, false)), LABELS);

        assertEquals(List.of("PLthree", "OLAK5uy_album", "PLone", "songs"), ids(cards));
        assertTrue(cards.get(3).noPlaylist());
        assertFalse(cards.get(0).noPlaylist());
    }

    @Test public void noPlaylistIsNotListedWithoutLooseCopies() {
        List<DownloadedCard> cards = downloadedCards(ACCOUNT, List.of(
                source("PLone", "PLone", 3, 3, false), source("songs", "songs", 5, 0, false)), LABELS);

        assertEquals(List.of("PLone"), ids(cards));
        assertTrue(downloadedCards(ACCOUNT, List.of(), LABELS).isEmpty());
    }

    @Test public void listsWithoutAReadyCopyAreNotListed() {
        List<DownloadedCard> cards = downloadedCards(ACCOUNT, List.of(
                source("PLpending", "PLpending", 8, 0, false), source("PLready", "PLready", 3, 1, false)), LABELS);

        assertEquals(List.of("PLready"), ids(cards));
    }

    @Test public void albumStoredAsItsPageAndAsItsPlaylistIsOneRowInThePlaceOfTheFirst() {
        List<DownloadedCard> cards = downloadedCards(ACCOUNT, List.of(
                source("MPREb_page", "OLAK5uy_album", 6, 5, true), source("PLone", "PLone", 2, 2, false),
                source("OLAK5uy_album", "OLAK5uy_album", 6, 6, true)), LABELS);

        assertEquals(List.of("OLAK5uy_album", "PLone"), ids(cards));
    }

    @Test public void subtitlesCountSongsAndNameAlbumsAndPartialCopies() {
        List<DownloadedCard> cards = downloadedCards(ACCOUNT, List.of(
                source("PLone", "PLone", 1, 1, false), source("PLmany", "PLmany", 12, 12, false),
                source("OLAK5uy_album", "OLAK5uy_album", 9, 9, true), source("PLpartial", "PLpartial", 7, 2, false),
                source("OLAK5uy_cut", "OLAK5uy_cut", 5, 4, true), source("songs", "songs", 3, 3, false)), LABELS);

        assertEquals(List.of("1 song", "12 songs", "Album · 9 songs",
                "Partially downloaded · 2 of 7 tracks available offline",
                "Album · Partially downloaded · 4 of 5 tracks available offline", "3 songs"),
                cards.stream().map(DownloadedCard::subtitle).toList());
    }

    @Test public void downloadedRowsOpenTheSongListOfTheirLocalSource() {
        List<DownloadedCard> cards = downloadedCards(ACCOUNT, List.of(
                source("MPREb_page", "OLAK5uy_album", 4, 4, true), source("songs", "songs", 2, 2, false)), LABELS);

        for (DownloadedCard card : cards) {
            assertEquals(card.source().id(), AndroidAutoPlaylistChildren.parseList(card.mediaId(), ACCOUNT));
            assertNull(AndroidAutoPlaylistChildren.parseList(card.mediaId(), "b".repeat(64)));
        }
    }

    @Test public void playlistsListOnlyTheAccountsOwnPlaylistsInTheirOrder() {
        var catalog = List.of(new AndroidAutoPlaylistCatalog.Entry("PLtwo", "Two", "Owner", "https://art/2"),
                new AndroidAutoPlaylistCatalog.Entry("PLone", "One", "Owner", ""));

        List<PlaylistCard> cards = playlistCards(ACCOUNT, catalog);

        assertEquals(List.of("PLtwo", "PLone"), cards.stream().map(card -> card.entry().id()).toList());
        for (PlaylistCard card : cards) {
            assertEquals(card.entry().id(), AndroidAutoPlaylistChildren.parseList(card.mediaId(), ACCOUNT));
        }
        assertTrue(playlistCards(ACCOUNT, List.of()).isEmpty());
    }

    @Test public void offlineLibraryHoldsPlaylistsThenTheDownloadedFolderWhenItHasEntries() {
        assertEquals(List.of(Folder.PLAYLISTS, Folder.DOWNLOADED_PLAYLISTS), offlineLibrary(true));
        assertEquals(List.of(Folder.PLAYLISTS), offlineLibrary(false));
    }

    @Test public void offlineRootOpensTheLibraryForCachedPlaylistsOrDownloads() {
        assertTrue(offlineRootShowsLibrary(false, true));
        assertTrue(offlineRootShowsLibrary(true, false));
        assertTrue(offlineRootShowsLibrary(true, true));
        assertFalse(offlineRootShowsLibrary(false, false));
    }

    @Test public void playAllIdsRoundTripPerAccountAndLoseTheBrowsePrefix() {
        String card = mediaId(ACCOUNT, "VLPLone");
        assertEquals("PLone", parseId(card, ACCOUNT));
        assertNull(parseId(card, "b".repeat(64)));
        assertNull(parseId(card + "/extra", ACCOUNT));
        assertEquals(card, mediaId(ACCOUNT, "PLone"));
    }

    @Test public void tapRoutesFollowConnectivityAtTapTime() {
        assertEquals(AndroidAutoPlaylistChildren.Route.ONLINE_PLAYLIST,
                AndroidAutoPlaylistChildren.route(true, true, "", -1));
        assertEquals(AndroidAutoPlaylistChildren.Route.LOCAL_QUEUE,
                AndroidAutoPlaylistChildren.route(false, true, "", 0));
        assertEquals(AndroidAutoPlaylistChildren.Route.UNAVAILABLE,
                AndroidAutoPlaylistChildren.route(false, true, "", -1));
        assertEquals(2, AndroidAutoPlaylistChildren.readyIndex(List.of("one", "two", "three"),
                List.of("one", "two", "three"), "three", 2));
    }
}
