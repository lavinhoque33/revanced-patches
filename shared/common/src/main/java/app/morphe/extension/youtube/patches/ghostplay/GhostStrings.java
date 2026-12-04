/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.extension.youtube.patches.ghostplay;

import java.util.Locale;

import app.morphe.extension.shared.utils.ResourceUtils;

public final class GhostStrings {
    private GhostStrings() {}

    public static String str(String key) {
        return ResourceUtils.getString(key);
    }

    public static String str(String key, Object... arguments) {
        return String.format(Locale.getDefault(), ResourceUtils.getString(key), arguments);
    }
}
