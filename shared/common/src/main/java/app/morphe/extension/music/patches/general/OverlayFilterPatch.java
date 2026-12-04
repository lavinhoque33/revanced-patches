/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-18.
 */

package app.morphe.extension.music.patches.general;

import static android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND;

import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.Window;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import app.morphe.extension.music.settings.PlayerSettings;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Export;
import app.reseam.runtime.Settings;

@SuppressWarnings("unused")
public final class OverlayFilterPatch {
    /** Only restore the bit for windows where this patch cleared it. Accessed on the UI thread. */
    private static final Set<Window> windowsWithSuppressedDim = Collections.newSetFromMap(new WeakHashMap<>());

    /**
     * Injection point. Called with the dialog of a bottom sheet or a player menu once its window attributes are set.
     */
    @Export
    public static void updateDialogDim(Dialog dialog) {
        if (dialog != null) updateWindowDim(dialog.getWindow());
    }

    static void updateWindowDim(Window window) {
        if (window == null) return;

        if (PlayerSettings.hideOverlayFilter.getValue()) {
            if ((window.getAttributes().flags & FLAG_DIM_BEHIND) != 0) {
                windowsWithSuppressedDim.add(window);
                window.clearFlags(FLAG_DIM_BEHIND);
            }
        } else if (windowsWithSuppressedDim.remove(window)) {
            window.addFlags(FLAG_DIM_BEHIND);
        }
    }

    /**
     * Injection point. Replaces the drawPaint call of the contextual menu scrim.
     */
    @Export
    public static void drawMenuScrim(Canvas canvas, Paint paint) {
        if (!PlayerSettings.hideOverlayFilter.getValue()) {
            canvas.drawPaint(paint);
        }
    }

    /**
     * Injection point. Called with the scrim view of the player controls when it is found.
     */
    @Export
    public static void trackPlayerScrim(View view) {
        if (view == null) return;

        PlayerScrim scrim = new PlayerScrim(view);
        view.addOnAttachStateChangeListener(scrim);
        if (view.isAttachedToWindow()) {
            scrim.onViewAttachedToWindow(view);
        } else {
            scrim.updateBackground();
        }
    }

    private static final class PlayerScrim implements View.OnAttachStateChangeListener {
        private final View view;
        private final Settings.OnChangeListener settingListener = this::onSettingChanged;
        private Drawable hiddenBackground;

        PlayerScrim(View view) {
            this.view = view;
        }

        @Override
        public void onViewAttachedToWindow(View attached) {
            SettingValues.settings().addOnChangeListener(settingListener);
            updateBackground();
        }

        @Override
        public void onViewDetachedFromWindow(View detached) {
            SettingValues.settings().removeOnChangeListener(settingListener);
        }

        private void onSettingChanged(String key) {
            if (PlayerSettings.hidePlayerOverlayFilter.getKey().equals(key)) {
                // The settings screen can store the value after this listener ran, so read it afterwards.
                Utils.runOnMainThread(this::updateBackground);
            }
        }

        private void updateBackground() {
            Drawable background = view.getBackground();
            if (PlayerSettings.hidePlayerOverlayFilter.getValue()) {
                if (background != null) {
                    hiddenBackground = background;
                    view.setBackground(null);
                }
            } else if (hiddenBackground != null) {
                if (background == null) view.setBackground(hiddenBackground);
                hiddenBackground = null;
            }
        }
    }
}
