/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavinhoque33, 2026-12-19.
 */
package app.morphe.extension.youtube.patches.feed;

import android.util.Base64;

import androidx.annotation.Nullable;

import com.google.protobuf.ByteString;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import app.morphe.extension.youtube.innertube.FeedCardLayoutOuterClass.ComponentType;

/**
 * On YouTube 21.49, every native Classic video of the feeds carries a key of its own: the entity key of the video
 * followed by a random number, such as "Egs1NjV1VTlZRVAxOCDMAygB0.466644", in the entity subscription of the
 * element (188490103) and in fields of its model. The cards that are converted to Classic have none, and
 * after the first card, or after a refresh of the feed, their thumbnails did not start the inline player.
 * The key is the likeliest difference seen on the device; it is not proven to be the cause.
 * <p>
 * The converter learns where the key is from a native Classic element, and gives every converted video a key
 * made the same way, with the subscriptions that the native element carries next to it.
 */
final class ClassicViewKey {
    /**
     * Subscriptions of the native element that the template needs next to the key. The first one maps the entity
     * with the key to a field of the model, and both are copied as they are.
     */
    private static final int[] COPIED_SUBSCRIPTIONS = {188490103, 386334487};
    private static final int SUBSCRIPTION_FIELD = 6;
    private static final int MODEL_FIELD = 5;
    private static final Pattern KEY = Pattern.compile("^([A-Za-z0-9+/_-]{16,})(0\\.(\\d{3,}))$");
    private static final Pattern VIDEO_ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    private static final int VIDEO_ID_LENGTH = 11;
    private static final byte ENTITY_KEY_VIDEO_TAG = 0x12;
    private static final int ENTITY_KEY_HEADER = 2;
    private static final Random RANDOM = new Random();

    /**
     * What a native Classic element of a template version shows about its keys.
     */
    static final class Sample {
        final String uri;
        final String videoId;
        final String key;
        /**
         * The decoded entity key of the sample video, in which the video id is replaced for the others.
         */
        private final byte[] entityKey;
        private final boolean urlSafe;
        private final int randomDigits;
        /**
         * Paths of the fields of the component that hold the key, outside of the subscriptions. They include
         * the inline commands, which the native element gives the key as well.
         */
        private final List<int[]> modelSites;
        private final int[] copiedSizes;
        private final byte[][] copied;

        private Sample(String uri, String videoId, String key, byte[] entityKey, boolean urlSafe, int randomDigits,
                       List<int[]> modelSites, byte[][] copied) {
            this.uri = uri;
            this.videoId = videoId;
            this.key = key;
            this.entityKey = entityKey;
            this.urlSafe = urlSafe;
            this.randomDigits = randomDigits;
            this.modelSites = modelSites;
            this.copied = copied;
            this.copiedSizes = new int[copied.length];
            for (int i = 0; i < copied.length; i++) {
                copiedSizes[i] = copied[i] == null ? -1 : copied[i].length;
            }
        }

        String describe() {
            StringBuilder out = new StringBuilder("uri=").append(uri).append(" sampleId=").append(videoId)
                    .append(" key=").append(key).append(" modelSites=[");
            for (int i = 0; i < modelSites.size(); i++) {
                out.append(i == 0 ? "" : ",").append(Arrays.toString(modelSites.get(i)));
            }

            return out.append("] copied=").append(Arrays.toString(COPIED_SUBSCRIPTIONS)).append("/")
                    .append(Arrays.toString(copiedSizes)).toString();
        }
    }

    private ClassicViewKey() {
    }

    /**
     * @return The sample of a native Classic element, or null if the element has no key to learn from,
     * such as the elements of the older versions of the app, which have none.
     */
    @Nullable
    static Sample learn(String uri, ComponentType nativeElement) {
        ByteString subscriptions = nativeElement.getSubscriptionConfig().toByteString();
        byte[][] copied = new byte[COPIED_SUBSCRIPTIONS.length][];
        String key = null;
        for (int i = 0; i < COPIED_SUBSCRIPTIONS.length; i++) {
            ByteString subscription = RawProto.field(subscriptions, COPIED_SUBSCRIPTIONS[i]);
            if (subscription == null) {
                continue;
            }

            copied[i] = subscription.toByteArray();
            if (key == null) {
                key = findKey(copied[i], 0);
            }
        }
        if (key == null) {
            return null;
        }

        Matcher matcher = KEY.matcher(key);
        if (!matcher.matches()) {
            return null;
        }

        final boolean urlSafe = isUrlSafe(matcher.group(1));
        byte[] entityKey = decode(matcher.group(1), urlSafe);
        String videoId = videoIdOf(entityKey);
        if (videoId == null) {
            return null;
        }

        byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);
        List<int[]> sites = new ArrayList<>();
        for (int[] path : RawProto.findLeaf(nativeElement.toByteArray(), keyBytes)) {
            if (path[0] != SUBSCRIPTION_FIELD) {
                sites.add(path);
            }
        }

