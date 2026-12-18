/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5441
 * https://github.com/MorpheApp/morphe-patches/pull/5484
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.youtube.interaction.cast

import app.morphe.patches.shared.misc.fix.proto.fixProtoLibraryPatch
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.auth.authHookPatch
import app.morphe.patches.youtube.utils.auth.watchedAccountHookInstalled
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_21_23_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.PatchRuntime
import app.reseam.patch.patch

private const val EXTENSION_SERVICE = "app.morphe.extension.youtube.cast.CastAdFreeService"
private const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
private const val FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK = 2

private val rows = SettingsRows()

/**
 * Lists every Cast device a second time, marked "(no ads)", in the Cast menu of the app. A device picked that way
 * is cast to from this phone, which sends the video without ads.
 *
 * Install-only: the foreground service that streams to the device and the permission that lets Android 17 reach
 * the local network need new manifest entries, which a mounted app cannot get. Mount builds keep the native Cast.
 */
@Suppress("unused")
val castAdFreePatch = patch(YouTubePatchStrings.castWithoutAds) {
    description(YouTubePatchStrings.castWithoutAdsDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(
        sharedExtensionPatch,
        settingsPatch,
        versionCheckPatch,
        castingPatch,
        authHookPatch,
        fixProtoLibraryPatch,
    )

    settings(youtubeSettings) { rows.sections() }

    execute {
        if (!is_21_23_or_greater) {
            log.warn("Casting without ads requires YouTube 21.23 or newer.")
            return@execute
        }
        if (!watchedAccountHookInstalled) {
            log.warn("Casting without ads is unavailable because the selected account is not tracked.")
            return@execute
        }

        val route = try {
            resolveCastRoute()
        } catch (exception: Exception) {
            log.warn("Casting without ads: the Cast menu code was not found (${exception.message}).")
            return@execute
        }

        installCastRoute(route)
        addCastManifestEntries()
        rows.addPreference(arrayOf("SETTINGS: CAST_WITHOUT_ADS"))
    }
}

private fun PatchRuntime.addCastManifestEntries() = manifest.edit {
    val permissions = findByTag("uses-permission")
    if (permissions.none { it["android:name"] == LOCAL_NETWORK_PERMISSION }) {
        // Android 17 requires local network access to find and connect to Cast devices.
        root.appendChild(createElement("uses-permission").apply {
            this["android:name"] = LOCAL_NETWORK_PERMISSION
        })
    }

    val application = requireNotNull(findByTag("application").firstOrNull()) {
        "Could not find the patched application's manifest node"
    }
    // YouTube already declares the permissions for a media playback foreground service.
    application.appendChild(createElement("service").apply {
        this["android:name"] = EXTENSION_SERVICE
        setBool("android:exported", false)
        setInt("android:foregroundServiceType", FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
    })
}
