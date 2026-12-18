/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04
 * Modified by lavin33, 2026-12-04
 *
 * ------------------------------------------------------------------------
 * GPLv3 Section 7 – Additional Terms & Attribution Requirements
 * ------------------------------------------------------------------------
 *
 * This file contains substantial original work by the author(s) listed above.
 *
 * In accordance with Section 7 of the GNU General Public License v3.0,
 * the following additional terms apply to this file:
 *
 * 1. Source Credit Preservation (Section 7(b)): This specific copyright notice
 *    and the list of original authors above must be preserved in any copy
 *    or derivative work. You may add your own copyright notice below it,
 *    but you may not remove the original one.
 *
 * 2. Origin & Modification Marking (Section 7(c)): Modified versions must be
 *    clearly marked as such (e.g., by adding a "Modified by" line or a new
 *    copyright notice) and must not be misrepresented as the original work.
 *
 * 3. Version Control Attribution (Section 7(b)): Any ports or substantial
 *    modifications must retain historical authorship credit in version control
 *    systems (e.g., Git), listing original author(s) appropriately and
 *    modifiers as committers or co-authors.
 *
 * 4. User Interface Attribution (Section 7(b)): Any works containing or
 *    derived from this material must maintain a visible credit or
 *    acknowledgment to the original author(s) within the application's
 *    user interface (e.g., in an "About" or "Credits" section).
 */

package app.morphe.extension.youtube.settings.icons;

import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.util.HashMap;
import java.util.Map;

import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.settings.VisualIconSettings;
import app.reseam.runtime.Export;
import app.reseam.runtime.ReseamBundle;
import app.reseam.runtime.ui.Ui;

public final class SettingsIcons {
    private static final String ICON_SUFFIX = "_icon";
    private static final String ALIASES_ARRAY = "revanced_settings_icon_aliases";
    private static final String RVX_ENTRY_ICON = "revanced_settings_key_icon";
    private static final String RVX_ENTRY_CAIRO_ICON = "revanced_settings_cairo_key_icon";
    private static Map<String, String> aliases;

    private SettingsIcons() { }

    public static SettingsIconStyle style() {
        return SettingValues.enumValue(VisualIconSettings.style, SettingsIconStyle.class);
    }

    /** Keeps Reseam's existing row icon slot, margins, and fallback icon. */
    @Export
    public static void applyRow(ReseamBundle bundle, LinearLayout row, String key, Ui ui, boolean screen) {
        if (!SettingValues.bundle().equals(bundle.name)) return;
        if (!(row.getChildAt(0) instanceof ImageView image)) return;

        SettingsIconStyle style = style();
        if (!screen && (!VisualIconSettings.applyToAll.getValue()
                || (style == SettingsIconStyle.YOUTUBE && !key.startsWith("revanced_about_")
                && !key.equals("sb_new_segment_alignment") && !key.equals("sb_auto_hide_skip_button_duration")
                && !key.equals("sb_toast_on_skip_duration") && !key.equals("sb_create_new_segment_step")))) {
            if (image.getVisibility() == View.VISIBLE) image.setVisibility(View.INVISIBLE);
            return;
        }

        int id = getIconIdentifier(key, style);
        if (id == 0) return;

        Drawable drawable = row.getContext().getDrawable(id);
        if (drawable == null) return;

        drawable = drawable.mutate();
        drawable.setTint(ui.getColors().onSurfaceVariant);
        image.setImageDrawable(drawable);
        fitToSlot(image, drawable);
        image.setVisibility(View.VISIBLE);
    }

    /**
     * The regular and bold artwork has padding around its glyph in a box twice the size of the row's icon slot.
     * Lay it out at the size of the box and shift it back, so the glyph is centred on the slot and the label
     * stays where it is, like it does for the artwork that has the size of the slot.
     */
    private static void fitToSlot(ImageView image, Drawable drawable) {
        if (!(image.getLayoutParams() instanceof ViewGroup.MarginLayoutParams params)) return;

        int box = drawable.getIntrinsicWidth();
        if (box != drawable.getIntrinsicHeight() || !SettingsIconFit.needsFit(box, params.width)) return;

        SettingsIconFit.Geometry fit = SettingsIconFit.fit(
                box, params.width, params.getMarginStart(), params.getMarginEnd(), params.topMargin,
                params.bottomMargin);
        params.width = fit.size();
        params.height = fit.size();
        params.setMargins(params.leftMargin, fit.marginTop(), params.rightMargin, fit.marginBottom());
        params.setMarginStart(fit.marginStart());
        params.setMarginEnd(fit.marginEnd());
        image.setLayoutParams(params);
    }

