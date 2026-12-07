// Modified by lavinhoque33, 2026-12-04

package app.morphe.extension.shared.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.action
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.text

object PatchesUpdateSettings : SettingsGroup(SharedSettingsStrings) {
    val patchesUpdateNotice by choice(
        key = "revanced_patches_update_notice",
        default = "STABLE",
        choices = listOf(
            Choice("OFF", SharedSettingsStrings.revancedPatchesUpdateOff),
            Choice("STABLE", SharedSettingsStrings.revancedPatchesUpdateStable),
            Choice("DEV", SharedSettingsStrings.revancedPatchesUpdateDevelopment),
        ),
    )
    val patchesUpdateCheck by action(key = "revanced_patches_update_check")
    val patchesUpdateLastCheck by text(key = "revanced_patches_update_last_check", default = "0")
    val patchesUpdateSkippedVersions by text(key = "revanced_patches_update_skipped_versions", default = "")
}
