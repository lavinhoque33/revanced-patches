/*
 * Copyright 2026 Morphe.
 * Copyright (C) 2026 lavinhoque33
 * https://github.com/MorpheApp/morphe-patches/pull/5137
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.video.effects

import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.misc.videoeffects.addVideoEffectsHooks
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.dismiss.dismissPlayerHookPatch
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_20_51_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.video.videoid.hookVideoId
import app.morphe.patches.youtube.video.videoid.videoIdPatch
import app.reseam.patch.patch

private val rows = SettingsRows()

@Suppress("unused")
val videoEffectsPatch = patch(YouTubePatchStrings.videoEffects) {
    description(YouTubePatchStrings.videoEffectsDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    // The video is reloaded when the effect changes, which needs the dismiss hook.
    dependsOn(sharedExtensionPatch, settingsPatch, versionCheckPatch, videoIdPatch, dismissPlayerHookPatch)
    settings(youtubeSettings) { rows.sections() }

    execute {
        // The OpenGL video renderer that the effects use was added to the app in 20.51.
        if (!is_20_51_or_greater) {
            return@execute log.warn("Video effects: this patch needs YouTube 20.51 or newer. Skipping it.")
        }

        val missing = addVideoEffectsHooks(::hookVideoId)
        if (missing != null) {
            return@execute log.warn("Video effects: the video renderer has no $missing. Skipping it.")
        }
        resources.copyResources(
            "shared/videoeffects", "drawable", "morphe_ic_video_effect.xml", "morphe_ic_video_effect_delete.xml",
        )
        rows.addPreference(arrayOf("PREFERENCE_SCREEN: VIDEO", "SETTINGS: VIDEO_EFFECTS"))
    }
}
