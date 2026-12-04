/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3287
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
 * Modified by lavinhoque33, 2026-12-04
 */

package app.morphe.extension.youtube.settings.preference;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.youtube.videoplayer.AppPlayerIconDrawable;
import app.morphe.extension.youtube.videoplayer.PlayerIcons;

/**
 * Icon style picker that previews each style with one icon on a player colored tile.
 */
@SuppressWarnings({"unused", "deprecation"})
public final class PlayerIconStyleListPreference {

    // Only the icons of the included patches exist, so the first one found is the sample.
    // The icons that exist in the thin and bold styles come first, so those two previews differ.
    // The app player icons have no base icon of their own and only count as a custom sample.
    private static final String[] SAMPLE_ICONS = {
            "morphe_reload_video",
            "morphe_save_to_watch_later_button",
            "morphe_pip_button",
            "revanced_fullscreen_video_scale_fit",
            "morphe_fullscreen_enter",
            "morphe_player_settings",
            "morphe_player_play",
            "morphe_player_pause",
            "morphe_player_next",
            "morphe_player_previous",
            "morphe_player_captions_on",
            "morphe_player_cast",
            "morphe_fullscreen_exit",
    };

    // The icons are always white over video, so the tile stays dark in the light theme too.
    private static final int TILE_COLOR = 0xFF2A3440;
    private static final float TILE_CORNER_FRACTION = 0.22f;
    private static final float ICON_SIZE_FRACTION = 0.55f;

    private PlayerIconStyleListPreference() { }

    @Nullable
    public static Drawable preview(Context context, String choice) {
        String sample = findSampleIcon();
        if (sample == null) return null;

        try {
            PlayerIcons.Style style = PlayerIcons.Style.valueOf(choice);
            String styleSample = style == PlayerIcons.Style.CUSTOM ? findCustomSampleIcon(sample) : sample;
            return buildTile(context, PlayerIcons.resolve(style, styleSample));
        } catch (Exception ex) {
            Logger.printException(() -> "Could not build icon style preview: " + choice, ex);
            return null;
        }
    }

    @Nullable
    private static String findSampleIcon() {
        for (String baseName : SAMPLE_ICONS) {
            if (PlayerIcons.exists(baseName) || PlayerIcons.exists(baseName + "_bold")) {
                return baseName;
            }
        }
        return null;
    }

    // A custom icon set may not have the usual sample, so it shows the first icon it does have.
    private static String findCustomSampleIcon(String fallback) {
        for (String baseName : SAMPLE_ICONS) {
            if (PlayerIcons.exists(baseName + PlayerIcons.Style.CUSTOM.suffix)) {
                return baseName;
            }
        }
        return fallback;
    }

    @Nullable
    private static Drawable buildTile(Context context, String drawableName) {
        int id = AppPlayerIconDrawable.getForkButtonArtwork(
                context.getResources(), context.getPackageName(), drawableName);
        if (id == 0) return null;
        Drawable icon = context.getDrawable(id);
        if (icon == null) return null;

        final int sizePx = Math.round(48 * context.getResources().getDisplayMetrics().density);
        Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(TILE_COLOR);
        final float radius = sizePx * TILE_CORNER_FRACTION;
        canvas.drawRoundRect(0, 0, sizePx, sizePx, radius, radius, paint);

        icon = icon.mutate();
        icon.setTint(Color.WHITE);
        final int iconSize = Math.round(sizePx * ICON_SIZE_FRACTION);
        final int offset = (sizePx - iconSize) / 2;
        icon.setBounds(offset, offset, offset + iconSize, offset + iconSize);
        icon.draw(canvas);

        return new BitmapDrawable(context.getResources(), bitmap);
    }
}
