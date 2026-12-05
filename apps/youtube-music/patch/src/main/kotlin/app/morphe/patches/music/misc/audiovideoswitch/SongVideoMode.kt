/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.misc.audiovideoswitch

import app.morphe.extension.music.patches.misc.bindings.EnableAudioVideoSwitchPatch
import app.morphe.patches.music.utils.queue.target
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.point

private const val HOLDER = $$"Lapp/morphe/extension/music/patches/misc/EnableAudioVideoSwitchPatch$ModeHolder;"
private const val OBJECT = "Ljava/lang/Object;"
private const val VIEW = "Landroid/view/View;"
private val modeEnum = method("Music Song/Video mode enum") {
    name("<clinit>")
    strings("ATV_PREFERRED", "OMV_PREFERRED", "DONT_PLAY_VIDEO_OVERRIDE")
}
private val press = method("Music Song/Video owner press") {
    params()
    returns("V")
    strings("Failed to update user last selected audio")
}

internal fun PatchRuntime.prepareSongVideoMode(): () -> Unit {
    val type = modeEnum.owner
    val setter = method("Music live Song/Video mode setter") {
        params(type)
        returns("V")
        custom {
            !isStatic && classDef.descriptor != type && instructions.size <= 16 &&
                instructions.filter { it.opcode == Opcode.INVOKE_VIRTUAL || it.opcode == Opcode.INVOKE_INTERFACE }
                    .singleOrNull()?.methodRef?.let { it.parameterTypes == listOf(OBJECT) && it.returnType == "V" } == true &&
                classDef.methods.any { !it.isStatic && it.parameterTypes.isEmpty() && it.returnType == type }
        }
    }
    val holder = klass(setter.owner)
    val getter = holder.classDef.methods.single { !it.isStatic && it.parameterTypes.isEmpty() && it.returnType == type }
    val nativeGate = checkNotNull(press.method.instructions.first().methodRef)
    check(nativeGate.definingClass == press.owner && nativeGate.proto == "()Z")
    val owner = klass(press.owner)
    val gate = owner.method(nativeGate.name, nativeGate.proto)
    val listener = method("Music Song/Video click listener") {
        name("onClick")
        params(VIEW)
        returns("V")
        calls { owner(press.owner); name(press.method.name); params(); returns("V") }
        custom { $$"Landroid/view/View$OnClickListener;" in classDef.interfaces }
    }
    val ownerRead = listener.point {
        opcode(Opcode.IGET_OBJECT)
        field { type(press.owner) }
    }
    ownerRead.index
    return {
        holder.classDef.addInterface(HOLDER)
        holder.addMethod("rvxMode", "()$OBJECT") { returnValue(thisObject.call(getter.target())) }
        holder.addMethod("rvxSetMode", "($OBJECT)V") {
            thisObject.call(setter, param(0).cast(type))
            returnVoid()
        }
        holder.classDef.methods.singleOrNull { it.name == "<init>" }?.target()?.after {
            EnableAudioVideoSwitchPatch.captureModeHolder(thisObject)
        }
        setter.before { EnableAudioVideoSwitchPatch.captureModeHolder(thisObject) }

        val bridge = owner.addMethod("rvxNativeSongVideoSwitchAvailable", "()Z") {
            returnValue(thisObject.call(gate))
        }
        val viewType = ownerRead.field().owner
        ownerRead.captureArgumentAs("pill", 1, viewType).captureAs("owner", press.owner).after {
            whenTrue(EnableAudioVideoSwitchPatch.enabled()) {
                val nativeAvailable = capture("owner").call(bridge)
                whenTrue(EnableAudioVideoSwitchPatch.onPillClick(capture("pill").cast(VIEW), nativeAvailable)) {
                    returnVoid()
                }
            }
        }
    }
}
