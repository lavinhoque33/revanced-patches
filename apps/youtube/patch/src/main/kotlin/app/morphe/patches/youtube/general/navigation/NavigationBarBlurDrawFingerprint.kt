/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-12-03.
 */

package app.morphe.patches.youtube.general.navigation

import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.point
import app.reseam.patch.types.MethodRef

private val drawView = MethodRef("Landroid/view/View;", "draw", "(Landroid/graphics/Canvas;)V")

/**
 * Draws the blurred background of the translucent navigation bar. If the canvas is hardware
 * accelerated, a copy of the watch layout, with the player, is drawn into a blurred render node,
 * then the bar color is drawn over it.
 */
internal val NavigationBarBlurDrawFingerprint = method("NavigationBarBlurDrawFingerprint") {
    inClass(klass("NavigationBarBlurDrawFingerprint class") {
        strings("frostedGlassRenderNode")
        custom {
            methods.any { method ->
                method.name == "draw" && method.proto == "(Landroid/graphics/Canvas;)V" &&
                    method.instructions.any { it.methodRef == drawView }
            }
        }
    })
    name("draw")
    returns("V")
    params("Landroid/graphics/Canvas;")
    calls(MethodRef("Landroid/graphics/Canvas;", "isHardwareAccelerated", "()Z"))
    opcode(Opcode.MOVE_RESULT)
    calls(drawView)
}

internal val NavigationBarBlurDrawFingerprintMatch1 = NavigationBarBlurDrawFingerprint.point {
    invoke { owner("Landroid/graphics/Canvas;"); name("isHardwareAccelerated"); params(); returns("Z") }
    then { opcode(Opcode.MOVE_RESULT) }
}
