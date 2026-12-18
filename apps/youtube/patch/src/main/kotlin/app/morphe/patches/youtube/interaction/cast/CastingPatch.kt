/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5441
 * https://github.com/MorpheApp/morphe-patches/pull/5484
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.youtube.interaction.cast

import app.morphe.extension.youtube.patches.bindings.CastingPatch
import app.morphe.extension.youtube.settings.GeneralToolbarSettings
import app.morphe.extension.youtube.settings.PlayerButtonsSettings
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.patches.shared.overrideLiteralResult
import app.morphe.patches.shared.overrideResult
import app.morphe.patches.youtube.utils.castbutton.nativeBooleanDecision
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.patch.PatchList.CASTING
import app.morphe.patches.youtube.utils.patch.PatchList.HIDE_PLAYER_BUTTONS
import app.morphe.patches.youtube.utils.patch.PatchList.TOOLBAR_COMPONENTS
import app.morphe.patches.youtube.utils.playservice.is_21_28_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_30_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.PointTarget
import app.reseam.patch.ReseamPatch
import app.reseam.patch.alwaysReturn
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.settings.section

private const val VIDEO_SELECT_HOOKED = 1
private const val PLAYER_CLOSE_HOOKED = 1 shl 1
private const val SWIPE_HOOKED = 1 shl 2

private val rows = SettingsRows()

/**
 * The Cast buttons are shown by default where the Casting patch makes casting work, as Morphe does.
 * The rows belong to the toolbar and player buttons patches, so the defaults are registered after every
 * selected patch has run, when both the rows and the Casting status are known.
 */
internal val castButtonDefaultsPatch: ReseamPatch = patch {
    dependsOn(youtubeSettings)

    afterDependents {
        if (!CASTING.included) return@afterDependents

        val toolbar = section(
            YouTubeSettingsPages.toolbar, YouTubeSettingsStrings.sectionRevancedPreferenceScreenToolbarTitle,
            GeneralToolbarSettings.hideToolbarCastButton.copy(default = false),
        )
        val playerButtons = section(
            YouTubeSettingsPages.playerButtons,
            YouTubeSettingsStrings.sectionRevancedPreferenceScreenPlayerButtonsTitle,
            PlayerButtonsSettings.hidePlayerCastButton.copy(default = false),
        )
        youtubeSettings.register(
            castButtonDefaultsPatch,
            listOfNotNull(
                toolbar.takeIf { TOOLBAR_COMPONENTS.included },
                playerButtons.takeIf { HIDE_PLAYER_BUTTONS.included },
            ),
        )
    }
}

/**
 * Keeps the native Cast session connected where newer versions of the app end it: when another video is
 * selected, when the player is closed and when it is swiped down. The patch edits no manifest.
 */
@Suppress("unused")
val castingPatch = patch(CASTING.title) {
    description(CASTING.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch, settingsPatch, versionCheckPatch, castButtonDefaultsPatch)

    settings(youtubeSettings) { rows.sections() }

    execute {
        var installed = 0

        val videoSelect = disconnectOnVideoSelectDecision()
        if (videoSelect != null) {
            videoSelect.overrideResult { CastingPatch.disconnectCastOnVideoSelect(it) }
            installed = installed or VIDEO_SELECT_HOOKED
        } else {
            log.warn("Casting: the native Cast video selection decision was not found.")
        }

        if (hookPlayerClose()) installed = installed or PLAYER_CLOSE_HOOKED
        if (hookPlayerSwipe()) installed = installed or SWIPE_HOOKED

        if (installed == 0) return@execute

        CastingPatch.installedDecisions.target.alwaysReturn(installed)
        rows.addPreference(arrayOf("SETTINGS: CASTING"))
        CASTING.markIncluded()
    }
}

/** The result of the flag that disconnects the Cast session when another video is selected, if found. */
internal fun disconnectOnVideoSelectDecision(): PointTarget? {
    remoteWatchHandler.all.singleOrNull()?.nativeBooleanDecision(DISCONNECT_ON_VIDEO_CHANGE)?.let { return it }

    return disconnectOnVideoSelectReaders.all
        .mapNotNull { it.nativeBooleanDecision(DISCONNECT_ON_VIDEO_CHANGE) }
        .singleOrNull()
}

private fun hookPlayerClose(): Boolean {
    if (!is_21_28_or_greater) return false

    val reads = disconnectOnPlayerCloseReaders.points("Cast player close flag reads") {
        literal(DISCONNECT_ON_PLAYER_CLOSE)
    }.all
    reads.forEach { it.overrideLiteralResult { flag -> CastingPatch.disconnectCastOnPlayerClose(flag) } }

    return reads.isNotEmpty()
}

private fun hookPlayerSwipe(): Boolean {
    if (!is_21_30_or_greater) return false

    val target = swipeDownTarget.all.singleOrNull()?.point { literal(SWIPE_DOWN_TARGET) }
    target?.overrideLiteralResult { flag -> CastingPatch.dismissPlayerOnSwipeWhileCasting(flag) }

    return target != null
}