    /** Music selects the style at patch time; compiled glyphs use the same slot as YouTube. */
    @Export
    public static void applyMusicRow(ReseamBundle bundle, LinearLayout row, String key, Ui ui) {
        if (!SettingValues.bundle().equals(bundle.name)) return;
        if (!(row.getChildAt(0) instanceof ImageView image)) return;

        int id = ResourceUtils.getDrawableIdentifier(getIconKey(key) + ICON_SUFFIX);
        if (id == 0) return;

        Drawable drawable = row.getContext().getDrawable(id);
        if (drawable == null) return;

        drawable.mutate().setTint(ui.getColors().onSurfaceVariant);
        image.setImageDrawable(drawable);
        image.setVisibility(View.VISIBLE);
    }
    /**
     * The icon of a preference in the selected style.
     *
     * @return The drawable, or 0 if the preference has no icon.
     */
    public static int getIconIdentifier(String key) {
        return getIconIdentifier(key, style());
    }

    /**
     * The icon of a preference in a style, such as for the previews of the styles.
     *
     * @return The drawable, or 0 if the preference has no icon.
     */
    public static int getIconIdentifier(String key, SettingsIconStyle style) {
        String regular = getIconKey(key) + ICON_SUFFIX;

        if (style == SettingsIconStyle.YOUTUBE) {
            // The icons of the app are for one preference each, the rounded icons are the ones for all.
            return firstIdentifier(
                    key + ICON_SUFFIX + SettingsIconStyle.YOUTUBE.suffix,
                    regular + SettingsIconStyle.BOLD_STOCK.suffix,
                    regular
            );
        }

        // The regular icon is the one that has no suffix.
        if (style == SettingsIconStyle.REGULAR) return ResourceUtils.getDrawableIdentifier(regular);

        return firstIdentifier(regular + style.suffix, regular);
    }

    /**
     * The icon of the RVX settings entry in the selected style.
     *
     * @param cairo Whether it is the icon of the Cairo layout of the entry, which is smaller.
     * @return The drawable, or 0 if the plain icon of the entry is the one to show.
     */
    public static int getRvxEntryIconIdentifier(boolean cairo) {
        SettingsIconStyle style = style();
        RvxSettingsIcon menuIcon = SettingValues.enumValue(VisualIconSettings.menuIcon, RvxSettingsIcon.class);

        if (style == SettingsIconStyle.REGULAR && menuIcon == RvxSettingsIcon.EXTENSION) return 0;

        return getRvxEntryIconIdentifier(menuIcon, style, cairo);
    }

    /**
     * The icon that a choice of the RVX settings menu icon puts on the RVX settings entry in the selected style,
     * such as for the previews of the choices. Unlike {@link #getRvxEntryIconIdentifier(boolean)}, the plain
     * icon of the entry is a drawable of its own here.
     *
     * @return The drawable, or 0 if the app has none for the choice.
     */
    public static int getRvxEntryIconPreviewIdentifier(RvxSettingsIcon menuIcon) {
        return getRvxEntryIconIdentifier(menuIcon, style(), false);
    }

    private static int getRvxEntryIconIdentifier(RvxSettingsIcon menuIcon, SettingsIconStyle style, boolean cairo) {
        String entry = cairo ? RVX_ENTRY_CAIRO_ICON : RVX_ENTRY_ICON;
        String icon = entry + "_" + menuIcon.drawableName;
        String defaultIcon = entry + "_" + RvxSettingsIcon.EXTENSION.drawableName;

        if (style == SettingsIconStyle.YOUTUBE) {
            // The app's own icon of the entry, where the app has one.
            return firstIdentifier(
                    entry + SettingsIconStyle.YOUTUBE.suffix,
                    icon + SettingsIconStyle.BOLD_STOCK.suffix,
                    defaultIcon + SettingsIconStyle.BOLD_STOCK.suffix
            );
        }

        return firstIdentifier(
                icon + style.suffix,
                icon + SettingsIconStyle.REGULAR.suffix,
                defaultIcon + SettingsIconStyle.REGULAR.suffix
        );
    }

    private static int firstIdentifier(String... drawableNames) {
        for (String drawableName : drawableNames) {
            int identifier = ResourceUtils.getDrawableIdentifier(drawableName);
            if (identifier != 0) return identifier;
        }

        return 0;
    }

    /**
     * The key of the preference that has the drawable of the icon, which is the preference itself
     * unless it has the icon of another one.
     */
    private static String getIconKey(String key) {
        if (aliases == null && Utils.getContext() != null) {
            Map<String, String> loaded = new HashMap<>();

            String[] entries = ResourceUtils.getStringArray(ALIASES_ARRAY);
            if (entries != null) {
                for (String entry : entries) {
                    int separator = entry.indexOf('=');
                    if (separator > 0) loaded.put(entry.substring(0, separator), entry.substring(separator + 1));
                }
            }

            aliases = loaded;
        }

        String iconKey = aliases == null ? null : aliases.get(key);
        return iconKey == null ? key : iconKey;
    }

}
