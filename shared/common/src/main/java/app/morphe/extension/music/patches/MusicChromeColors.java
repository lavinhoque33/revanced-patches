/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-25.
 */

package app.morphe.extension.music.patches;

import app.reseam.runtime.Export;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.View;

import java.lang.ref.WeakReference;

import androidx.annotation.Nullable;

import app.morphe.extension.music.patches.player.MusicPlayerLightTheme;
import app.morphe.extension.music.patches.utils.MusicLightTheme;
import app.morphe.extension.music.settings.NavigationBarSettings;
import app.morphe.extension.music.settings.PlayerSettings;
import app.morphe.extension.shared.utils.BaseThemeUtils;
import app.morphe.extension.shared.ui.glass.GlassCapsuleDrawable;

/** Foregrounds paired with the surfaces of Music's bottom navigation and miniplayer. */
public final class MusicChromeColors {
    private static final int MUTED_DARK = 0xFF505357;
    private static final int MUTED_LIGHT = 0xFFDADCE0;
    private static final float TEXT_CONTRAST = 4.5f;
    private static final int[][] PIVOT_STATES = {{android.R.attr.state_selected}, {}};
    private static final int[][] CONTROL_STATES = {{-android.R.attr.state_enabled}, {}};

    /** Suppresses trailing post-dismiss updates from restoring the previous album color. */
    private static final long MINIPLAYER_DISMISS_WINDOW_MS = 1500L;

    @Nullable
    private static volatile Integer lastMiniplayerColor;
    @Nullable
    private static volatile Integer initialCapturedMiniplayerColor;
    private static volatile WeakReference<View> navigationBarRef = new WeakReference<>(null);
    @Nullable
    private static volatile Integer defaultNavigationBarColor;
    private static volatile long miniplayerDismissWindowUntilMs;

    private MusicChromeColors() {
    }

    static ColorStateList pivotTint(int selected, int unselected) {
        return new ColorStateList(PIVOT_STATES, new int[]{selected, unselected});
    }

    static ColorStateList controlTint(int foreground) {
        final int disabled = (foreground & 0x00FFFFFF) | 0x61000000;
        return new ColorStateList(CONTROL_STATES, new int[]{disabled, foreground});
    }

    static int foreground(int surface) {
        if (contrast(surface, MusicLightTheme.FOREGROUND) >= TEXT_CONTRAST) {
            return MusicLightTheme.FOREGROUND;
        }
        return contrast(surface, Color.WHITE) >= TEXT_CONTRAST ? Color.WHITE : Color.BLACK;
    }

    static int secondary(int surface, int foreground) {
        final int muted = foreground == Color.WHITE ? MUTED_LIGHT : MUTED_DARK;
        if (contrast(surface, muted) >= TEXT_CONTRAST) return muted;

        // Keep as much distinction as the particular album/custom surface allows.
        final int softened = blend(foreground, muted, 0.5f);
        return contrast(surface, softened) >= TEXT_CONTRAST ? softened : foreground;
    }

    private static float contrast(int first, int second) {
        final float firstLuminance = Color.luminance(first);
        final float secondLuminance = Color.luminance(second);
        return (Math.max(firstLuminance, secondLuminance) + 0.05f)
                / (Math.min(firstLuminance, secondLuminance) + 0.05f);
    }

    /** Approximate the center fill of the shared glass capsule over the light browse surface. */
    static int glassSurface(int albumColor, float opacityScale, boolean lightTint) {
        if (albumColor == 0) return MusicLightTheme.SURFACE;

        final int tint = GlassCapsuleDrawable.toTintColor(albumColor);
        final int fill = lightTint ? blend(tint, Color.WHITE, 0.55f) : tint;
        return blend(MusicLightTheme.SURFACE, fill, Math.min(1f, (lightTint ? 0.44f : 0.54f) * opacityScale));
    }

    static int drawableSurface(@Nullable Drawable background, int fallback) {
        if (background instanceof ColorDrawable drawable) {
            return over(drawable.getColor(), fallback);
        }
        if (background instanceof GradientDrawable gradient) {
            ColorStateList color = gradient.getColor();
            if (color != null) return over(color.getDefaultColor(), fallback);
        }
        return fallback;
    }

    private static int over(int foreground, int background) {
        if (Color.alpha(foreground) == 255) return foreground;
        if (Color.alpha(foreground) == 0) return background;

        return blend(background, foreground, Color.alpha(foreground) / 255f);
    }

