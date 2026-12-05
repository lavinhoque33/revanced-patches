/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.shared.spoof;

import static org.junit.Assert.assertEquals;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class MusicPlaybackLengthTest {
    @After
    public void resetResolver() {
        SpoofVideoStreamsPatch.setVideoLengthResolver(null);
    }

    @Test
    public void usesTheSongTimelineOnlyForTheSubstitutedMusicRecording() {
        SpoofVideoStreamsPatch.setVideoLengthResolver(id -> id.equals("abcdefghijk") ? 181 : 0);
        assertEquals(181, SpoofVideoStreamsPatch.resolvePlaybackLength("abcdefghijk", 252, true));
        assertEquals(252, SpoofVideoStreamsPatch.resolvePlaybackLength("abcdefghijk", 252, false));
        assertEquals(199, SpoofVideoStreamsPatch.resolvePlaybackLength("lmnopqrstuv", 199, true));
    }
}
