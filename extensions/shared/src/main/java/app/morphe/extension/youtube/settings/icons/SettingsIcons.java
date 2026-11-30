/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-30.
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

import android.content.Context;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceGroup;
import android.preference.PreferenceScreen;
import android.preference.SwitchPreference;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.youtube.settings.Settings;

/**
 * Gives the preferences of the RVX settings the icons and the rows of the selected style.
 * <p>
 * The preferences of the patch have the regular icons, and with every icon on, which is the default.
 * This changes them for the other styles and for fewer icons, see the 'Visual preferences icons' patch.
 */
@SuppressWarnings("deprecation")
public final class SettingsIcons {

    private static final String ICON_SUFFIX = "_icon";

    /**
     * Keys of the preferences that open a screen of the RVX settings, which have an icon without the full set.
     */
    private static final String PARENT_KEYS_ARRAY = "revanced_settings_icon_parent_keys";

    private static final String ABOUT_KEY_PREFIX = "revanced_about_";

    private static final String ROW_WITH_ICON = "revanced_preference_stock_icon";

    // Keeps the space of the icon without one, so rows with and without an icon line up.
    private static final String ROW_RESERVED_ICON = "revanced_preference_reserved_icon";

    private static final String ROW_WITHOUT_ICON = "revanced_preference_no_icon";

    private SettingsIcons() {
    }

    /**
     * Injection point.
     * Called once the preferences of the RVX settings are inflated.
     */
    public static void apply(PreferenceScreen root) {
        SettingsIconStyle style = Settings.SETTINGS_ICON_STYLE.get();
        boolean applyToAll = Settings.SETTINGS_ICON_APPLY_TO_ALL.get();

        if (style == SettingsIconStyle.YOUTUBE) {
            applyYouTubeStyle(root);
            return;
        }

        // The preferences have every regular icon already.
        if (style == SettingsIconStyle.REGULAR && applyToAll) return;
        if (style == SettingsIconStyle.BOLD && applyToAll) return;

        Set<String> parentKeys = applyToAll ? null : new HashSet<>(Arrays.asList(getParentKeys()));
        int iconRow = style == SettingsIconStyle.BOLD_STOCK ? ResourceUtils.getLayoutIdentifier(ROW_WITH_ICON) : 0;
        Set<Integer> defaultLayouts = iconRow == 0 ? Collections.emptySet() : getDefaultLayouts(root);

        for (Preference row : getRows(root)) {
            String key = row.getKey();
            if (key == null || !hasIcon(key)) continue;

            if (parentKeys != null && !parentKeys.contains(key)) {
                row.setIcon(null);
                continue;
            }

            if (iconRow != 0 && defaultLayouts.contains(row.getLayoutResource())) {
                row.setLayoutResource(iconRow);
            }
        }
    }

    /**
     * The YouTube style has icons on the preferences that open a screen and on the about rows, and
     * keeps the space of the icons on the other rows of a screen that has any.
     */
    private static void applyYouTubeStyle(PreferenceScreen root) {
        int iconRow = ResourceUtils.getLayoutIdentifier(ROW_WITH_ICON);
        int reservedRow = ResourceUtils.getLayoutIdentifier(ROW_RESERVED_ICON);
        int rowWithoutIcon = ResourceUtils.getLayoutIdentifier(ROW_WITHOUT_ICON);
        Set<Integer> defaultLayouts = getDefaultLayouts(root);

        for (PreferenceScreen screen : getScreens(root)) {
            List<Preference> rows = getScreenRows(screen);

            boolean hasIcons = false;
            for (Preference row : rows) {
                hasIcons |= isIconRow(row);
            }

            for (Preference row : rows) {
                row.setIcon(null);

                boolean iconRowOfScreen = isIconRow(row);
                if (iconRowOfScreen) {
                    int icon = ResourceUtils.getDrawableIdentifier(
                            row.getKey() + ICON_SUFFIX + SettingsIconStyle.YOUTUBE.suffix);
                    if (icon != 0) row.setIcon(icon);
                }

                int layout = iconRowOfScreen ? iconRow : (hasIcons ? reservedRow : rowWithoutIcon);
                if (layout != 0 && defaultLayouts.contains(row.getLayoutResource())) {
                    row.setLayoutResource(layout);
                }
            }
        }
    }

    /**
     * About is informational, so its rows keep their icons like the rows that open a screen.
     */
    private static boolean isIconRow(Preference row) {
        String key = row.getKey();
        return row instanceof PreferenceScreen || (key != null && key.startsWith(ABOUT_KEY_PREFIX));
    }

    private static boolean hasIcon(String key) {
        return ResourceUtils.getDrawableIdentifier(key + ICON_SUFFIX) != 0;
    }

    private static String[] getParentKeys() {
        String[] keys = ResourceUtils.getStringArray(PARENT_KEYS_ARRAY);
        return keys == null ? new String[0] : keys;
    }

    /**
     * The layouts a preference has without one of its own, as the patch only changes those.
     */
    private static Set<Integer> getDefaultLayouts(PreferenceScreen root) {
        Context context = root.getContext();

        Set<Integer> layouts = new HashSet<>();
        layouts.add(root.getLayoutResource());
        layouts.add(new Preference(context).getLayoutResource());
        layouts.add(new SwitchPreference(context).getLayoutResource());
        layouts.add(new ListPreference(context).getLayoutResource());
        return layouts;
    }

    /**
     * Every preference that is a row of a screen, which is not a category.
     */
    private static List<Preference> getRows(PreferenceGroup group) {
        List<Preference> rows = new ArrayList<>();
        collectRows(group, rows);
        return rows;
    }

    private static void collectRows(PreferenceGroup group, List<Preference> rows) {
        for (int i = 0, count = group.getPreferenceCount(); i < count; i++) {
            Preference preference = group.getPreference(i);

            if (!(preference instanceof PreferenceCategory)) {
                rows.add(preference);
            }
            if (preference instanceof PreferenceGroup child) {
                collectRows(child, rows);
            }
        }
    }

    /**
     * The screen and all the screens in it.
     */
    private static List<PreferenceScreen> getScreens(PreferenceScreen root) {
        List<PreferenceScreen> screens = new ArrayList<>();
        collectScreens(root, screens);
        return screens;
    }

    private static void collectScreens(PreferenceGroup group, List<PreferenceScreen> screens) {
        if (group instanceof PreferenceScreen screen) {
            screens.add(screen);
        }

        for (int i = 0, count = group.getPreferenceCount(); i < count; i++) {
            if (group.getPreference(i) instanceof PreferenceGroup child) {
                collectScreens(child, screens);
            }
        }
    }

    /**
     * The rows of a screen. A category belongs to its screen, but a screen in it is a row of the screen.
     */
    private static List<Preference> getScreenRows(PreferenceScreen screen) {
        List<Preference> rows = new ArrayList<>();
        collectScreenRows(screen, rows);
        return rows;
    }

    private static void collectScreenRows(PreferenceGroup group, List<Preference> rows) {
        for (int i = 0, count = group.getPreferenceCount(); i < count; i++) {
            Preference preference = group.getPreference(i);

            if (preference instanceof PreferenceCategory category) {
                collectScreenRows(category, rows);
            } else {
                rows.add(preference);
            }
        }
    }
}
