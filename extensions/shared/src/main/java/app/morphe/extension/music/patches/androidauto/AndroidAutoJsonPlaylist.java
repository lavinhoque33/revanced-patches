/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-03.
 */
package app.morphe.extension.music.patches.androidauto;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * The songs of one page of a playlist, read from Music's JSON browse response. Music's native page of a playlist you
 * created lists only related playlists, so the songs come from this format, which playlist downloads also read.
 * Contains no Android code.
 */
final class AndroidAutoJsonPlaylist {
    private static final String[] SHELVES = {"musicPlaylistShelfRenderer", "musicPlaylistShelfContinuation"};
    private static final String[] APPENDS = {"appendContinuationItemsAction", "reloadContinuationItemsCommand"};
    private static final String[] ROWS = {
            "musicTwoColumnItemRenderer", "musicResponsiveListItemRenderer", "musicMultiRowListItemRenderer"};
    // Parts of a page whose rows are never the playlist's songs.
    private static final Set<String> NOT_SONGS = Set.of(
            "header", "menu", "menus", "frameworkUpdates", "musicCarouselShelfRenderer");
    private static final int OUTLINE_DEPTH = 14;
    private static final int OUTLINE_LIMIT = 1500;

    private AndroidAutoJsonPlaylist() {}

    /** @throws IOException when the response has no list of songs at all, even an empty one */
    static AndroidAutoPlaylistChildren.Page read(JSONObject response) throws IOException {
        JSONArray rows = songRows(response);
        if (rows == null) {
            throw new IOException("Music's playlist page has no song list " + outline(response));
        }

        List<AndroidAutoPlaylistChildren.Track> tracks = new ArrayList<>();
        String playlistId = "";
        String continuation = continuationOf(response);
        for (int index = 0; index < rows.length(); index++) {
            JSONObject entry = rows.optJSONObject(index);
            if (entry == null) continue;

            JSONObject row = row(entry);
            if (row == null) {
                if (continuation.isEmpty()) continuation = pageToken(entry);
                continue;
            }

            JSONObject watch = watchEndpoint(row);
            if (isAddSongRow(row)) continue;

            String videoId = videoId(row, watch);
            String title = title(row);
            if (videoId.isEmpty() && title.isEmpty()) continue;

            String rowPlaylist = watch == null ? "" : watch.optString("playlistId");
            if (!rowPlaylist.isEmpty()) {
                if (!playlistId.isEmpty() && !playlistId.equals(rowPlaylist)) {
                    throw new IOException("Conflicting playlist track commands");
                }
                playlistId = rowPlaylist;
            }
            tracks.add(new AndroidAutoPlaylistChildren.Track(videoId, title, subtitle(row), artwork(row)));
        }
        return new AndroidAutoPlaylistChildren.Page(playlistId, List.copyOf(tracks), continuation);
    }

