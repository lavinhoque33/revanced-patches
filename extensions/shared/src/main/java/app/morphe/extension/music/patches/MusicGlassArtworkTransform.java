/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavinhoque33, 2026-12-30.
 */

package app.morphe.extension.music.patches;

import android.view.View;

/** Tracks the glass correction separately from the transforms Music writes during a drag. */
final class MusicGlassArtworkTransform {
    private final MusicGlassTranslationShift x = new MusicGlassTranslationShift();
    private final MusicGlassTranslationShift y = new MusicGlassTranslationShift();
    private final MusicGlassTranslationShift scaleX = new MusicGlassTranslationShift();
    private final MusicGlassTranslationShift scaleY = new MusicGlassTranslationShift();

    void fit(View artwork, int[] card, int[] parent, int cardWidth, int cardHeight, int inset,
             int imageSize, boolean rtl, float alpha) {
        // Keep the image in its slot while the card dominates. Hand it back continuously as the player takes over.
        float fraction = Math.min(1f, alpha * 2f);
        float weight = fraction * fraction * (3f - 2f * fraction);
        int width = artwork.getWidth();
        int height = artwork.getHeight();
        float scale = Math.min(1f, (float) imageSize / height);
        float left = rtl ? cardWidth - inset - width * scale : inset;
        float top = (cardHeight - height * scale) / 2f;

        // Use the layout origin, not the previous frame's transformed bounds. The cover is outside the card
        // on some layouts, so its center moves independently even while the card is still fully visible.
        float targetX = card[0] - parent[0] + left - artwork.getLeft() - artwork.getPivotX() * (1f - scale);
        float targetY = card[1] - parent[1] + top - artwork.getTop() - artwork.getPivotY() * (1f - scale);

        artwork.setScaleX(blend(scaleX, artwork.getScaleX(), scale, weight));
        artwork.setScaleY(blend(scaleY, artwork.getScaleY(), scale, weight));
        artwork.setTranslationX(blend(x, artwork.getTranslationX(), targetX, weight));
        artwork.setTranslationY(blend(y, artwork.getTranslationY(), targetY, weight));
    }

    private static float blend(MusicGlassTranslationShift shift, float current, float target, float weight) {
        float nativeValue = shift.restore(current);
        return shift.shift(nativeValue, (target - nativeValue) * weight);
    }

    void restore(View artwork) {
        artwork.setScaleX(scaleX.restore(artwork.getScaleX()));
        artwork.setScaleY(scaleY.restore(artwork.getScaleY()));
        artwork.setTranslationX(x.restore(artwork.getTranslationX()));
        artwork.setTranslationY(y.restore(artwork.getTranslationY()));
    }
}
