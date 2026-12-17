/*
 * Copyright (C) 2026 lavinhoque33
 *
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-11.
 * Modified by lavin33, 2026-12-04.
 *
 * Ported from Morphe's "Continue watching on startup":
 * Copyright 2026 Morphe. https://github.com/MorpheApp/morphe-patches/pull/5436
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.patches.youtube.player.miniplayer.session

import app.morphe.patches.shared.exactFlags
import app.morphe.patches.youtube.video.playbackstart.PlaybackStartDescriptorToStringFingerprint
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.methods

/** Presence bit of the start paused field of the playback start descriptor proto. */
private const val START_PAUSED_PRESENCE_BIT = 0x4000L

/** Presence bit of the start position field of the playback start descriptor proto. */
private const val START_POSITION_PRESENCE_BIT = 0x200L

internal val playbackStartDescriptorClass = classTarget("PlaybackStartDescriptor class") {
    PlaybackStartDescriptorToStringFingerprint.method.classDef
}

/** Starts the video paused. Used by the native startup miniplayer of YouTube Premium. */
internal val PlaybackStartDescriptorStartPausedFingerprint = methods("PlaybackStartDescriptorStartPaused") {
    inClass(playbackStartDescriptorClass)
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    params()
    literals(START_PAUSED_PRESENCE_BIT)
    opcode(Opcode.IPUT_BOOLEAN)
}

/** Sets the start position in milliseconds. */
internal val PlaybackStartDescriptorStartPositionFingerprint = methods("PlaybackStartDescriptorStartPosition") {
    inClass(playbackStartDescriptorClass)
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    params("J")
    literals(START_POSITION_PRESENCE_BIT)
    opcode(Opcode.IPUT_WIDE)
}
