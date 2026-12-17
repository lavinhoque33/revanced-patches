/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-12-03.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.general.splashanimation

import app.morphe.patches.youtube.utils.navigation.YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE
import app.reseam.patch.MethodTarget
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.literal
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.point

private const val SPLASH_SCREEN_STYLE_LITERAL = 1074339245L // 20.30+
private const val SPLASH_SCREEN_STYLE_LEGACY_LITERAL = 269032877L // 20.29 and lower.

internal val splashScreenStyleOnCreate = methods("SplashScreenStyleFingerprint") {
    inClass(klass(YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE))
    name("onCreate")
    returns("V")
    params("Landroid/os/Bundle;")
    custom {
        containsLiteral(SPLASH_SCREEN_STYLE_LITERAL) || containsLiteral(SPLASH_SCREEN_STYLE_LEGACY_LITERAL)
    }
}

// 21.44+ delegates splash setup from MainActivity.onCreate to a parameterless method.
internal val splashScreenStyleDelegate = method("SplashScreenStyleDelegateFingerprint") {
    returns("V")
    params()
    literals(SPLASH_SCREEN_STYLE_LITERAL)
}

internal fun MethodTarget.splashScreenStyleConstant() = point {
    where { literal == SPLASH_SCREEN_STYLE_LITERAL || literal == SPLASH_SCREEN_STYLE_LEGACY_LITERAL }
}

/**
 * Matches the splash visibility check in the resolved setup method.
 * The animated style constant is set between both branches, or before them in 21.49+.
 */
internal fun MethodTarget.splashScreenVisibilityComparison() = point {
    invoke(Opcode.INVOKE_STATIC) { params("I"); returns("Z") }
    then { opcode(Opcode.MOVE_RESULT) }
    then(within = 3) { opcode(Opcode.IF_EQZ, Opcode.IF_NEZ) }
    then(within = 4) { opcode(Opcode.IF_NE) }
}
