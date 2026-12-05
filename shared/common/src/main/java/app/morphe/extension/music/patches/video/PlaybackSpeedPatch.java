// Modified by lavinhoque33, 2026-12-04.
package app.morphe.extension.music.patches.video;

import app.morphe.extension.music.settings.MusicSettingsStrings;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.music.settings.VideoSettings;
import static app.morphe.extension.shared.utils.Utils.showToastShort;

import app.morphe.extension.shared.utils.Logger;
import app.reseam.runtime.Export;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

@SuppressWarnings("unused")
public class PlaybackSpeedPatch {

    private static final float STOCK_SPEED = 1.0f;
    private static final Map<SpeedParametersPlayer, float[]> players =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static float settingSpeed() {
        return Math.max(25, Math.min(300, SettingValues.intValue(VideoSettings.playbackSpeed))) / 100f;
    }

    @Export
    public static void initializeExoPlayer(SpeedParametersPlayer player) {
        players.put(player, new float[]{STOCK_SPEED, STOCK_SPEED});
    }

    @Export
    public static float overridePlaybackSpeed(float speed) {
        float selected = settingSpeed();
        return selected == STOCK_SPEED ? speed : selected;
    }

    @Export
    public static float overridePlaybackPitch(float speed, float pitch) {
        return VideoSettings.playbackSpeedChangePitch.getValue() ? overridePlaybackSpeed(speed) : pitch;
    }

    /** Apply a changed setting to the live local players without waiting for another track. */
    @Export
    public static void setVideoTime(long time) {
        float speed = settingSpeed();
        float pitch = VideoSettings.playbackSpeedChangePitch.getValue() ? speed : STOCK_SPEED;
        ArrayList<SpeedParametersPlayer> changed = null;
        synchronized (players) {
            for (var entry : players.entrySet()) {
                SpeedParametersPlayer player = entry.getKey();
                float[] applied = entry.getValue();
                if (player == null || (applied[0] == speed && applied[1] == pitch)) continue;
                applied[0] = speed;
                applied[1] = pitch;
                if (changed == null) changed = new ArrayList<>();
                changed.add(player);
            }
        }
        if (changed == null) return;
        for (SpeedParametersPlayer player : changed) {
            player.patch_setPlaybackParameters(speed, pitch);
        }
    }

    @Export
    public static float getPlaybackSpeed(final float playbackSpeed) {
        try {
            return SettingValues.floatValue(VideoSettings.defaultPlaybackSpeed);
        } catch (Exception ex) {
            Logger.printException(() -> "Failed to getPlaybackSpeed", ex);
        }
        return playbackSpeed;
    }

    @Export
    public static void userSelectedPlaybackSpeed(final float playbackSpeed) {
        if (!VideoSettings.rememberPlaybackSpeedLastSelected.getValue())
            return;

        SettingValues.save(VideoSettings.defaultPlaybackSpeed, playbackSpeed);

        if (!VideoSettings.rememberPlaybackSpeedLastSelectedToast.getValue())
            return;

        showToastShort(MusicSettingsStrings.INSTANCE.revancedRememberPlaybackSpeedToast(playbackSpeed + "x"));
    }
}
