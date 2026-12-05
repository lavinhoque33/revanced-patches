/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */

package app.morphe.patches.youtube.utils.loadvideo

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.util.findFreeRegister
import app.morphe.util.setExtensionIsPatchIncluded
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val EXTENSION_CLASS =
    "Lapp/morphe/extension/youtube/patches/BackgroundVideoStartPatch;"

/**
 * The method of the main activity that runs a watch request. Only a started activity may show the remote watch
 * dialog, which this method checks, and it ends with the call of the dispatcher that plays the request.
 */
internal object WatchRequestRunnerFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("L", "L"),
    strings = listOf("showRemoteWatchDialogFragment called while paused.")
)

/**
 * Lets the extension play a watch request while the main activity is stopped, as when the app is in the background.
 *
 * The dispatcher of watch requests plays a request only between the start and the stop of the main activity.
 * Before that it parks the request in a single slot, which the next start of the activity plays. This is meant for
 * an intent that reaches an activity which is about to start. The extension hands a watch intent to a stopped
 * activity that no start follows, so its request was never played. The patched dispatcher plays it at once while
 * the extension delivers it, see BackgroundVideoStartPatch.
 *
 * @return If the dispatcher was found and patched. Without it a video cannot start in the background.
 */
context(context: BytecodePatchContext)
internal fun backgroundVideoStartHook(): Boolean {
    val runner = WatchRequestRunnerFingerprint.methodOrNull ?: return false
    val dispatchCall = runner.dispatchCall() ?: return false

    val dispatcher = context.mutableClassDefBy(dispatchCall.definingClass)
    val dispatch = dispatcher.methods.firstOrNull { method ->
        method.name == dispatchCall.name && method.parameterTypeNames() == dispatchCall.parameterTypeNames()
    } ?: return false
    val start = dispatch.startCall() ?: return false

    val register = dispatch.findFreeRegister(0)
    dispatch.addInstructionsWithLabels(
        0,
        """
            invoke-static { }, $EXTENSION_CLASS->isDeliveringIntent()Z
            move-result v$register
            if-eqz v$register, :parked
            invoke-direct { p0, p1, p2 }, $start
            return-void
            :parked
            nop
        """
    )

    setExtensionIsPatchIncluded(EXTENSION_CLASS)
    return true
}

/**
 * The only method of another class that the runner calls with its own parameters.
 * That is the dispatcher, which takes the watch request and the player options.
 */
private fun Method.dispatchCall(): MethodReference? {
    val runnerParameters = parameterTypeNames()

    return methodReferences(Opcode.INVOKE_VIRTUAL)
        .filter {
            it.returnType == "V" && it.definingClass != definingClass && it.parameterTypeNames() == runnerParameters
        }
        .distinctBy { "${it.definingClass}->${it.name}" }
        .toList()
        .singleOrNull()
}

/**
 * The private method that plays the request, called by the dispatcher after its check of the activity state.
 */
private fun MutableMethod.startCall(): MethodReference? {
    val dispatcherParameters = parameterTypeNames()

    return methodReferences(Opcode.INVOKE_DIRECT)
        .filter {
            it.returnType == "V" &&
                    it.definingClass == definingClass &&
                    it.parameterTypeNames() == dispatcherParameters
        }
        .toList()
        .singleOrNull()
}

private fun Method.methodReferences(opcode: Opcode): Sequence<MethodReference> =
    (implementation?.instructions ?: emptyList())
        .asSequence()
        .filter { it.opcode == opcode }
        .mapNotNull { (it as? ReferenceInstruction)?.reference as? MethodReference }

private fun Method.parameterTypeNames() = parameterTypes.map { it.toString() }

private fun MethodReference.parameterTypeNames() = parameterTypes.map { it.toString() }
