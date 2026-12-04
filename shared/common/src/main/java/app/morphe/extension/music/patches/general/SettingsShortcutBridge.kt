/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-03
 */

@file:JvmName("SettingsShortcutBridge")

package app.morphe.extension.music.patches.general

import app.reseam.runtime.Export

/** Asks the theme class of the app for the drawable of its settings icon. The patch implements it. */
@Export
external fun appGearIconId(themeClass: Any): Int
