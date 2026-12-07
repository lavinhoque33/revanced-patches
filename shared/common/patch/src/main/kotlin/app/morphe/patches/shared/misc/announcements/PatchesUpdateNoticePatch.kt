// Modified by lavinhoque33, 2026-12-04
@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package app.morphe.patches.shared.misc.announcements

import app.morphe.extension.shared.patches.bindings.PatchesUpdateNoticePatch
import app.morphe.extension.shared.settings.PatchesUpdateSettings
import app.morphe.patches.shared.SharedPatchStrings
import app.morphe.patches.shared.mainactivity.injectOnCreateMethodCall
import app.reseam.patch.CompatiblePackage
import app.reseam.patch.ReseamPatch
import app.reseam.patch.patch
import app.reseam.patch.settings.SettingsHost
import app.reseam.patch.settings.SettingsPage
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.section
import app.reseam.patch.settings.stored

fun patchesUpdateNotice(
    compatibility: CompatiblePackage,
    host: SettingsHost,
    page: SettingsPage,
    settingsPatch: ReseamPatch,
    mainActivityResolvePatch: ReseamPatch,
) = patch(SharedPatchStrings.patchesUpdateNotice) {
    description(SharedPatchStrings.patchesUpdateNoticeDescription)
    compatibleWith(compatibility)
    dependsOn(settingsPatch, mainActivityResolvePatch)

    settings(host) {
        val version = bundle.version.substringBefore('+')
        val channel = if ('-' in version) "DEV" else "STABLE"
        listOf(
            section(
                page, page.title,
                PatchesUpdateSettings.patchesUpdateNotice.copy(default = channel),
                PatchesUpdateSettings.patchesUpdateCheck,
            ),
            stored(PatchesUpdateSettings.patchesUpdateLastCheck, PatchesUpdateSettings.patchesUpdateSkippedVersions),
        )
    }
    execute {
        injectOnCreateMethodCall(PatchesUpdateNoticePatch.showNoticeIfNeeded)
        onAction(PatchesUpdateSettings.patchesUpdateCheck) { PatchesUpdateNoticePatch.checkNow(activity) }
    }
}
