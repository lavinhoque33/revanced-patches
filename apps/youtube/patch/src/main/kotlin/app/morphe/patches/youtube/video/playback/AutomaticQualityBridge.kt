/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.youtube.video.playback

import app.morphe.extension.youtube.patches.video.bindings.VideoQualityPatch
import app.reseam.patch.ClassTarget
import app.reseam.patch.MethodTarget
import app.reseam.patch.RunList
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methodTarget
import app.reseam.patch.point

private val observedPresetMethods = RunList<String>()

/** Both stock quality menus forward adaptive presets to the same native playback controller. */
internal fun ClassTarget.installAutomaticQualityBridge(fixedWrapper: MethodTarget) {
    val presetEnum = VideoQualitySettingEnumFingerprint.owner
    val auto = VideoQualitySettingEnumFingerprint.point {
        string("VIDEO_QUALITY_SETTING_UNKNOWN")
        then(within = 4) {
            opcode(Opcode.SPUT_OBJECT)
            field { owner(presetEnum); type(presetEnum) }
        }
    }.field("automatic video quality preset")
    val playerField = fixedWrapper.method.qualityForwarder()?.first ?: return
    if (playerField.definingClass != descriptor) return

    val wrapper = classDef.methods.singleOrNull {
        it.parameterTypes == listOf(presetEnum) && it.qualityForwarder()?.first == playerField
    } ?: return
    val nativeRef = wrapper.qualityForwarder()?.second ?: return
    val native = klass(nativeRef.definingClass).method(nativeRef.name) {
        params(presetEnum)
        returns("V")
    }

    val nativeMethod = native.method
    val calls = nativeMethod.instructions.filter {
        it.opcode == Opcode.INVOKE_INTERFACE && it.methodRef?.let { method ->
            method.returnType == "V" && method.parameterTypes.size == 1
        } == true
    }
    val directCall = calls.singleOrNull { it.methodRef?.parameterTypes == listOf(presetEnum) }
    // The queued path passes the constructed preset event through its common interface,
    // not the concrete constructor type. Follow the event register to the dispatch.
    val presetEvent = nativeMethod.instructions.singleOrNull { instruction ->
        instruction.opcode == Opcode.INVOKE_DIRECT && instruction.methodRef?.let {
            it.name == "<init>" && it.parameterTypes == listOf(presetEnum)
        } == true
    }
    val eventRegister = presetEvent?.invokeRegisters?.firstOrNull()
    val eventCall = eventRegister?.let { register ->
        calls.singleOrNull { it != directCall && it.invokeRegisters?.getOrNull(1) == register }
    }
    val dispatch = directCall != null &&
        if (presetEvent == null) calls.size == 1 else calls.size == 2 && eventCall != null

    if (native.descriptor !in observedPresetMethods.values) {
        observedPresetMethods.add(native.descriptor)
        if (dispatch) {
            for (call in calls) {
                // An earlier injection can renumber registers in the next dispatch instruction.
                val target = call.methodRef
                native.point { where { methodRef == target } }.after { VideoQualityPatch.onAutomaticQualityDispatched() }
            }
        }
        native.before { VideoQualityPatch.onPresetQualitySelected(param(0)) }
    }
    if (!dispatch) return

    val presetWrapper = methodTarget("native quality preset forwarder") { wrapper }
    classDef.addInterface(VideoQualityPatch.descriptor.removeSuffix(";") + "\$AutomaticVideoQualityMenu;")
    addMethod("patch_setAutomaticQuality", "()V") {
        thisObject.call(presetWrapper, staticField(auto))
        returnVoid()
    }
}

private fun Method.qualityForwarder(): Pair<app.reseam.patch.types.FieldRef, app.reseam.patch.types.MethodRef>? {
    if (returnType != "V" || parameterTypes.size != 1) return null
    val code = instructions
    if (code.size != 3 || code[0].opcode != Opcode.IGET_OBJECT || code[1].opcode != Opcode.INVOKE_VIRTUAL ||
        code[2].opcode != Opcode.RETURN_VOID
    ) return null
    val receiver = registersSize - insSize
    val args = code[1].invokeRegisters ?: return null
    if (code[0].regB != receiver || args.size != 2 || args[0] != code[0].regA || args[1] != receiver + 1) return null
    val field = code[0].fieldRef ?: return null
    val call = code[1].methodRef ?: return null
    return if (call.definingClass == field.fieldType && call.parameterTypes == parameterTypes && call.returnType == "V") {
        field to call
    } else null
}
