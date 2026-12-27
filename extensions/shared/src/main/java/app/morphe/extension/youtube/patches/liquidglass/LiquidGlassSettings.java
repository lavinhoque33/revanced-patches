/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6768
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.extension.youtube.patches.liquidglass;

import app.morphe.extension.shared.settings.preference.SeekBarPreference;
import app.morphe.extension.youtube.patches.general.GlassNavigationBar;
import app.morphe.extension.youtube.patches.general.GlassNavigationBar.GlassStyle;
import app.morphe.extension.youtube.settings.Settings;

/**
 * How the liquid glass navigation bar looks and what it does. The settings need a restart, so they are read once.
 */
public final class LiquidGlassSettings {

    /**
     * The tint with the default opacity, and the most tint.
     */
    static final float DEFAULT_TINT = 0.22f;
    static final float MAX_TINT = 0.78f;
    private static final int DEFAULT_OPACITY = Settings.NAVIGATION_BAR_GLASS_OPACITY.defaultValue;
    private static final int MAX_OPACITY = 100;

    /**
     * If the glass navigation bar is drawn as liquid glass.
     */
    public static final boolean ACTIVE = GlassNavigationBar.isEnabled()
            && Settings.NAVIGATION_BAR_GLASS_STYLE.get() == GlassStyle.LIQUID;

    public static final boolean DETACHED_SEARCH = ACTIVE && LiquidGlassNavBar.isTouchSupported()
            && Settings.NAVIGATION_BAR_LIQUID_GLASS_SEARCH.get();

    static final boolean HOLD_DRAG_TABS = ACTIVE && LiquidGlassNavBar.isTouchSupported()
            && Settings.NAVIGATION_BAR_LIQUID_GLASS_HOLD_DRAG.get();

    static final float TINT;
    static final float READABILITY_TINT;

    static {
        final int opacity = SeekBarPreference.clampToRange(Settings.NAVIGATION_BAR_GLASS_OPACITY);
        TINT = tint(opacity);
        READABILITY_TINT = readabilityTint(opacity);
    }

    private LiquidGlassSettings() {
    }

    /**
     * @param opacity The opacity of the glass navigation bar, from 0 to 100.
     * @return The tint of the glass, from 0, which is clear, to {@link #MAX_TINT}.
     */
    static float tint(int opacity) {
        if (opacity <= DEFAULT_OPACITY) return DEFAULT_TINT * opacity / DEFAULT_OPACITY;

        return DEFAULT_TINT + (MAX_TINT - DEFAULT_TINT) * (opacity - DEFAULT_OPACITY) / (MAX_OPACITY - DEFAULT_OPACITY);
    }

    /**
     * The glass is tinted more than the setting where its content would be hard to read. The added tint fades out
     * below the default of the setting, so glass without a tint is clear everywhere.
     *
     * @param opacity The opacity of the glass navigation bar, from 0 to 100.
     * @return How much of the added tint is used, from 0 to 1.
     */
    static float readabilityTint(int opacity) {
        return Math.min(1, (float) opacity / DEFAULT_OPACITY);
    }
}
