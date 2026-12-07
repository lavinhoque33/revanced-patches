/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/2029
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.layout.hide.settingsmenu

import app.morphe.patches.shared.misc.settingsmenu.PreferenceSetTitleFingerprint
import app.morphe.patches.shared.settingmenu.PreferenceGroupFindPreferenceFingerprint
import app.reseam.patch.dex.Opcode
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.point

private const val PREFERENCE = "Landroidx/preference/Preference;"

private const val SETTINGS_HEADERS_FRAGMENT_CLASS =
    "Lcom/google/android/apps/youtube/music/settings/fragment/SettingsHeadersFragment;"

/**
 * YT Music top-level Settings fragment. The return hook preserves the fragment receiver even
 * when onCreatePreferences reuses its register for the peer object.
 */
internal val SettingsHeadersOnCreatePreferencesFingerprint = method("SettingsHeadersOnCreatePreferencesFingerprint") {
    inClass(klass(SETTINGS_HEADERS_FRAGMENT_CLASS))
    name("onCreatePreferences")
    returns("V")
    params("Landroid/os/Bundle;", "Ljava/lang/String;")
    opcode(Opcode.IGET_OBJECT)
    accesses { type(SETTINGS_HEADERS_FRAGMENT_CLASS) }
}

/**
 * The android:key field of a preference. The recursive PreferenceGroup.findPreference compares it with its key
 * argument, and no other String field of Preference is read first.
 */
internal val PreferenceKeyFieldMatch0 = PreferenceGroupFindPreferenceFingerprint.point {
    opcode(Opcode.IGET_OBJECT)
    field { owner(PREFERENCE); type("Ljava/lang/String;") }
}

/** The title field of a preference, the only CharSequence field Preference.setTitle writes. */
internal val PreferenceTitleFieldMatch0 = PreferenceSetTitleFingerprint.point {
    opcode(Opcode.IPUT_OBJECT)
    field { owner(PREFERENCE); type("Ljava/lang/CharSequence;") }
}
