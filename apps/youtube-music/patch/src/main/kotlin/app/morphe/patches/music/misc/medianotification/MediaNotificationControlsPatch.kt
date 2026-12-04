/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.misc.medianotification

import app.morphe.extension.music.patches.misc.bindings.MediaNotificationControlsPatch
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.patch.PatchList.MEDIA_NOTIFICATION_CONTROLS
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.misc.media.MediaSessionSetPlaybackStateFingerprintMatch0
import app.reseam.patch.before
import app.reseam.patch.patch

private val rows = SettingsRows()

@Suppress("unused")
val mediaNotificationControlsPatch = patch(MEDIA_NOTIFICATION_CONTROLS.title) {
    description(MEDIA_NOTIFICATION_CONTROLS.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    dependsOn(settingsPatch)

    settings(musicSettings) { rows.sections() }

    execute {
        // Inserted directly before the call, so the filtered state is what the session receives and a hook
        // added earlier or later still runs before the call.
        MediaSessionSetPlaybackStateFingerprintMatch0.captureArgumentAs("state", 1).before {
            capture("state").assign(MediaNotificationControlsPatch.changePlaybackState(capture("state")))
        }

        rows.addSwitchPreference(CategoryType.PLAYER, "revanced_hide_notification_media_prev_next")
        rows.addSwitchPreference(CategoryType.PLAYER, "revanced_disable_notification_media_seekbar")

        MEDIA_NOTIFICATION_CONTROLS.markIncluded()
    }
}
