/*
 * Copyright (C) 2026 lavinhoque33
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 *
 * Ported from Morphe's "Hold gesture":
 * Copyright 2026 Morphe. https://github.com/MorpheApp/morphe-patches/pull/5099
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.patches.youtube.interaction.holdgesture

import app.morphe.extension.youtube.holdgesture.bindings.HoldGestureController
import app.morphe.patches.shared.addInMorpheOrder
import app.morphe.patches.shared.morpheOrderPatch
import app.morphe.patches.youtube.player.components.tapAndHoldRunnable
import app.morphe.patches.youtube.player.components.tapAndHoldRunnablePatch
import app.morphe.patches.youtube.utils.bottomsheet.bottomSheetHookPatch
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.engagement.engagementPanelHookPatch
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.lockmodestate.lockModeStateHookPatch
import app.morphe.patches.youtube.utils.patch.PatchList.HOLD_GESTURE
import app.morphe.patches.youtube.utils.playercontrols.playerControlsPatch
import app.morphe.patches.youtube.utils.playertype.playerTypeHookPatch
import app.morphe.patches.youtube.utils.resourceid.insetOverlayViewLayout
import app.morphe.patches.youtube.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.utils.youtubeControlsOverlayFingerprint
import app.morphe.patches.youtube.video.information.videoInformationPatch
import app.reseam.patch.PointTarget
import app.reseam.patch.after
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.literal
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points

private val rows = SettingsRows()

/**
 * Takes over the tap and hold (2x) of the player. A long press that the app is about to answer with
 * the faster speed goes to the extension first, which decides if the gesture takes it over.
 */
@Suppress("unused")
val holdGesturePatch = patch(HOLD_GESTURE.title) {
    description(HOLD_GESTURE.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(
        morpheOrderPatch,
        sharedExtensionPatch,
        sharedResourceIdPatch,
        settingsPatch,
        videoInformationPatch,
        playerTypeHookPatch,
        playerControlsPatch,
        bottomSheetHookPatch,
        engagementPanelHookPatch,
        lockModeStateHookPatch,
        // Finds the tap and hold before the speed overlay patch changes it.
        tapAndHoldRunnablePatch,
    )

    settings(youtubeSettings) { rows.sections() }

    execute {
        // Both places are found before either is changed, so the gesture is never half installed.
        val tapAndHold = runCatching { alreadyFasterCheck() }
        val overlay = runCatching {
            check(youtubeControlsOverlayFingerprint.points { literal(insetOverlayViewLayout) }.all.isNotEmpty()) {
                "The overlay of the player controls was not found"
            }
        }
        val alreadyFasterCheck = tapAndHold.getOrNull()
        val missing = tapAndHold.exceptionOrNull() ?: overlay.exceptionOrNull()
        if (alreadyFasterCheck == null || missing != null) {
            log.warn("Hold gesture is unavailable: the tap and hold of the player was not found ($missing).")
            return@execute
        }

        // The app checks if it is already playing faster, and if not, it is about to play faster.
        alreadyFasterCheck.after { whenTrue(HoldGestureController.onTapAndHold()) { returnVoid() } }

        addInMorpheOrder(youtubeControlsOverlayFingerprint, HoldGestureController.initialize, prepends = true) {
            youtubeControlsOverlayFingerprint.point { literal(insetOverlayViewLayout) }
                .next { opcode(Opcode.CHECK_CAST) }
                .captureAs("overlay")
                .after { HoldGestureController.initialize(capture("overlay")) }
        }

        rows.addPreference(arrayOf("SETTINGS: HOLD_GESTURE"))
        HOLD_GESTURE.markIncluded()
    }
}

/**
 * The `if-nez` that is the last check of the app before it plays faster, which is "already playing faster".
 * It follows the removal of the callback and an `iget-boolean`, and comes before the speed 2.0f is read.
 */
private fun alreadyFasterCheck(): PointTarget {
    val runnable = tapAndHoldRunnable()
    val speedValue = runnable.point { literal(2.0f.toRawBits().toLong()) }
    val removeCallbacks = runnable.points { invoke { name("removeCallbacks") } }.all
        .last { it.index < speedValue.index }
    val flag = removeCallbacks.next { opcode(Opcode.IGET_BOOLEAN) }
    val ifNez = flag.next { opcode(Opcode.IF_NEZ) }
    check(flag.next { }.index == ifNez.index && ifNez.index < speedValue.index) {
        "The flag of the tap and hold is not checked before the speed is read"
    }

    return ifNez
}
