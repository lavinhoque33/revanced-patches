/*
 * Copyright (C) 2026 anddea
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.sponsorblock

import app.morphe.patches.youtube.utils.seekbarFingerprint
import app.reseam.patch.classTarget
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.methodRef
import app.reseam.patch.method

private val seekbarClass = classTarget("seekbarFingerprint class") { seekbarFingerprint.method.classDef }

// Every patch resolves this against the class of seekbarFingerprint.
internal val rectangleFieldInvalidatorFingerprint = method("rectangleFieldInvalidatorFingerprint") {
    inClass(seekbarClass)
    returns("V")
    params()
    custom { indexOfInvalidateInstruction(this) >= 0 }
}

internal fun indexOfInvalidateInstruction(method: Method) =
    method.indexOfFirstInstructionReversed {
        methodRef?.name == "invalidate"
    } ?: -1
