/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3337
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.layout.statusbar

import app.morphe.extension.youtube.patches.bindings.HideStatusBarPatch
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.general.navigation.navigationBarComponentsPatch
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsLayout
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.alwaysReturn
import app.reseam.patch.patch

@Suppress("unused")
val hideStatusBarPatch = patch(YouTubePatchStrings.hideStatusBar) {
    description(YouTubePatchStrings.hideStatusBarDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(navigationBarComponentsPatch)
    settings(youtubeSettings, *YouTubeSettingsLayout.HIDE_STATUS_BAR)

    execute {
        HideStatusBarPatch.isPatchIncluded.target.alwaysReturn(true)
    }
}
