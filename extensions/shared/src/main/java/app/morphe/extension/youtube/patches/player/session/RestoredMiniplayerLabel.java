/*
 * Copyright (C) 2026 lavinhoque33
 *
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-11.
 *
 * Ported from Morphe's "Continue watching on startup":
 * Copyright 2026 Morphe. https://github.com/MorpheApp/morphe-patches/pull/5436
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.extension.youtube.patches.player.session;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.LocaleList;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;

import androidx.annotation.Nullable;

import app.morphe.extension.shared.ui.Dim;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.player.MiniplayerPatch;

/**
 * The "Ready to resume" label of the restored session. It is drawn above the floating miniplayer, and the Minimal bars
 * take it in front of the channel name instead, as they have no room above the video.
 */
public final class RestoredMiniplayerLabel implements ViewTreeObserver.OnPreDrawListener,
        View.OnAttachStateChangeListener {
    private static final int LABEL_TEXT_SIZE_SP = 10;
    private static final int LABEL_BACKGROUND_COLOR = 0xE6212121;
    private static final String SEPARATOR = " \u00B7 ";

    @Nullable
    private static volatile RestoredMiniplayerLabel current;

    private final ViewGroup decor;
    private final ViewTreeObserver observer;
    private final int watchPlayerId;
    private final Rect playerBounds = new Rect();
    private final LabelDrawable badgeLabel;
    @Nullable
    private LocaleList displayLocales;
    private int availableWidth;
    private int layoutDirection = -1;
    private boolean added;

    private RestoredMiniplayerLabel(ViewGroup decor) {
        this.decor = decor;
        observer = decor.getViewTreeObserver();
        watchPlayerId = ResourceUtils.getIdIdentifier("watch_player");
        badgeLabel = new LabelDrawable(createLabel());
    }

    /**
     * The label of the Premium "Continue watching" miniplayer of the app, which the app translates.
     */
    public static String resumeLabel() {
        return ResourceUtils.getString("continue_watching_ready_to_resume");
    }

    /**
     * @return What the subtitle of a Minimal bar says while the restored session waits to be played, which keeps
     * the channel the video is of.
     */
    public static String subtitle(String label, String channel) {
        return channel.isEmpty() ? label : label + SEPARATOR + channel;
    }

    static void refresh() {
        if (current == null && !PlaybackSessionPatch.isRestoredAwaitingPlayback()) return;

        Utils.runOnMainThreadNowOrLater(() -> {
            View decor = PlaybackSessionPatch.restoredMiniplayerDecor();
            RestoredMiniplayerLabel label = current;
            if (label != null && label.decor != decor) label.stop();
            if (current != null || !(decor instanceof ViewGroup root) || !root.isAttachedToWindow()) return;

            // The bars say it in their subtitle.
            MiniplayerPatch.MiniplayerType type = MiniplayerPatch.getCurrentMiniplayerType();
            if (type == MiniplayerPatch.MiniplayerType.MINIMAL_BAR
                    || type == MiniplayerPatch.MiniplayerType.MINIMAL_BAR_2) {
                return;
            }

            RestoredMiniplayerLabel presenter = new RestoredMiniplayerLabel(root);
            current = presenter;
            root.addOnAttachStateChangeListener(presenter);
            presenter.observer.addOnPreDrawListener(presenter);
            root.invalidate();
        });
    }

    private TextView createLabel() {
        TextView view = new TextView(decor.getContext());
        view.setTextColor(Color.WHITE);
        view.setTextSize(LABEL_TEXT_SIZE_SP);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setIncludeFontPadding(false);
        view.setPadding(Dim.dp4, Dim.dp2, Dim.dp4, Dim.dp2);
        GradientDrawable background = new GradientDrawable();
        background.setColor(LABEL_BACKGROUND_COLOR);
        background.setCornerRadius(Dim.dp4);
        view.setBackground(background);

        return view;
    }

    @Override
    public boolean onPreDraw() {
        if (PlaybackSessionPatch.restoredMiniplayerDecor() != decor) {
            stop();
            return true;
        }

        View player = watchPlayerId == 0 ? null : decor.findViewById(watchPlayerId);
        if (!getPlayerBounds(player)) {
            player = PlaybackSessionPatch.observedWatchPlayer();
            if (!getPlayerBounds(player)) {
                removeLabel();
                return true;
            }
        }

        int margin = Dim.dp6;
        int width = playerBounds.width() - 2 * margin;
        if (width <= 0 || playerBounds.height() <= 2 * margin) {
            removeLabel();
            return true;
        }

        TextView label = badgeLabel.label;
        LocaleList locales = player.getResources().getConfiguration().getLocales();
        int direction = player.getLayoutDirection();
        if (width != availableWidth || direction != layoutDirection || !locales.equals(displayLocales)) {
            measureLabel(label, resumeLabel(), direction, width);
            availableWidth = width;
            layoutDirection = direction;
            displayLocales = locales;
            badgeLabel.invalidateSelf();
        }
        placeLabel(badgeLabel, playerBounds, label.getWidth(), label.getHeight(), margin,
                direction == View.LAYOUT_DIRECTION_RTL);
        if (!added) {
            // The decor overlay stays above video surfaces and has no touch targets.
            decor.getOverlay().add(badgeLabel);
            added = true;
            Logger.printDebug(() -> "Showing restored miniplayer label at " + badgeLabel.getBounds());
        }

        return true;
    }

    private static void measureLabel(TextView label, CharSequence text, int direction, int width) {
        // The drawable draws this unattached TextView. Android needs layout parameters
        // when text changes after the first layout, even without a parent.
        if (label.getLayoutParams() == null) {
            label.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        label.setLayoutDirection(direction);
        label.setText(text, TextView.BufferType.NORMAL);
        label.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        label.layout(0, 0, label.getMeasuredWidth(), label.getMeasuredHeight());
    }

    private static void placeLabel(Drawable badge, Rect player, int width, int height, int margin, boolean rtl) {
        int left = rtl ? player.right - margin - width : player.left + margin;
        int bottom = player.bottom - margin;
        badge.setBounds(left, bottom - height, left + width, bottom);
    }

    private boolean getPlayerBounds(@Nullable View player) {
        return player != null && player.getRootView() == decor && player.isShown()
                && player.getGlobalVisibleRect(playerBounds);
    }

    private void removeLabel() {
        if (!added) return;

        decor.getOverlay().remove(badgeLabel);
        added = false;
    }

    private void stop() {
        removeLabel();
        if (observer.isAlive()) observer.removeOnPreDrawListener(this);
        decor.removeOnAttachStateChangeListener(this);
        if (current == this) current = null;
    }

    @Override
    public void onViewAttachedToWindow(View view) {
    }

    @Override
    public void onViewDetachedFromWindow(View view) {
        stop();
    }

    private static final class LabelDrawable extends Drawable {
        private final TextView label;

        private LabelDrawable(TextView label) {
            this.label = label;
        }

        @Override
        public void draw(Canvas canvas) {
            int save = canvas.save();
            canvas.translate(getBounds().left, getBounds().top);
            label.draw(canvas);
            canvas.restoreToCount(save);
        }

        @Override
        public void setAlpha(int alpha) {
            label.setAlpha(alpha / 255f);
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
        }

        @SuppressWarnings("deprecation")
        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
