/*
 * Copyright 2026 Morphe.
 * Copyright (C) 2026 lavinhoque33
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-13.
 */

package app.morphe.extension.music.settings.preference;

import static app.morphe.extension.shared.utils.StringRef.str;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import app.morphe.extension.music.patches.MusicGlassMiniplayer;
import app.morphe.extension.music.patches.MusicGlassNavigationBar;
import app.morphe.extension.music.settings.Settings;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.shared.settings.IntegerSetting;
import app.morphe.extension.shared.settings.preference.SeekBarPreference;
import app.morphe.extension.shared.settings.preference.SeekBarsPreviewPreference;
import app.morphe.extension.shared.utils.BaseThemeUtils;
import app.morphe.extension.shared.ui.Dim;
import app.morphe.extension.shared.ui.glass.GlassCapsuleDrawable;
import app.morphe.extension.shared.settings.search.DialogSearchTerms;

/**
 * Sets the corner radius, the artwork padding, the rim brightness and the opacity of the glass miniplayer,
 * and its gap above the navigation bar, with a preview of the miniplayer that follows the sliders.
 */
@SuppressWarnings("unused")
public class MusicGlassMiniplayerPreference extends SeekBarsPreviewPreference
        implements DialogSearchTerms {

    private static final IntegerSetting[] SETTINGS = {
            Settings.MINIPLAYER_GLASS_CORNER_RADIUS,
            Settings.MINIPLAYER_GLASS_ARTWORK_PADDING,
            Settings.MINIPLAYER_GLASS_RIM,
            Settings.MINIPLAYER_GLASS_OPACITY
    };

    private static final IntegerSetting[] SETTINGS_WITH_GAP = {
            Settings.MINIPLAYER_GLASS_CORNER_RADIUS,
            Settings.MINIPLAYER_GLASS_ARTWORK_PADDING,
            Settings.MINIPLAYER_GLASS_RIM,
            Settings.MINIPLAYER_GLASS_OPACITY,
            Settings.NAVIGATION_BAR_MINIPLAYER_GAP
    };

    private static final String[] TITLES = {
            "morphe_music_miniplayer_glass_corner_radius_title",
            "morphe_music_miniplayer_glass_artwork_padding_title",
            "morphe_music_miniplayer_glass_rim_title",
            "morphe_music_miniplayer_glass_opacity_title"
    };

    private static final int INDEX_CORNER_RADIUS = 0;
    private static final int INDEX_ARTWORK_PADDING = 1;
    private static final int INDEX_RIM = 2;
    private static final int INDEX_OPACITY = 3;
    private static final int INDEX_GAP = 4;

    public MusicGlassMiniplayerPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Nullable
    @Override
    public CharSequence getDialogSearchText() {
        // With the style off the slider has its own row, and without a navigation bar it has no use.
        return Settings.MINIPLAYER_GLASS.get() && !Settings.HIDE_NAVIGATION_BAR.get()
                ? str("morphe_music_navigation_bar_miniplayer_gap_title")
                : null;
    }

    @Override
    protected IntegerSetting[] getSettings() {
        // There is no gap to set without a navigation bar.
        return Settings.HIDE_NAVIGATION_BAR.get() ? SETTINGS : SETTINGS_WITH_GAP;
    }

    @Override
    protected String[] getTitleKeys() {
        if (Settings.HIDE_NAVIGATION_BAR.get()) return TITLES;

        return new String[]{
                TITLES[INDEX_CORNER_RADIUS],
                TITLES[INDEX_ARTWORK_PADDING],
                TITLES[INDEX_RIM],
                TITLES[INDEX_OPACITY],
                // The merged card keeps the miniplayer on the bar, whatever the gap is.
                isMerged() ? "morphe_music_navigation_bar_miniplayer_gap_merged_title"
                        : "morphe_music_navigation_bar_miniplayer_gap_title"
        };
    }

    private static boolean isMerged() {
        return MusicGlassMiniplayer.isMergeSupported()
                && Settings.MINIPLAYER_GLASS_MERGE_NAVIGATION_BAR.get()
                && Settings.MINIPLAYER_GLASS_MERGE_NAVIGATION_BAR.isAvailable();
    }

    @Override
    protected View createPreview(Context context, int[] values) {
        return new PreviewView(context, values);
    }

    @Override
    protected void updatePreview(View preview, int[] values) {
        ((PreviewView) preview).update();
    }

    /**
     * The miniplayer at its real size over some content, so the translucency of the glass shows,
     * above the navigation bar if there is a gap between them to set.
     */
    private static final class PreviewView extends View implements GlassCapsuleDrawable.Host {
        private static final int HEIGHT = Dim.dp(120);
        private static final int HEIGHT_WITH_BAR = Dim.dp(156);
        private static final int BAR_HEIGHT = Dim.dp(48);
        private static final int BAR_BOTTOM_ROOM = Dim.dp8;
        private static final int MARGIN = MusicGlassNavigationBar.MARGIN_HORIZONTAL;

        /**
         * The height of the floating miniplayer of the app.
         */
        private static final int CARD_HEIGHT = Dim.dp(56);
        private static final int BUTTON_SIZE = Dim.dp(42);
        private static final float ICON_HALF_SIZE = Dim.dp(6);

        /**
         * The color of the album art when no song played yet.
         */
        private static final int SAMPLE_ALBUM_COLOR = 0xFF7B3B5E;

        private final int[] values;
        private final GlassCapsuleDrawable glass;
        private final boolean round = Settings.MINIPLAYER_GLASS_SPINNING_ARTWORK.get();
        private final boolean progressBarShown = !Settings.MINIPLAYER_GLASS_HIDE_PROGRESS_BAR.get();
        private final boolean lightTint = Settings.MINIPLAYER_GLASS_LIGHT.get();
        private final int tintColor;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Rect card = new Rect();
        private final Path icon = new Path();
        private final boolean barShown;
        private final boolean merged;
        /**
         * The glass navigation bar, or null to draw the bar of the app.
         */
        @Nullable
        private final GlassCapsuleDrawable barGlass;

        PreviewView(Context context, int[] values) {
            super(context);
            this.values = values;
            final int albumColor = MusicGlassNavigationBar.getAlbumColor();
            tintColor = !Settings.MINIPLAYER_GLASS_ALBUM_TINT.get() ? 0
                    : albumColor != 0 ? albumColor : SAMPLE_ALBUM_COLOR;
            glass = new GlassCapsuleDrawable(this, this, 1);
            glass.setTintColor(tintColor);
            barShown = values.length > INDEX_GAP;
            merged = barShown && isMerged();
            barGlass = barShown && !merged && Settings.NAVIGATION_BAR_GLASS.get() ? createBarGlass(albumColor) : null;
        }

        private GlassCapsuleDrawable createBarGlass(int albumColor) {
            GlassCapsuleDrawable bar = new GlassCapsuleDrawable(this, new GlassCapsuleDrawable.Host() {
                @Override
                public void getCapsule(Rect bounds, RectF capsule) {
                    capsule.set(bounds);
                }

                @Nullable
                @Override
                public View getSelectedTabView() {
                    return null;
                }

                @Override
                public float getCornerRadius(RectF capsule) {
                    return capsule.height() * MusicGlassNavigationBar.getCornerRadiusFraction();
                }
            }, 1);
            bar.setStyle(SeekBarPreference.clampToRange(Settings.NAVIGATION_BAR_GLASS_OPACITY) / 50f,
                    Settings.NAVIGATION_BAR_GLASS_LIGHT.get(),
                    SeekBarPreference.clampToRange(Settings.NAVIGATION_BAR_GLASS_RIM) / 50f);
            bar.setTintColor(Settings.NAVIGATION_BAR_GLASS_ALBUM_TINT.get() ? albumColor : 0);
            return bar;
        }

        void update() {
            glass.setStyle(values[INDEX_OPACITY] / 50f, lightTint, values[INDEX_RIM] / 50f);
            invalidate();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                    barShown ? HEIGHT_WITH_BAR : HEIGHT);
        }

        @Override
        public void getCapsule(Rect bounds, RectF capsule) {
            capsule.set(bounds);
        }

        @Nullable
        @Override
        public View getSelectedTabView() {
            return null;
        }

        @Override
        public float getCornerRadius(RectF capsule) {
            final float radius = Dim.dp(values[INDEX_CORNER_RADIUS]);
            return merged ? MusicGlassMiniplayer.getMergedCornerRadius(radius, capsule.height())
                    : MusicGlassMiniplayer.getCornerRadius(radius, capsule.height());
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            final boolean dark = BaseThemeUtils.isDarkModeEnabled();
            final int foreground = BaseThemeUtils.getAppForegroundColor();
            final float width = getWidth();
            final float height = getHeight();
            final float corner = Dim.dp12;

            // The screen, with content behind the miniplayer.
            rect.set(0, 0, width, height);
            paint.setColor(dark ? Color.rgb(24, 24, 24) : Color.rgb(236, 236, 236));
            canvas.drawRoundRect(rect, corner, corner, paint);
            paint.setColor(dark ? Color.rgb(70, 90, 130) : Color.rgb(150, 180, 230));
            rect.set(width * 0.06f, height * 0.12f, width * 0.55f, height * 0.92f);
            canvas.drawRoundRect(rect, corner, corner, paint);
            paint.setColor(dark ? Color.rgb(130, 70, 70) : Color.rgb(240, 170, 160));
            rect.set(width * 0.6f, height * 0.12f, width * 0.94f, height * 0.92f);
            canvas.drawRoundRect(rect, corner, corner, paint);

            final int barBottom = Math.round(height) - BAR_BOTTOM_ROOM;
            final int barTop = barBottom - BAR_HEIGHT;
            final int top = barShown
                    ? barTop - CARD_HEIGHT - (merged ? 0 : Dim.dp4 + Dim.dp(values[INDEX_GAP]))
                    : Math.round((height - CARD_HEIGHT) / 2);
            card.set(MARGIN, top, Math.round(width) - MARGIN, top + CARD_HEIGHT);
            if (merged) {
                glass.setBounds(card.left, card.top, card.right, barBottom);
                glass.draw(canvas);
                drawBarButtons(canvas, barTop, foreground);
            } else {
                glass.setBounds(card);
                glass.draw(canvas);
                if (barGlass != null) {
                    barGlass.setBounds(card.left, barTop, card.right, barBottom);
                    barGlass.draw(canvas);
                    drawBarButtons(canvas, barTop, foreground);
                } else if (barShown) {
                    paint.setColor(dark ? Color.BLACK : Color.WHITE);
                    canvas.drawRect(0, barTop, width, height, paint);
                    drawBarButtons(canvas, barTop, foreground);
                }
            }

            // The artwork, inset and with corners that follow the card, or round.
            final float padding = Dim.dp(values[INDEX_ARTWORK_PADDING]);
            final float radiusSetting = Dim.dp(values[INDEX_CORNER_RADIUS]);
            final float cardRadius = merged
                    ? MusicGlassMiniplayer.getMergedCornerRadius(radiusSetting, barBottom - card.top)
                    : MusicGlassMiniplayer.getCornerRadius(radiusSetting, CARD_HEIGHT);
            final float artworkSize = CARD_HEIGHT - 2 * padding;
            final float artworkRadius = round ? artworkSize / 2
                    : MusicGlassMiniplayer.getArtworkRadius(cardRadius, padding);
            rect.set(card.left + padding, card.top + padding, card.left + padding + artworkSize, card.bottom - padding);
            paint.setColor(tintColor != 0 ? tintColor | 0xFF000000 : dark ? 0xFF5A78A8 : 0xFF7898C8);
            canvas.drawRoundRect(rect, artworkRadius, artworkRadius, paint);
            if (round) {
                // The hole of a record.
                paint.setColor(dark ? Color.rgb(24, 24, 24) : Color.rgb(236, 236, 236));
                canvas.drawCircle(rect.centerX(), rect.centerY(), artworkSize * 0.16f, paint);
            }

            // The title and the artist.
            final float textLeft = rect.right + Dim.dp10;
            final float lineHeight = Dim.dp6;
            final float titleTop = card.top + CARD_HEIGHT * 0.36f - lineHeight / 2;
            rect.set(textLeft, titleTop, textLeft + card.width() * 0.3f, titleTop + lineHeight);
            paint.setColor(foreground);
            paint.setAlpha(225);
            canvas.drawRoundRect(rect, lineHeight / 2, lineHeight / 2, paint);
            final float subtitleTop = card.top + CARD_HEIGHT * 0.64f - lineHeight / 2;
            rect.set(textLeft, subtitleTop, textLeft + card.width() * 0.2f, subtitleTop + lineHeight);
            paint.setAlpha(140);
            canvas.drawRoundRect(rect, lineHeight / 2, lineHeight / 2, paint);

            // The previous, the pause and the next buttons, away from the rounded end.
            paint.setColor(foreground);
            final float centerY = card.exactCenterY();
            final float nextX = card.right - Dim.dp8 - BUTTON_SIZE / 2f;
            final float pauseX = nextX - BUTTON_SIZE;
            final float previousX = pauseX - BUTTON_SIZE;
            drawSkip(canvas, nextX, centerY, 1);
            drawSkip(canvas, previousX, centerY, -1);
            final float bar = Dim.dp(2.5f);
            canvas.drawRect(pauseX - ICON_HALF_SIZE * 0.65f, centerY - ICON_HALF_SIZE,
                    pauseX - ICON_HALF_SIZE * 0.65f + bar, centerY + ICON_HALF_SIZE, paint);
            canvas.drawRect(pauseX + ICON_HALF_SIZE * 0.65f - bar, centerY - ICON_HALF_SIZE,
                    pauseX + ICON_HALF_SIZE * 0.65f, centerY + ICON_HALF_SIZE, paint);

            // The progress bar, which ends before the rounded corners.
            if (progressBarShown) {
                final float barHeight = Dim.dp2;
                // The seam of the merged card is straight.
                final float inset = merged ? Dim.dp8 : cardRadius;
                final float left = card.left + inset;
                final float right = card.right - inset;
                rect.set(left, card.bottom - barHeight, right, card.bottom);
                paint.setAlpha(56);
                canvas.drawRect(rect, paint);
                rect.right = left + (right - left) * 0.45f;
                paint.setAlpha(220);
                canvas.drawRect(rect, paint);
            }
        }

        private void drawBarButtons(Canvas canvas, int barTop, int foreground) {
            paint.setColor(foreground);
            paint.setAlpha(180);
            final float slot = (getWidth() - 2f * MARGIN) / 4;
            for (int i = 0; i < 4; i++) {
                canvas.drawCircle(MARGIN + slot * (i + 0.5f), barTop + BAR_HEIGHT / 2f, ICON_HALF_SIZE, paint);
            }
        }

        /**
         * A triangle and a bar, pointing right for the next button and left for the previous button.
         */
        private void drawSkip(Canvas canvas, float x, float y, int direction) {
            final float half = ICON_HALF_SIZE;
            icon.reset();
            icon.moveTo(x - direction * half, y - half);
            icon.lineTo(x - direction * half, y + half);
            icon.lineTo(x + direction * half * 0.5f, y);
            icon.close();
            canvas.drawPath(icon, paint);
            final float barLeft = x + direction * half * 0.5f;
            final float barRight = x + direction * half;
            canvas.drawRect(Math.min(barLeft, barRight), y - half, Math.max(barLeft, barRight), y + half, paint);
        }
    }
}
