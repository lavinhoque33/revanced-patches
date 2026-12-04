/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.general.orientation

import app.morphe.extension.music.patches.general.bindings.ForcePortraitOrientationPatch
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.mainactivity.mainActivityResolvePatch
import app.morphe.patches.music.utils.patch.PatchList.FORCE_PORTRAIT_ORIENTATION
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.mainactivity.injectOnCreateMethodCall
import app.reseam.patch.patch

private val rows = SettingsRows()

@Suppress("unused")
val forcePortraitOrientationPatch = patch(FORCE_PORTRAIT_ORIENTATION.title) {
    description(FORCE_PORTRAIT_ORIENTATION.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    dependsOn(
        mainActivityResolvePatch,
        settingsPatch,
    )

    settings(musicSettings) { rows.sections() }

    execute {
        // The hook runs at the start of MusicActivity.onCreate, in front of the settings hook.
        injectOnCreateMethodCall(ForcePortraitOrientationPatch.setRequestedOrientation)

        rows.addSwitchPreference(CategoryType.GENERAL, "revanced_force_portrait_orientation")

        FORCE_PORTRAIT_ORIENTATION.markIncluded()
    }
}
