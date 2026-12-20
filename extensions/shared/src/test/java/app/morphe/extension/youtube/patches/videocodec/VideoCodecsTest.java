/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04.
 */

package app.morphe.extension.youtube.patches.videocodec;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class VideoCodecsTest {

    private static final String AVC_MIME = "video/mp4; codecs=\"avc1.64002a\"";
    private static final String VP9_MIME = "video/webm; codecs=\"vp9\"";
    private static final String AV1_MIME = "video/mp4; codecs=\"av01.0.08M.08\"";
    private static final String VP9_HDR_MIME = "video/webm; codecs=\"vp09.02.51.10.01.09.16.09.00\"";
    private static final String AV1_HDR_MIME = "video/mp4; codecs=\"av01.0.17M.10.0.110.09.16.09.0\"";
    private static final String AUDIO_MIME = "audio/mp4; codecs=\"mp4a.40.2\"";

    private record Format(String mime, int itag, int height) {
    }

    private static List<Format> filter(List<Format> formats, VideoCodec wanted) {
        return VideoCodecs.keepCodec(formats, wanted, Format::mime, Format::itag, Format::height);
    }

    @Test
    public void mimeTypesTellTheCodec() {
        assertEquals(VideoCodec.AVC, VideoCodecs.classify(AVC_MIME, 0));
        assertEquals(VideoCodec.VP9, VideoCodecs.classify(VP9_MIME, 0));
        assertEquals(VideoCodec.VP9, VideoCodecs.classify("video/webm; codecs=\"vp09.00.40.08\"", 0));
        assertEquals(VideoCodec.AV1, VideoCodecs.classify(AV1_MIME, 0));
    }

    @Test
    public void theMimeTypeWinsOverTheItag() {
        // Itag 303 is VP9, but the stream says it is AVC.
        assertEquals(VideoCodec.AVC, VideoCodecs.classify(AVC_MIME, 303));
    }

    @Test
    public void itagsTellTheCodecWhenTheMimeTypeDoesNot() {
        assertEquals(VideoCodec.VP9, VideoCodecs.classify(null, 303));
        assertEquals(VideoCodec.AVC, VideoCodecs.classify("", 299));
        assertEquals(VideoCodec.AV1, VideoCodecs.classify("video/mp4", 399));
        assertEquals(VideoCodec.VP9_HDR, VideoCodecs.classify(null, 337));
        assertNull(VideoCodecs.classify(null, 9999));
    }

    @Test
    public void highDynamicRangeIsRecognizedByTransferCharacteristics() {
        assertEquals(VideoCodec.VP9_HDR, VideoCodecs.classify(VP9_HDR_MIME, 0));
        assertEquals(VideoCodec.AV1_HDR, VideoCodecs.classify(AV1_HDR_MIME, 0));
        // HLG.
        assertEquals(VideoCodec.VP9_HDR,
                VideoCodecs.classify("video/webm; codecs=\"vp09.02.51.10.01.09.18.09.00\"", 0));
        // Standard dynamic range transfer, even with 10 bits.
        assertEquals(VideoCodec.AV1,
                VideoCodecs.classify("video/mp4; codecs=\"av01.0.17M.10.0.110.01.01.01.0\"", 0));
    }

    @Test
    public void shortCodecStringsFallBackToProfileAndBitDepth() {
        assertEquals(VideoCodec.VP9_HDR, VideoCodecs.classify("video/webm; codecs=\"vp09.02.51.10\"", 0));
        assertEquals(VideoCodec.AV1_HDR, VideoCodecs.classify("video/mp4; codecs=\"av01.0.12M.10\"", 0));
        assertEquals(VideoCodec.AV1, VideoCodecs.classify("video/mp4; codecs=\"av01.0.12M.08\"", 0));
    }

    @Test
    public void audioStreamsAreNotVideoCodecs() {
        assertNull(VideoCodecs.classify(AUDIO_MIME, 140));
        // Even when the itag of audio is not known, an audio mime type must not turn into a video codec.
        assertNull(VideoCodecs.classify("audio/webm; codecs=\"opus\"", 303));
    }

    @Test
    public void summaryHasTheHighestResolutionOfEachCodec() {
        List<Format> formats = List.of(
                new Format(AVC_MIME, 137, 1080), new Format(AVC_MIME, 136, 720),
                new Format(VP9_MIME, 303, 1080), new Format(VP9_MIME, 315, 2160),
                new Format(AUDIO_MIME, 140, 0));

        Map<VideoCodec, Integer> summary = VideoCodecs.summarize(formats, Format::mime, Format::itag, Format::height);

        assertEquals(2, summary.size());
        assertEquals(Integer.valueOf(1080), summary.get(VideoCodec.AVC));
        assertEquals(Integer.valueOf(2160), summary.get(VideoCodec.VP9));
    }

    @Test
    public void choosingAvcRemovesVp9OfTheResolutionsAvcHas() {
        Format avc1080 = new Format(AVC_MIME, 299, 1080);
        Format vp91080 = new Format(VP9_MIME, 303, 1080);
        Format vp9720 = new Format(VP9_MIME, 302, 720);
        Format avc720 = new Format(AVC_MIME, 298, 720);
        Format audio = new Format(AUDIO_MIME, 140, 0);

        List<Format> result = filter(List.of(vp91080, vp9720, avc1080, avc720, audio), VideoCodec.AVC);

        assertEquals(List.of(avc1080, avc720, audio), result);
    }

    @Test
    public void aResolutionTheWantedCodecLacksKeepsTheOtherCodec() {
        Format avc1080 = new Format(AVC_MIME, 299, 1080);
        Format vp91080 = new Format(VP9_MIME, 303, 1080);
        Format vp92160 = new Format(VP9_MIME, 315, 2160);

        List<Format> result = filter(List.of(avc1080, vp91080, vp92160), VideoCodec.AVC);

        assertEquals(List.of(avc1080, vp92160), result);
    }

    @Test
    public void aCodecTheVideoLacksChangesNothing() {
        List<Format> formats = List.of(new Format(VP9_MIME, 303, 1080), new Format(AUDIO_MIME, 140, 0));

        assertSame(formats, filter(formats, VideoCodec.AV1));
    }

    @Test
    public void highDynamicRangeAndStandardDynamicRangeAreChosenSeparately() {
        Format sdrVp9 = new Format(VP9_MIME, 303, 2160);
        Format hdrVp9 = new Format(VP9_HDR_MIME, 337, 2160);
        Format sdrAvc = new Format(AVC_MIME, 266, 2160);
        Format hdrAv1 = new Format(AV1_HDR_MIME, 702, 2160);

        // The standard dynamic range choice leaves the HDR streams alone.
        assertEquals(List.of(hdrVp9, sdrAvc, hdrAv1), filter(List.of(sdrVp9, hdrVp9, sdrAvc, hdrAv1), VideoCodec.AVC));

        // The HDR choice leaves the SDR streams alone.
        assertEquals(List.of(sdrVp9, sdrAvc, hdrAv1),
                filter(List.of(sdrVp9, hdrVp9, sdrAvc, hdrAv1), VideoCodec.AV1_HDR));
    }

    @Test
    public void wantedCodecAlwaysLeavesAVideoStreamForEveryResolution() {
        List<Format> formats = new ArrayList<>();
        for (int height : new int[]{144, 360, 720, 1080, 1440, 2160}) {
            formats.add(new Format(VP9_MIME, 242, height));
            if (height <= 1080) {
                formats.add(new Format(AVC_MIME, 133, height));
            }
        }

        for (VideoCodec wanted : VideoCodec.values()) {
            List<Format> result = filter(formats, wanted);
            for (Format format : formats) {
                boolean hasStreamOfResolution = result.stream().anyMatch(it -> it.height() == format.height());
                assertTrue("resolution " + format.height() + " for " + wanted, hasStreamOfResolution);
            }
        }
    }
}
