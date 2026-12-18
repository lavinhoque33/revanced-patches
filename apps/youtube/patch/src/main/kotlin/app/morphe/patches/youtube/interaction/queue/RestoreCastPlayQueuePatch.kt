/*
 * Copyright 2026 Morphe.
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.interaction.queue

import app.morphe.extension.youtube.patches.queue.bindings.CastPlayQueuePatch
import app.morphe.extension.youtube.settings.VideoNativePlaybackSettings
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.patches.shared.overrideResult
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.interaction.cast.disconnectOnVideoSelectDecision
import app.morphe.patches.youtube.interaction.cast.remoteWatchHandler
import app.morphe.patches.youtube.utils.castbutton.nativeBooleanDecision
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_21_02_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.points
import app.reseam.patch.settings.section

private const val DISABLE_PLAY_QUEUE_DIALOG = 45414906L

@Suppress("unused")
val restoreCastPlayQueuePatch = patch(YouTubePatchStrings.restoreCastPlayQueue) {
    description(YouTubePatchStrings.restoreCastPlayQueueDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch, versionCheckPatch)
    settings(youtubeSettings) { rows.values }

    execute {
        val legacyGetter = methods("Legacy Cast dialog flag") {
            returns("Z")
            params()
            literals(DISABLE_PLAY_QUEUE_DIALOG)
        }.all.singleOrNull()
        val handler = remoteWatchHandler.single()
        val dialog = handler.nativeBooleanDecision(DISABLE_PLAY_QUEUE_DIALOG) ?: legacyGetter?.let { getter ->
            handler.points {
                where { methodRef?.let { it.definingClass == getter.owner && it.name == getter.name && it.proto == getter.proto } == true }
                then { opcode(Opcode.MOVE_RESULT) }
            }.all.singleOrNull()
        }
        val disconnect = disconnectOnVideoSelectDecision()
        if (dialog == null || (is_21_02_or_greater && disconnect == null)) {
            log.warn("Restore Cast Play/Queue: the native Cast video selection decisions were not found.")
            return@execute
        }
        // The Casting patch hooks the same decision for its own setting. Both are `original && condition`.
        dialog.overrideResult { original -> CastPlayQueuePatch.disablePlayQueueDialog(original) }
        disconnect?.overrideResult { original -> CastPlayQueuePatch.useStockCastRestriction(original) }
        rows.add(section(YouTubeSettingsPages.video, YouTubeSettingsStrings.sectionRevancedPreferenceScreenVideoTitle,
            VideoNativePlaybackSettings.restoreCastPlayQueue))
    }
}

private val rows = app.reseam.patch.RunList<app.reseam.patch.settings.SettingsSection>()
