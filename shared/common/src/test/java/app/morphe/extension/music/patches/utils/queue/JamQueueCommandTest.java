/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * Written by lavinhoque33, 2026-12-05: Reseam port of the production JamQueueCommandTest.
 */

package app.morphe.extension.music.patches.utils.queue;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/** Runs the Android-free queue command decoder against unsupported native wire forms. */
public class JamQueueCommandTest {
    private static final String VIDEO_ID = "abcdefghijk";
    private static final int ENQUEUE_ENDPOINT = 163162354;
    private static final int WATCH_ENDPOINT = 48687757;

    private static byte[] varint(int value) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int remaining = value;
        while ((remaining & -128) != 0) {
            out.write((remaining & 127) | 128);
            remaining >>>= 7;
        }
        out.write(remaining);
        return out.toByteArray();
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) out.write(part, 0, part.length);
        return out.toByteArray();
    }

    private static byte[] field(int number, byte[] bytes) {
        return concat(varint((number << 3) | 2), varint(bytes.length), bytes);
    }

    private static byte[] text(String value) {
        return value.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] enqueue(byte[] target) {
        return field(ENQUEUE_ENDPOINT, concat(field(1, target), new byte[]{16, 2}));
    }

    @Test
    public void singleTracksDecodeButPlaylistDownloadedAndMalformedTargetsDoNot() {
        byte[] video = field(1, text(VIDEO_ID));
        byte[] playlist = field(2, text("PLplaylist"));

        assertNotNull(QueueCommand.decode(enqueue(video)));
        assertNull(QueueCommand.decode(enqueue(playlist)));
        assertNull(QueueCommand.decode(enqueue(concat(video, playlist))));
        assertNull(QueueCommand.decode(enqueue(concat(video, new byte[]{24, 1}))));
        assertNull(QueueCommand.decode(enqueue(concat(video, video))));
        assertNull(QueueCommand.decode(new byte[]{-1}));

        byte[] playlistWatch = field(WATCH_ENDPOINT, concat(video, playlist));
        assertEquals(VIDEO_ID, QueueCommand.watchVideo(field(WATCH_ENDPOINT, video)));
        assertEquals(VIDEO_ID, QueueCommand.watchVideo(playlistWatch));
        assertNull(QueueCommand.watchVideo(field(WATCH_ENDPOINT, playlist)));
        assertNull(QueueCommand.watchVideo(field(WATCH_ENDPOINT, concat(video, video))));
        assertTrue(QueueCommand.isPlayback(playlistWatch));
    }

    @Test
    public void menuRequestAsksForTheSongMenuWithoutQueueingIt() {
        byte[] request = QueueCommand.menuRequest(VIDEO_ID);

        // A target holding only the video, in the queue edit endpoint, and no mode.
        assertArrayEquals(field(ENQUEUE_ENDPOINT, field(1, field(1, text(VIDEO_ID)))), request);
        // Without a mode it is not an enqueue, so the Jam enqueue hook never mistakes it for one.
        assertNull(QueueCommand.decode(request));
    }
}
