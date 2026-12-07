/*
 * Copyright (C) 2026 anddea
 * https://github.com/anddea/revanced-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.layout.hide.settingsmenu

import app.morphe.extension.music.patches.bindings.SettingsMenuFilterPatch
import app.morphe.extension.music.patches.bindings.SettingsMenuNativeFields
import app.morphe.extension.music.settings.GeneralSettings
import app.morphe.extension.shared.patches.bindings.SettingsMenuFilterPicker
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.patch.PatchList.SETTINGS_MENU_FILTER
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.makePublic
import app.morphe.patches.shared.misc.settingsmenu.PreferenceSetTitleFingerprint
import app.morphe.patches.shared.misc.settingsmenu.PreferenceSetVisibleFingerprint
import app.morphe.patches.shared.misc.settingsmenu.implementSettingsMenuPreferences
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.field
import app.reseam.patch.patch
import app.reseam.patch.settings.onAction

private const val PREFERENCE = "Landroidx/preference/Preference;"
private const val SETTINGS_HEADERS_FRAGMENT_CLASS =
    "Lcom/google/android/apps/youtube/music/settings/fragment/SettingsHeadersFragment;"

private val rows = SettingsRows()

@Suppress("unused")
val hideSettingsMenuFilterPatch = patch(SETTINGS_MENU_FILTER.title) {
    description(SETTINGS_MENU_FILTER.summary)
    dependsOn(
        settingsPatch,
        sharedExtensionPatch
    )

    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    settings(musicSettings) { rows.sections() }

    execute {
        rows.add(CategoryType.GENERAL, "morphe_settings_menu_filter_screen")
        rows.addTextPreference(CategoryType.GENERAL, "morphe_settings_menu_filter_strings")
        onAction(GeneralSettings.settingsMenuFilterScreen) { SettingsMenuFilterPicker.show(activity) }

        SETTINGS_MENU_FILTER.markIncluded()

        rows.store(GeneralSettings.settingsMenuFilterKeys)

        // Rows are told apart by the key of their native preference, so the selection survives a language change.
        implementSettingsMenuPreferences()
        val keyField = PreferenceKeyFieldMatch0.field("keyField")
        val titleField = PreferenceTitleFieldMatch0.field("titleField")
        makePublic(keyField, titleField)
        SettingsMenuNativeFields.nativeKey.implement {
            returnValue(param(0).cast(PREFERENCE).field(keyField))
        }
        SettingsMenuNativeFields.nativeTitle.implement {
            returnValue(param(0).cast(PREFERENCE).field(titleField))
        }

        PreferenceSetTitleFingerprint.before { SettingsMenuFilterPatch.onTitleChanged(thisObject, param(0)) }
        PreferenceSetVisibleFingerprint.before {
            param(0).assign(SettingsMenuFilterPatch.onVisibilityChanged(thisObject, param(0)))
        }

        // Music 6.20 has two returns after inflation, so the hook runs at every one of them.
        SettingsHeadersOnCreatePreferencesFingerprint.after {
            val screen = thisObject.callVirtual(
                SETTINGS_HEADERS_FRAGMENT_CLASS,
                "getPreferenceScreen",
                "()Landroidx/preference/PreferenceScreen;",
            )
            whenNotNull(screen) {
                val context = thisObject.callVirtual(
                    SETTINGS_HEADERS_FRAGMENT_CLASS,
                    "getContext",
                    "()Landroid/content/Context;",
                )
                SettingsMenuFilterPatch.filterHeaders(screen, context)
            }
        }
    }
}
