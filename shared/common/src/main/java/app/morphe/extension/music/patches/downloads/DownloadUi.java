/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.music.patches.downloads;

import java.util.Locale;

import app.morphe.extension.shared.utils.ResourceUtils;

/** Resolves the localized runtime resources installed by the Music downloads patch. */
public final class DownloadUi {
    private DownloadUi() {}

    public static String str(String key, Object... args) {
        String text = ResourceUtils.getString(key);
        return args.length == 0 ? text : String.format(Locale.getDefault(), text, args);
    }
}
