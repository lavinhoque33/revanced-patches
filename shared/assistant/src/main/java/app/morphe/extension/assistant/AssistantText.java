/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.assistant;

import java.util.Locale;

import app.reseam.runtime.StringTable;

/** Text of the assistant, from the string catalog of the RVX settings. */
final class AssistantText {
    private static final String CATALOG = "reseam/rvx-lavin/strings/SharedSettingsStrings";
    private static final String PREFIX = "morphe_";

    private static StringTable table;

    private AssistantText() {
    }

    /**
     * @param name Name of the string, with or without the {@code morphe_} prefix of the original catalog.
     * @param args Values for the format specifiers of the text, if it has any.
     */
    static synchronized String str(String name, Object... args) {
        if (table == null) {
            table = new StringTable(CATALOG);
        }
        String text = table.get(name.startsWith(PREFIX) ? name.substring(PREFIX.length()) : name);
        return args.length == 0 ? text : String.format(Locale.getDefault(), text, args);
    }
}
