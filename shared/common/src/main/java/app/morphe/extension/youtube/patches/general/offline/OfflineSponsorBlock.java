/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-05.
 */
package app.morphe.extension.youtube.patches.general.offline;

import java.util.List;

import app.morphe.extension.youtube.sponsorblock.objects.SegmentCategory;
import app.morphe.extension.youtube.sponsorblock.requests.SBRequester;

/**
 * The storage of the SponsorBlock segments of downloaded videos, in the offline index.
 * <p>
 * Download-scoped choices and snapshots; never changes the category list of the online player.
 * The online player does not read this, the offline player decides what to skip with
 * {@link OfflineSponsorSegments}.
 */
final class OfflineSponsorBlock {
    record Result(SBRequester.DownloadStatus status, List<OfflineSponsorSegments.Segment> segments, long durationMs) {
    }

    record Selection(boolean include, List<String> categories, Result result) {
    }

    /** Must be called off the main thread. */
    static Result fetch(String videoId) {
        SBRequester.DownloadSegments result = SBRequester.getSegments(videoId, OfflineSponsorSegments.CATEGORIES);
        List<OfflineSponsorSegments.Segment> segments = OfflineSponsorSegments.fromJson(result.segments(), true);
        SBRequester.DownloadStatus status = result.status() == SBRequester.DownloadStatus.OK && segments.isEmpty()
                ? SBRequester.DownloadStatus.NONE : result.status();
        return new Result(status, segments, result.durationMs());
    }

    static void save(OfflineVideo video, Selection selection, Result result) {
        if (!selection.include()) return;
        video.sponsorChecked = result.status() != SBRequester.DownloadStatus.ERROR;
        video.sponsorDurationMs = result.durationMs();
        video.sponsorCategories = selection.categories();
        video.sponsorSegments = result.segments();
    }

    /** The live skip behavior of a category, read from the settings on every call. */
    static String behavior(String key) {
        SegmentCategory category = SegmentCategory.byCategoryKey(key);
        return category == null ? "ignore" : category.behaviorSetting.getValue();
    }

    private OfflineSponsorBlock() {
    }
}
