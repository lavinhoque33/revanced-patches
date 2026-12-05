/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/2691
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-05.
 */

package app.morphe.patches.shared.misc.settings

import app.morphe.extension.shared.patches.bindings.SettingsNamePatch
import app.morphe.patches.shared.misc.settingsmenu.PreferenceSetTitleFingerprint
import app.morphe.patches.shared.settingmenu.PreferenceGroupFindPreferenceFingerprint
import app.reseam.patch.CodeScope
import app.reseam.patch.ValueRef

/** Key used by the YouTube settings screen for the RVX entry. */
const val YOUTUBE_SETTINGS_ENTRY_KEY = "revanced_settings_key"
const val YOUTUBE_SETTINGS_SECTION_KEY = "revanced_settings_section"

/** Renames the group heading when present, otherwise the settings entry itself. */
fun CodeScope.applyCustomSettingsName(screen: ValueRef, preferenceKey: String, sectionKey: String? = null) {
    val name = SettingsNamePatch.getCustomSettingsName()
    whenNotNull(name) {
        fun renameEntry() {
            val preference = screen.call(PreferenceGroupFindPreferenceFingerprint, string(preferenceKey))
            whenNotNull(preference) { preference.call(PreferenceSetTitleFingerprint, name) }
        }
        if (sectionKey == null) {
            renameEntry()
        } else {
            val section = screen.call(PreferenceGroupFindPreferenceFingerprint, string(sectionKey))
            whenNotNull(section) {
                section.call(PreferenceSetTitleFingerprint, name)
            }.otherwise {
                renameEntry()
            }
        }
    }
}
