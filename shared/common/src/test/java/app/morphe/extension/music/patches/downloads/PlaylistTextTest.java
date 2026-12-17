/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-11-28.
 * Modified by lavin33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-08.
 */
package app.morphe.extension.music.patches.downloads;

import static org.junit.Assert.*;

import org.junit.Test;

import java.io.IOException;

public class PlaylistTextTest {
    @Test public void theReasonIsTheMessage() {
        assertEquals("Playlist title is unavailable",
                PlaylistText.failureReason(new IOException("Playlist title is unavailable")));
    }

    @Test public void aMessageWithoutTextNamesTheClass() {
        assertEquals("IOException", PlaylistText.failureReason(new IOException()));
        assertEquals("IOException", PlaylistText.failureReason(new IOException("  \n ")));
    }

    @Test public void onlyTheFirstLineIsKept() {
        assertEquals("first", PlaylistText.failureReason(new IOException("first\nsecond")));
        assertEquals("first", PlaylistText.failureReason(new IOException("\n  first  \r\nsecond")));
        assertEquals("first", PlaylistText.failureReason(new IOException("first\rsecond")));
    }

    @Test public void aLongReasonIsCutToOneShortLine() {
        String reason = PlaylistText.failureReason(new IOException("x".repeat(300)));
        assertEquals(PlaylistText.MAX_REASON, reason.length());
        assertTrue(reason.endsWith("…"));
    }

    @Test public void theDeviceFilesTextKeepsItsTranslatedStringForManyTracks() {
        // Translations of this string take the plain number, so only the singular has a string of its own.
        assertEquals("morphe_music_playlist_download_complete", PlaylistText.deviceFilesCompleteKey(12));
        assertEquals("morphe_music_playlist_download_complete_one", PlaylistText.deviceFilesCompleteKey(1));
    }
}
