/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavinhoque33, 2026-12-19.
 */
package app.morphe.extension.youtube.patches.feed;

import static app.morphe.extension.youtube.patches.feed.RawProtoTest.bytes;
import static app.morphe.extension.youtube.patches.feed.RawProtoTest.field;
import static app.morphe.extension.youtube.patches.feed.RawProtoTest.message;
import static app.morphe.extension.youtube.patches.feed.RawProtoTest.varint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.Nullable;

import com.google.protobuf.ByteString;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import app.morphe.extension.youtube.innertube.FeedCardLayoutOuterClass.ComponentType;
import app.morphe.extension.youtube.innertube.FeedCardLayoutOuterClass.ElementModel;
import app.morphe.extension.youtube.innertube.FeedCardLayoutOuterClass.SubscriptionConfig;
import app.morphe.extension.youtube.innertube.FeedCardLayoutOuterClass.TemplateConfig;
import app.morphe.extension.youtube.innertube.FeedCardLayoutOuterClass.UriTemplateConfig;
import app.morphe.extension.youtube.innertube.FeedCardLayoutOuterClass.VideoWithContextData;
import app.morphe.extension.youtube.innertube.FeedCardLayoutOuterClass.VideoWithContextModel;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 34)
public class ClassicViewKeyTest {
    static final String URI = "video_lockup_with_attachment.eml-fe|6e8aa9cc545a6f95";
    static final String SAMPLE_ID = "565uU9YEP18";
    static final String SAMPLE_KEY = "Egs1NjV1VTlZRVAxOCDMAygB0.466644";
    private static final int MODEL_FIELD = 232954548;
    private static final int KEY_SITE_FIELD = 77;

    @Test
    public void learnsWhereTheKeyIsFromANativeVideo() throws Exception {
        ClassicViewKey.Sample sample = ClassicViewKey.learn(URI, nativeVideo(URI, SAMPLE_KEY, true));

        assertNotNull(sample);
        assertEquals(SAMPLE_KEY, sample.key);
        assertEquals(SAMPLE_ID, sample.videoId);
        assertTrue(sample.describe(), sample.describe().contains("[5, 232954548, 18, 77]"));
    }

    @Test
    public void learnsNothingFromElementsWithoutAKeyOfTheirVideo() throws Exception {
        // Older versions of the app, and playlists.
        assertNull(ClassicViewKey.learn(URI, nativeVideo(URI, null, false)));
        // A text like a key that is not an entity key of a video.
        assertNull(ClassicViewKey.learn(URI,
                nativeVideo(URI, "QUJDREVGR0hJSktMTU5PUFFSU1RV0.466644", false)));
    }

    @Test
    public void givesAConvertedVideoItsOwnKeyInTheSubscriptionAndTheModelAndCopiesTheNativeSubscriptions()
            throws Exception {
        ClassicViewKey.Sample sample = ClassicViewKey.learn(URI, nativeVideo(URI, SAMPLE_KEY, true));
        ComponentType converted = ComponentType.newBuilder().setTemplateConfig(template(URI))
                .setModel(ElementModel.newBuilder().setVideoWithContextModel(VideoWithContextModel.newBuilder()
                        .setData(VideoWithContextData.newBuilder().setInlinePlayback(ByteString.copyFromUtf8("go")))))
                .setSubscriptionConfig(SubscriptionConfig.newBuilder()).build();

        ClassicViewKey.Wired wired = ClassicViewKey.wire(sample, converted, "NWItxGY5NNk");
        ClassicViewKey.Wired other = ClassicViewKey.wire(sample, converted, "AAAAAAAAAAA");

        assertNotNull(wired.note, wired.key);
        assertTrue(wired.key, wired.key.startsWith(entityKey("NWItxGY5NNk")));
        assertTrue(other.key, other.key.startsWith(entityKey("AAAAAAAAAAA")));
        byte[] bytes = wired.component.toByteArray();
        // The key of the entity subscription and of the field of the model are the same.
        assertEquals(2, count(bytes, wired.key));
        assertEquals(0, count(bytes, SAMPLE_KEY));
        assertEquals(1, RawProto.findLeaf(bytes, wired.key.getBytes(StandardCharsets.UTF_8)).stream()
                .filter(path -> path[0] == 5).count());
        assertEquals("go", wired.component.getModel().getVideoWithContextModel().getData().getInlinePlayback()
                .toStringUtf8());
        // The device subscriptions of the native element are copied with it.
        assertEquals(1, count(bytes, "/device/orientation"));
        ByteString copied = RawProto.field(wired.component.getSubscriptionConfig().toByteString(), 386334487);
        assertEquals(Long.valueOf(MODEL_FIELD), RawProto.varint(copied, 1));
    }

