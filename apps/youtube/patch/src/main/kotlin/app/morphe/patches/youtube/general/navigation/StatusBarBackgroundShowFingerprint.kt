/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3337
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-03.
 */

package app.morphe.patches.youtube.general.navigation

import app.morphe.patches.shared.ANYWHERE
import app.morphe.patches.shared.exactFlags
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.methodRef
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.types.MethodRef

private val bringToFront = MethodRef("Landroid/view/View;", "bringToFront", "()V")
private val getParent = MethodRef("Landroid/view/View;", "getParent", "()Landroid/view/ViewParent;")

private val statusBarBackgroundShowClass = classTarget("StatusBarBackgroundShowFingerprint class") {
    methods("StatusBarBackgroundShowClassFingerprint") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("V")
        params()
        calls(bringToFront)
        calls(getParent)
    }.points {
        where { methodRef == bringToFront }
        then(within = ANYWHERE) { where { methodRef == getParent } }
        then(within = ANYWHERE) { where { methodRef == bringToFront } }
    }.single().method.method.classDef
}

/**
 * Shows the view drawn behind the status bar and sets its color.
 */
internal val StatusBarBackgroundShowFingerprint = methods("StatusBarBackgroundShowFingerprint") {
    inClass(statusBarBackgroundShowClass)
    exactFlags(AccessFlags.PRIVATE or AccessFlags.FINAL)
    returns("V")
    params("I")
    calls(MethodRef("Landroid/view/View;", "setVisibility", "(I)V"))
    calls(MethodRef("Landroid/view/View;", "setBackgroundColor", "(I)V"))
}

internal val StatusBarBackgroundShowFingerprintMatch1 = StatusBarBackgroundShowFingerprint.points {
    invoke { owner("Landroid/view/View;"); name("setVisibility"); params("I"); returns("V") }
    then(within = ANYWHERE) {
        invoke { owner("Landroid/view/View;"); name("setBackgroundColor"); params("I"); returns("V") }
    }
}
