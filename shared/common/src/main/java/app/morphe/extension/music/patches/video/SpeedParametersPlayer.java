/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.music.patches.video;

/** The native playback parameter setter for a live Music player. */
public interface SpeedParametersPlayer {
    void patch_setPlaybackParameters(float speed, float pitch);
}
