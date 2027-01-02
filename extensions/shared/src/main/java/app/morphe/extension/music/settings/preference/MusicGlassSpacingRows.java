/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavin33, 2026-12-04.
 */

package app.morphe.extension.music.settings.preference;

import android.preference.Preference;
import android.preference.PreferenceGroup;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

import app.morphe.extension.music.settings.Settings;
import app.morphe.extension.shared.settings.BooleanSetting;
import app.morphe.extension.shared.settings.IntegerSetting;

/**
 * The rows of the spacing sliders. Each is on the screen only while the glass style whose preview dialog also
 * has the slider is off, also right after that style is switched.
 */
@SuppressWarnings("deprecation")
final class MusicGlassSpacingRows {
    private record Row(PreferenceGroup group, Preference preference, IntegerSetting setting, BooleanSetting glass) {
    }

    private final List<Row> rows = new ArrayList<>(2);

    MusicGlassSpacingRows(PreferenceGroup screen) {
        add(screen, Settings.NAVIGATION_BAR_BOTTOM_SPACING, Settings.NAVIGATION_BAR_GLASS);
        add(screen, Settings.NAVIGATION_BAR_MINIPLAYER_GAP, Settings.MINIPLAYER_GLASS);
    }

    private void add(PreferenceGroup screen, IntegerSetting setting, BooleanSetting glass) {
        PreferenceGroup group = findParent(screen, setting.key);
        // The rows are absent if the app has no glass styles.
        if (group != null) rows.add(new Row(group, group.findPreference(setting.key), setting, glass));
    }

    @Nullable
    private static PreferenceGroup findParent(PreferenceGroup group, String key) {
        for (int i = 0, count = group.getPreferenceCount(); i < count; i++) {
            Preference preference = group.getPreference(i);
            if (key.equals(preference.getKey())) return group;

            if (preference instanceof PreferenceGroup subgroup) {
                PreferenceGroup parent = findParent(subgroup, key);
                if (parent != null) return parent;
            }
        }
        return null;
    }

    /**
     * @return If a row was added or removed.
     */
    boolean update() {
        boolean changed = false;
        for (Row row : rows) {
            final boolean wanted = !row.glass.get();
            if (wanted == (row.group.findPreference(row.setting.key) != null)) continue;

            if (wanted) {
                // The row keeps its order, and was not updated while it was off the screen.
                row.preference.setEnabled(row.setting.isAvailable());
                row.group.addPreference(row.preference);
            } else {
                row.group.removePreference(row.preference);
            }
            changed = true;
        }
        return changed;
    }
}
