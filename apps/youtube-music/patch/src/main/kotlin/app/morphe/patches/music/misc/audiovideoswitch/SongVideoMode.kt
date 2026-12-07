/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.misc.audiovideoswitch

import app.morphe.extension.music.patches.misc.bindings.EnableAudioVideoSwitchPatch
import app.morphe.patches.music.utils.queue.target
import app.reseam.patch.ClassTarget
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.point
import app.reseam.patch.reserveLocal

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
    val pressBody = press.method
    val setter = pressBody.instructions.mapNotNull { it.methodRef }.single {
        it.parameterTypes == listOf(type) && it.returnType == "V"
    }
    val getter = pressBody.instructions.mapNotNull { it.methodRef }.single {
        it.definingClass == setter.definingClass && it.parameterTypes.isEmpty() && it.returnType == type
    }
    val holder = klass(setter.definingClass)
    val nativeGetter = holder.method(getter.name) { params(); returns(type) }
    val nativeSetter = holder.method(setter.name) { params(type); returns("V") }
    val nativeGate = checkNotNull(pressBody.instructions.first().methodRef)
    check(nativeGate.definingClass == press.owner && nativeGate.proto == "()Z")
    val owner = klass(press.owner)
    val gate = owner.method(nativeGate.name) { params(); returns("Z") }
    val listener = method("Music Song/Video click listener") {
        name("onClick")
        params(VIEW)
        returns("V")
        calls { owner(press.owner); name(press.method.name); params(); returns("V") }
        custom { $$"Landroid/view/View$OnClickListener;" in classDef.interfaces }
    }
    val nativePress = listener.point {
        invokeVirtual { owner(press.owner); name(pressBody.name); params(); returns("V") }
    }
    nativePress.index
    return {
        installModeHolderAccess(holder, HOLDER, nativeGetter, nativeSetter, type)
        holder.classDef.methods.singleOrNull { it.name == "<init>" }?.target()?.after {
            EnableAudioVideoSwitchPatch.captureModeHolder(thisObject)
        }
        nativeSetter.before {
            EnableAudioVideoSwitchPatch.captureModeHolder(thisObject)
        }

        val bridge = owner.addMethod("rvxNativeSongVideoSwitchAvailable", "()Z") {
            returnValue(thisObject.call(gate))
        }
        val pill = listener.reserveLocal("songVideoPill", VIEW)
        listener.before { local(pill).assign(param(0)) }
        nativePress.captureArgumentAs("owner", 0, press.owner).before {
            whenTrue(EnableAudioVideoSwitchPatch.enabled()) {
                val nativeAvailable = capture("owner").call(bridge)
                whenTrue(EnableAudioVideoSwitchPatch.onPillClick(local(pill), nativeAvailable)) {
                    returnVoid()
                }
            }
        }
    }
}

/** Both native consumers use the same stock mode holder; implement their common methods only once. */
internal fun installModeHolderAccess(
    holder: ClassTarget, access: String, getter: MethodTarget, setter: MethodTarget, mode: String,
) {
    holder.classDef.addInterface(access)
    if (holder.classDef.method("rvxMode", "()$OBJECT") != null) return
    holder.addMethod("rvxMode", "()$OBJECT") { returnValue(thisObject.call(getter)) }
    holder.addMethod("rvxSetMode", "($OBJECT)V") {
        thisObject.call(setter, param(0).cast(mode))
        returnVoid()
    }
}
