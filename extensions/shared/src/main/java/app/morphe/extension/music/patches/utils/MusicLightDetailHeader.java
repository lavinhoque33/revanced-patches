/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-11-30.
 * Modified by lavinhoque33, 2026-11-28.
 * Written by lavinhoque33, 2026-11-26.
 */

package app.morphe.extension.music.patches.utils;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ImageButton;
import android.widget.ImageView;

import app.morphe.extension.shared.utils.ResourceUtils;

/** Foreground roles for the stock dark scrim, not the light surface underneath the track list. */
public final class MusicLightDetailHeader {
    static final int PRIMARY = 0xFFF1F1F1;
    private static final int SECONDARY = 0xFFAAAAAA;
    private static final String HEADER = "music_page_header.eml";

    private MusicLightDetailHeader() {
    }

    static boolean isCoverHeader(StringBuilder path) {
        return path != null && (path.indexOf(HEADER) == 0 || path.indexOf("|" + HEADER) >= 0)
                && path.indexOf("|play_button.") < 0;
    }

    static CharSequence styleText(CharSequence original) {
        if (original instanceof Spanned spanned) {
            ForegroundColorSpan[] colors = spanned.getSpans(0, spanned.length(), ForegroundColorSpan.class);
            if (colors.length != 0) return restoreTextColors(spanned, colors);
        }

        SpannableString text = new SpannableString(original);
        text.setSpan(new ForegroundColorSpan(PRIMARY), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    private static CharSequence restoreTextColors(Spanned original, ForegroundColorSpan[] colors) {
        SpannableString text = null;
        for (ForegroundColorSpan span : colors) {
            int color = switch (span.getForegroundColor()) {
                case 0xFF000000, MusicLightTheme.FOREGROUND -> PRIMARY;
                case 0xFF606060, 0xFF41464C -> SECONDARY;
                default -> 0;
            };
            if (color == 0) continue;

            if (text == null) text = new SpannableString(original);
            text.removeSpan(span);
            text.setSpan(new ForegroundColorSpan(color),
                    original.getSpanStart(span), original.getSpanEnd(span), original.getSpanFlags(span));
        }
        return text == null ? original : text;
    }

    /** Text on a dark artwork scrim elsewhere (Home photo cards): only the stock dark spans change role. */
    static CharSequence styleScrimText(CharSequence original) {
        if (!(original instanceof Spanned spanned)) return original;

        ForegroundColorSpan[] colors = spanned.getSpans(0, spanned.length(), ForegroundColorSpan.class);
        return colors.length == 0 ? original : restoreTextColors(spanned, colors);
    }

    /** Only named action glyphs, never a cover, an avatar, a gradient, or the primary Play button. */
    public static Drawable styleGlyph(String asset, Drawable drawable) {
        if (drawable == null || asset == null || !asset.contains("_vd_theme_")
                || !(asset.startsWith("yt_") || asset.equals("quantum_ic_comment_vd_theme_24"))) {
            return drawable;
        }
        if (asset.contains("_shuffle_") || asset.contains("_download_") || asset.contains("_bookmark_")
                || asset.contains("_text_bubble_") || asset.contains("_comment_") || asset.contains("_share_")
                || asset.contains("_more_") || asset.contains("_library_add_") || asset.contains("_add_to_")) {
            Drawable tinted = drawable.mutate();
            tinted.setColorFilter(asset.contains("_shuffle_") ? GlyphTints.SHUFFLE : GlyphTints.ACTION);
            return tinted;
        }
        return drawable;
    }

    static void bindHeader(ViewGroup elements) {
        ToolbarTint tint = new ToolbarTint();
        HeaderFade fade = new HeaderFade();
        elements.addOnAttachStateChangeListener(tint);
        elements.addOnAttachStateChangeListener(fade);
        if (elements.isAttachedToWindow()) {
            tint.onViewAttachedToWindow(elements);
            fade.onViewAttachedToWindow(elements);
        }
    }

    private static final class GlyphTints {
        private static final PorterDuffColorFilter ACTION =
                new PorterDuffColorFilter(PRIMARY, PorterDuff.Mode.SRC_IN);
        private static final PorterDuffColorFilter SHUFFLE =
                new PorterDuffColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
    }

    /** Native menu items use the Light XML tint. Change it only while the cover is behind the toolbar. */
    private static final class ToolbarTint implements View.OnAttachStateChangeListener,
            ViewTreeObserver.OnGlobalLayoutListener, ViewTreeObserver.OnPreDrawListener {
        private static final ColorStateList OVER_COVER = ColorStateList.valueOf(PRIMARY);
        private static final ColorStateList OVER_SURFACE = ColorStateList.valueOf(MusicLightTheme.FOREGROUND);
        private static final int COLLAPSING_TOOLBAR = ResourceUtils.getIdIdentifier("detail_page_collapsing_toolbar");
        private static final int TOOLBAR = ResourceUtils.getIdIdentifier("detail_page_toolbar");
        private static final int TOOLBAR_GLYPH = ResourceUtils.getIdIdentifier("top_bar_menu_item_image_view");

        private ViewGroup toolbar;
        private ColorStateList applied;

        @Override
        public void onViewAttachedToWindow(View elements) {
            if (!(elements.getParent() instanceof View header) || !(header.getParent() instanceof View parent)
                    || parent.getId() != COLLAPSING_TOOLBAR
                    || !(parent.findViewById(TOOLBAR) instanceof ViewGroup group)) return;

            toolbar = group;
            ViewTreeObserver observer = group.getViewTreeObserver();
            observer.addOnGlobalLayoutListener(this);
            observer.addOnPreDrawListener(this);
        }

        @Override
        public void onViewDetachedFromWindow(View elements) {
            if (toolbar == null) return;

            ViewTreeObserver observer = toolbar.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.removeOnGlobalLayoutListener(this);
                observer.removeOnPreDrawListener(this);
            }
            tintIcons(toolbar, OVER_SURFACE, true);
            toolbar = null;
            applied = null;
        }

        @Override
        public void onGlobalLayout() {
            // A presenter can replace the menu items even when the cover stays expanded.
            applied = null;
        }

        @Override
        public boolean onPreDraw() {
            if (toolbar == null) return true;

            Drawable background = toolbar.getBackground();
            ColorStateList tint = background == null || background.getAlpha() < 128 ? OVER_COVER : OVER_SURFACE;
            if (applied != tint) {
                tintIcons(toolbar, tint, true);
                applied = tint;
            }
            return true;
        }

        private static void tintIcons(ViewGroup group, ColorStateList tint, boolean toolbarRoot) {
            for (int index = 0, count = group.getChildCount(); index < count; index++) {
                View child = group.getChildAt(index);
                if (child instanceof ViewGroup nested) {
                    tintIcons(nested, tint, false);
                } else if (child instanceof ImageView icon
                        && (child.getId() == TOOLBAR_GLYPH
                        || (toolbarRoot && child.getId() == View.NO_ID && child instanceof ImageButton))
                        && icon.getImageTintList() != tint) {
                    icon.setImageTintList(tint);
                }
            }
        }
    }

    /**
     * The artwork behind a cover header carries its own dark scrim, and the track list below it sits on the page
     * surface. Fade the bottom of that artwork into the surface instead of ending the scrim in a hard edge. The
     * title and the action row are drawn above the artwork and keep their pale roles.
     */
    private static final class HeaderFade implements View.OnAttachStateChangeListener,
            ViewTreeObserver.OnGlobalLayoutListener {
        private ViewGroup elements;
        private ImageView backdrop;
        private Drawable fade;

        @Override
        public void onViewAttachedToWindow(View view) {
            if (!(view instanceof ViewGroup group) || !(group.getParent() instanceof View header)
                    || !(header.getParent() instanceof View parent)
                    || parent.getId() != ToolbarTint.COLLAPSING_TOOLBAR) return;

            elements = group;
            fade = new SurfaceFade(group.getResources().getDisplayMetrics().density);
            group.getViewTreeObserver().addOnGlobalLayoutListener(this);
        }

        @Override
        public void onViewDetachedFromWindow(View view) {
            if (elements == null) return;

            ViewTreeObserver observer = elements.getViewTreeObserver();
            if (observer.isAlive()) observer.removeOnGlobalLayoutListener(this);
            release();
            elements = null;
            fade = null;
        }

        @Override
        public void onGlobalLayout() {
            ImageView current = findBackdrop(elements);
            if (current != backdrop) {
                release();
                backdrop = current;
            }
            if (backdrop != null && backdrop.getForeground() == null) backdrop.setForeground(fade);
        }

        private void release() {
            if (backdrop != null && backdrop.getForeground() == fade) backdrop.setForeground(null);
            backdrop = null;
        }

        /** The same two shapes the dark theme finds: an album's artwork, and a playlist's inside its holder. */
        private static ImageView findBackdrop(ViewGroup elements) {
            if (!(elements.getChildAt(0) instanceof ViewGroup first)) return null;

            View second = first.getChildAt(0);
            final ImageView image;
            if (second instanceof ImageView album) {
                image = album;
            } else if (second instanceof ViewGroup holder && holder.getChildCount() == 1
                    && holder.getChildAt(0) instanceof ImageView playlist) {
                image = playlist;
            } else {
                return null;
            }

            // The Elements layout reuses this view for buttons. Only the artwork sits in a plain, unlabeled parent.
            return image.getParent() instanceof View parent && parent.getContentDescription() != null ? null : image;
        }
    }

    /** Transparent at the top of a short band along the bottom edge, ending in the page surface. */
    private static final class SurfaceFade extends Drawable {
        private static final float BAND_DP = 72f;
        private static final int STEPS = 8;
        private static final int SURFACE_RGB = MusicLightTheme.SURFACE & 0x00FFFFFF;

        private final float bandPixels;
        private final Paint paint = new Paint();

        SurfaceFade(float density) {
            bandPixels = BAND_DP * density;
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            float top = bandTop(bounds);
            int[] colors = new int[STEPS + 1];
            float[] stops = new float[STEPS + 1];
            for (int step = 0; step <= STEPS; step++) {
                float position = step / (float) STEPS;
                // Ease in, so the artwork stays clear behind the action row.
                colors[step] = (Math.round(255 * position * position) << 24) | SURFACE_RGB;
                stops[step] = position;
            }
            paint.setShader(new LinearGradient(0, top, 0, bounds.bottom, colors, stops, Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            canvas.drawRect(bounds.left, bandTop(bounds), bounds.right, bounds.bottom, paint);
        }

        private float bandTop(Rect bounds) {
            return bounds.bottom - Math.min(bandPixels, bounds.height());
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
