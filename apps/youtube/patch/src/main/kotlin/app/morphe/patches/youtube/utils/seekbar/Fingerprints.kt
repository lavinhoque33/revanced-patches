/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 *
 * The fingerprints were moved from the SponsorBlock patch (Copyright (C) 2026 anddea).
 */

package app.morphe.patches.youtube.utils.seekbar

import app.morphe.patches.youtube.utils.seekbarFingerprint
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.method

private val seekbarClass = classTarget("seekbarFingerprint class") { seekbarFingerprint.method.classDef }

/**
 * The shared timebar dispatches event 3 when scrubbing finishes. Calling this method routes
 * seeking through the active Shorts controller, including versions with preloaded players.
 */
// The patch takes the first superclass of the seekbar, below View, that declares this method.
internal val shortsSeekCompleteFingerprint = method("shortsSeekCompleteFingerprint") {
    val seekbar = seekbarClass.classDef
    val seekbarParents = seekbar.superclassChain.map { it.descriptor }
        .filter { it != seekbar.descriptor }
        .takeWhile { it != "Landroid/view/View;" }
    inClass(seekbarClass, inherited = true)
    flags(AccessFlags.PROTECTED or AccessFlags.FINAL)
    params("J")
    returns("V")
    literals(3)
    calls { params("I", "J"); returns("V") }
    custom {
        info.accessFlags.toInt() == (AccessFlags.PROTECTED or AccessFlags.FINAL) &&
                owner in seekbarParents
    }
    rankBy("nearest seekbar superclass") { -seekbarParents.indexOf(type) }
}

// The patch resolves this against the class of shortsSeekCompleteFingerprint.
internal val shortsIsScrubbingFingerprint = method("shortsIsScrubbingFingerprint") {
    inClass(classTarget("shortsSeekCompleteFingerprint class") { shortsSeekCompleteFingerprint.method.classDef })
    flags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    params()
    returns("Z")
    opcodeSequence(
        Opcode.IGET_OBJECT,
        Opcode.IGET_BOOLEAN,
        Opcode.RETURN,
    )
    custom { info.accessFlags.toInt() == (AccessFlags.PUBLIC or AccessFlags.FINAL) }
}
