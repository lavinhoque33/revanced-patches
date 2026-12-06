/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * Written by lavinhoque33, 2026-10-24
 * Modified by lavinhoque33, 2026-12-04
 */
package app.morphe.extension.music.patches;

/** Native ExoPlayer methods exposed to the standalone track fades. */
public interface FadePlayer {
    void patch_setFadeVolume(float volume);

    /** The current track's duration in milliseconds, or a negative value when unknown. */
    long patch_getDurationMs();

    /** The track's current playback position in milliseconds. */
    long patch_getPositionMs();
}
