/*
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.general.autocaptions

import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.patch.PatchList.CAPTIONS
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.patch

internal val captionRows = SettingsRows()

@Suppress("unused")
val captionsPatch = patch(CAPTIONS.title) {
    description(CAPTIONS.summary)
    dependsOn(
        settingsPatch,
        autoCaptionsPatch,
        preferredCaptionLanguagePatch,
        translatedCaptionPensPatch,
        captionTrackCapturePatch,
        captionWindowMeasurePatch,
        stableCaptionBlocksPatch,
        captionViewportPatch,
        captionTimingOffsetPatch,
    )
    compatibleWith(COMPATIBILITY_YOUTUBE)

    settings(youtubeSettings) { captionRows.sections() }

    execute {
        captionRows.addPreference(arrayOf("PREFERENCE_SCREEN: PLAYER", "SETTINGS: BILINGUAL_CAPTIONS"))
        CAPTIONS.markIncluded()
    }
}
