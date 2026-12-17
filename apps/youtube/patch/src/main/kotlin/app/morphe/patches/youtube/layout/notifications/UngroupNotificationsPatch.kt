/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/4896
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.layout.notifications

import app.morphe.extension.youtube.patches.bindings.UngroupNotificationsPatch
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.patch.PatchList.UNGROUP_NOTIFICATIONS
import app.morphe.patches.youtube.utils.playertype.playerTypeHookPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.video.information.videoInformationPatch
import app.morphe.patches.youtube.video.videoid.hookBackgroundPlayVideoId
import app.morphe.patches.youtube.video.videoid.hookVideoId
import app.morphe.patches.youtube.video.videoid.videoIdPatch
import app.reseam.patch.before
import app.reseam.patch.patch

private val rows = SettingsRows()

@Suppress("unused")
val ungroupNotificationsPatch = patch(UNGROUP_NOTIFICATIONS.title) {
    description(UNGROUP_NOTIFICATIONS.summary)
    dependsOn(
        sharedExtensionPatch,
        settingsPatch,
        videoIdPatch,
        videoInformationPatch,
        playerTypeHookPatch,
    )

    compatibleWith(COMPATIBILITY_YOUTUBE)

    settings(youtubeSettings) { rows.sections() }

    execute {
        val constructors = when (val version = manifest.versionName) {
            "20.05.46" -> listOf(
                NetworkResponseBytesConstructorOldFingerprint to UngroupNotificationsPatch.ungroupNotificationBytes,
            )
            "21.13.164", "21.39.525" -> listOf(
                NetworkResponseBytesConstructorFingerprint to UngroupNotificationsPatch.ungroupNotificationBytes,
                NetworkResponseBuffersConstructorLegacyFingerprint to
                    UngroupNotificationsPatch.ungroupNotificationBuffers,
            )
            "21.45.90", "21.49.128" -> listOf(
                NetworkResponseBytesConstructorFingerprint to UngroupNotificationsPatch.ungroupNotificationBytes,
                NetworkResponseBuffersConstructorFingerprint to UngroupNotificationsPatch.ungroupNotificationBuffers,
            )
            else -> {
                log.warn("Ungroup notifications: unsupported YouTube version $version.")
                return@execute
            }
        }

        // Resolve both response routes before registering hooks or exposing the switch.
        for ((constructor, _) in constructors) {
            try {
                constructor.method
            } catch (_: IllegalStateException) {
                log.warn("Ungroup notifications: a required response constructor was not found.")
                return@execute
            }
        }

        constructors.forEach { (constructor, ungroup) ->
            constructor.before { param(1).assign(call(ungroup, param(1))) }
        }
        hookVideoId(UngroupNotificationsPatch.onVideoLoaded)
        hookBackgroundPlayVideoId(UngroupNotificationsPatch.onVideoLoaded)
        rows.addPreference(arrayOf("PREFERENCE_SCREEN: FEED", "SETTINGS: UNGROUP_NOTIFICATIONS"))
        UNGROUP_NOTIFICATIONS.markIncluded()
    }
}
