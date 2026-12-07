/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-11-26
 * Modified by lavinhoque33, 2026-11-14
 * Modified by lavinhoque33, 2026-11-13
 * Written by lavinhoque33, 2026-11-01.
 * Modified by lavinhoque33, 2026-11-10
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.music.patches.androidauto;

import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.support.v4.media.MediaBrowserCompat;
import android.support.v4.media.MediaDescriptionCompat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

import app.morphe.extension.music.patches.downloads.NativePlaylistStore;
import app.morphe.extension.music.patches.downloads.OfflineStreamBrowse;
import app.morphe.extension.music.settings.MiscellaneousSettings;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.utils.Utils;

import static app.morphe.extension.music.patches.androidauto.AndroidAutoDownloadsData.*;

/** Reads only the fork's published native playlists; it never needs a phone browse client or login headers. */
final class AndroidAutoDownloadsFolder {
    private AndroidAutoDownloadsFolder() {}

    /** The device-file playlists are the fork's own downloads: they need a device files download method. */
    static boolean deviceFilesEnabled() {
        return AndroidAutoPatch.downloadedPlaylistsSupported()
                && NativePlaylistStore.deviceFilesEnabled()
                && MiscellaneousSettings.androidAutoDownloadedPlaylists.getValue();
    }

    /** The stream copies are played by the offline replay, whatever the download methods are now. */
    static boolean streamEnabled() {
        return AndroidAutoPatch.downloadedPlaylistsSupported()
                && MiscellaneousSettings.androidAutoDownloadedPlaylists.getValue() && OfflineStreamBrowse.enabled();
    }

    static boolean enabled() {
        return deviceFilesEnabled();
    }

    /** Whether the Downloaded playlists folder has anything to show. Reads the disk: not for the main thread. */
    static boolean hasEntries() {
        return AndroidAutoPlaylists.showDeviceDownloads(deviceFilesEnabled(), readPlaylists().size());
    }


    static MediaBrowserCompat.MediaItem folder() {
        return item(ROOT_ID, ResourceUtils.getString("morphe_music_android_auto_downloaded_playlists_folder"),
                null, MediaBrowserCompat.MediaItem.FLAG_BROWSABLE, null, null);
    }


    static MediaBrowserCompat.MediaItem library() {
        return item(LIBRARY_ID, ResourceUtils.getString("morphe_music_android_auto_downloaded_playlists_library"),
                null, MediaBrowserCompat.MediaItem.FLAG_BROWSABLE, null, null);
    }

    static List<MediaBrowserCompat.MediaItem> load(String requestedId) {
        List<MediaBrowserCompat.MediaItem> items = new ArrayList<>();
        List<Playlist> playlists = readPlaylists();
        if (LIBRARY_ID.equals(requestedId)) {
            items.add(AndroidAutoPatch.playlistsFolder());
            if (!playlists.isEmpty()) items.add(folder());
            return items;
        }
        if (ROOT_ID.equals(requestedId)) {
            var artwork = new AndroidAutoDownloadsArtwork.Batch();
            for (Playlist playlist : playlists) {
                items.add(item(playlistId(playlist.id()), playlist.title(),
                        playlist.tracks().size() + " " + ResourceUtils.getString(
                                "morphe_music_android_auto_downloaded_playlists_tracks"),
                        MediaBrowserCompat.MediaItem.FLAG_BROWSABLE,
                        AndroidAutoDownloadsArtworkData.coverTrack(playlist), artwork));
            }
            artwork.finish(items.size());
        } else {
            long playlistId = parsePlaylistId(requestedId);
            for (Playlist playlist : playlists) {
                if (playlist.id() != playlistId) continue;
                int count = playlist.tracks().size();
                var artwork = new AndroidAutoDownloadsArtwork.Batch();
                items.add(item(playAllId(playlistId, count), AndroidAutoPlaylistFolder.text("stream_play_all"), "",
                        MediaBrowserCompat.MediaItem.FLAG_PLAYABLE, playlist.tracks().get(0), artwork));
                for (int index = 0; index < count; index++) {
                    Track track = playlist.tracks().get(index);
                    long seconds = track.durationMs() / 1000;
                    String duration = seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
                    String subtitle = track.artist() + " · " + track.album() + " · " + duration;
                    items.add(item(playId(playlistId, index, count), track.title(), subtitle,
                            MediaBrowserCompat.MediaItem.FLAG_PLAYABLE, track, artwork));
                }
                artwork.finish(items.size());
                break;
            }
        }
        return items;
    }


