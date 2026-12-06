/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.music.patches.scrobbling;

import app.morphe.extension.music.settings.ScrobblingSettings;
import app.reseam.runtime.Export;

/**
 * Which metadata rows take changes. They need either service switched on, not both,
 * and the custom regex also needs the cleanup it extends.
 */
public final class ScrobblingAvailability {

    private ScrobblingAvailability() {
    }

    @Export
    public static boolean isMetadataEnabled() {
        return ScrobblingSettings.listenbrainzEnabled.getValue() || ScrobblingSettings.lastfmEnabled.getValue();
    }

    @Export
    public static boolean isCustomRegexEnabled() {
        return isMetadataEnabled() && ScrobblingSettings.scrobblingMetadataCleanup.getValue();
    }
}
