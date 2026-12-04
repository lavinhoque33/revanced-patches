/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3659
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-03.
 */

package app.morphe.extension.shared.spoof;

import static app.morphe.extension.shared.patches.AppCheckPatch.IS_YOUTUBE_MUSIC;

import android.app.Activity;

import androidx.annotation.GuardedBy;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import app.morphe.extension.music.settings.MiscellaneousSettings;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.settings.SharedSettingsStrings;
import app.morphe.extension.shared.settings.SpoofWarningSettings;
import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.settings.LiveChatTranslationSettings;
import app.reseam.runtime.ChoiceValue;

/** Offers a selectable fallback when the preferred client fails on several distinct videos. */
public final class PreferredClientCheck {
    private static final int FAILED_VIDEOS_THRESHOLD = 3;
    private static final long REMINDER_INTERVAL = TimeUnit.HOURS.toMillis(1);

    @GuardedBy("PreferredClientCheck.class")
    private static final Set<String> failedVideoIds = new HashSet<>();

    private PreferredClientCheck() {}

    static ChoiceValue clientSetting() {
        return IS_YOUTUBE_MUSIC ? MiscellaneousSettings.spoofVideoStreamsClientType
                : LiveChatTranslationSettings.spoofVideoStreamsClientType;
    }

    public static synchronized void onStreamsFetched(String videoId, boolean preferredWorked,
                                                     ClientType workingClient) {
        if (preferredWorked) {
            failedVideoIds.clear();
        } else if (SpoofWarningSettings.spoofVideoStreamsClientFailingDialog.getValue()) {
            failedVideoIds.add(videoId);
            if (failedVideoIds.size() == FAILED_VIDEOS_THRESHOLD) {
                failedVideoIds.clear();
                Utils.runOnMainThreadDelayed(() -> showDialogIfDue(workingClient), 100);
            }
        }
    }

    private static void showDialogIfDue(ClientType workingClient) {
        // TV device and DASH fallbacks are internal and cannot be picked in settings.
        boolean selectable = switch (workingClient) {
            case TV_SABR, VISIONOS_1_02 -> true;
            case ANDROID_CREATOR -> !IS_YOUTUBE_MUSIC;
            case ANDROID_MUSIC_NO_SDK, ANDROID_MUSIC_REEL -> IS_YOUTUBE_MUSIC;
            default -> false;
        };
        Activity activity = Utils.getActivity();
        if (!selectable || activity == null || activity.isFinishing() || activity.isDestroyed()
                || !SpoofWarningSettings.spoofVideoStreamsClientFailingDialog.getValue()) return;

        ChoiceValue setting = clientSetting();
        ClientType selected = SettingValues.enumValue(setting, ClientType.class);
        if (workingClient == selected) return;

        var lastShown = SpoofWarningSettings.spoofVideoStreamsClientFailingDialogLastShown;
        long now = System.currentTimeMillis();
        long last = SettingValues.longValue(lastShown);
        if (now >= last && now - last < REMINDER_INTERVAL) return;

        SharedSettingsStrings strings = SharedSettingsStrings.INSTANCE;
        CustomDialog.create(activity, strings.getSpoofVideoStreamsClientFailingDialogTitle(),
                String.format(strings.getSpoofVideoStreamsClientFailingDialogMessage(),
                        selected.friendlyName, workingClient.friendlyName),
                null, strings.getSpoofVideoStreamsClientFailingDialogSwitch(), () -> {
                    SettingValues.save(setting, workingClient);
                    Utils.restartApp(activity);
                }, () -> {}, null, null, true).first.show();
        SettingValues.save(lastShown, now);
    }
}