    /** The rows of the playlist shelf, or of a continuation's appended items; null when there is neither. */
    @Nullable
    private static JSONArray songRows(Object node) {
        if (node instanceof JSONObject object) {
            for (String shelfKey : SHELVES) {
                JSONObject shelf = object.optJSONObject(shelfKey);
                if (shelf != null && shelf.optJSONArray("contents") != null) return shelf.optJSONArray("contents");
            }
            for (String appendKey : APPENDS) {
                JSONObject append = object.optJSONObject(appendKey);
                if (append != null && append.optJSONArray("continuationItems") != null) {
                    return append.optJSONArray("continuationItems");
                }
            }
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (NOT_SONGS.contains(key)) continue;

                JSONArray found = songRows(object.opt(key));
                if (found != null) return found;
            }
        } else if (node instanceof JSONArray array) {
            for (int index = 0; index < array.length(); index++) {
                JSONArray found = songRows(array.opt(index));
                if (found != null) return found;
            }
        }
        return null;
    }

    /** The token that asks for the next page of songs, kept in the shelf next to its rows; empty when none. */
    private static String continuationOf(Object node) {
        if (node instanceof JSONObject object) {
            for (String shelfKey : SHELVES) {
                JSONObject shelf = object.optJSONObject(shelfKey);
                if (shelf == null) continue;

                JSONArray continuations = shelf.optJSONArray("continuations");
                for (int index = 0; continuations != null && index < continuations.length(); index++) {
                    String token = pageToken(continuations.optJSONObject(index));
                    if (!token.isEmpty()) return token;
                }
                return "";
            }
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (NOT_SONGS.contains(key)) continue;

                String found = continuationOf(object.opt(key));
                if (!found.isEmpty()) return found;
            }
        } else if (node instanceof JSONArray array) {
            for (int index = 0; index < array.length(); index++) {
                String found = continuationOf(array.opt(index));
                if (!found.isEmpty()) return found;
            }
        }
        return "";
    }

    /** The token of a continuation entry or of a trailing continuation item; empty when it holds none. */
    private static String pageToken(@Nullable JSONObject entry) {
        if (entry == null) return "";

        JSONObject data = entry.optJSONObject("nextContinuationData");
        if (data != null) return data.optString("continuation");

        JSONObject item = entry.optJSONObject("continuationItemRenderer");
        JSONObject endpoint = item == null ? null : item.optJSONObject("continuationEndpoint");
        JSONObject command = endpoint == null ? null : endpoint.optJSONObject("continuationCommand");
        return command == null ? "" : command.optString("token");
    }

    @Nullable
    private static JSONObject row(JSONObject entry) {
        for (String key : ROWS) {
            JSONObject row = entry.optJSONObject(key);
            if (row != null) return row;
        }
        return null;
    }

    @Nullable
    private static JSONObject watchEndpoint(JSONObject row) {
        JSONObject endpoint = row.optJSONObject("navigationEndpoint");
        if (endpoint == null) endpoint = row.optJSONObject("onTap");
        return endpoint == null ? null : endpoint.optJSONObject("watchEndpoint");
    }

    /** The owner's "Add a song" row is a search action that names no song and has no playlist item data. */
    private static boolean isAddSongRow(JSONObject row) {
        JSONObject endpoint = row.optJSONObject("navigationEndpoint");
        return row.optJSONObject("playlistItemData") == null && endpoint != null && endpoint.has("searchEndpoint");
    }

    private static String videoId(JSONObject row, @Nullable JSONObject watch) {
        JSONObject itemData = row.optJSONObject("playlistItemData");
        String videoId = itemData == null ? "" : itemData.optString("videoId");
        if (videoId.isEmpty() && watch != null) videoId = watch.optString("videoId");
        return videoId;
    }

    private static String title(JSONObject row) {
        return isResponsive(row) ? flexColumnText(row, 0) : runs(row.optJSONObject("title"));
    }

    private static String subtitle(JSONObject row) {
        return isResponsive(row) ? flexColumnText(row, 1) : runs(row.optJSONObject("subtitle"));
    }

    private static boolean isResponsive(JSONObject row) {
        return row.optJSONArray("flexColumns") != null;
    }

    private static String flexColumnText(JSONObject row, int column) {
        JSONArray columns = row.optJSONArray("flexColumns");
        JSONObject entry = columns == null ? null : columns.optJSONObject(column);
        JSONObject renderer = entry == null ? null : entry.optJSONObject("musicResponsiveListItemFlexColumnRenderer");
        return renderer == null ? "" : runs(renderer.optJSONObject("text"));
    }

    private static String runs(@Nullable JSONObject text) {
        JSONArray runs = text == null ? null : text.optJSONArray("runs");
        StringBuilder value = new StringBuilder();
        for (int index = 0; runs != null && index < runs.length(); index++) {
            JSONObject run = runs.optJSONObject(index);
            if (run != null) value.append(run.optString("text"));
        }
        return value.toString();
    }

    /** The last https picture of the row's thumbnail, the largest one. */
    private static String artwork(JSONObject row) {
        JSONObject renderer = row.optJSONObject("thumbnail");
        renderer = renderer == null ? null : renderer.optJSONObject("musicThumbnailRenderer");
        JSONObject thumbnail = renderer == null ? null : renderer.optJSONObject("thumbnail");
        JSONArray thumbnails = thumbnail == null ? null : thumbnail.optJSONArray("thumbnails");
        String url = "";
        for (int index = 0; thumbnails != null && index < thumbnails.length(); index++) {
            JSONObject entry = thumbnails.optJSONObject(index);
            String candidate = entry == null ? "" : entry.optString("url");
            if (candidate.startsWith("https://")) url = candidate;
        }
        return url;
    }

    /** The keys of the page, never its values, so that a layout the reader does not know can be read from a log. */
    private static String outline(JSONObject page) {
        StringBuilder out = new StringBuilder();
        appendOutline(page, 0, out);
        return out.toString();
    }

    private static void appendOutline(Object node, int depth, StringBuilder out) {
        if (out.length() >= OUTLINE_LIMIT || depth > OUTLINE_DEPTH) return;

        if (node instanceof JSONObject object) {
            out.append('{');
            Iterator<String> keys = object.keys();
            while (keys.hasNext() && out.length() < OUTLINE_LIMIT) {
                String key = keys.next();
                out.append(key);
                appendOutline(object.opt(key), depth + 1, out);
                if (keys.hasNext()) out.append(',');
            }
            out.append('}');
        } else if (node instanceof JSONArray array) {
            out.append('[');
            if (array.length() > 0) appendOutline(array.opt(0), depth + 1, out);
            out.append(" x").append(array.length()).append(']');
        }
    }
}
