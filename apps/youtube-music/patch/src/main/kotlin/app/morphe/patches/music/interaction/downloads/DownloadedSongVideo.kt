/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.AudioFirst
import app.morphe.extension.music.patches.downloads.bindings.PillAvailability
import app.morphe.patches.music.interaction.playlisttracktap.CommandResolverFingerprint
import app.morphe.patches.music.misc.audiovideoswitch.installModeHolderAccess
import app.morphe.patches.shared.addInMorpheOrder
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.method

internal val downloadedPillPress = method("Music Song/Video preference press") {
    params()
    returns("V")
    strings("Failed to update user last selected audio")
}

internal fun PatchRuntime.prepareDownloadedSongVideo(commandType: String): () -> Unit {
    val enumType = method("Music downloaded track display mode") {
        name("<clinit>")
        strings("ATV_PREFERRED", "OMV_PREFERRED", "DONT_PLAY_VIDEO_OVERRIDE")
    }.owner
    val setter = method("Music active display mode setter") {
        returns("V")
        params(enumType)
        custom {
            !isStatic && owner != enumType && instructions.size in 1..6 &&
                instructions.mapNotNull { inst ->
                    inst.methodRef?.takeIf { inst.opcode == Opcode.INVOKE_VIRTUAL || inst.opcode == Opcode.INVOKE_INTERFACE }
                }.singleOrNull()?.proto == "($DOWNLOAD_OBJECT)V" && classDef.methods.any {
                    !it.isStatic && it.proto == "()$enumType"
                }
        }
    }
    val holder = klass(setter.owner)
    val getter = holder.classDef.methods.single { !it.isStatic && it.proto == "()$enumType" }.downloadTarget()
    val constructor = holder.classDef.methods.singleOrNull { it.name == "<init>" }?.downloadTarget()
    val press = downloadedPillPress
    val gateRef = press.method.instructions.asSequence().mapNotNull { it.methodRef }.first {
        it.definingClass == press.owner && it.proto == "()Z"
    }
    val gate = checkNotNull(klass(press.owner).classDef.method(gateRef.name, gateRef.proto)).downloadTarget()
    val listener = method("Music Song/Video stock listener") {
        name("onClick")
        params("Landroid/view/View;")
        returns("V")
        calls { owner(press.owner); name(press.name); params(); returns("V") }
        custom { "Landroid/view/View\$OnClickListener;" in classDef.interfaces }
    }
    val view = listener.method.instructions.mapNotNull { it.fieldRef }.map { it.definingClass }.distinct().single { type ->
        bytecode.findClass(type)?.instanceFields?.any { it.fieldType == press.owner } == true &&
            bytecode.findClass(type)?.methods?.any { m ->
                m.proto == "(Z)V" && m.instructions.any { i -> i.methodRef?.name == "setAlpha" }
            } == true
    }
    val pill = klass(view)
    val look = pill.classDef.methods.single { m ->
        !m.isStatic && m.proto == "(Z)V" && m.instructions.any { it.methodRef?.name == "setAlpha" }
    }
    val bright = look.instructions.filter { it.opcode == Opcode.IPUT_BOOLEAN }.mapNotNull { it.fieldRef }
        .distinct().single { it.definingClass == view }
    val callerMethods = pill.classDef.methods.filter { it.instructions.any { i -> i.methodRef == look.ref() } }
    val callers = callerMethods.map { it.ref() }
    // 9.50 keeps one state method, which the app's observers call from outside the view: the caller itself.
    val states = pill.classDef.methods.filter { m ->
        !m.isStatic && m.proto == "()V" && m.instructions.any { it.methodRef in callers }
    }.ifEmpty { callerMethods.filter { !it.isStatic && it.proto == "()V" } }.map { it.downloadTarget() }
    check(states.isNotEmpty())
    val command = CommandResolverFingerprint
    check(command.parameterTypes.first() == commandType)
    val queuePill = prepareDownloadedQueuePill(commandType)
    return {
        installModeHolderAccess(holder, "${DOWNLOADS_PACKAGE}AudioFirst\$ModeHolder;", getter, setter, enumType)
        constructor?.after { AudioFirst.captureHolder(thisObject) }
        setter.before {
            AudioFirst.captureHolder(thisObject)
            param(0).assign(AudioFirst.overrideMode(param(0)).cast(enumType))
        }
        pill.classDef.addInterface("${DOWNLOADS_PACKAGE}PillAvailability\$Gate;")
        pill.addMethod("rvxBright", "()V") {
            thisObject.call(look.downloadTarget(), bool(true))
            returnVoid()
        }
        pill.addMethod("rvxShown", "()Z") { returnValue(thisObject.field(bright)) }
        look.downloadTarget().before { param(0).assign(PillAvailability.onPillLook(thisObject, param(0))) }
        states.forEach { it.before { PillAvailability.onPillState(thisObject) } }
        gate.after { result.assign(PillAvailability.onToggleGate(result)) }
        queuePill()
        addInMorpheOrder(command, AudioFirst.overrideCommand) {
            command.before { param(0).assign(AudioFirst.overrideCommand(param(0)).cast(commandType)) }
        }
        AudioFirst.supported.target.alwaysReturn(true)
    }
}
