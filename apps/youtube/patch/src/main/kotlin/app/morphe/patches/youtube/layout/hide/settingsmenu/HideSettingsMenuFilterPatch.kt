/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/2029
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-05.
 */

package app.morphe.patches.youtube.layout.hide.settingsmenu

import app.morphe.extension.shared.patches.bindings.BaseSettingsMenuFilter
import app.morphe.extension.shared.patches.bindings.SettingsMenuFilterPicker
import app.morphe.extension.youtube.patches.bindings.SettingsMenuFilterPatch
import app.morphe.extension.youtube.settings.SettingsMenuFilterSettings
import app.morphe.patches.shared.misc.settings.YOUTUBE_SETTINGS_ENTRY_KEY
import app.morphe.patches.shared.misc.settings.YOUTUBE_SETTINGS_SECTION_KEY
import app.morphe.patches.shared.misc.settingsmenu.injectSettingsMenuFilterHook
import app.morphe.patches.shared.settingmenu.PreferenceGroupFindPreferenceFingerprint
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.fix.preference.addPreferenceScreenHook
import app.morphe.patches.youtube.utils.fix.preference.fixPreferenceIconPatch
import app.morphe.patches.youtube.utils.patch.PatchList.SETTINGS_MENU_FILTER
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.patch
import app.reseam.patch.settings.onAction

private val rows = SettingsRows()

@Suppress("unused")
val hideSettingsMenuFilterPatch = patch(SETTINGS_MENU_FILTER.title) {
    description(SETTINGS_MENU_FILTER.summary)
    dependsOn(
        settingsPatch,
        sharedExtensionPatch,
        fixPreferenceIconPatch,
    )

    compatibleWith(COMPATIBILITY_YOUTUBE)

    settings(youtubeSettings) { rows.sections() }

    execute {
        rows.addPreference(
            arrayOf(
                "SETTINGS: HIDE_SETTINGS_MENU_FILTER"
            )
        )
        onAction(SettingsMenuFilterSettings.settingsMenuFilter) { SettingsMenuFilterPicker.show(activity) }
        SETTINGS_MENU_FILTER.markIncluded()

        injectSettingsMenuFilterHook(SettingsMenuFilterPatch.getNeedles)

        addPreferenceScreenHook { screen ->
            val needles = SettingsMenuFilterPatch.getNeedles()
            whenNotNull(needles) {
                BaseSettingsMenuFilter.beginCapture()
                for (key in listOf(YOUTUBE_SETTINGS_ENTRY_KEY, YOUTUBE_SETTINGS_SECTION_KEY)) {
                    val ownPreference = screen.call(PreferenceGroupFindPreferenceFingerprint, string(key))
                    whenNotNull(ownPreference) { BaseSettingsMenuFilter.protect(ownPreference) }
                }
                BaseSettingsMenuFilter.hideMatching(screen, needles, nullObject)
                BaseSettingsMenuFilter.endCapture()
            }
        }
    }
}