    @Test
    public void replacesTheKeyInTheInlineCommandsOfTheConvertedVideoToo() throws Exception {
        byte[] nativeCommands = message(field(1, message(field(2, bytes(SAMPLE_KEY)), varint(3, 1))), varint(6, 1));
        ComponentType nativeElement = nativeVideo(URI, SAMPLE_KEY, true);
        VideoWithContextData nativeData = VideoWithContextData.parseFrom(message(
                nativeElement.getModel().getVideoWithContextModel().getData().toByteArray()));
        nativeElement = nativeElement.toBuilder().setModel(ElementModel.newBuilder().setVideoWithContextModel(
                VideoWithContextModel.newBuilder().setData(nativeData.toBuilder()
                        .setInlinePlayback(ByteString.copyFrom(nativeCommands))))).build();
        ClassicViewKey.Sample sample = ClassicViewKey.learn(URI, nativeElement);
        byte[] homeCommands = message(field(1, message(field(2, bytes("source-key")), varint(3, 1))), varint(6, 1));
        ComponentType converted = ComponentType.newBuilder().setTemplateConfig(template(URI))
                .setModel(ElementModel.newBuilder().setVideoWithContextModel(VideoWithContextModel.newBuilder()
                        .setData(VideoWithContextData.newBuilder()
                                .setInlinePlayback(ByteString.copyFrom(homeCommands)))))
                .build();

        ClassicViewKey.Wired wired = ClassicViewKey.wire(sample, converted, "NWItxGY5NNk");

        ByteString commands = wired.component.getModel().getVideoWithContextModel().getData().getInlinePlayback();
        ByteString inner = RawProto.field(commands, 1);
        assertEquals(wired.key, RawProto.field(inner, 2).toStringUtf8());
        assertEquals(Long.valueOf(1), RawProto.varint(inner, 3));
        assertEquals(Long.valueOf(1), RawProto.varint(commands, 6));
    }

    @Test
    public void leavesAVideoWhoseIdDoesNotFitTheSampleAsItIs() throws Exception {
        ClassicViewKey.Sample sample = ClassicViewKey.learn(URI, nativeVideo(URI, SAMPLE_KEY, true));
        ComponentType converted = ComponentType.newBuilder().setTemplateConfig(template(URI)).build();

        ClassicViewKey.Wired wired = ClassicViewKey.wire(sample, converted, "short");

        assertNull(wired.key);
        assertEquals(converted, wired.component);
    }

    /**
     * A native Classic video with the subscriptions that the 21.45+ templates send, and the key in them
     * and, if asked, in a field of the model that the schema of the extension does not have.
     */
    static ComponentType nativeVideo(String uri, @Nullable String key, boolean keyInModel) throws Exception {
        VideoWithContextData data = VideoWithContextData.newBuilder()
                .setInlinePlayback(ByteString.copyFromUtf8("start")).build();
        if (key != null && keyInModel) {
            data = VideoWithContextData.parseFrom(message(data.toByteArray(),
                    field(KEY_SITE_FIELD, key.getBytes(StandardCharsets.UTF_8))));
        }
        SubscriptionConfig subscriptions = key == null
                ? SubscriptionConfig.getDefaultInstance()
                : SubscriptionConfig.parseFrom(nativeSubscriptions(key));

        return ComponentType.newBuilder().setTemplateConfig(template(uri))
                .setModel(ElementModel.newBuilder().setVideoWithContextModel(
                        VideoWithContextModel.newBuilder().setData(data)))
                .setSubscriptionConfig(subscriptions).build();
    }

    private static byte[] nativeSubscriptions(String key) throws Exception {
        byte[] entity = message(field(1, key.getBytes(StandardCharsets.UTF_8)), varint(2, 42), varint(3, 42));
        byte[] orientation = message(field(1, bytes("/device/orientation")), varint(2, 9));
        byte[] entities = message(field(1, entity), field(1, orientation), varint(2, MODEL_FIELD));
        byte[] device = message(varint(1, MODEL_FIELD), field(2, message(field(1, bytes("x")), varint(2, 9))));

        return message(field(188490103, entities), field(386334487, device));
    }

    /** The entity key of a video that the templates send, in the form of the sample key. */
    static String entityKey(String videoId) {
        byte[] id = videoId.getBytes(StandardCharsets.US_ASCII);
        byte[] bytes = new byte[id.length + 7];
        bytes[0] = 0x12;
        bytes[1] = (byte) id.length;
        System.arraycopy(id, 0, bytes, 2, id.length);
        byte[] tail = {0x20, (byte) 0xcc, 0x03, 0x28, 0x01};
        System.arraycopy(tail, 0, bytes, 2 + id.length, tail.length);

        return Base64.getEncoder().withoutPadding().encodeToString(bytes);
    }

    private static int count(byte[] bytes, String text) {
        Matcher matcher = Pattern.compile(Pattern.quote(text)).matcher(new String(bytes, StandardCharsets.ISO_8859_1));
        int count = 0;
        while (matcher.find()) {
            count++;
        }

        return count;
    }

    private static TemplateConfig template(String uri) {
        return TemplateConfig.newBuilder().setUriTemplateConfig(UriTemplateConfig.newBuilder().setUri(uri)).build();
    }
}
