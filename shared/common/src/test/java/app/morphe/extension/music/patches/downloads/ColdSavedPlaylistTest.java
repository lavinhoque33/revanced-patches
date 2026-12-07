/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.music.patches.downloads;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.zip.GZIPOutputStream;

import app.morphe.extension.shared.innertube.PlayerResponseOuterClass.ByteRange;
import app.morphe.extension.shared.innertube.PlayerResponseOuterClass.Format;
import app.morphe.extension.shared.innertube.PlayerResponseOuterClass.PlayerResponse;
import app.morphe.extension.shared.innertube.PlayerResponseOuterClass.StreamingData;
import app.morphe.extension.shared.innertube.PlayerResponseOuterClass.VideoDetails;

public final class ColdSavedPlaylistTest {
    private static final String SOURCE = "PL_owned_fixture";
    private static final String SONG = "Z2345678901";
    private static final String OTHER = "A2345678902";
    private static final String MIME = "audio/webm; codecs=\"opus\"";
    private static final byte[] MEDIA = {0, 1, 2, 3, 4, 5, 6, 7};

    @Rule public TemporaryFolder fixture = new TemporaryFolder();

    @Test public void committedPlaylistRetainsBrowsePageAndExactRepeatedTrackOnColdStart() throws Exception {
        File raw = fixture.newFolder("rvx_raw");
        File metadata = fixture.newFolder("rvx_offline");
        writeTrack(raw, metadata, SONG);
        writeTrack(raw, metadata, OTHER);
        File sourceFile = fixture.newFile("rvx_offline_sources.json");
        var sources = new JSONObject().put(SOURCE, new JSONObject().put("explicitStream", true)
                .put("title", "Owned Playlist").put("browsePage", "playlist-revision.gz")
                .put("videoIds", new JSONArray(List.of(SONG, "not_saved__", OTHER, SONG))));
        Files.writeString(sourceFile.toPath(), sources.toString());
        byte[] page = new ProtoWriter().string(2, "native browse payload").toByteArray();
        File sync = fixture.newFolder("rvx_offline_sync");
        try (var writer = new GZIPOutputStream(Files.newOutputStream(sync.toPath().resolve("playlist-revision.gz")))) {
            writer.write(page);
        }

        var index = new OfflineSourceStore(sourceFile);
        index.ensureLoaded();
        var source = index.get(SOURCE);
        var copies = new OfflineCopyFiles(metadata);
        Set<String> committed = new RawAudioFiles(raw).committedIds();
        var tracks = OfflineSourceStore.tracksOf(source, committed, copies::metadata);
        assertEquals(List.of(SONG, OTHER, SONG), tracks.stream().map(OfflineSourceStore.Track::videoId).toList());
        assertArrayEquals(page, index.readBrowsePage(source));
        var queue = tracks.stream().map(track -> new OfflineWatchNext.Item(track.videoId(), track.stored().title(),
                "", "", track.stored().durationMs(), null, 1)).toList();
        String queueId = OfflineReplay.playlistId(SOURCE);
        for (int requested : new int[]{1, 2}) {
            String id = queue.get(requested).videoId();
            int selected = OfflineReplayLogic.currentIndex(queue, id, requested);
            byte[] next = OfflineWatchNext.build(queueId, queue, selected);
            var watch = OfflineReplayLogic.offlineWatchOf(ProtoFields.one(next, 9));
            assertNotNull(watch);
            assertEquals(id, watch.videoId());
            assertEquals(queueId, watch.playlistId());
            assertEquals(requested, watch.index());
        }
    }

    @Test public void committedMediaKeepsItsOwnRangesAndRejectsEvenSameLengthCorruption() throws Exception {
        File raw = fixture.newFolder("rvx_raw");
        File metadata = fixture.newFolder("rvx_offline");
        writeTrack(raw, metadata, SONG);
        var store = new RawAudioFiles(raw);
        var entry = store.find(SONG, id -> null);
        assertNotNull(entry);
        byte[] bytes = new OfflineCopyFiles(metadata).readResponse(SONG);
        assertNotNull(bytes);
        byte[] prepared = OfflineReplayResponse.prepare(bytes);
        assertEquals(1, ProtoFields.varint(ProtoFields.one(prepared, 14), 5));
        var player = PlayerResponse.parseFrom(prepared);
        var format = StreamSwapLogic.savedAudio(SONG, SONG, entry, player, player);
        assertNotNull(format);
        String local = StreamSwapLogic.tokenUrl(SONG, 251, "audio", entry.digest());
        var response = StreamSwapLogic.replaceAudio(player, format.toBuilder().setUrl(local).build(), true);
        var storedFormat = response.getStreamingData().getAdaptiveFormats(0);
        assertEquals(SONG, response.getVideoDetails().getVideoId());
        assertEquals(local, storedFormat.getUrl());
        assertEquals(MEDIA.length, storedFormat.getContentLength());
        assertEquals(3, storedFormat.getIndexRange().getEnd());
        assertFalse(response.getStreamingData().hasServerAbrStreamingUrl());
        assertTrue(response.getPlayerConfig().getExoPlayerConfig().getUseExoPlayer());

        Files.write(entry.file().toPath(), new byte[MEDIA.length]);
        assertNull(new RawAudioFiles(raw).find(SONG, id -> null));
    }

    private static void writeTrack(File raw, File metadata, String id) throws Exception {
        Files.write(raw.toPath().resolve(id + ".251"), MEDIA);
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(MEDIA));
        JSONObject sidecar = new JSONObject().put("itag", 251).put("mime", MIME).put("length", MEDIA.length)
                .put("lmt", 42).put("sha256", digest).put("origin", "stream");
        Files.writeString(raw.toPath().resolve(id + ".json"), sidecar.toString());
        Format format = Format.newBuilder().setItag(251).setMimeType(MIME).setContentLength(MEDIA.length)
                .setLastModified(42).setInitRange(ByteRange.newBuilder().setStart(0).setEnd(1))
                .setIndexRange(ByteRange.newBuilder().setStart(2).setEnd(3)).build();
        byte[] player = PlayerResponse.newBuilder().setVideoDetails(
                VideoDetails.newBuilder().setVideoId(id).setTitle(id).setLengthSeconds(30))
                .setStreamingData(StreamingData.newBuilder().setServerAbrStreamingUrl("https://unused.example/")
                        .addAdaptiveFormats(format)).build().toByteArray();
        var copy = new OfflineCopyMetadata(id, id, "", null, 30_000, null, 1,
                OfflineCopyMetadata.SOURCE_DOWNLOAD);
        assertNotNull(new OfflineCopyFiles(metadata).write(copy, player, null));
    }
}
