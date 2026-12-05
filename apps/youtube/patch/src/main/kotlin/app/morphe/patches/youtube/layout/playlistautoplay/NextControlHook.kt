/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.layout.playlistautoplay

import app.reseam.patch.ExtMethod
import app.reseam.patch.FieldTarget
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.before
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.enumConstant
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methodTarget
import app.reseam.patch.methods
import app.reseam.patch.point
import app.reseam.patch.points

/**
 * Hooks the handlers of the native Next controls: the Next button of the player controls
 * and the Next action of the media notification and media session.
 *
 * The navigation intent hook does not see every Next. The player controls of some builds, which the server
 * chooses with a flag, handle the button themselves when the native Next is unavailable (a single video, no
 * playlist) and play the recommended video without any navigation request. These handlers run before every
 * other native Next path, so the hook sees each press.
 *
 * The handlers are found by the NEXT request they send: a method without parameters that loads the shared NEXT
 * request and hands it to an interface method straight away. A subclass of the controls overrides the handler
 * and calls the original one only in some states, so each override is hooked too.
 *
 * @param onNextControl The extension method that returns true to cancel the native Next. It has no parameters.
 * @return The number of hooked handlers.
 */
internal fun PatchRuntime.nextControlHook(onNextControl: ExtMethod): Int {
    val request = resolveNextRequest()
    if (request == null) {
        log.warn("Next control hook: the NEXT navigation request was not found.")
        return 0
    }

    // Resolve every handler before the app is changed.
    val handlers = findNextRequestSenders(request)
    val overrides = handlers.flatMap { findOverrides(it) }
    val hooked = handlers + overrides

    hooked.forEach { handler ->
        log.info("Next control hook: ${handler.descriptor}")
        handler.before { whenTrue(call(onNextControl)) { returnVoid() } }
    }

    return hooked.size
}

/**
 * The NEXT request is the one the request class creates from the NEXT constant of the intent enum,
 * and keeps in a static field of its own class. Null when the request class does not follow that layout.
 */
private fun PatchRuntime.resolveNextRequest(): FieldTarget? = runCatching {
    val nextIntent = klass(NavigationIntentEnumFingerprint.owner).enumConstant("NEXT")
    val requestType = navigationIntentWrapperClass.descriptor

    val nextRequest = navigationIntentWrapperClass.method("<clinit>").point {
        field { owner(nextIntent.owner); name(nextIntent.name); type(nextIntent.type) }
    }.next {
        opcode(Opcode.SPUT_OBJECT)
        field { owner(requestType); type(requestType) }
    }.field("NEXT navigation request")

    // Resolve the field here, so that a failure is caught here.
    nextRequest.also { it.type }
}.getOrNull()

/**
 * Every method without parameters that sends the NEXT request, in the player controls and in the media session.
 */
private fun PatchRuntime.findNextRequestSenders(request: FieldTarget): List<MethodTarget> =
    methods("native Next control handlers") {
        returns("V")
        params()
        accesses { owner(request.owner); name(request.name); type(request.type) }
    }.points("NEXT request sends") {
        opcode(Opcode.SGET_OBJECT)
        field { owner(request.owner); name(request.name); type(request.type) }
        then { invokeInterface { returns("V"); params(request.type) } }
    }.all.map { it.method }.distinctBy { it.descriptor }

/**
 * The methods of the subclasses of the handler's class that override it.
 */
private fun PatchRuntime.findOverrides(handler: MethodTarget): List<MethodTarget> =
    bytecode.classesExtending(handler.owner).mapNotNull { subclass ->
        subclass.methods.firstOrNull { it.overrides(handler) }
    }.map { declared -> methodTarget(declared.descriptor) { declared } }

private fun Method.overrides(handler: MethodTarget) =
    name == handler.name && proto == handler.proto && !isStatic && instructionCount > 0
