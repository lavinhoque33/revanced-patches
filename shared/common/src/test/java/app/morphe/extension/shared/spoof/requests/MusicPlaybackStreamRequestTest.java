/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.shared.spoof.requests;

import static org.junit.Assert.assertEquals;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class MusicPlaybackStreamRequestTest {
    private static final String VIDEO = "abcdefghijk";
    private static final String SONG = "lmnopqrstuv";

    @After
    public void resetHooks() {
        StreamOrDetailsDataRequest.setVideoIdResolver(null);
        StreamOrDetailsDataRequest.setFetchGate(null);
    }

    @Test
    public void waitingOnTheSongBeforePickingItsStreams() {
        StreamOrDetailsDataRequest.setFetchGate(id ->
                StreamOrDetailsDataRequest.setVideoIdResolver(candidate -> candidate.equals(id) ? SONG : null));
        assertEquals(VIDEO, StreamOrDetailsDataRequest.sourceId(VIDEO, true, false, false, true));
        assertEquals(SONG, StreamOrDetailsDataRequest.sourceId(VIDEO, true, false, false, false));
        assertEquals(SONG, StreamOrDetailsDataRequest.sourceId(VIDEO, true, false, false, true));
    }

    @Test
    public void metadataDownloadsAndYouTubeNeverRunMusicPlaybackHooks() {
        StreamOrDetailsDataRequest.setVideoIdResolver(id -> SONG);
        StreamOrDetailsDataRequest.setFetchGate(id -> { throw new AssertionError("Waited on a scoped request"); });
        assertEquals(VIDEO, StreamOrDetailsDataRequest.sourceId(VIDEO, false, false, false, false));
        assertEquals(VIDEO, StreamOrDetailsDataRequest.sourceId(VIDEO, true, true, false, false));
        assertEquals(VIDEO, StreamOrDetailsDataRequest.sourceId(VIDEO, true, false, true, false));
    }
}
