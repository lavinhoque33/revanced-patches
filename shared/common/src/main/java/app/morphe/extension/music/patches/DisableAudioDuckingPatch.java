/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/4618
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-03
 */

package app.morphe.extension.music.patches;

import android.media.AudioManager;

import app.morphe.extension.music.settings.PlayerSettings;
import app.reseam.runtime.Export;

@SuppressWarnings("unused")
public class DisableAudioDuckingPatch {

    private static volatile boolean duckingDisabled;

    /**
     * Injection point. Android ducks the app itself, unless the focus request declares that the app pauses when
     * ducked. Declaring it makes the app get told to duck instead, which {@link #ignoreAudioFocusChange} ignores.
     *
     * @param original If the app pauses when ducked, which it does for spoken content.
     */
    @Export
    public static boolean willPauseWhenDucked(boolean original) {
        return requestFocus(PlayerSettings.disableAudioDucking.getValue(), original);
    }

    static boolean requestFocus(boolean settingEnabled, boolean original) {
        duckingDisabled = settingEnabled && !original;

        return original || duckingDisabled;
    }

    /**
     * Injection point. Only the transient loss that allows ducking is ignored; a permanent or a
     * transient loss that needs a pause still reaches the app.
     */
    @Export
    public static boolean ignoreAudioFocusChange(int focusChange) {
        return duckingDisabled && focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK;
    }
}
