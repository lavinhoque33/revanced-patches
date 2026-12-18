/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavin33, 2026-12-04
 * Written by lavin33, 2026-12-18
 */

package app.morphe.extension.music.patches.casting;

/**
 * Decides when the phone has played a track to its end without moving on to the next track.
 * <p>
 * While a speaker plays the stream, the phone player is the clock of the stream. When its output ends the player
 * has to move to the next queue item by itself, or the speaker gets no audio until its stream is restarted. A
 * player that does not do that keeps counting its position past the duration of the track.
 */
final class TrackEnd {
    /**
     * How far beyond the duration the position has to be before the player is taken to be stuck. A player that
     * ends normally moves on well within this time.
     */
    static final long OVERRUN_MILLIS = 1500;

    private TrackEnd() {
    }

    /**
     * @param durationMillis The duration of the track, or zero or less if unknown (live streams).
     * @param positionMillis The position the player reported, plus the time passed since at its speed.
     * @return If the track is playing beyond its end, so the queue has to be advanced.
     */
    static boolean isPlayingPastEnd(boolean playing, long durationMillis, long positionMillis) {
        return playing && durationMillis > 0 && positionMillis >= durationMillis + OVERRUN_MILLIS;
    }

    /**
     * @return The position of a media session at the time of {@code now}, as the session reports its
     * position at {@code updateTime} and keeps playing at {@code speed} since.
     */
    static long extrapolate(long reportedPosition, long updateTime, long now, float speed) {
        return reportedPosition + (long) (Math.max(0, now - updateTime) * speed);
    }
}
