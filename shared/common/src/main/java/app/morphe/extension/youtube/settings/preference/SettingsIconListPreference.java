/*
 * Copyright (C) 2026 lavinhoque33
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04
 */

package app.morphe.extension.youtube.settings.preference;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import app.morphe.extension.shared.settings.preference.IconPreviewTile;
import app.morphe.extension.shared.utils.BaseThemeUtils;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.youtube.settings.icons.RvxSettingsIcon;
import app.morphe.extension.youtube.settings.icons.SettingsIcons;
import app.morphe.extension.youtube.settings.icons.SettingsIconStyle;

/** Adapts the #118 drawable previews to the settings host's existing choice dialog. */
public class SettingsIconListPreference {
    private final boolean menuIcon;

    public SettingsIconListPreference(boolean menuIcon) {
        this.menuIcon = menuIcon;
    }

    @Nullable
    public final Drawable preview(Context context, String choice) {
        try {
            int identifier = getIconIdentifier(choice);
            if (identifier == 0) return null;

            Drawable loaded = loadIcon(context, identifier);
            if (loaded == null) return null;

            Drawable icon = loaded.mutate();
            if (!keepsOwnColors(choice)) icon.setTint(BaseThemeUtils.getAppForegroundColor());
            return IconPreviewTile.render(context, (canvas, size) -> {
                icon.setBounds(fitIcon(size, icon.getIntrinsicWidth(), icon.getIntrinsicHeight()));
                icon.draw(canvas);
            });
        } catch (Exception ex) {
            Logger.printDebug(() -> "Could not build settings icon preview of: " + choice, ex);
            return null;
        }
    }

    protected int getIconIdentifier(@NonNull String choice) {
        return menuIcon
                ? SettingsIcons.getRvxEntryIconPreviewIdentifier(RvxSettingsIcon.valueOf(choice))
                : SettingsIcons.getIconIdentifier("general_key", SettingsIconStyle.valueOf(choice));
    }

    protected boolean keepsOwnColors(@NonNull String choice) {
        return menuIcon && RvxSettingsIcon.valueOf(choice).hasOwnColors;
    }

    @Nullable
    protected Drawable loadIcon(@NonNull Context context, int identifier) {
        return context.getDrawable(identifier);
    }

    /**
     * Places an icon in the middle of the tile at the size it has in the settings, which is smaller than the
     * tile for the icons of the stock size. An icon that does not fit is scaled down to the tile.
     *
     * @param iconWidth  The width of the icon, or a value of 0 or less if it has none.
     * @param iconHeight The height of the icon, or a value of 0 or less if it has none.
     * @return The bounds of the icon in the tile. An icon without a size fills the tile.
     */
    static Rect fitIcon(int tileSize, int iconWidth, int iconHeight) {
        if (iconWidth <= 0 || iconHeight <= 0) {
            return new Rect(0, 0, tileSize, tileSize);
        }

        float scale = Math.min(1f, Math.min((float) tileSize / iconWidth, (float) tileSize / iconHeight));
        int width = Math.round(iconWidth * scale);
        int height = Math.round(iconHeight * scale);
        int left = (tileSize - width) / 2;
        int top = (tileSize - height) / 2;

        return new Rect(left, top, left + width, top + height);
    }
}