        return new Sample(uri, videoId, key, entityKey, urlSafe, matcher.group(3).length(), sites, copied);
    }

    /**
     * The converted component, and the key that it got or why it got none.
     */
    static final class Wired {
        final ComponentType component;
        @Nullable
        final String key;
        final String note;

        private Wired(ComponentType component, @Nullable String key, String note) {
            this.component = component;
            this.key = key;
            this.note = note;
        }
    }

    /**
     * Gives the converted video a key like the one of a native video, with the subscriptions of the native element.
     *
     * @return The component with the key, or the component as it is if the id of the video does not fit the sample.
     */
    static Wired wire(Sample sample, ComponentType converted, String videoId) {
        byte[] id = videoId.getBytes(StandardCharsets.US_ASCII);
        byte[] sampleId = sample.videoId.getBytes(StandardCharsets.US_ASCII);
        final int idStart = indexOf(sample.entityKey, sampleId);
        if (id.length != sampleId.length || idStart < 0) {
            return new Wired(converted, null, "the video id does not fit the sample");
        }

        byte[] entityKey = sample.entityKey.clone();
        System.arraycopy(id, 0, entityKey, idStart, id.length);
        String key = encode(entityKey, sample.urlSafe) + "0." + randomDigits(sample.randomDigits);
        byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);
        byte[] oldKey = sample.key.getBytes(StandardCharsets.UTF_8);

        try {
            byte[] bytes = converted.toByteArray();
            for (int[] site : sample.modelSites) {
                bytes = RawProto.setField(bytes, Arrays.copyOf(site, site.length - 1), site[site.length - 1],
                        keyBytes);
            }
            int subscriptions = 0;
            for (int i = 0; i < COPIED_SUBSCRIPTIONS.length; i++) {
                if (sample.copied[i] != null) {
                    bytes = RawProto.setField(bytes, new int[] {SUBSCRIPTION_FIELD}, COPIED_SUBSCRIPTIONS[i],
                            RawProto.replaceLeaf(sample.copied[i], oldKey, keyBytes));
                    subscriptions++;
                }
            }

            return new Wired(ComponentType.parseFrom(bytes), key,
                    "modelSites=" + sample.modelSites.size() + " subscriptions=" + subscriptions);
        } catch (IOException ex) {
            return new Wired(converted, null, "failed: " + ex.getMessage());
        }
    }

    /**
     * @return The id of the video in an entity key, which is the text of a field that comes after the tag
     * of the field and its length, or null if the key is not made so.
     */
    @Nullable
    private static String videoIdOf(@Nullable byte[] entityKey) {
        if (entityKey == null || entityKey.length < ENTITY_KEY_HEADER + VIDEO_ID_LENGTH
                || entityKey[0] != ENTITY_KEY_VIDEO_TAG || entityKey[1] != VIDEO_ID_LENGTH) {
            return null;
        }

        String id = new String(entityKey, ENTITY_KEY_HEADER, VIDEO_ID_LENGTH, StandardCharsets.ISO_8859_1);

        return VIDEO_ID.matcher(id).matches() ? id : null;
    }

    /**
     * @return The first text in the message, or in a message nested in it, that is a key of a video, or null.
     */
    @Nullable
    private static String findKey(byte[] message, int depth) {
        if (depth > 6) {
            return null;
        }

        for (byte[] field : RawProto.lengthDelimitedFields(message)) {
            String text = new String(field, StandardCharsets.ISO_8859_1);
            Matcher matcher = KEY.matcher(text);
            if (matcher.matches()) {
                if (videoIdOf(decode(matcher.group(1), isUrlSafe(matcher.group(1)))) != null) {
                    return text;
                }
            } else if (field.length > 2) {
                String nested = findKey(field, depth + 1);
                if (nested != null) {
                    return nested;
                }
            }
        }

        return null;
    }

    private static boolean isUrlSafe(String base64) {
        return base64.indexOf('-') >= 0 || base64.indexOf('_') >= 0;
    }

    @Nullable
    private static byte[] decode(String text, boolean urlSafe) {
        try {
            return Base64.decode(text, flags(urlSafe));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String encode(byte[] bytes, boolean urlSafe) {
        return Base64.encodeToString(bytes, flags(urlSafe));
    }

    private static int flags(boolean urlSafe) {
        return Base64.NO_WRAP | Base64.NO_PADDING | (urlSafe ? Base64.URL_SAFE : Base64.DEFAULT);
    }

    private static String randomDigits(int count) {
        StringBuilder digits = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            digits.append((char) ('0' + RANDOM.nextInt(10)));
        }

        return digits.toString();
    }

    private static int indexOf(byte[] array, byte[] sub) {
        outer:
        for (int i = 0; i <= array.length - sub.length; i++) {
            for (int j = 0; j < sub.length; j++) {
                if (array[i + j] != sub[j]) {
                    continue outer;
                }
            }
            return i;
        }

        return -1;
    }
}
