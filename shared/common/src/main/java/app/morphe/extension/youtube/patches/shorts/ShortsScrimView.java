/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-03
 */

package app.morphe.extension.youtube.patches.shorts;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;

import app.morphe.extension.youtube.settings.ShortsSettings;
import app.reseam.runtime.Reseam;
import app.reseam.runtime.Settings;

/** A drawing-only switch for the native, background-only Shorts scrims. */
public final class ShortsScrimView extends View implements Settings.OnChangeListener {
    private boolean hideDimming;

    public ShortsScrimView(Context context) {
        super(context);
    }

    public ShortsScrimView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        settings().addOnChangeListener(this);
        updateDimming();
    }

    @Override
    protected void onDetachedFromWindow() {
        settings().removeOnChangeListener(this);
        super.onDetachedFromWindow();
    }

    @Override
    public void onChanged(String key) {
        if (key == null || ShortsSettings.hideShortsDimming.getKey().equals(key)) updateDimming();
    }

    private static Settings settings() {
        return Reseam.bundle(ShortsSettings.hideShortsDimming.getBundle()).getSettings();
    }

    private void updateDimming() {
        boolean hide = ShortsSettings.hideShortsDimming.getValue();
        if (hideDimming != hide) {
            hideDimming = hide;
            invalidate();
        }
    }

    @Override
    public void draw(Canvas canvas) {
        // Keep native visibility, hit testing, dimensions and drawable state unchanged.
        if (!hideDimming) super.draw(canvas);
    }
}
