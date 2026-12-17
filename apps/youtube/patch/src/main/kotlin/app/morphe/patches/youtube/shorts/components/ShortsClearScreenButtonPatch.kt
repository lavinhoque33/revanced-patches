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
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.shorts.components

import app.morphe.extension.youtube.patches.shorts.bindings.ShortsClearScreenButton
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

private const val UNSUPPORTED_WARNING = "Shorts Clear screen button is not supported on this YouTube version: "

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
 * Adds the Clear screen button above the action buttons of every Shorts page when the setting is on.
 *
 * The button runs the native command of the Clear screen row of the Shorts menu, so the app hides the
 * Shorts controls itself, and restores them itself. The extension is told when the clear mode changes
 * to hide the button while the controls are hidden.
 *
 * Nothing is changed, a warning is printed and false is returned if the version, the command router,
 * or one of the two hooks is not available.
 */
internal fun PatchRuntime.hookShortsClearScreenButton(): Boolean {
    val unsupportedReason = when {
        !is_21_39_or_greater -> "the clear mode of Shorts needs YouTube 21.39 or newer."
        !commandRouterHookInstalled -> "native command router hook not found."
        else -> null
    }
    if (unsupportedReason != null) {
        log.warn(UNSUPPORTED_WARNING + unsupportedReason)
        return false
    }

    val overlayBuilder = shortsOverlayBuilder()
    val clearModeKeyWriter = shortsClearModeKeyWriter()
    if (overlayBuilder == null || clearModeKeyWriter == null) {
        log.warn(UNSUPPORTED_WARNING + "the Shorts overlay or the clear mode state was not found.")
        return false
    }

    resources.copyResources(
        "youtube/shorts/clearscreen",
        "drawable",
        "revanced_shorts_clear_screen_button_icon.xml",
    )

    // The page is complete when its constructor returns. The constructor of 21.49+ reuses the register of the
    // receiver for other values, so the page is kept in a register of its own once the superclass initialized it.
    val page = overlayBuilder.reserveLocal("Shorts overlay page", FRAME_LAYOUT)
    overlayBuilder.point { invokeDirect { owner(FRAME_LAYOUT); name("<init>") } }.after {
        local(page).assign(thisObject.cast(FRAME_LAYOUT))
    }
    overlayBuilder.after { ShortsClearScreenButton.install(local(page)) }
    // The parameter of the writer is the clear mode state.
    clearModeKeyWriter.before { ShortsClearScreenButton.onClearModeChanged(param(0)) }

    return true
}
