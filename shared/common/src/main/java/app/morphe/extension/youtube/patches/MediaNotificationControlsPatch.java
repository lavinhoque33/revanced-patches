/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/1322
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.extension.youtube.patches;

import java.util.Locale;

import app.reseam.runtime.Export;


import android.media.session.PlaybackState;

import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceType;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.settings.PlayerSettings;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;

@SuppressWarnings("unused")
public class MediaNotificationControlsPatch {

    private static final boolean HIDE_NOTIFICATIONS_MEDIA_SEEKBAR =
            PlayerSettings.disableNotificationMediaSeekbar.getValue();
    private static final boolean HIDE_NOTIFICATION_MEDIA_PREV_NEXT =
            PlayerSettings.hideNotificationMediaPrevNext.getValue();
    private static final boolean SEEK_NOTIFICATION_MEDIA_PREV_NEXT =
            !HIDE_NOTIFICATION_MEDIA_PREV_NEXT && PlayerSettings.seekNotificationMediaPrevNext.getValue();

    /**
     * Maximum seek length, in seconds.
     */
    private static final int SEEK_LENGTH_MAXIMUM = 3600;

    private static int previousTitleId;
    private static int nextTitleId;

    /**
     * Injection point.
     * <p>
     * Android 12 and lower build the media notification buttons from the notification actions,
     * not from the playback state actions. Skipping the previous/next actions removes the buttons
     * instead of leaving non-functional ones on the notification and lock screen.
     *
     * @param titleId String resource id of the action title.
     * @return If the notification action should not be added.
     */
    @Export
    public static boolean hideNotificationAction(int titleId) {
        if (!HIDE_NOTIFICATION_MEDIA_PREV_NEXT) {
            return false;
        }

        try {
            if (previousTitleId == 0) {
                previousTitleId = ResourceUtils.getIdentifier(ResourceType.STRING, "playback_control_previous");
                nextTitleId = ResourceUtils.getIdentifier(ResourceType.STRING, "playback_control_next");
            }

            return titleId != 0 && (titleId == previousTitleId || titleId == nextTitleId);
        } catch (Exception ex) {
            Logger.printException(() -> "hideNotificationAction failure", ex);
        }

        return false;
    }

    /**
     * Injection point.
     *
     * @return If Previous and Next should rewind and fast forward the current video
     *         instead of changing videos.
     */
    @Export
    public static boolean seekInsteadOfSkip() {
        return SEEK_NOTIFICATION_MEDIA_PREV_NEXT;
    }

    /**
     * Injection point.
     *
     * @param seekLength Relative seek of the media session fast forward (positive)
     *                   or rewind (negative) action, in milliseconds.
     * @return The seek length to use, in milliseconds.
     */
    @Export
    public static long getSeekLength(long seekLength) {
        if (!SEEK_NOTIFICATION_MEDIA_PREV_NEXT) {
            return seekLength;
        }

        try {
            final boolean fastForward = seekLength > 0;
            var setting = fastForward
                    ? PlayerSettings.seekNotificationMediaFastForwardLength
                    : PlayerSettings.seekNotificationMediaRewindLength;

            int seconds = SettingValues.intValue(setting);
            if (seconds < 1 || seconds > SEEK_LENGTH_MAXIMUM) {
                Utils.showToastLong(String.format(Locale.getDefault(),
                        YouTubeSettingsStrings.INSTANCE.getSeekNotificationMediaLengthInvalid(), SEEK_LENGTH_MAXIMUM));
                setting.setValue(setting.getDefault());
                seconds = SettingValues.intDefault(setting);
            }

            final long millis = seconds * 1000L;
            return fastForward ? millis : -millis;
        } catch (Exception ex) {
            Logger.printException(() -> "getSeekLength failure", ex);
        }

        return seekLength;
    }

    /**
     * Injection point.
     */
    @Export
    public static PlaybackState changePlaybackState(PlaybackState state) {
        try {
            if (HIDE_NOTIFICATIONS_MEDIA_SEEKBAR || HIDE_NOTIFICATION_MEDIA_PREV_NEXT
                    || SEEK_NOTIFICATION_MEDIA_PREV_NEXT) {
                long filtered = state.getActions();

                if (HIDE_NOTIFICATIONS_MEDIA_SEEKBAR) {
                    filtered &= ~PlaybackState.ACTION_SEEK_TO;
                }
                if (HIDE_NOTIFICATION_MEDIA_PREV_NEXT) {
                    filtered &= ~PlaybackState.ACTION_SKIP_TO_NEXT;
                    filtered &= ~PlaybackState.ACTION_SKIP_TO_PREVIOUS;
                }
                if (SEEK_NOTIFICATION_MEDIA_PREV_NEXT) {
                    // Media buttons are only delivered if the action is available,
                    // and there may be no previous or next video to skip to.
                    filtered |= PlaybackState.ACTION_SKIP_TO_NEXT;
                    filtered |= PlaybackState.ACTION_SKIP_TO_PREVIOUS;
                }

                return new PlaybackState.Builder(state).setActions(filtered).build();
            }
        } catch (Exception ex) {
            Logger.printException(() -> "changePlaybackState failure", ex);
        }

        return state;
    }
}
