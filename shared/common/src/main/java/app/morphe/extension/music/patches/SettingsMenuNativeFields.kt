/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04
 */

@file:JvmName("SettingsMenuNativeFields")

package app.morphe.extension.music.patches

import app.reseam.runtime.Export

/** The android:key of a native preference, which is the same in every language. The patch implements it. */
@Export
external fun nativeKey(preference: Any): String?

/** The title a native preference shows, not its summary. The patch implements it. */
@Export
external fun nativeTitle(preference: Any): CharSequence?
