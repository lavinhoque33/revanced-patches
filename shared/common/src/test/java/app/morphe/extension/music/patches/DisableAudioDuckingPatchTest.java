/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-03
 */

package app.morphe.extension.music.patches;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.media.AudioManager;

import org.junit.Before;
import org.junit.Test;

public class DisableAudioDuckingPatchTest {
    @Before
    public void forgetEarlierRequests() {
        DisableAudioDuckingPatch.requestFocus(false, false);
    }

    @Test
    public void ducksAreIgnoredOnlyWhileTheSettingIsOnAndTheContentIsMusic() {
        assertTrue(DisableAudioDuckingPatch.requestFocus(true, false));

        assertTrue(DisableAudioDuckingPatch.ignoreAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK));
    }

    @Test
    public void lossesThatMustStopOrPauseThePlaybackAreNeverIgnored() {
        DisableAudioDuckingPatch.requestFocus(true, false);

        assertFalse(DisableAudioDuckingPatch.ignoreAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS));
        assertFalse(DisableAudioDuckingPatch.ignoreAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT));
        assertFalse(DisableAudioDuckingPatch.ignoreAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN));
    }

    @Test
    public void spokenContentKeepsThePauseOnDuckOfTheApp() {
        assertTrue(DisableAudioDuckingPatch.requestFocus(true, true));

        assertFalse(DisableAudioDuckingPatch.ignoreAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK));
    }

    @Test
    public void nothingChangesWhileTheSettingIsOff() {
        assertFalse(DisableAudioDuckingPatch.requestFocus(false, false));
        assertFalse(DisableAudioDuckingPatch.ignoreAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK));
        assertTrue(DisableAudioDuckingPatch.requestFocus(false, true));
    }

    @Test
    public void aLaterRequestReplacesTheDecisionOfTheEarlierOne() {
        DisableAudioDuckingPatch.requestFocus(true, false);
        DisableAudioDuckingPatch.requestFocus(false, false);

        assertFalse(DisableAudioDuckingPatch.ignoreAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK));
    }
}
