/*
 * Portions of this file are ported from Morphe:
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 *
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.player.miniplayer.general

import app.morphe.extension.youtube.patches.player.bindings.FloatingMiniplayerPatch
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.paramsLike
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val RECT = "Landroid/graphics/Rect;"
private const val OPTIONAL = "Lj\$/util/Optional;"
private const val VALUE_ANIMATOR = "Landroid/animation/ValueAnimator;"

private const val SNAP_TO_SIDES_ROW = "SETTINGS: MINIPLAYER_SNAP_TO_SIDES"
private const val STOP_AUTO_MOVE_ON_SCROLL_ROW = "SETTINGS: MINIPLAYER_STOP_AUTO_MOVE_ON_SCROLL"

/** The fling angle of a corner, in degrees. */
private val FLING_ANGLE_BITS = (-135.0).toRawBits()

// region Fingerprints

/**
 * Moves the miniplayer to a corner, such as after it is dropped:
 * `snap(corner) { rect.set(cornerRect(corner)); animator.start(); }`
 *
 * Newer versions animate to the corner rect without setting a rect first, and are matched by
 * [MiniplayerSnapToCornerModernFingerprint] from 21.49.
 */
internal val MiniplayerSnapToCornerFingerprint = methods("MiniplayerSnapToCornerFingerprint") {
    inClass(miniplayerControllerClass)
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    paramsLike("L")
    calls { owner(RECT); name("set"); params(RECT); returns("V") }
    calls { owner(VALUE_ANIMATOR); name("start"); params(); returns("V") }
    custom { instructions.cornerRectResults(owner).isNotEmpty() }
}

/**
 * [MiniplayerSnapToCornerFingerprint] for 21.49+, which hands the corner rect to a method
 * that sets it and animates to it, with the parameters of the rect, whether it is animated and a flag.
 */
internal val MiniplayerSnapToCornerModernFingerprint = methods("MiniplayerSnapToCornerModernFingerprint") {
    inClass(miniplayerControllerClass)
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    paramsLike("L")
    custom { instructions.animatedCornerRectResults(owner).isNotEmpty() }
}

/**
 * Sets the size of the area the miniplayer is in, and moves the miniplayer to its corner.
 */
internal val MiniplayerLayoutFingerprint = methods("MiniplayerLayoutFingerprint") {
    inClass(miniplayerControllerClass)
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    params("I", "I")
    custom { instructions.layoutRectResults(owner).isNotEmpty() }
}

/**
 * Moves the miniplayer to its corner again, such as after the navigation bar
 * hides or shows while scrolling.
 */
internal val MiniplayerBottomBarChangeFingerprint = methods("MiniplayerBottomBarChangeFingerprint") {
    inClass(miniplayerControllerClass)
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    params()
    custom { instructions.readsOptionalThenCastsToRect(owner) }
}

/**
 * Fling of the miniplayer, which chooses the corner to move to from the fling direction.
 * Some versions have it in onFling, and others in a method that onFling calls.
 * The last two parameters are the fling velocity.
 */
internal val MiniplayerFlingFingerprint = methods("MiniplayerFlingFingerprint") {
    calls { owner("Ljava/lang/Math;"); name("atan2"); params("D", "D"); returns("D") }
    calls { owner(OPTIONAL); name("empty"); params(); returns(OPTIONAL) }
    custom { isFlingOfMiniplayer() }
}

// endregion

// region Instruction patterns

/** Whether this calls a method of [owner] that returns [returnType] and takes parameters accepted by [takes]. */
private fun Instruction.callsOwn(owner: String, returnType: String, takes: (List<String>) -> Boolean) =
    methodRef?.let { it.definingClass == owner && it.returnType == returnType && takes(it.parameterTypes) } == true

private fun Instruction.callsRectSet() = methodRef?.descriptor == "$RECT->set($RECT)V"

private fun Instruction.callsAnimatorStart() = methodRef?.descriptor == "$VALUE_ANIMATOR->start()V"

