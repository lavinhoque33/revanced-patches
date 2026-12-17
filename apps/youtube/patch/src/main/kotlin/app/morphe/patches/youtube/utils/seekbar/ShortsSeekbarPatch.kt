/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04.
 *
 * The seekbar hook was moved out of the SponsorBlock patch (Copyright (C) 2026 anddea)
 * so Shorts swipe gestures can seek without SponsorBlock.
 */

package app.morphe.patches.youtube.utils.seekbar

import app.morphe.extension.youtube.shared.bindings.ShortsSeekbar
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.seekbarFingerprint
import app.morphe.patches.youtube.utils.seekbarOnDrawFingerprint
import app.reseam.patch.ExtMethod
import app.reseam.patch.RunList
import app.reseam.patch.addMethod
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.patch

private val installed = RunList<Boolean>()

/** Whether the Shorts seekbar hook was installed. Read by patches that cannot work without it. */
internal val shortsSeekbarHooked get() = installed.values.isNotEmpty()

/**
 * Lets [observer], `(View, long)`, see the committed time of a Shorts scrub before the app dispatches the seek,
 * which can update the seekbar right away. Does nothing unless [shortsSeekbarHooked].
 */
internal fun hookShortsSeekCommit(observer: ExtMethod) {
    if (!shortsSeekbarHooked) return

    shortsSeekCompleteFingerprint.before { call(observer, thisObject, param(0)) }
}

private const val SHORTS_SEEKBAR_INTERFACE = $$"Lapp/morphe/extension/youtube/shared/ShortsSeekbar$Seekbar;"

/**
 * Lets the extension seek the active Short through the Shorts seekbar and know where that seekbar is.
 * Videos that are not Shorts are unaffected.
 *
 * The patch never fails. If a hook cannot be found, it warns and [shortsSeekbarHooked] stays false.
 */
internal val shortsSeekbarPatch = patch {
    dependsOn(sharedExtensionPatch)

    execute {
        // Resolve every target before changing any bytecode.
        val resolved = runCatching {
            seekbarFingerprint.method
            seekbarOnDrawFingerprint.method
            shortsSeekCompleteFingerprint.method
            shortsIsScrubbingFingerprint.method
        }
        if (resolved.isFailure) {
            log.warn(
                "Could not hook the Shorts seekbar. Shorts swipe seeking and SponsorBlock in Shorts are unavailable."
            )
            return@execute
        }

        val seekbarClass = classTarget("seekbarClass") { seekbarFingerprint.method.classDef }

        // The inherited scrub-completion callback is resolved without depending on obfuscated names.
        seekbarClass.classDef.addInterface(SHORTS_SEEKBAR_INTERFACE)
        seekbarClass.addMethod("patch_seekTo", "(J)V") {
            thisObject.call(shortsSeekCompleteFingerprint, param(0))
            returnVoid()
        }
        seekbarClass.addMethod("patch_isScrubbing", "()Z") {
            returnValue(thisObject.call(shortsIsScrubbingFingerprint))
        }

        seekbarOnDrawFingerprint.before { ShortsSeekbar.setSeekbar(thisObject) }

        ShortsSeekbar.isHookInstalled.target.alwaysReturn(true)
        installed.add(true)
    }
}
