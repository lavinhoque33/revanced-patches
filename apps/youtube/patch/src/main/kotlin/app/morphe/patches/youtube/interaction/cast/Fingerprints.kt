/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.youtube.interaction.cast

import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.methods

internal const val DISCONNECT_ON_VIDEO_CHANGE = 45693138L
internal const val DISCONNECT_ON_PLAYER_CLOSE = 45798912L
internal const val SWIPE_DOWN_TARGET = 45783248L
private const val SWIPE_DOWN_DISMISS = 4096L

/** Shows the Play or Queue dialog when a video is selected while casting, and decides to disconnect. */
internal val remoteWatchHandler = methods("Cast remote watch dialog") {
    returns("V")
    paramCount(2)
    param(1, "Lj$/util/Optional;")
    strings("showRemoteWatchDialogFragment called while paused.")
}

/** Where the flag of the video selection is read by a method other than the remote watch dialog. */
internal val disconnectOnVideoSelectReaders = methods("Cast disconnect on video select readers") {
    returns("V")
    literals(DISCONNECT_ON_VIDEO_CHANGE)
}

/** Reads the flag that disconnects the Cast session when the player is closed or minimized. */
internal val disconnectOnPlayerCloseReaders = methods("Cast disconnect on player close readers") {
    literals(DISCONNECT_ON_PLAYER_CLOSE)
}

/**
 * Picks where the player goes when swiped down.
 * While casting, the player is dismissed into the You tab instead of minimized.
 */
internal val swipeDownTarget = methods("Cast swipe down target") {
    flags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("I")
    params("I")
    literals(SWIPE_DOWN_TARGET, SWIPE_DOWN_DISMISS)
    custom { info.accessFlags.toInt() == (AccessFlags.PUBLIC or AccessFlags.FINAL) }
}
