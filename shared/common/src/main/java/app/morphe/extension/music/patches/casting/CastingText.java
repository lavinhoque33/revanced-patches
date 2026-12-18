/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 * Written by lavin33, 2026-12-04.
 */

package app.morphe.extension.music.patches.casting;

import java.util.Locale;

import app.morphe.extension.shared.utils.ResourceUtils;

/** The strings of the speaker route, which the patch adds to the app with the resources it needs. */
final class CastingText {
    private CastingText() {
    }

    static String str(String key, Object... args) {
        String text = ResourceUtils.getString(key);
        return args.length == 0 ? text : String.format(Locale.getDefault(), text, args);
    }
}
