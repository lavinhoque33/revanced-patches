/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04.
 */
package app.morphe.extension.shared.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.action

/** The settings of both apps that belong to RVX Runtime, the companion module of mounted (root) apps. */
object RuntimeSettings : SettingsGroup(SharedSettingsStrings) {
    /** Opens the sheet with the connection to RVX Runtime and the features it offers. */
    val runtimeStatus by action(
        key = "rvx_runtime_status",
        icon = SharedPreferenceIcons.icon("rvx_runtime_status"),
    )
}