/** The first index within [within] instructions after [after] that is [matches], as the Morphe location does. */
private fun List<Instruction>.firstWithin(after: Int, within: Int, matches: Instruction.() -> Boolean) =
    ((after + 1)..minOf(after + 1 + within, lastIndex)).firstOrNull { this[it].matches() }

/**
 * The `move-result-object` of the corner rect in `rect = this.cornerRect(corner); ...; current.set(rect); ...;
 * animator.start()`, the call taking the corner and returning a rect.
 */
private fun List<Instruction>.cornerRectResults(owner: String): List<Int> = indices.mapNotNull { call ->
    if (!this[call].callsOwn(owner, RECT) { it.size == 1 && it[0].startsWith("L") }) return@mapNotNull null

    val result = call + 1
    if (getOrNull(result)?.opcode != Opcode.MOVE_RESULT_OBJECT) return@mapNotNull null

    val set = firstWithin(result, 5) { callsRectSet() } ?: return@mapNotNull null
    firstWithin(set, 10) { callsAnimatorStart() }?.let { result }
}

/**
 * The `move-result-object` of the corner rect in `rect = this.cornerRect(corner); ...; this.animateTo(rect, z, z)`
 * of 21.49+, the call taking the corner and returning a rect.
 */
private fun List<Instruction>.animatedCornerRectResults(owner: String): List<Int> = indices.mapNotNull { call ->
    if (!this[call].callsOwn(owner, RECT) { it.size == 1 && it[0].startsWith("L") }) return@mapNotNull null

    val result = call + 1
    if (getOrNull(result)?.opcode != Opcode.MOVE_RESULT_OBJECT) return@mapNotNull null

    firstWithin(result, 5) { callsOwn(owner, "V") { it == listOf(RECT, "Z", "Z") } }?.let { result }
}

/** The corner rect results of either snap to corner shape. */
private fun List<Instruction>.snapCornerRectResults(owner: String) =
    cornerRectResults(owner).ifEmpty { animatedCornerRectResults(owner) }

/**
 * The `move-result-object` of the corner rect in `this.moveTo(this.cornerRect())`, which is a call returning a rect
 * with no parameters, and then a call taking that rect.
 */
private fun List<Instruction>.layoutRectResults(owner: String): List<Int> = indices.filter { call ->
    this[call].callsOwn(owner, RECT) { it.isEmpty() } &&
        getOrNull(call + 1)?.opcode == Opcode.MOVE_RESULT_OBJECT &&
        getOrNull(call + 2)?.callsOwn(owner, "V") { it == listOf(RECT) } == true
}.map { it + 1 }

/** Reads the optional rect of the controller, which is cast to a rect on each path of the method. */
private fun List<Instruction>.readsOptionalThenCastsToRect(owner: String): Boolean {
    val read = indexOfFirst {
        it.opcode == Opcode.IGET_OBJECT &&
            it.fieldRef?.let { field -> field.definingClass == owner && field.fieldType == OPTIONAL } == true
    }

    return read >= 0 && (read + 1 until size).any { this[it].opcode == Opcode.CHECK_CAST && this[it].typeRef == RECT }
}

/** The fling of the miniplayer calls `atan2`, then compares with the angle of a corner, then clears an optional. */
private fun Method.isFlingOfMiniplayer(): Boolean {
    if (isStatic || parameterTypes.takeLast(2) != listOf("F", "F")) return false

    val code = instructions
    val atan2 = code.indexOfFirst { it.methodRef?.descriptor == "Ljava/lang/Math;->atan2(DD)D" }
    if (atan2 < 0) return false

    val angle = code.firstWithin(atan2, code.size) { literal == FLING_ANGLE_BITS } ?: return false
    return code.firstWithin(angle, code.size) { methodRef?.descriptor == "$OPTIONAL->empty()$OPTIONAL" } != null
}

// endregion

// region Seams

/** The points of the stock controller that a drop and a fling of the miniplayer pass through. */
private class SnapSeams(
    val cornerRect: PointTarget,
    val drop: PointTarget,
    val fling: MethodTarget,
    val flingReturns: List<PointTarget>,
)

