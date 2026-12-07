// Modified by lavinhoque33, 2026-12-04

package app.morphe.extension.shared.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.action

object TranslationSettings : SettingsGroup(SharedSettingsStrings) {
    val translations by action(key = "revanced_translations", icon = SharedPreferenceIcons.icon("revanced_translations"))
}
