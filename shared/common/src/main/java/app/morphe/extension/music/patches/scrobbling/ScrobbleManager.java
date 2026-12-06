/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/1856
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
 * Modified by lavinhoque33, 2026-12-05.
 * The fork has no Morphe "Play album songs" patch, so the album-song substitution and the
 * video id reload are removed.
 */

package app.morphe.extension.music.patches.scrobbling;

import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.util.Pair;

import androidx.annotation.Nullable;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.morphe.extension.music.patches.scrobbling.lastfm.LastFM;
import app.morphe.extension.music.patches.scrobbling.listenbrainz.ListenBrainz;
import app.morphe.extension.music.settings.ScrobblingSettings;
import app.morphe.extension.music.shared.TrackMetadataCleanup;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.Utils;

/**
 * All methods must be called on main thread.
 */
public class ScrobbleManager {
    private static ScrobbleManager instance;

    public static ScrobbleManager getInstance() {
        Utils.verifyOnMainThread();
        if (instance == null) {
            instance = new ScrobbleManager();
        }
        return instance;
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private String currentTitle;
    private String currentArtist;
    private String currentAlbum;
    private String currentSongId;
    private int currentDurationSeconds;
    private Bitmap currentArtwork;

    public String getCurrentTitle() { return currentTitle; }
    public String getCurrentArtist() { return currentArtist; }
    public String getCurrentAlbum() { return currentAlbum; }
    public int getCurrentDurationSeconds() { return currentDurationSeconds; }
    public Bitmap getCurrentArtwork() { return currentArtwork; }

    private long songStartedAtSeconds;
    private boolean songStarted;
    private boolean isPlayerPlaying;

    // ListenBrainz Timer State
    private long lbScrobbleRemainingMillis;
    private long lbScrobbleTimerStartedAt;
    private boolean lbScrobbled;
    private Runnable lbRunnable;

    // Last.fm Timer State
    private long lfScrobbleRemainingMillis;
    private long lfScrobbleTimerStartedAt;
    private boolean lfScrobbled;
    private Runnable lfRunnable;

    private ScrobbleManager() {
    }

    private String cleanTitle(String title) {
        if (title == null) return null;
        String clean = title;
        if (ScrobblingSettings.scrobblingMetadataCleanup.getValue()) {
            clean = applyCustomRegex(TrackMetadataCleanup.removeTitleClutter(clean));
        }
        return TrackMetadataCleanup.normalizeWhitespace(clean);
    }

    private String cleanArtist(String artist) {
        if (artist == null) return null;
        String clean = artist;
        if (ScrobblingSettings.scrobblingMetadataCleanup.getValue()) {
            clean = applyCustomRegex(TrackMetadataCleanup.removeArtistClutter(clean));
        }
        return TrackMetadataCleanup.normalizeWhitespace(clean);
    }

    private String cleanAlbum(String album) {
        if (album == null) return null;
        String clean = album;
        if (ScrobblingSettings.scrobblingMetadataCleanup.getValue()) {
            clean = applyCustomRegex(TrackMetadataCleanup.removeAlbumClutter(clean));
        }
        return TrackMetadataCleanup.normalizeWhitespace(clean);
    }

    private Pair<String, String> resolveTitleAndArtist(String rawTitle, String rawArtist) {
        String title = cleanTitle(rawTitle);
        String artist = cleanArtist(rawArtist);

        if (ScrobblingSettings.scrobblingParseTitle.getValue() && rawTitle != null) {
            String separator = " - ";
            final int separatorLength = separator.length();
            final int separatorIndex = rawTitle.indexOf(separator);
            if (separatorIndex > 0 && separatorIndex < rawTitle.length() - separatorLength) {
                String parsedArtist = cleanArtist(rawTitle.substring(0, separatorIndex).trim());
                String parsedTrack = cleanTitle(rawTitle.substring(separatorIndex + separatorLength).trim());
                if (!parsedArtist.isEmpty() && !parsedTrack.isEmpty()) {
                    title = parsedTrack;
                    artist = parsedArtist;
                }
            }
        }

        return new Pair<>(title, artist);
    }

    private static String applyCustomRegex(String input) {
        String customRegex = ScrobblingSettings.scrobblingCustomRegex.getValue();
        if (customRegex.isBlank()) return input;
        try {
            return input.replaceAll(customRegex, "");
        } catch (Exception ex) {
            Logger.printException(() -> "Error applying custom regex: " + customRegex, ex);
            return input;
        }
    }

    public void onSetMetadata(MediaMetadata metadata) {
        Utils.verifyOnMainThread();
        if (metadata == null) return;

        try {
            String songId = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID);
            String album = cleanAlbum(metadata.getString(MediaMetadata.METADATA_KEY_ALBUM));
            String rawTitle = metadata.getString(MediaMetadata.METADATA_KEY_TITLE);
            String rawArtist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST);

            Pair<String, String> resolved = resolveTitleAndArtist(rawTitle, rawArtist);
            String title = resolved.first;
            String artist = resolved.second;
            final int duration = (int) (metadata.getLong(MediaMetadata.METADATA_KEY_DURATION) / 1000);
            Bitmap artwork = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (artwork == null) artwork = metadata.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (title == null || title.isBlank() || artist == null || artist.isBlank()) {
                return;
            }

            // Check if it is a new song
            if (!title.equals(currentTitle) || !artist.equals(currentArtist)) {
                Logger.printDebug(() -> "new song detected: " + title + " - " + artist);
                stopTimers();
                songStarted = false;
                lbScrobbled = false;
                lfScrobbled = false;

                currentTitle = title;
                currentArtist = artist;
                currentAlbum = album;
                currentSongId = songId;
                currentDurationSeconds = duration;
                currentArtwork = artwork;

                if (isPlayerPlaying) {
                    onSongStart();
                }
            } else {
                // If it is the same song, but some metadata got updated (e.g. duration, album, songId)
                boolean updated = false;
                if (duration > currentDurationSeconds) {
                    currentDurationSeconds = duration;
                    updated = true;
                    Logger.printDebug(() -> "Updated duration for " + title + ": " + duration + "s");
                }
                if (album != null && !album.isBlank() && (currentAlbum == null || currentAlbum.isBlank())) {
                    currentAlbum = album;
                    updated = true;
                    Logger.printDebug(() -> "Updated album for " + title + ": " + album);
                }
                if (songId != null && !songId.isBlank() && (currentSongId == null || currentSongId.isBlank())) {
                    currentSongId = songId;
                    updated = true;
                    Logger.printDebug(() -> "Updated songId for " + title + ": " + songId);
                }

                if (updated && songStarted) {
                    if (isPlayerPlaying) {
                        // If playback is already active, check if we need to start/update the scrobble timers
                        // because they might have been skipped initially due to 0/invalid duration.
                        if (ScrobblingSettings.listenbrainzEnabled.getValue()) {
                            if (!lbScrobbled && lbRunnable == null && lbScrobbleTimerStartedAt == 0L) {
                                startListenBrainzTimer();
                            }
                            if (ScrobblingSettings.listenbrainzNowPlaying.getValue()) {
                                ListenBrainz.updateNowPlayingAsync(currentArtist, currentTitle, currentSongId,
                                        currentAlbum, currentDurationSeconds);
                            }
                        }
                        if (ScrobblingSettings.lastfmEnabled.getValue()) {
                            String sk = ScrobblingSettings.lastfmSessionKey.getValue();
                            if (!sk.isBlank()) {
                                if (!lfScrobbled && lfRunnable == null && lfScrobbleTimerStartedAt == 0L) {
                                    startLastFMTimer();
                                }
                                if (ScrobblingSettings.lastfmNowPlaying.getValue()) {
                                    LastFM.updateNowPlaying(sk, currentArtist, currentTitle, currentAlbum,
                                            currentDurationSeconds);
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception ex) {
            Logger.printException(() -> "onSetMetadata failure", ex);
        }
    }

    public void onSetPlaybackState(PlaybackState state) {
        Utils.verifyOnMainThread();
        if (state == null) return;
        isPlayerPlaying = state.getState() == PlaybackState.STATE_PLAYING;
        onPlayerStateChanged(isPlayerPlaying);
    }

    public void onLikeClicked(String serviceName, String videoId) {
        Utils.verifyOnMainThread();
        if (serviceName == null || videoId == null) return;
        Logger.printDebug(() -> "onLikeClicked - serviceName: " + serviceName + " videoId: " + videoId);

        // Check if Last.fm scrobbling and love-on-like are enabled
        if (!ScrobblingSettings.lastfmEnabled.getValue() || !ScrobblingSettings.lastfmLoveOnLike.getValue()) {
            return;
        }

        // We only care about the currently playing song
        if (currentSongId != null && !videoId.equals(currentSongId)) {
            return;
        }

        if (currentTitle == null || currentArtist == null) {
            return;
        }

        String sk = ScrobblingSettings.lastfmSessionKey.getValue();
        if (sk.isBlank()) {
            return;
        }

        if ("like/like".equals(serviceName)) {
            LastFM.love(sk, currentArtist, currentTitle);
        } else if ("like/removelike".equals(serviceName) || "like/dislike".equals(serviceName)) {
            LastFM.unlove(sk, currentArtist, currentTitle);
        }
    }


    private void onPlayerStateChanged(boolean isPlaying) {
        Utils.verifyOnMainThread();
        if (currentTitle == null || currentArtist == null) return;

        if (isPlaying) {
            if (!songStarted) {
                onSongStart();
            } else {
                onSongResume();
            }
        } else {
            onSongPause();
        }
    }

    private void onSongStart() {
        Utils.verifyOnMainThread();
        songStartedAtSeconds = System.currentTimeMillis() / 1000;
        songStarted = true;

        // ListenBrainz
        if (ScrobblingSettings.listenbrainzEnabled.getValue()) {
            startListenBrainzTimer();
            if (ScrobblingSettings.listenbrainzNowPlaying.getValue()) {
                ListenBrainz.updateNowPlayingAsync(currentArtist, currentTitle, currentSongId, currentAlbum,
                        currentDurationSeconds);
            }
        }

        // Last.fm
        if (ScrobblingSettings.lastfmEnabled.getValue()) {
            String sk = ScrobblingSettings.lastfmSessionKey.getValue();
            if (!sk.isBlank()) {
                startLastFMTimer();
                if (ScrobblingSettings.lastfmNowPlaying.getValue()) {
                    LastFM.updateNowPlaying(sk, currentArtist, currentTitle, currentAlbum, currentDurationSeconds);
                }
            }
        }
    }

    private void onSongResume() {
        // ListenBrainz
        if (ScrobblingSettings.listenbrainzEnabled.getValue() && !lbScrobbled && lbScrobbleRemainingMillis > 0) {
            cancelListenBrainzRunnable();
            lbScrobbleTimerStartedAt = System.currentTimeMillis();
            scheduleListenBrainzScrobble(lbScrobbleRemainingMillis);
        }

        // Last.fm
        if (ScrobblingSettings.lastfmEnabled.getValue() && !lfScrobbled && lfScrobbleRemainingMillis > 0) {
            String sk = ScrobblingSettings.lastfmSessionKey.getValue();
            if (!sk.isEmpty()) {
                cancelLastFMRunnable();
                lfScrobbleTimerStartedAt = System.currentTimeMillis();
                scheduleLastFMScrobble(lfScrobbleRemainingMillis);
            }
        }
    }

    private void onSongPause() {
        if (!songStarted) return;
        pauseTimers();
    }

    private void startListenBrainzTimer() {
        cancelListenBrainzRunnable();

        final int minSongDuration = SettingValues.intValue(ScrobblingSettings.listenbrainzMinSongDuration);
        if (currentDurationSeconds <= minSongDuration) {
            Logger.printDebug(() -> "DurationL " + currentDurationSeconds
                    + "s <= minimum: " + minSongDuration + "s, skipping scrobble");
            return;
        }

        final float delayPercent = SettingValues.intValue(ScrobblingSettings.listenbrainzDelayPercent) / 100.0f;
        final int delaySeconds = SettingValues.intValue(ScrobblingSettings.listenbrainzDelaySeconds);

        final long thresholdMs = (long) (currentDurationSeconds * 1000L * delayPercent);
        final long totalDelayMs = Math.min(thresholdMs, (long) delaySeconds * 1000L);

        final long elapsedMs = Math.max(0, System.currentTimeMillis() - (songStartedAtSeconds * 1000L));

        lbScrobbleRemainingMillis = totalDelayMs - elapsedMs;

        if (lbScrobbleRemainingMillis <= 0) {
            scrobbleListenBrainz();
            return;
        }

        if (isPlayerPlaying) {
            lbScrobbleTimerStartedAt = System.currentTimeMillis();
            scheduleListenBrainzScrobble(lbScrobbleRemainingMillis);
        } else {
            lbScrobbleTimerStartedAt = 0L;
        }
    }

    private void startLastFMTimer() {
        cancelLastFMRunnable();

        final int minSongDuration = SettingValues.intValue(ScrobblingSettings.lastfmMinSongDuration);
        if (currentDurationSeconds <= minSongDuration) {
            Logger.printDebug(() -> "Last.fm: duration " + currentDurationSeconds
                    + "s <= minimum " + minSongDuration + "s, skipping scrobble");
            return;
        }

        final float delayPercent = SettingValues.intValue(ScrobblingSettings.lastfmDelayPercent) / 100.0f;
        final int delaySeconds = SettingValues.intValue(ScrobblingSettings.lastfmDelaySeconds);

        final long thresholdMs = (long) (currentDurationSeconds * 1000L * delayPercent);
        final long totalDelayMs = Math.min(thresholdMs, (long) delaySeconds * 1000L);

        final long elapsedMs = Math.max(0, System.currentTimeMillis() - (songStartedAtSeconds * 1000L));

        lfScrobbleRemainingMillis = totalDelayMs - elapsedMs;

        if (lfScrobbleRemainingMillis <= 0) {
            scrobbleLastFM();
            return;
        }

        if (isPlayerPlaying) {
            lfScrobbleTimerStartedAt = System.currentTimeMillis();
            scheduleLastFMScrobble(lfScrobbleRemainingMillis);
        } else {
            lfScrobbleTimerStartedAt = 0L;
        }
    }

    private void pauseTimers() {
        // ListenBrainz
        cancelListenBrainzRunnable();
        if (lbScrobbleTimerStartedAt != 0L) {
            long elapsed = System.currentTimeMillis() - lbScrobbleTimerStartedAt;
            lbScrobbleRemainingMillis -= elapsed;
            if (lbScrobbleRemainingMillis < 0) {
                lbScrobbleRemainingMillis = 0;
            }
            lbScrobbleTimerStartedAt = 0L;
        }

        // Last.fm
        cancelLastFMRunnable();
        if (lfScrobbleTimerStartedAt != 0L) {
            final long elapsed = System.currentTimeMillis() - lfScrobbleTimerStartedAt;
            lfScrobbleRemainingMillis -= elapsed;
            if (lfScrobbleRemainingMillis < 0) {
                lfScrobbleRemainingMillis = 0;
            }
            lfScrobbleTimerStartedAt = 0L;
        }
    }

    private void stopTimers() {
        cancelListenBrainzRunnable();
        lbScrobbleRemainingMillis = 0L;
        lbScrobbleTimerStartedAt = 0L;

        cancelLastFMRunnable();
        lfScrobbleRemainingMillis = 0L;
        lfScrobbleTimerStartedAt = 0L;
    }

    private void scheduleListenBrainzScrobble(long delayMs) {
        lbRunnable = () -> {
            scrobbleListenBrainz();
            lbRunnable = null;
        };
        handler.postDelayed(lbRunnable, delayMs);
    }

    private void scheduleLastFMScrobble(long delayMs) {
        lfRunnable = () -> {
            scrobbleLastFM();
            lfRunnable = null;
        };
        handler.postDelayed(lfRunnable, delayMs);
    }

    private void cancelListenBrainzRunnable() {
        if (lbRunnable != null) {
            handler.removeCallbacks(lbRunnable);
            lbRunnable = null;
        }
    }

    private void cancelLastFMRunnable() {
        if (lfRunnable != null) {
            handler.removeCallbacks(lfRunnable);
            lfRunnable = null;
        }
    }

    private void scrobbleListenBrainz() {
        if (lbScrobbled) return;
        ListenBrainz.scrobbleAsync(currentArtist, currentTitle, songStartedAtSeconds,
                currentSongId, currentAlbum, currentDurationSeconds);
        lbScrobbled = true;
    }

    private void scrobbleLastFM() {
        if (lfScrobbled) return;
        String sk = ScrobblingSettings.lastfmSessionKey.getValue();
        if (!sk.isBlank()) {
            LastFM.scrobble(sk, currentArtist, currentTitle, currentAlbum,
                    currentDurationSeconds, songStartedAtSeconds);
        }
        lfScrobbled = true;
    }

    @Nullable
    public static String getEffectiveAlbum(String artist, String track, @Nullable String album) {
        if (album != null && !album.isBlank()) return album;
        if (!ScrobblingSettings.scrobblingGuessAlbum.getValue()) return null;
        return LastFM.fetchAlbum(artist, track);
    }

    /**
     * Safe to call from any thread.
     */
    public void runOnBackgroundThread(Runnable runnable) {
        executor.submit(runnable);
    }
}
