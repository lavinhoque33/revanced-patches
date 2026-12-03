/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-03: the Downloaded playlists folder replaces the merge into Playlists.
 * Modified by lavinhoque33, 2026-11-14
 * Written by lavinhoque33, 2026-11-13.
 */
package app.morphe.extension.music.patches.androidauto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

import app.morphe.extension.music.patches.downloads.DownloadMethod;
import app.morphe.extension.music.patches.downloads.OfflineStreamBrowse;

/**
 * Android-free composition of the Library's two folders: Playlists lists the account's online playlists only, and
 * Downloaded playlists lists what the global download method keeps on the phone, whatever the network is.
 */
final class AndroidAutoPlaylists {
    static final String PREFIX = "morphe-aa-playlist://play/";

    /** What the Downloaded playlists folder lists. The download method picks it, like the phone's Downloads chip. */
    enum Listing { STREAM_COPIES, DEVICE_FILES, NONE }

    /** A folder of the Library the fork serves by itself. */
    enum Folder { PLAYLISTS, DOWNLOADED_PLAYLISTS }

    record Source(String id, String canonicalId, String title, int total, int ready, boolean album,
                  String coverVideoId) {}
    record Labels(String album, String partial, IntFunction<String> songCount) {}

    /** A row of Playlists: the account's playlist, which opens its song list. */
    record PlaylistCard(String mediaId, AndroidAutoPlaylistCatalog.Entry entry) {}

    /** A row of Downloaded playlists; {@code noPlaylist} is the list of the songs no downloaded list holds. */
    record DownloadedCard(String mediaId, Source source, boolean noPlaylist, String subtitle) {}

    private AndroidAutoPlaylists() {}

    static String canonical(String id) {
        return id.startsWith("VL") ? id.substring(2) : id;
    }

    /**
     * The downloads the folder lists. Stream mode lists the stream copies, device files mode the device-file
     * playlists, and the external downloader leaves the downloads to the app.
     */
    static Listing listing(boolean supported, boolean enabled, DownloadMethod method, boolean copiesPlayOffline) {
        if (!supported || !enabled) return Listing.NONE;

        return switch (method) {
            case STREAM -> copiesPlayOffline ? Listing.STREAM_COPIES : Listing.NONE;
            case DEVICE_FILES -> Listing.DEVICE_FILES;
            case DELEGATED -> Listing.NONE;
        };
    }

    /** The folder appears whenever the listed downloads have an entry, online or offline. */
    static boolean showsDownloadedFolder(Listing listing, int entries) {
        return listing != Listing.NONE && entries > 0;
    }

    /** The Library the fork serves without a network: Playlists, then Downloaded playlists when it has entries. */
    static List<Folder> offlineLibrary(boolean downloadedFolder) {
        return downloadedFolder ? List.of(Folder.PLAYLISTS, Folder.DOWNLOADED_PLAYLISTS) : List.of(Folder.PLAYLISTS);
    }

    /** Offline root: the Library opens while it has something to show, the cached playlists or the downloads. */
    static boolean offlineRootShowsLibrary(boolean cachedPlaylists, boolean downloadedFolder) {
        return cachedPlaylists || downloadedFolder;
    }

    static List<PlaylistCard> playlistCards(String account, List<AndroidAutoPlaylistCatalog.Entry> catalog) {
        List<PlaylistCard> cards = new ArrayList<>(catalog.size());
        for (AndroidAutoPlaylistCatalog.Entry entry : catalog) {
            cards.add(new PlaylistCard(AndroidAutoPlaylistChildren.listId(account, entry.id()), entry));
        }
        return cards;
    }

    /**
     * The downloaded lists in the recorded order, then No Playlist last and only when it holds songs. A list without
     * a song on the phone is left out, and an album stored twice, as its page and as its playlist, is one row.
     */
    static List<DownloadedCard> downloadedCards(String account, List<Source> sources, Labels labels) {
        Map<String, Source> lists = new LinkedHashMap<>();
        Source loose = null;
        for (Source source : sources) {
            if (source.ready() <= 0) continue;

            if (OfflineStreamBrowse.SONGS.equals(source.id())) {
                loose = source;
                continue;
            }
            Source previous = lists.get(canonical(source.canonicalId()));
            if (previous == null || source.ready() > previous.ready()) {
                lists.put(canonical(source.canonicalId()), source);
            }
        }

        List<DownloadedCard> cards = new ArrayList<>(lists.size() + 1);
        for (Source source : lists.values()) cards.add(downloadedCard(account, source, false, labels));
        if (loose != null) cards.add(downloadedCard(account, loose, true, labels));
        return cards;
    }

    private static DownloadedCard downloadedCard(String account, Source source, boolean noPlaylist, Labels labels) {
        return new DownloadedCard(AndroidAutoPlaylistChildren.listId(account, source.id()), source, noPlaylist,
                subtitle(source, labels));
    }

    static String subtitle(Source source, Labels labels) {
        String songs = source.ready() < source.total()
                ? String.format(labels.partial(), source.ready(), source.total())
                : labels.songCount().apply(source.ready());
        return source.album() ? labels.album() + " · " + songs : songs;
    }

    static String mediaId(String account, String id) {
        if (!account.matches("[a-f0-9]{64}") || !id.matches("[A-Za-z0-9_-]{1,128}")) {
            throw new IllegalArgumentException("Invalid AA playlist identity");
        }
        return PREFIX + account + "/" + canonical(id);
    }

    /** Account-scoped stable IDs also reject head-unit cards left over from another selected account. */
    static String parseId(String mediaId, String account) {
        String prefix = PREFIX + account + "/";
        if (account.isEmpty() || !mediaId.startsWith(prefix)) return null;

        String id = mediaId.substring(prefix.length());
        return id.matches("[A-Za-z0-9_-]{1,128}") ? id : null;
    }
}
