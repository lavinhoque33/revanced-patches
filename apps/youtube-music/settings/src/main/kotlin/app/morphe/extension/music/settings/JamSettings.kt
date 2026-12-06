/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.music.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.action
import app.reseam.patch.settings.toggle

object JamSettings : SettingsGroup(MusicSettingsStrings) {
    val jamEnabled by
        toggle(
            default = false,
            key = "morphe_music_jam_enabled",
            takesEffect = TakesEffect.ON_RESTART,
        )
    val jamDownload by action(key = "morphe_music_jam_download")
    val jamControls by action(key = "morphe_music_jam_controls")
    val jamCompanionPackage by action(key = "morphe_music_jam_companion_package")
}
