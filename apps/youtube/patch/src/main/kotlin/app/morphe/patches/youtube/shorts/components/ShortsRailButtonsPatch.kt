/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This file is part of the revanced-patches project.
 *
 * Original author(s):
 * - lavinhoque33 (https://github.com/lavinhoque33)
 *
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05
 * Modified by lavinhoque33, 2026-12-10
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.shorts.components

import app.morphe.extension.youtube.patches.shorts.bindings.ShortsRailButtons
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.morphe.patches.shared.paramsLike
import app.morphe.patches.youtube.utils.commandrouter.commandRouterHookInstalled
import app.morphe.patches.youtube.utils.playservice.is_21_39_or_greater
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.opcode
import app.reseam.patch.methods
import app.reseam.patch.point
import app.reseam.patch.reserveLocal

private const val FRAME_LAYOUT = "Landroid/widget/FrameLayout;"

private const val UNSUPPORTED_WARNING = "Shorts %s is not supported on this YouTube version: "

/**
 * The buttons that the extension can add above the Like button of Shorts on this YouTube version.
 */
internal class ShortsRailButtonsSupport(
    val clearScreen: Boolean = false,
    val description: Boolean = false,
    val download: Boolean = false,
    val quality: Boolean = false,
) {
    val any get() = clearScreen || description || download || quality
}

/**
 * The view that the app builds in code for the overlay of every Shorts page. It is the only user of the id of the
 * native exit button of the clear mode, and the footer that holds the action buttons is one of its children.
 * The page is complete when its constructor returns, so it must have a single return.
 */
private fun shortsOverlayBuilder(): MethodTarget? {
    val exitButtonId = getResourceId(ResourceType.ID, "reel_clear_mode_exit_button")
    if (exitButtonId == -1L) return null

    val builder = methods("Shorts overlay builder") {
        name("<init>")
        returns("V")
        literals(exitButtonId)
        custom { classDef.superclass == FRAME_LAYOUT }
    }.all.singleOrNull() ?: return null

    val returnCount = builder.method.instructions.count { it.opcode == Opcode.RETURN_VOID }
    return builder.takeIf { returnCount == 1 }
}

/**
 * The only writer of the Litho global key that hides the Shorts action buttons in the clear mode.
 * The first parameter tells if the clear mode is active.
 */
private fun shortsClearModeKeyWriter(): MethodTarget? = methods("Shorts clear mode key writer") {
    returns("V")
    paramsLike("Z", "L")
    strings("shorts_clear_mode_global_key")
}.all.singleOrNull()

/**
 * The buttons that this version can have, each with the reason when it cannot. The conditions are checked first,
 * so nothing is changed when no button can work.
 */
private fun PatchRuntime.supportedRailButtons(): ShortsRailButtonsSupport {
    fun warn(button: String, reason: String) = log.warn(UNSUPPORTED_WARNING.format(button) + reason)

    if (!is_21_39_or_greater) {
        val reason = "the Shorts overlay and its clear mode need YouTube 21.39 or newer."
        listOf("Download button", "Description button", "Quality button", "Clear screen button")
            .forEach { warn(it, reason) }
        return ShortsRailButtonsSupport()
    }

    val commandRouter = commandRouterHookInstalled
    if (!commandRouter) {
        warn("Clear screen button", "native command router hook not found.")
        warn("Description button", "native command router hook not found.")
    }

    val download = shortsDownloadTargetBound
    if (!download) warn("Download button", "the active Shorts reel could not be bound.")

    // The quality menu needs only the video information, which the Shorts components patch depends on.
    return ShortsRailButtonsSupport(commandRouter, commandRouter, download, quality = true)
}

/**
 * Adds the buttons above the action buttons of every Shorts page: Quality, Description, Download and Clear screen.
 * The settings decide which of them are shown.
 *
 * The Clear screen and Description buttons run native commands with the command router of the app, so the app
 * hides the Shorts controls itself, restores them itself, and shows its own panel. The extension is told when the
 * clear mode changes, to hide the buttons while the controls are hidden.
 *
 * Nothing is changed and no button is supported if the version, or one of the two hooks is not available. A button
 * whose own requirement is missing is not supported, and the others still work.
 */
internal fun PatchRuntime.hookShortsRailButtons(): ShortsRailButtonsSupport {
    val support = supportedRailButtons()
    if (!support.any) return support

    val overlayBuilder = shortsOverlayBuilder()
    val clearModeKeyWriter = shortsClearModeKeyWriter()
    if (overlayBuilder == null || clearModeKeyWriter == null) {
        log.warn(UNSUPPORTED_WARNING.format("buttons") + "the Shorts overlay or the clear mode state was not found.")
        return ShortsRailButtonsSupport()
    }

    // The glyphs of the buttons. The stock fullscreen glyph is not used for Clear screen, as the overlay buttons
    // patch can replace it. The glyphs of the other buttons are the ones that the icon styles do not have.
    resources.copyResources(
        "youtube/shorts/railbuttons",
        "drawable",
        "revanced_shorts_clear_screen_button_icon.xml",
        "revanced_shorts_description_button_icon.xml",
        "revanced_shorts_download_button_icon.xml",
        "revanced_shorts_quality_button_icon.xml",
    )

    // The page is complete when its constructor returns. The constructor of 21.49+ reuses the register of the
    // receiver for other values, so the page is kept in a register of its own once the superclass initialized it.
    val page = overlayBuilder.reserveLocal("Shorts overlay page", FRAME_LAYOUT)
    overlayBuilder.point { invokeDirect { owner(FRAME_LAYOUT); name("<init>") } }.after {
        local(page).assign(thisObject.cast(FRAME_LAYOUT))
    }
    overlayBuilder.after { ShortsRailButtons.install(local(page)) }
    // The parameter of the writer is the clear mode state, which the buttons must follow.
    clearModeKeyWriter.before { ShortsRailButtons.onClearModeChanged(param(0)) }

    return support
}
