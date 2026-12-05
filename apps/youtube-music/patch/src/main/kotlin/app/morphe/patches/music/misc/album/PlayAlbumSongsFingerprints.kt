/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3471
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.misc.album

import app.morphe.patches.shared.exactFlags
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.method

/** The account-scoped wrapper that reads the built-in Don't play music videos preference. */
internal val SharedPreferencesGetBooleanFingerprint = method("SharedPreferencesGetBooleanFingerprint") {
    name("getBoolean")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("Z")
    params("Ljava/lang/String;", "Z")
    custom { "Landroid/content/SharedPreferences;" in classDef.interfaces }
}
