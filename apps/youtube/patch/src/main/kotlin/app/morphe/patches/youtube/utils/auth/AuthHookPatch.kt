// Modified by lavinhoque33, 2026-12-04.
// Modified by lavin33, 2026-12-04.

/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package app.morphe.patches.youtube.utils.auth

import app.morphe.extension.shared.innertube.utils.bindings.AuthUtils
import app.morphe.patches.shared.fieldFromToString
import app.morphe.patches.shared.misc.request.buildRequestPatch
import app.morphe.patches.shared.misc.request.hookBuildRequest
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_21_02_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.reseam.patch.RunList
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.patch

private val watchedAccountHooked = RunList<Boolean>()

/** Whether the selected account is tracked, which the extension reads with AuthUtils.getStableAccountId. */
internal val watchedAccountHookInstalled get() = watchedAccountHooked.values.isNotEmpty()

val authHookPatch = patch {
    dependsOn(
        sharedExtensionPatch,
        buildRequestPatch,
        versionCheckPatch,
    )

    execute {
        val pageIdField = AccountIdentityToStringFingerprint.fieldFromToString(GET_PAGE_ID_STRING).ref
        val incognitoField = AccountIdentityToStringFingerprint.fieldFromToString(IS_INCOGNITO_STRING).ref

        if (hookWatchedAccount(pageIdField, incognitoField)) {
            watchedAccountHooked.add(true)
        } else {
            log.warn("Mark as watched is unavailable: could not track the selected YouTube account.")
        }

        val pageIdFingerprints = mutableListOf(getPageIdFingerprint(pageIdField))

        if (is_21_02_or_greater) {
            pageIdFingerprints += isEmptyPageIdFingerprint(pageIdField)
        }

        pageIdFingerprints.forEach {
            pageIdFingerprintMatch0(it, pageIdField).captureAs("pageId").after {
                AuthUtils.setPageId(capture("pageId"))
            }
        }

        // The incognito status is returned right after it is read.
        getIncognitoStatusFingerprintMatch0(incognitoField).forEach {
            captureAs("incognito", "Z").before { AuthUtils.setIncognitoStatus(capture("incognito")) }
        }

        hookBuildRequest(AuthUtils.setRequestHeaders)
    }
}
