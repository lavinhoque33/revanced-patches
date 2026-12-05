package app.morphe.extension.youtube.patches.player;

import app.morphe.extension.youtube.settings.PlayerButtonsSettings;
import android.view.View;

import app.morphe.extension.shared.utils.ResourceUtils;
import app.reseam.runtime.Export;

@SuppressWarnings("unused")
public final class PlayerCastButtonPatch {

    private PlayerCastButtonPatch() {
    }

    private static final class CastLayout {
        private static final int ID = ResourceUtils.getLayoutIdentifier("player_cast_media_route_button");
    }

    @Export
    public static void markPlayerCastButton(View view) {
        int id = CastLayout.ID;
        if (id == 0) return;
        view.setTag(id, Boolean.TRUE);
        if (PlayerButtonsSettings.hidePlayerCastButton.getValue()) view.setVisibility(View.GONE);
    }

    // The toolbar uses the same MediaRouteButton class. Its state must remain native.
    @Export
    public static int hideCastButton(View view, int original) {
        int id = CastLayout.ID;
        return id != 0 && PlayerButtonsSettings.hidePlayerCastButton.getValue()
                && Boolean.TRUE.equals(view.getTag(id)) ? View.GONE : original;
    }

    /**
     * Injection point.
     */
    @Export
    public static boolean getCastButtonOverride(boolean original) {
        if (PlayerButtonsSettings.hidePlayerCastButton.getValue()) {
            return false;
        }

        return original;
    }
}
