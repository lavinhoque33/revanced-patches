/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.layout.playeroverlay

import app.morphe.extension.music.patches.general.bindings.OverlayFilterPatch
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.patch.PatchList.HIDE_PLAYER_OVERLAY_FILTER
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.morphe.patches.shared.mapping.hasResourceId
import app.morphe.patches.shared.mapping.resourceMappingPatch
import app.reseam.patch.after
import app.reseam.patch.dex.Opcode
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point

private val rows = SettingsRows()

/** The constructor of the player controls, which looks up the scrim view the controls overlay draws. */
private val PlayerControlScreenFingerprint = method("PlayerControlScreenFingerprint") {
    name("<init>")
    returns("V")
    literals(
        getResourceId(ResourceType.LAYOUT, "music_controls_overlay"),
        getResourceId(ResourceType.ID, "player_control_screen"),
    )
}

@Suppress("unused")
val playerOverlayFilterPatch = patch(HIDE_PLAYER_OVERLAY_FILTER.title) {
    description(HIDE_PLAYER_OVERLAY_FILTER.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    dependsOn(
        settingsPatch,
        resourceMappingPatch,
    )

    settings(musicSettings) { rows.sections() }

    execute {
        if (!hasResourceId(ResourceType.ID, "player_control_screen") ||
            !hasResourceId(ResourceType.LAYOUT, "music_controls_overlay")
        ) {
            log.warn("Hide player overlay filter: player_control_screen lookup unavailable.")
            return@execute
        }

        PlayerControlScreenFingerprint
            .point { literal(getResourceId(ResourceType.ID, "player_control_screen")) }
            .next { invokeVirtual { name("findViewById"); params("I") } }
            .next { opcode(Opcode.MOVE_RESULT_OBJECT) }
            .captureAs("scrim")
            .after { OverlayFilterPatch.trackPlayerScrim(capture("scrim")) }

        rows.addSwitchPreference(CategoryType.PLAYER, "revanced_hide_player_overlay_filter")
        HIDE_PLAYER_OVERLAY_FILTER.markIncluded()
    }
}
