/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-10-10.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.extension.youtube.patches.general.offline;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

/**
 * One downloaded video as stored in the offline index.
 */
public final class OfflineVideo {
    public final String videoId;
    public final String title;
    public final String author;
    public final String channelId;
    public final long lengthMs;
    public final String contentUri;
    public final String displayName;
    public final long sizeBytes;
    public final String qualityLabel;
    public final String codec;
    public final long downloadedAt;
    public final String thumbnailPath;
    public volatile long lastPositionMs;
    /** Set once the SponsorBlock segments of the video were looked up while it was downloaded. */
    boolean sponsorChecked;
    long sponsorDurationMs;
    List<String> sponsorCategories = List.of();
    List<OfflineSponsorSegments.Segment> sponsorSegments = List.of();

    public OfflineVideo(@NonNull String videoId, @NonNull String title, @NonNull String author,
                        @NonNull String channelId, long lengthMs, @NonNull String contentUri,
                        @NonNull String displayName, long sizeBytes, @NonNull String qualityLabel,
                        @NonNull String codec, long downloadedAt, @NonNull String thumbnailPath,
                        long lastPositionMs) {
        this.videoId = videoId;
        this.title = title;
        this.author = author;
        this.channelId = channelId;
        this.lengthMs = lengthMs;
        this.contentUri = contentUri;
        this.displayName = displayName;
        this.sizeBytes = sizeBytes;
        this.qualityLabel = qualityLabel;
        this.codec = codec;
        this.downloadedAt = downloadedAt;
        this.thumbnailPath = thumbnailPath;
        this.lastPositionMs = lastPositionMs;
    }

    JSONObject toJson() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("videoId", videoId);
        json.put("title", title);
        json.put("author", author);
        json.put("channelId", channelId);
        json.put("lengthMs", lengthMs);
        json.put("contentUri", contentUri);
        json.put("displayName", displayName);
        json.put("sizeBytes", sizeBytes);
        json.put("qualityLabel", qualityLabel);
        json.put("codec", codec);
        json.put("downloadedAt", downloadedAt);
        json.put("thumbnailPath", thumbnailPath);
        json.put("lastPositionMs", lastPositionMs);
        json.put("sponsorChecked", sponsorChecked);
        json.put("sponsorDurationMs", sponsorDurationMs);
        json.put("sponsorCategories", String.join(",", sponsorCategories));
        json.put("sponsorSegments", OfflineSponsorSegments.toJson(sponsorSegments));
        return json;
    }

    @Nullable
    static OfflineVideo fromJson(JSONObject json) {
        String videoId = json.optString("videoId", "");
        String contentUri = json.optString("contentUri", "");
        if (videoId.isEmpty() || contentUri.isEmpty()) return null;
        OfflineVideo video = new OfflineVideo(
                videoId,
                json.optString("title", videoId),
                json.optString("author", ""),
                json.optString("channelId", ""),
                json.optLong("lengthMs", 0),
                contentUri,
                json.optString("displayName", ""),
                json.optLong("sizeBytes", 0),
                json.optString("qualityLabel", ""),
                json.optString("codec", ""),
                json.optLong("downloadedAt", 0),
                json.optString("thumbnailPath", ""),
                json.optLong("lastPositionMs", 0)
        );
        video.sponsorChecked = json.optBoolean("sponsorChecked", false);
        video.sponsorDurationMs = json.optLong("sponsorDurationMs", 0);
        video.sponsorCategories = OfflineSponsorSegments.categories(json.optString("sponsorCategories", ""));
        video.sponsorSegments = OfflineSponsorSegments.fromJson(json.optJSONArray("sponsorSegments"), false);
        return video;
    }
}