    static List<Playlist> readPlaylists() {
        Utils.verifyOffMainThread();
        if (!deviceFilesEnabled()) return List.of();
        var stored = NativePlaylistStore.ownedPlaylists();
        if (stored.isEmpty()) return List.of();

        StringJoiner audioIds = new StringJoiner(",");
        for (var playlist : stored) {
            for (var track : playlist.tracks()) audioIds.add(Long.toString(track.mediaId()));
        }
        Map<Long, Track> audio = readAudio(audioIds.toString());
        List<Playlist> playlists = new ArrayList<>();
        for (var playlist : stored) {
            List<Track> tracks = new ArrayList<>();
            for (var position : playlist.tracks()) {
                Track track = audio.get(position.mediaId());
                if (track == null) continue;
                tracks.add(new Track(track.mediaId(), position.position(), track.title(), track.artist(),
                        track.album(), track.durationMs(), track.modifiedSeconds(), track.fileSize()));
            }
            playlists.add(playlist(playlist.id(), playlist.sourceId(), playlist.title(),
                    ResourceUtils.getString("morphe_music_not_in_playlist"), tracks));
        }
        return nonemptyPlaylists(playlists);
    }

    private static Map<Long, Track> readAudio(String ids) {
        Map<Long, Track> audio = new HashMap<>();
        String[] projection = {MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATE_MODIFIED, MediaStore.Audio.Media.SIZE};
        try (Cursor cursor = Utils.getContext().getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection, MediaStore.Audio.Media._ID + " IN (" + ids + ")", null, null)) {
            while (cursor != null && cursor.moveToNext()) {
                long id = cursor.getLong(0);
                audio.put(id, new Track(id, 0, text(cursor, 1), text(cursor, 2), text(cursor, 3),
                        cursor.getLong(4), cursor.getLong(5), cursor.getLong(6)));
            }
        }
        return audio;
    }

    private static String text(Cursor cursor, int column) {
        return cursor.isNull(column) ? "" : cursor.getString(column);
    }

    /** Stock white PNG avoids the theme-dependent tint of Music's vector download drawable. */
    private static Uri categoryIconUri() {
        var context = Utils.getContext();
        var resources = context.getResources();
        String packageName = context.getPackageName();
        String name = "yt_outline_download_white_24";
        if (resources.getIdentifier(name, "drawable", packageName) == 0) {
            name = "yt_outline_experimental_playlist_vd_theme_24";
            if (resources.getIdentifier(name, "drawable", packageName) == 0) return null;
        }
        return Uri.parse("android.resource://" + packageName + "/drawable/" + name);
    }

    private static MediaBrowserCompat.MediaItem item(String id, String title, String subtitle, int flags,
            Track cover, AndroidAutoDownloadsArtwork.Batch artwork) {
        Bundle extras = extras();
        MediaDescriptionCompat description = artwork == null
                ? new MediaDescriptionCompat(id, title, subtitle, null, null, categoryIconUri(), extras, null)
                : artwork.description(id, title, subtitle, extras, cover);
        return new MediaBrowserCompat.MediaItem(description, flags);
    }

    private static Bundle extras() {
        Bundle extras = new Bundle();
        extras.putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", 1);
        extras.putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", 1);
        return extras;
    }
}
