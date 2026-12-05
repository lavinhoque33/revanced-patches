/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-02.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.utils.mediasession

import app.morphe.extension.music.patches.utils.bindings.MusicMediaSession
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.playservice.is_8_51_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.shared.misc.media.MediaSessionSetMetadataFingerprintMatch0
import app.reseam.patch.before
import app.reseam.patch.patch

/** Capture Music's own session. Older miniplayers still use Music's notification actions. */
val musicMediaSessionPatch = patch {
    dependsOn(sharedExtensionPatch, versionCheckPatch)

    execute {
        if (!is_8_51_or_greater) return@execute

        MediaSessionSetMetadataFingerprintMatch0.captureArgumentAs("musicSession", 0).before {
            MusicMediaSession.onMediaSessionMetadata(capture("musicSession"))
        }
    }
}
