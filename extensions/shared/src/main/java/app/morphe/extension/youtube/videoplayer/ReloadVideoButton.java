package app.morphe.extension.youtube.videoplayer;

import android.view.View;

import androidx.annotation.Nullable;

import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.ReloadVideoPatch;
import app.morphe.extension.youtube.settings.Settings;
import app.morphe.extension.youtube.shared.PlayerControlButton;
import app.morphe.extension.youtube.shared.PlayerControlsVisibility;
import app.morphe.extension.youtube.shared.RootView;
import kotlin.Unit;

@SuppressWarnings("unused")
public class ReloadVideoButton {
    @Nullable
    private static PlayerControlButton instance;

    static {
        // The fullscreen button reports bottom-row layout changes, not the end of the top controls' fade.
        PlayerControlsVisibility.getOnChange().addObserver(state -> {
            if (state == PlayerControlsVisibility.PLAYER_CONTROLS_VISIBILITY_WILL_HIDE
                    || state == PlayerControlsVisibility.PLAYER_CONTROLS_VISIBILITY_HIDDEN) {
                Utils.runOnMainThreadNowOrLater(() -> {
                    if (PlayerControlsVisibility.getCurrent() != state) return;

                    setVisibility(false, state == PlayerControlsVisibility.PLAYER_CONTROLS_VISIBILITY_WILL_HIDE);
                });
            }
            return Unit.INSTANCE;
        });
    }

    /**
     * Injection point.
     */
    public static void initializeButton(View controlsView) {
        try {
            instance = new PlayerControlButton(
                    controlsView,
                    "morphe_reload_video_button",
                    false,
                    () -> Settings.RELOAD_VIDEO.get() && !RootView.isAdProgressTextVisible(),
                    v -> ReloadVideoPatch.reloadVideo(),
                    null
            );
            instance.setTopActionIcon("morphe_reload_video");
        } catch (Exception ex) {
            Logger.printException(() -> "initialize failure", ex);
        }
    }

    /**
     * Injection point.
     */
    public static void setVisibilityNegatedImmediate() {
        // A motion event after the controls disappeared must not start another fade.
        if (PlayerControlsVisibility.getCurrent() == PlayerControlsVisibility.PLAYER_CONTROLS_VISIBILITY_HIDDEN) {
            setVisibilityImmediate(false);
        }
    }

    /**
     * Injection point.
     */
    public static void setVisibilityImmediate(boolean visible) {
        if (instance != null) instance.setVisibilityImmediate(visible);
    }

    /**
     * Injection point.
     */
    public static void setVisibility(boolean visible, boolean animated) {
        if (instance != null) instance.setVisibility(visible, animated);
    }
}
