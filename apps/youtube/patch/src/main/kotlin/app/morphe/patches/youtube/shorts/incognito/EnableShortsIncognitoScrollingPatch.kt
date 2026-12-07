/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5645
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-12-04
 */

package app.morphe.patches.youtube.shorts.incognito

import app.morphe.extension.youtube.patches.bindings.EnableShortsIncognitoScrollingPatch
import app.morphe.patches.youtube.general.spoofappversion.Endpoint
import app.morphe.patches.youtube.general.spoofappversion.addUserIncognitoHook
import app.morphe.patches.youtube.general.spoofappversion.canHookRequestBodies
import app.morphe.patches.youtube.general.spoofappversion.clientContextHookPatch
import app.morphe.patches.youtube.general.spoofappversion.resolveUserIncognitoFields
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.patch.PatchList.ENABLE_SHORTS_INCOGNITO_SCROLLING
import app.morphe.patches.youtube.utils.playservice.is_21_13_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.PatchRuntime
import app.reseam.patch.before
import app.reseam.patch.patch

private val rows = SettingsRows()

private fun PatchRuntime.skipPatch(missing: String) =
    log.warn("Enable Shorts scrolling in incognito: $missing not found, the patch is skipped.")

/**
 * Clears the incognito flag of the Shorts feed requests, so the server recommends Shorts while incognito
 * instead of answering with a page that says recommendations are off.
 *
 * Every hook point is resolved before anything is changed. When one is missing, the patch changes nothing
 * and leaves out its setting, because a setting without its hooks would do nothing.
 */
@Suppress("unused")
val enableShortsIncognitoScrollingPatch = patch(ENABLE_SHORTS_INCOGNITO_SCROLLING.title) {
    description(ENABLE_SHORTS_INCOGNITO_SCROLLING.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(
        settingsPatch,
        versionCheckPatch,
        clientContextHookPatch,
    )

    settings(youtubeSettings) { rows.sections() }

    execute {
        val userIncognitoFields = resolveUserIncognitoFields()
            ?: return@execute skipPatch("the user info incognito flag")

        if (!canHookRequestBodies(Endpoint.REEL_FEED)) {
            return@execute skipPatch("the Shorts feed request bodies")
        }

        // YouTube 21.13 is the oldest version with a soft refresh that was checked. YouTube 20.05 has none,
        // so only the incognito flag is cleared there. Newer versions must have the soft refresh to hook.
        val hasSoftRefresh = runCatching { ReelSoftRefreshFingerprint.method }.isSuccess
        if (!hasSoftRefresh && is_21_13_or_greater) {
            return@execute skipPatch("the Shorts soft refresh")
        }

        addUserIncognitoHook(
            userIncognitoFields,
            EnableShortsIncognitoScrollingPatch.overrideIncognito,
            EnableShortsIncognitoScrollingPatch.restoreDeviceOSName,
        )

        if (hasSoftRefresh) {
            ReelSoftRefreshFingerprint.before {
                whenTrue(EnableShortsIncognitoScrollingPatch.disableSoftRefresh()) { returnVoid() }
            }
        }

        rows.addPreference(arrayOf("SETTINGS: ENABLE_SHORTS_INCOGNITO_SCROLLING"))
        ENABLE_SHORTS_INCOGNITO_SCROLLING.markIncluded()
    }
}
