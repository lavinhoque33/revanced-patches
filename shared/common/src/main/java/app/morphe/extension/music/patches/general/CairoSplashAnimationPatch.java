package app.morphe.extension.music.patches.general;

import app.morphe.extension.shared.patches.CustomBrandingPatch;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Export;

import app.morphe.extension.music.settings.GeneralSettings;

@SuppressWarnings("unused")
public class CairoSplashAnimationPatch {

    @Export
    public static boolean disableCairoSplashAnimation(boolean original) {
        return original
                && !GeneralSettings.disableCairoSplashAnimation.getValue()
                && !CustomBrandingPatch.isCustomSplashSelected(Utils.getContext());
    }
}
