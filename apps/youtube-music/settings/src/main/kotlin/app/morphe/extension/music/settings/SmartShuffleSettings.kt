/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.music.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.toggle

/** Smart Shuffle has no settings row: its playlist-header Shuffle button long press flips this switch. */
object SmartShuffleSettings : SettingsGroup(MusicSettingsStrings) {
    val smartShuffleEnabled by
        toggle(default = false, key = "revanced_smart_shuffle", takesEffect = TakesEffect.IMMEDIATELY)
}
