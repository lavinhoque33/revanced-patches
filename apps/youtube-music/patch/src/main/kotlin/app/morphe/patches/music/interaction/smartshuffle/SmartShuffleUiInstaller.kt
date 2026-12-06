/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-05.
 * Written by lavinhoque33, 2026-11-15.
 */
package app.morphe.patches.music.interaction.smartshuffle

import app.morphe.extension.music.patches.smartshuffle.bindings.SmartShuffleManager
import app.morphe.extension.music.patches.smartshuffle.bindings.SmartShuffleUi
import app.morphe.patches.music.interaction.playlisttracktap.CommandResolverFingerprint
import app.morphe.patches.music.layout.theme.ElementsContainerFingerprint
import app.morphe.patches.music.utils.queue.NativeQueueAbi
import app.morphe.patches.music.utils.queue.OBJECT
import app.morphe.patches.music.utils.queue.VIEW
import app.morphe.patches.music.utils.queue.target
import app.morphe.patches.music.video.information.videoIdHook
import app.morphe.patches.shared.misc.spoof.accountIdentityFingerprint
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.points
import app.reseam.patch.types.Instruction

private const val ACTIVITY = "Lcom/google/android/apps/youtube/music/activities/MusicActivity;"
private const val GROUP = "Landroid/view/ViewGroup;"
private const val MOTION_EVENT = "Landroid/view/MotionEvent;"
private const val TOUCH_PROTO = "($MOTION_EVENT)Z"
private const val HEADER_ATTACH_PARAMETERS = 4
private const val HEADER_BIND_PARAMETERS = 2
private const val HEADER_VIEW_ARGUMENT = 1
private val ACCOUNT_IDENTITY = listOf("Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;", "Z")

/** The static call that attaches the playlist header's content view to its container, which is the bind's anchor. */
internal fun Instruction.isSmartShuffleHeaderAttach(): Boolean {
    val call = methodRef ?: return false

    return opcode == Opcode.INVOKE_STATIC && call.returnType == VIEW && call.parameterTypes.size == HEADER_ATTACH_PARAMETERS &&
        call.parameterTypes[0] == OBJECT && call.parameterTypes[1] == GROUP && call.parameterTypes[2].startsWith("L") &&
        call.parameterTypes[3].startsWith("L")
}

/** The bind that attaches the header content in [this], when this class has exactly one such method. */
private fun DexClass.headerBind(): Method? = methods.singleOrNull { method ->
    AccessFlags.PUBLIC.isSet(method.info.accessFlags) && AccessFlags.FINAL.isSet(method.info.accessFlags) &&
        !AccessFlags.SYNTHETIC.isSet(method.info.accessFlags) && method.returnType == "V" &&
        method.parameterTypes.size == HEADER_BIND_PARAMETERS && method.parameterTypes[1] != OBJECT &&
        method.instructions.any { it.isSmartShuffleHeaderAttach() }
}

/** Resolves every UI boundary without adding a hook. The queue bridge and the playlist tap are already installed. */
internal fun PatchRuntime.resolveSmartShuffleUi(queue: NativeQueueAbi): () -> Unit {
    val headerBind = ElementsContainerFingerprint.method.classDef.headerBind()
        ?: error("The playlist header bind is missing or ambiguous")
    val attachIndex = headerBind.instructions.indexOfFirst { it.isSmartShuffleHeaderAttach() }

    val activity = bytecode.findClass(ACTIVITY) ?: error("Missing native MusicActivity")
    val touchMethods = activity.methods.filter { it.name == "dispatchTouchEvent" && it.proto == TOUCH_PROTO }
    check(touchMethods.size <= 1) { "Ambiguous Music touch dispatcher" }
    val touch = touchMethods.singleOrNull()
    check(touch == null || touch.instructionCount > 0) { "The Music touch dispatcher has no body" }
    check(CommandResolverFingerprint.method.instructionCount > 0) { "The native command resolver has no body" }

    val account = accountIdentityFingerprint.method
    check(account.parameterTypes.take(ACCOUNT_IDENTITY.size) == ACCOUNT_IDENTITY) {
        "Unsupported native account identity constructor"
    }

    return {
        headerBind.target().points { where { methodRef == headerBind.instructions[attachIndex].methodRef } }.all
            .single { it.index == attachIndex }
            .captureArgumentAs("container", HEADER_VIEW_ARGUMENT, GROUP)
            .after { SmartShuffleUi.onHeaderBound(capture("container"), param(HEADER_VIEW_ARGUMENT)) }
        CommandResolverFingerprint.before { SmartShuffleUi.onCommand(param(0)) }
        installTouch(activity.superclass, touch)
        queue.row.bind.target().after {
            SmartShuffleUi.onQueueRowBound(thisObject.call(queue.row.rootView.target()), param(2))
        }
        accountIdentityFingerprint.before { SmartShuffleUi.onAccountIdentity(param(0), param(2), param(3)) }
        videoIdHook(SmartShuffleManager.onPlaybackStarted)
    }
}

/** The Activity sees every touch, which Smart Shuffle uses to tell a long press on the header's Shuffle button. */
private fun PatchRuntime.installTouch(superclass: String?, touch: Method?) {
    if (touch != null) {
        touch.target().before { SmartShuffleUi.onTouch(param(0)) }
        return
    }
    klass(ACTIVITY).addMethod("dispatchTouchEvent", TOUCH_PROTO, AccessFlags.PUBLIC) {
        SmartShuffleUi.onTouch(param(0))
        returnValue(thisObject.callSuper(checkNotNull(superclass), "dispatchTouchEvent", TOUCH_PROTO, param(0)))
    }
}
