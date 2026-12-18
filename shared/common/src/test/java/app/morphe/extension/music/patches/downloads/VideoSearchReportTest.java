/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.extension.music.patches.downloads;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import app.morphe.extension.shared.innertube.PlayerResponseOuterClass.Format;
import app.morphe.extension.shared.innertube.PlayerResponseOuterClass.PlayerResponse;
import app.morphe.extension.shared.innertube.PlayerResponseOuterClass.StreamingData;

public class VideoSearchReportTest {
    private static final VideoDecoders ANY = (codec, width, height, fps) -> VideoDecoders.Support.HARDWARE;

    private static Format format(int itag, String mime, String url) {
        return Format.newBuilder().setItag(itag).setMimeType(mime).setUrl(url).build();
    }

    private static PlayerResponse response(boolean serverAbr, Format... formats) {
        StreamingData.Builder streaming = StreamingData.newBuilder();
        if (serverAbr) streaming.setServerAbrStreamingUrl("https://abr.example/videoplayback");
        for (Format format : formats) streaming.addAdaptiveFormats(format);
        return PlayerResponse.newBuilder().setStreamingData(streaming).build();
    }

    @Test public void aSabrOnlyAnswerIsNamedAsSuch() {
        PlayerResponse sabr = response(true, format(396, "video/mp4; codecs=\"av01.0.01M.08\"", ""),
                format(251, "audio/webm; codecs=\"opus\"", ""));

        String reason = VideoCopyLogic.emptyReason(sabr, VideoDownloadQuality.MEDIUM, ANY);

        assertTrue(reason, reason.startsWith("SABR only: 2 adaptive formats, none with a direct url"));
        assertTrue(reason, reason.contains("server ABR url"));
    }

    @Test public void anAnswerWithUrlsButNoPlayableVideoSaysWhatWasPassedOver() {
        PlayerResponse audioOnly = response(false, format(251, "audio/webm; codecs=\"opus\"", "https://a/b"));

        String reason = VideoCopyLogic.emptyReason(audioOnly, VideoDownloadQuality.MEDIUM, ANY);

        assertTrue(reason, reason.startsWith("no video-only stream up to 360p"));
    }

    @Test public void everyClientAnsweringNoIsDefinite() {
        VideoSearchReport report = new VideoSearchReport();
        report.declined("ANDROID_MUSIC_NO_SDK", "SABR only: 3 adaptive formats, none with a direct url");
        report.declined("ANDROID_VR", "its details name another video");

        assertTrue(report.definitelyUnavailable());
        assertEquals("ANDROID_MUSIC_NO_SDK: SABR only: 3 adaptive formats, none with a direct url; "
                + "ANDROID_VR: its details name another video", report.reason());
    }

    @Test public void aClientThatFailedLeavesTheVideoForALaterTry() {
        VideoSearchReport report = new VideoSearchReport();
        report.declined("ANDROID_MUSIC_NO_SDK", "SABR only: 1 adaptive formats, none with a direct url");
        report.failed("ANDROID_VR", "java.net.SocketTimeoutException");

        assertFalse(report.definitelyUnavailable());
    }

    @Test public void aSearchThatAskedNoClientSaysSo() {
        assertEquals("no stream client could be asked", new VideoSearchReport().reason());
    }
}