    private static int blend(int from, int to, float fraction) {
        final float remaining = 1f - fraction;
        return Color.rgb(Math.round(Color.red(from) * remaining + Color.red(to) * fraction),
                Math.round(Color.green(from) * remaining + Color.green(to) * fraction),
                Math.round(Color.blue(from) * remaining + Color.blue(to) * fraction));
    }
    @Export
    public static boolean changeMiniPlayerColor() {
        return PlayerSettings.changeMiniplayerColor.getValue()
                || (PlayerSettings.miniplayerGlass.getValue() && PlayerSettings.miniplayerGlassAlbumTint.getValue())
                || (NavigationBarSettings.navigationBarGlass.getValue() && NavigationBarSettings.navigationBarGlassAlbumTint.getValue());
    }

    /** Stores the resolved miniplayer color and immediately applies it to the navigation bar. */
    public static void setLastMiniplayerColor(int color) {
        if (SystemClock.uptimeMillis() < miniplayerDismissWindowUntilMs) return;

        final Integer initial = initialCapturedMiniplayerColor;
        if (initial == null) {
            initialCapturedMiniplayerColor = color;
            return;
        }

        if (color == initial) {
            if (lastMiniplayerColor == null) return;
            lastMiniplayerColor = null;
            final Integer defaultColor = defaultNavigationBarColor;
            if (defaultColor != null) postNavigationBarColor(defaultColor);
            return;
        }

        lastMiniplayerColor = color;
        applyToNavigationBar(color);
        notifyGlass();
    }

    /** Remembers the navigation bar and its theme color for immediate repainting. */
    @Export
    public static void registerNavigationBar(View view, int defaultColor) {
        navigationBarRef = new WeakReference<>(view);
        defaultNavigationBarColor = defaultColor;
    }

    /** Overrides the navigation bar background while miniplayer color matching is enabled. */
    @Export
    public static int overrideNavigationBarColor(int defaultColor) {
        if (NavigationBarSettings.navigationBarGlass.getValue()) return Color.TRANSPARENT;

        final Integer color = lastMiniplayerColor;
        return color != null && matchNavigationBarEnabled() ? color : defaultColor;
    }

    /** Clears the cached tint after the queue/miniplayer is dismissed. */
    @Export
    public static void onMiniplayerDismissed() {
        lastMiniplayerColor = null;
        if (MusicLightTheme.isEnabled()) MusicPlayerLightTheme.useSolidMiniplayerAlbumColor(false);
        miniplayerDismissWindowUntilMs = SystemClock.uptimeMillis() + MINIPLAYER_DISMISS_WINDOW_MS;
        final Integer defaultColor = defaultNavigationBarColor;
        if (defaultColor != null) postNavigationBarColor(defaultColor);
        notifyGlass();
    }

    private static void applyToNavigationBar(int color) {
        if (!matchNavigationBarEnabled()) return;
        postNavigationBarColor(color);
    }

    private static void postNavigationBarColor(int color) {
        View view = navigationBarRef.get();
        if (view != null) view.post(() -> view.setBackgroundColor(color));
    }

    private static boolean matchNavigationBarEnabled() {
        return PlayerSettings.changeMiniplayerColor.getValue()
                && PlayerSettings.changeNavigationBarColor.getValue()
                && !NavigationBarSettings.navigationBarGlass.getValue();
    }

    /** Returns the selected app theme when dynamic miniplayer color matching is disabled. */
    @Export
    public static int getMiniPlayerThemeColor() {
        if (MusicLightTheme.isEnabled()) {
            MusicPlayerLightTheme.useSolidMiniplayerAlbumColor(false);
            return BaseThemeUtils.getAppBackgroundColor();
        }
        return BaseThemeUtils.getThemeDarkColor();
    }

    @Nullable
    public static Integer getLastMiniplayerColor() {
        return lastMiniplayerColor;
    }

    private static void notifyGlass() {
        MusicGlassNavigationBar.onAlbumColorChanged();
        MusicGlassMiniplayer.onAlbumColorChanged();
    }

    /** Captures album tint independently of the solid miniplayer-color option. */
    @Export
    public static int resolveMiniplayerColor(int color) {
        if (PlayerSettings.miniplayerGlass.getValue() || NavigationBarSettings.navigationBarGlass.getValue()) {
            if (SystemClock.uptimeMillis() >= miniplayerDismissWindowUntilMs) {
                lastMiniplayerColor = color;
                applyToNavigationBar(color);
                notifyGlass();
            }
        } else {
            setLastMiniplayerColor(color);
        }
        if (PlayerSettings.changeMiniplayerColor.getValue() && !PlayerSettings.miniplayerGlass.getValue()) {
            if (MusicLightTheme.isEnabled()) MusicPlayerLightTheme.useSolidMiniplayerAlbumColor(true);
            return color;
        }
        return getMiniPlayerThemeColor();
    }

}
