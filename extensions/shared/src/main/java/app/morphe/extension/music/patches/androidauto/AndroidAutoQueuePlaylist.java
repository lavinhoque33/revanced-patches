/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-03.
 */
package app.morphe.extension.music.patches.androidauto;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * The songs of a playlist, read from the queue that Music's watch-next request lists for it. Music's browse page of a
 * playlist you created can answer with related playlists only, but the queue of the playlist always lists its songs.
 * Contains no Android code.
 */
final class AndroidAutoQueuePlaylist {
    private static final String[] PANELS = {"playlistPanelRenderer", "playlistPanelContinuation"};
    private static final String WRAPPER = "playlistPanelVideoWrapperRenderer";
    private static final String ROW = "playlistPanelVideoRenderer";
    private static final int OUTLINE_DEPTH = 14;
    private static final int OUTLINE_LIMIT = 1500;

    private AndroidAutoQueuePlaylist() {}

    /** The watch-next fields for the first page of a playlist, or for the page that a continuation token names. */
    static JSONObject request(String playlistId, String continuation) throws JSONException {
        return continuation.isEmpty() ? new JSONObject().put("playlistId", playlistId)
                : new JSONObject().put("continuation", continuation);
    }

    /**
     * @param firstIndex the position of the page's first song in the playlist, the number of songs read before it
     * @throws IOException when the response lists no queue at all
     */
    static AndroidAutoPlaylistChildren.Page read(JSONObject response, int firstIndex) throws IOException {
        JSONObject panel = panel(response);
        JSONArray items = panel == null ? null : panel.optJSONArray("contents");
        if (items == null) throw new IOException("Music's playlist queue has no songs " + outline(response));

        List<AndroidAutoPlaylistChildren.Track> tracks = new ArrayList<>();
        for (int position = 0; position < items.length(); position++) {
            JSONObject row = row(items.optJSONObject(position));
            if (row == null) continue;

            // A song the queue leaves out, such as a deleted video, keeps its place so that positions stay true.
            int index = indexOf(row);
            while (index > firstIndex + tracks.size()) {
                tracks.add(new AndroidAutoPlaylistChildren.Track("", "", "", ""));
            }

            tracks.add(new AndroidAutoPlaylistChildren.Track(row.optString("videoId"), text(row, "title"),
                    firstRun(row, "shortBylineText"), artwork(row)));
        }
        return new AndroidAutoPlaylistChildren.Page(panel.optString("playlistId"), List.copyOf(tracks),
                continuation(panel));
    }

    /** The queue panel of a first page or of a continuation; other panels, such as an engagement panel, are not it. */
    @Nullable
    private static JSONObject panel(Object node) {
        if (node instanceof JSONObject object) {
            for (String key : PANELS) {
                JSONObject panel = object.optJSONObject(key);
                if (panel != null && panel.optJSONArray("contents") != null) return panel;
            }
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                JSONObject found = panel(object.opt(keys.next()));
                if (found != null) return found;
            }
        } else if (node instanceof JSONArray array) {
            for (int index = 0; index < array.length(); index++) {
                JSONObject found = panel(array.opt(index));
                if (found != null) return found;
            }
        }
        return null;
    }

    /** The song of a queue item, which is the primary renderer of a song and video pair; null for other items. */
    @Nullable
    private static JSONObject row(@Nullable JSONObject item) {
        if (item == null) return null;

        JSONObject pair = item.optJSONObject(WRAPPER);
        JSONObject primary = pair == null ? null : pair.optJSONObject("primaryRenderer");
        return primary == null ? item.optJSONObject(ROW) : primary.optJSONObject(ROW);
    }

    /** The position the item has in its playlist, or -1 when it names none. */
    private static int indexOf(JSONObject row) {
        JSONObject endpoint = row.optJSONObject("navigationEndpoint");
        JSONObject watch = endpoint == null ? null : endpoint.optJSONObject("watchEndpoint");
        return watch == null ? -1 : watch.optInt("index", -1);
    }

    /** Only the panel's own next page; the continuation of an endless radio is never part of a playlist. */
    private static String continuation(JSONObject panel) {
        JSONArray continuations = panel.optJSONArray("continuations");
        for (int index = 0; continuations != null && index < continuations.length(); index++) {
            JSONObject entry = continuations.optJSONObject(index);
            JSONObject data = entry == null ? null : entry.optJSONObject("nextContinuationData");
            if (data != null && !data.optString("continuation").isEmpty()) return data.optString("continuation");
        }
        return "";
    }

    private static String text(JSONObject row, String key) {
        JSONObject text = row.optJSONObject(key);
        JSONArray runs = text == null ? null : text.optJSONArray("runs");
        StringBuilder value = new StringBuilder();
        for (int index = 0; runs != null && index < runs.length(); index++) {
            JSONObject run = runs.optJSONObject(index);
            if (run != null) value.append(run.optString("text"));
        }
        return value.toString();
    }

    private static String firstRun(JSONObject row, String key) {
        JSONObject text = row.optJSONObject(key);
        JSONArray runs = text == null ? null : text.optJSONArray("runs");
        JSONObject run = runs == null ? null : runs.optJSONObject(0);
        return run == null ? "" : run.optString("text");
    }

    /** The last https picture of the row, the largest one. */
    private static String artwork(JSONObject row) {
        JSONObject thumbnail = row.optJSONObject("thumbnail");
        JSONArray thumbnails = thumbnail == null ? null : thumbnail.optJSONArray("thumbnails");
        String url = "";
        for (int index = 0; thumbnails != null && index < thumbnails.length(); index++) {
            JSONObject entry = thumbnails.optJSONObject(index);
            String candidate = entry == null ? "" : entry.optString("url");
            if (candidate.startsWith("https://")) url = candidate;
        }
        return url;
    }

    /** The keys of the response, never its values, so that a layout the reader does not know can be read from a log. */
    private static String outline(JSONObject response) {
        StringBuilder out = new StringBuilder();
        appendOutline(response, 0, out);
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
