/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5441
 *
 * Modified by lavin33, 2026-12-04
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.toggle

/** Settings of casting to a TV, in Player → Casting. */
object CastingSettings : SettingsGroup(YouTubeSettingsStrings) {
    val restoreOldCastBehavior by
        toggle(
            default = false,
            key = "rvx_restore_old_cast_behavior",
            takesEffect = TakesEffect.ON_RESTART,
            icon = PreferenceIcons.icon("revanced_hide_player_cast_button"),
        )
}