/** The points of the stock controller that move the miniplayer when the layout or the navigation bar change. */
private class ScrollSeams(val layoutRect: PointTarget, val bottomBarRects: List<PointTarget>)

/** The first `move-result-object` of a call of this class that returns a rect, which is one of [results]. */
private fun MethodTarget.ownRectResult(results: List<Int>): PointTarget? {
    val controller = owner

    return points("rect results of calls of the controller") {
        invoke { owner(controller); returns(RECT) }
        then { opcode(Opcode.MOVE_RESULT_OBJECT) }
    }.all.firstOrNull { it.index in results }
}

/**
 * Finds where the stock controller moves the miniplayer to the corner it was dropped at.
 *
 * One method of the controller calls the snap method, to move to the corner chosen by the controller.
 * The TalkBack action that names a corner also reaches it, from another class. Inside the controller
 * only the method that runs after a drop calls it, so a call from there is a drop and not that action.
 */
private fun MethodTarget.dropMoveCall(): PointTarget? {
    val controller = klass(owner)
    val snapRef = ref

    val moveToCorner = controller.methods("method that moves the miniplayer to a corner") {
        custom { instructions.any { it.methodRef == snapRef } }
    }.all.singleOrNull() ?: return null

    val moveRef = moveToCorner.ref
    val drop = controller.methods("method that runs after a drop") {
        custom { instructions.any { it.methodRef == moveRef } }
    }.all.singleOrNull() ?: return null

    return drop.points("move to corner after a drop") { where { methodRef == moveRef } }.all.minByOrNull { it.index }
}

/** Every seam of the snap is found before anything is changed, as an edit moves the points of a method. */
private fun findSnapSeams(snapToCorner: MethodTarget, cornerRect: PointTarget): SnapSeams? {
    val fling = MiniplayerFlingFingerprint.all.singleOrNull() ?: return null
    val drop = snapToCorner.dropMoveCall() ?: return null
    val flingReturns = fling.points("returns of the fling") {
        opcode(Opcode.RETURN, Opcode.RETURN_VOID)
    }.all

    return SnapSeams(cornerRect, drop, fling, flingReturns)
}

private fun findScrollSeams(): ScrollSeams? {
    val layout = MiniplayerLayoutFingerprint.all.singleOrNull() ?: return null
    val bottomBar = MiniplayerBottomBarChangeFingerprint.all.singleOrNull() ?: return null

    val layoutRect = layout.ownRectResult(layout.method.instructions.layoutRectResults(layout.owner)) ?: return null
    // The stock method has a path for each state of a feature flag, and each one ends with the corner rect.
    val bottomBarRects = bottomBar.points("rect casts of the bottom bar change") { checkCast(RECT) }.all

    return ScrollSeams(layoutRect, bottomBarRects).takeIf { bottomBarRects.isNotEmpty() }
}

// endregion

// region Hooks

/**
 * Lets the extension read the rect the floating miniplayer has now and the rect of each corner, by adding
 * the corner controller interface to the stock controller. The corner index is the ordinal of its corner enum.
 */
private fun addCornerController(currentRect: FieldRef, cornerRect: MethodRef) {
    val controller = miniplayerControllerClass
    val cornerType = cornerRect.parameterTypes.single()

    controller.classDef.addInterface(FloatingMiniplayerPatch.MiniplayerCornerController.descriptor)

    controller.addMethod("patch_getMiniplayerRect", "()$RECT") {
        returnValue(thisObject.field(currentRect))
    }

    controller.addMethod("patch_getCornerRect", "(I)$RECT") {
        val corner = callStatic(cornerType, "values", "()[$cornerType").get(param(0))
        returnValue(thisObject.callVirtual(controller.descriptor, cornerRect.name, cornerRect.proto, corner))
    }
}

