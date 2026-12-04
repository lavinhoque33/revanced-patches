/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/1322
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Ported to RVX by lavinhoque33, 2026-10-16.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.extension.music.patches.misc;

import android.media.session.PlaybackState;

import app.morphe.extension.music.settings.PlayerSettings;
import app.morphe.extension.shared.utils.Logger;
import app.reseam.runtime.Export;

@SuppressWarnings("unused")
public class MediaNotificationControlsPatch {

    private static final boolean HIDE_NOTIFICATIONS_MEDIA_SEEKBAR =
            PlayerSettings.disableNotificationMediaSeekbar.getValue();
    private static final boolean HIDE_NOTIFICATION_MEDIA_PREV_NEXT =
            PlayerSettings.hideNotificationMediaPrevNext.getValue();

    /**
     * Injection point.
     */
    @Export
    public static PlaybackState changePlaybackState(PlaybackState state) {
        try {
            if (HIDE_NOTIFICATIONS_MEDIA_SEEKBAR || HIDE_NOTIFICATION_MEDIA_PREV_NEXT) {
                long filtered = state.getActions();

                if (HIDE_NOTIFICATIONS_MEDIA_SEEKBAR) {
                    filtered &= ~PlaybackState.ACTION_SEEK_TO;
                }
                if (HIDE_NOTIFICATION_MEDIA_PREV_NEXT) {
                    filtered &= ~PlaybackState.ACTION_SKIP_TO_NEXT;
                    filtered &= ~PlaybackState.ACTION_SKIP_TO_PREVIOUS;
                }

                return new PlaybackState.Builder(state).setActions(filtered).build();
            }
        } catch (Exception ex) {
            Logger.printException(() -> "changePlaybackState failure", ex);
        }

        return state;
    }
}
