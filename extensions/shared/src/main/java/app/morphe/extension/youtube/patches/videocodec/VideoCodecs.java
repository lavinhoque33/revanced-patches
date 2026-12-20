/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04.
 */

package app.morphe.extension.youtube.patches.videocodec;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Finds the codec of a stream and removes the streams of the codecs that were not chosen.
 * Nothing here depends on Android, so it can be tested on the JVM.
 */
public final class VideoCodecs {

    private static final String CODECS_PARAMETER = "codecs=";

    /**
     * PQ and HLG, the transfer characteristics (ITU-T H.273) of high dynamic range video.
     */
    private static final int TRANSFER_PQ = 16;
    private static final int TRANSFER_HLG = 18;

    private static final int VP9_PROFILE_INDEX = 1;
    private static final int VP9_TRANSFER_INDEX = 6;
    private static final int VP9_HDR_PROFILE = 2;

    private static final int AV1_BIT_DEPTH_INDEX = 3;
    private static final int AV1_TRANSFER_INDEX = 7;
    private static final int HDR_BIT_DEPTH = 10;

    private VideoCodecs() {
    }

    /**
     * @param mimeType Mime type of the stream with its codecs, like {@code video/webm; codecs="vp9"}. May be null.
     * @param itag     Itag of the stream, which is used only when the mime type does not tell the codec.
     * @return The codec of a video stream, or null if the stream is not a video stream.
     */
    public static VideoCodec classify(String mimeType, int itag) {
        String mime = mimeType == null ? "" : mimeType.toLowerCase(Locale.ROOT);
        if (mime.startsWith("audio/") || mime.startsWith("text/") || mime.startsWith("application/")) {
            return null;
        }

        for (String codec : codecTokens(mime)) {
            VideoCodec result = classifyCodecToken(codec);
            if (result != null) {
                return result;
            }
        }

        return classifyItag(itag);
    }

    private static List<String> codecTokens(String mime) {
        List<String> tokens = new ArrayList<>();
        int start = mime.indexOf(CODECS_PARAMETER);
        if (start < 0) {
            return tokens;
        }

        String value = mime.substring(start + CODECS_PARAMETER.length()).replace("\"", "");
        int end = value.indexOf(';');
        if (end >= 0) {
            value = value.substring(0, end);
        }

        for (String token : value.split(",")) {
            tokens.add(token.trim());
        }
        return tokens;
    }

    private static VideoCodec classifyCodecToken(String token) {
        String[] parts = token.split("\\.");
        switch (parts[0]) {
            case "avc1":
            case "avc3":
                return VideoCodec.AVC;
            case "vp9":
            case "vp09":
                return isVp9Hdr(parts) ? VideoCodec.VP9_HDR : VideoCodec.VP9;
            case "av01":
                return isAv1Hdr(parts) ? VideoCodec.AV1_HDR : VideoCodec.AV1;
            default:
                return null;
        }
    }

    /**
     * vp09.PP.LL.DD.CC.cp.tc.mc.FF, where PP is the profile and tc the transfer characteristics.
     */
    private static boolean isVp9Hdr(String[] parts) {
        if (parts.length > VP9_TRANSFER_INDEX) {
            return isHdrTransfer(parseInt(parts[VP9_TRANSFER_INDEX]));
        }
        return parts.length > VP9_PROFILE_INDEX && parseInt(parts[VP9_PROFILE_INDEX]) >= VP9_HDR_PROFILE;
    }

    /**
     * av01.P.LLT.DD.M.CCC.cp.tc.mc.F, where DD is the bit depth and tc the transfer characteristics.
     */
    private static boolean isAv1Hdr(String[] parts) {
        if (parts.length > AV1_TRANSFER_INDEX) {
            return isHdrTransfer(parseInt(parts[AV1_TRANSFER_INDEX]));
        }
        return parts.length > AV1_BIT_DEPTH_INDEX && parseInt(parts[AV1_BIT_DEPTH_INDEX]) >= HDR_BIT_DEPTH;
    }

    private static boolean isHdrTransfer(int transfer) {
        return transfer == TRANSFER_PQ || transfer == TRANSFER_HLG;
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private static VideoCodec classifyItag(int itag) {
        if (itag == 18 || itag == 22 || itag == 138 || itag == 160 || itag == 212 || itag == 264
                || itag == 266 || itag == 298 || itag == 299 || (itag >= 133 && itag <= 137)) {
            return VideoCodec.AVC;
        }
        if ((itag >= 242 && itag <= 248) || itag == 271 || itag == 272 || itag == 278 || itag == 302
                || itag == 303 || itag == 308 || itag == 313 || itag == 315) {
            return VideoCodec.VP9;
        }
        if (itag >= 330 && itag <= 337) {
            return VideoCodec.VP9_HDR;
        }
        if ((itag >= 394 && itag <= 402) || itag == 571) {
            return VideoCodec.AV1;
        }
        return null;
    }

    /**
     * @return The highest resolution each codec is offered in, in the order of {@link VideoCodec}.
     */
    public static <T> Map<VideoCodec, Integer> summarize(List<T> formats, Function<T, String> mimeType,
                                                         ToIntFunction<T> itag, ToIntFunction<T> height) {
        Map<VideoCodec, Integer> maxHeights = new EnumMap<>(VideoCodec.class);
        for (T format : formats) {
            VideoCodec codec = classify(mimeType.apply(format), itag.applyAsInt(format));
            if (codec != null) {
                maxHeights.merge(codec, height.applyAsInt(format), Math::max);
            }
        }
        return maxHeights;
    }

    /**
     * Removes the video streams that are not of the wanted codec. Streams of another dynamic range are not touched,
     * and a resolution the wanted codec is not offered in keeps its streams, so no quality is lost.
     *
     * @return The same list if nothing is removed, otherwise a new list.
     */
    public static <T> List<T> keepCodec(List<T> formats, VideoCodec wanted, Function<T, String> mimeType,
                                        ToIntFunction<T> itag, ToIntFunction<T> height) {
        int size = formats.size();
        VideoCodec[] codecs = new VideoCodec[size];
        Set<Long> tiersWithWanted = new HashSet<>();
        for (int i = 0; i < size; i++) {
            T format = formats.get(i);
            codecs[i] = classify(mimeType.apply(format), itag.applyAsInt(format));
            if (codecs[i] != null && codecs[i] == wanted) {
                tiersWithWanted.add(tier(height.applyAsInt(format), wanted.hdr));
            }
        }

        List<T> kept = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            T format = formats.get(i);
            if (isKept(codecs[i], wanted) || !tiersWithWanted.contains(tier(height.applyAsInt(format), wanted.hdr))) {
                kept.add(format);
            }
        }

        return kept.size() == size ? formats : kept;
    }

    private static boolean isKept(VideoCodec codec, VideoCodec wanted) {
        return codec == null || codec.hdr != wanted.hdr || codec.isSameFamily(wanted);
    }

    private static long tier(int height, boolean hdr) {
        return ((long) height << 1) | (hdr ? 1 : 0);
    }
}
