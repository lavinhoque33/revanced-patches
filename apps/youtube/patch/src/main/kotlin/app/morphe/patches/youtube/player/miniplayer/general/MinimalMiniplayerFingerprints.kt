/*
 * Portions of this file are ported from Morphe:
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to Morphe contributions.
 *
 * Modified by lavinhoque33, 2026-12-04
 */

@file:Suppress("SpellCheckingInspection")

package app.morphe.patches.youtube.player.miniplayer.general

import app.morphe.patches.shared.ANYWHERE
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.morphe.patches.shared.paramsLike
import app.reseam.patch.classTarget
import app.reseam.patch.PointMatch
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.typeRef
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.klass
import app.reseam.patch.point

private const val RECT_SET = "Landroid/graphics/Rect;->set(IIII)V"
private const val GET_LAYOUT_PARAMS =
    $$"Landroid/view/ViewGroup;->getLayoutParams()Landroid/view/ViewGroup$LayoutParams;"
private const val SET_VISIBILITY = "Landroid/view/ViewGroup;->setVisibility(I)V"

internal val MiniplayerOffscreenHandlerFingerprint = method("MiniplayerOffscreenHandlerFingerprint") {
    inClass(classTarget("MiniplayerRectDragFieldsNameFingerprint class") { MiniplayerRectDragFieldsNameFingerprint.method.classDef })
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    params("I", "I", "I", "I")
    opcode(Opcode.IGET_OBJECT, Opcode.INVOKE_VIRTUAL)
    accesses { type("Landroid/graphics/Rect;") }
    calls { owner("Landroid/graphics/Rect;"); name("set"); params("I", "I", "I", "I"); returns("V") }
}

internal val MiniplayerOffscreenHandlerFingerprintMatch1 = MiniplayerOffscreenHandlerFingerprint.point {
    opcode(Opcode.IGET_OBJECT)
    field { type("Landroid/graphics/Rect;") }
    then(within = ANYWHERE) {
        opcode(Opcode.INVOKE_VIRTUAL)
        where { methodRef?.descriptor == RECT_SET }
    }
}

internal val MiniplayerLegacyControlsFingerprint = method("MiniplayerLegacyControlsFingerprint") {
    name("<init>")
    literals(getResourceId(ResourceType.ID, "controls_layout"))
    opcode(Opcode.CHECK_CAST)
    custom { instructions.any { it.opcode == Opcode.CHECK_CAST && it.typeRef == "Landroid/view/ViewGroup;" } }
}

internal val MiniplayerLegacyControlsFingerprintMatch1 = MiniplayerLegacyControlsFingerprint.point {
    literal(getResourceId(ResourceType.ID, "controls_layout"))
    then(within = 6) { checkCast("Landroid/view/ViewGroup;") }
}

internal val MiniplayerLegacyControlsVisibilityFingerprint = method("MiniplayerLegacyControlsVisibilityFingerprint") {
    inClass(classTarget("MiniplayerLegacyControlsFingerprint class") { MiniplayerLegacyControlsFingerprint.method.classDef })
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    paramsLike("L")
    opcode(Opcode.INVOKE_VIRTUAL)
    calls {
        owner("Landroid/view/ViewGroup;")
        name("getLayoutParams")
        params()
        returns($$"Landroid/view/ViewGroup$LayoutParams;")
    }
    literals(8L)
    calls { owner("Landroid/view/ViewGroup;"); name("setVisibility"); params("I"); returns("V") }
}

internal val MiniplayerLegacyControlsVisibilityFingerprintMatch1 = MiniplayerLegacyControlsVisibilityFingerprint.point {
    opcode(Opcode.INVOKE_VIRTUAL)
    where { methodRef?.descriptor == GET_LAYOUT_PARAMS }
    then(within = ANYWHERE) { literal(8L) }
    then {
        opcode(Opcode.INVOKE_VIRTUAL)
        where { methodRef?.descriptor == SET_VISIBILITY }
    }
}.previous { literal(8L) }

/**
 * Measures the minimal miniplayer container in the bounds of the bar, while YouTube shows it.
 * Ported from Morphe bd962fb68 (0xrxL).
 */
internal val MiniplayerContainerMeasureFingerprint = methods("MiniplayerContainerMeasureFingerprint") {
    inClass(klass("Lcom/google/android/apps/youtube/app/watch/nextgenwatch/ui/NextGenWatchLayout;"))
    name("onMeasure")
}

/**
 * Whether the container is shown, the bounds of the bar, then the read of the container field and of the view of it.
 * The point is the read of the view, and the read of the container field is the instruction before it.
 */
internal fun PointMatch.minimalContainerRead() {
    invoke(Opcode.INVOKE_VIRTUAL) { params(); returns("Z") }
    then { opcode(Opcode.MOVE_RESULT) }
    then { opcode(Opcode.IF_EQZ) }
    then { invokeInterface { returns("Landroid/graphics/Rect;") } }
    then { opcode(Opcode.MOVE_RESULT_OBJECT) }
    then { invokeInterface { returns("Landroid/graphics/Rect;") } }
    then { opcode(Opcode.MOVE_RESULT_OBJECT) }
    then { opcode(Opcode.IGET_OBJECT) }
    then {
        opcode(Opcode.IGET_OBJECT)
        field { type("Landroid/view/View;") }
    }
}
