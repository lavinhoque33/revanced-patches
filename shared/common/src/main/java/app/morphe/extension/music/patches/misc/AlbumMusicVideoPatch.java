// Modified by lavinhoque33, 2026-12-04.
package app.morphe.extension.music.patches.misc;

import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.music.settings.MiscellaneousSettings;
import android.view.View;

import androidx.annotation.GuardedBy;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

import app.morphe.extension.music.patches.misc.requests.PlaylistRequest;
import app.morphe.extension.music.patches.lyrics.LyricsManager;
import app.morphe.extension.music.shared.VideoInformation;
import app.morphe.extension.music.utils.VideoUtils;
import app.morphe.extension.shared.utils.Logger;
import app.reseam.runtime.Export;

@SuppressWarnings("unused")
public class AlbumMusicVideoPatch {

    public enum RedirectType {
        REDIRECT,
        ON_CLICK,
        ON_LONG_CLICK
    }

    private static final RedirectType REDIRECT_TYPE =
            SettingValues.enumValue(MiscellaneousSettings.disableMusicVideoInAlbumRedirectType, RedirectType.class);

    private static final boolean DISABLE_MUSIC_VIDEO_IN_ALBUM =
            MiscellaneousSettings.disableMusicVideoInAlbum.getValue();

    private static final boolean REDIRECT = REDIRECT_TYPE == RedirectType.REDIRECT;

    private static final boolean ON_CLICK = REDIRECT_TYPE == RedirectType.ON_CLICK;

    private static final boolean ON_LONG_CLICK = REDIRECT_TYPE == RedirectType.ON_LONG_CLICK;

    private static final String YOUTUBE_MUSIC_ALBUM_PREFIX = "OLAK";

    private static volatile boolean isVideoLaunched = false;

    private record ResolvedSong(PlaylistRequest request, PlaylistRequest.Song song) {}

    /** Album metadata keyed by the music-video id the player exposes. */
    @GuardedBy("itself")
    private static final Map<String, ResolvedSong> lastSongs = new LinkedHashMap<>() {
        private static final int NUMBER_OF_LAST_VIDEO_IDS_TO_TRACK = 10;

        @Override
        protected boolean removeEldestEntry(Map.Entry eldest) {
            return size() > NUMBER_OF_LAST_VIDEO_IDS_TO_TRACK;
        }
    };

    /**
     * Injection point.
     */
    @Export
    public static void newPlayerResponse(@NonNull String videoId, @NonNull String playlistId, final int playlistIndex) {
        if (!DISABLE_MUSIC_VIDEO_IN_ALBUM) {
            return;
        }
        if (!playlistId.startsWith(YOUTUBE_MUSIC_ALBUM_PREFIX)) {
            return;
        }
        // Several album videos can report the same index; the video ID identifies the recording.
        PlaylistRequest.fetchRequestIfNeeded(videoId, playlistId);
    }

    /**
     * Injection point.
     */
    @Export
    public static void newVideoLoaded(@NonNull String videoId) {
        if (!DISABLE_MUSIC_VIDEO_IN_ALBUM) {
            return;
        }
        checkVideo(videoId);
    }

    private static void checkVideo(@NonNull String videoId) {
        try {
            PlaylistRequest request = PlaylistRequest.getRequestForVideoId(videoId);
            if (request == null) {
                return;
            }
            synchronized (lastSongs) {
                ResolvedSong resolved = lastSongs.get(videoId);
                if (resolved != null && resolved.request() == request) return;
            }
            PlaylistRequest.Song song = request.getSong();
            if (song == null || song.getVideoId().isEmpty()) {
                Logger.printDebug(() -> "Official song not found, videoId: " + videoId);
                return;
            }
            String songId = song.getVideoId();
            boolean changed;
            synchronized (lastSongs) {
                if (PlaylistRequest.getRequestForVideoId(videoId) != request) return;
                ResolvedSong previous = lastSongs.put(videoId, new ResolvedSong(request, song));
                changed = previous == null || !previous.song().getVideoId().equals(songId);
            }
            LyricsManager.onAlbumSongResolved(videoId);
            if (changed) {
                Logger.printDebug(() -> "Official song found, videoId: " + videoId + ", songId: " + songId);
                if (REDIRECT && !AutoSongVersionPatch.shouldPlaySongVersions()) {
                    openMusic(songId);
                }
            }
        } catch (Exception ex) {
            Logger.printException(() -> "check failure", ex);
        }
    }

    /**
     * Returns album metadata already resolved for a music-video id.
     *
     * <p>The lyrics manager uses this non-blocking accessor on the main thread. The request itself
     * is resolved by {@link #checkVideo(String)} before this method is called.
     */
    @Nullable
    public static PlaylistRequest.Song getSong(@NonNull String videoId) {
        synchronized (lastSongs) {
            ResolvedSong resolved = lastSongs.get(videoId);
            return resolved != null && PlaylistRequest.getRequestForVideoId(videoId) == resolved.request()
                    ? resolved.song() : null;
        }
    }

    /**
     * Injection point.
     */
    @Export
    public static boolean openMusic() {
        if (DISABLE_MUSIC_VIDEO_IN_ALBUM && ON_CLICK) {
            try {
                String videoId = VideoInformation.getVideoId();
                PlaylistRequest.Song song = getSong(videoId);
                if (song != null) {
                    openMusic(song.getVideoId());
                    return true;
                }
            } catch (Exception ex) {
                Logger.printException(() -> "openMusic failure", ex);
            }
        }
        return false;
    }

    private static void openMusic(@NonNull String songId) {
        try {
            VideoUtils.runOnMainThreadDelayed(() -> {
                isVideoLaunched = true;
                VideoUtils.openInYouTubeMusic(songId);
                VideoUtils.runOnMainThreadDelayed(() -> isVideoLaunched = false, 3000);
            }, 1500);

        } catch (Exception ex) {
            Logger.printException(() -> "openMusic failure", ex);
        }
    }

    /**
     * Injection point.
     */
    @Export
    public static void setAudioVideoSwitchToggleOnLongClickListener(View view) {
        if (DISABLE_MUSIC_VIDEO_IN_ALBUM && ON_LONG_CLICK) {
            view.setOnLongClickListener(v -> {
                try {
                    String videoId = VideoInformation.getVideoId();
                    PlaylistRequest.Song song = getSong(videoId);
                    if (song != null) openMusic(song.getVideoId());
                } catch (Exception ex) {
                    Logger.printException(() -> "onLongClickListener failure", ex);
                }
                return true;
            });
        }
    }

    /**
     * Injection point.
     */
    @Export
    public static boolean hideSnackBar() {
        return DISABLE_MUSIC_VIDEO_IN_ALBUM && isVideoLaunched;
    }

}