private fun hookSnap(seams: SnapSeams) {
    // The rect of the corner the miniplayer is about to move to, after a drop or a fling.
    seams.cornerRect.captureAs("rect", RECT).after {
        FloatingMiniplayerPatch.snapToSide(thisObject, capture("rect"))
    }

    // Tells the extension the corner is being chosen by a drop, and not by an action that names the corner.
    seams.drop.before { FloatingMiniplayerPatch.startDrop() }

    // The horizontal velocity of the fling is the second to last parameter, and is dropped when
    // no snap follows. The vertical velocity is the last one, which is not used as the height is kept.
    seams.flingReturns.forEach { it.before { FloatingMiniplayerPatch.clearFlingVelocity() } }
    val velocityX = seams.fling.parameterTypes.size - 2
    seams.fling.before { FloatingMiniplayerPatch.setFlingVelocity(param(velocityX)) }
}

private fun hookScroll(seams: ScrollSeams) {
    seams.layoutRect.captureAs("rect", RECT).after {
        FloatingMiniplayerPatch.keepPositionOnLayout(thisObject, capture("rect"))
    }

    seams.bottomBarRects.forEach {
        it.captureAs("rect", RECT).after { FloatingMiniplayerPatch.keepPositionOnBottomBarChange(thisObject, capture("rect")) }
    }
}

// endregion

/** The rect field the stock controller keeps the floating miniplayer in, read before the rect is set. */
private fun MethodTarget.currentRectField(): FieldRef? {
    val code = method.instructions
    val set = code.indexOfLast { it.methodRef?.descriptor == "$RECT->set(IIII)V" }

    return code.take(maxOf(set, 0)).firstNotNullOfOrNull {
        it.fieldRef?.takeIf { field -> it.opcode == Opcode.IGET_OBJECT && field.fieldType == RECT }
    }
}

/**
 * Snaps the floating miniplayer to the nearest side instead of the nearest corner, and keeps its position
 * while the navigation bar hides or shows. Both only change the corner rect the stock controller is moving
 * the miniplayer to, so dragging, offscreen peeking, resizing and rotation stay with the stock code.
 * The snap applies to a drop and a fling, and not to the TalkBack action that names a corner.
 *
 * Every seam of a feature is found before anything is changed, so a version that lacks one keeps the stock
 * behavior of that feature and the preference is not shown.
 *
 * Must run before the minimal miniplayer region, which adds a method to the same controller class.
 *
 * @return The preferences of the features that were applied.
 */
internal fun PatchRuntime.installFloatingMiniplayerMotion(): List<String> {
    val currentRect = MiniplayerOffscreenHandlerFingerprint.currentRectField()
    val snapToCorner = MiniplayerSnapToCornerFingerprint.all.singleOrNull()
        ?: MiniplayerSnapToCornerModernFingerprint.all.singleOrNull()
    val cornerRect = snapToCorner?.let { it.ownRectResult(it.method.instructions.snapCornerRectResults(it.owner)) }

    val cornerRectCall = cornerRect?.let { snapToCorner.method.instructions[it.index - 1].methodRef }
    if (currentRect == null || snapToCorner == null || cornerRect == null || cornerRectCall == null) {
        log.warn(
            "\"Snap to nearest side\" and \"Stop auto-move on scroll\" are unavailable: " +
                "the controller of the floating miniplayer was not found."
        )
        return emptyList()
    }

    val snap = findSnapSeams(snapToCorner, cornerRect)
    val scroll = findScrollSeams()

    if (snap == null) {
        log.warn("\"Snap to nearest side\" is unavailable: the drop or fling of the miniplayer was not found.")
    }
    if (scroll == null) {
        log.warn("\"Stop auto-move on scroll\" is unavailable: the layout of the miniplayer was not found.")
    }
    if (snap == null && scroll == null) return emptyList()

    addCornerController(currentRect, cornerRectCall)

    val preferences = mutableListOf<String>()
    if (snap != null) {
        hookSnap(snap)
        preferences += SNAP_TO_SIDES_ROW
    }
    if (scroll != null) {
        hookScroll(scroll)
        preferences += STOP_AUTO_MOVE_ON_SCROLL_ROW
    }

    return preferences
}
