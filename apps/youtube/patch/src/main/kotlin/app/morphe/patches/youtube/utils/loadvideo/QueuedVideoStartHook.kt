/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */

package app.morphe.patches.youtube.utils.loadvideo

import app.morphe.extension.youtube.patches.bindings.LocalQueuePatch
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods

private const val SEQUENCER_INTERFACE = "Lapp/morphe/extension/youtube/patches/LocalQueuePatch\$SequencerInterface;"
private const val PARCELABLE = "Landroid/os/Parcelable;"
private const val CONSTRUCTOR = "<init>"

/**
 * A method of the playback sequencer, the class that decides which video plays and loads it into the player.
 */
private val playbackSequencerMethods = methods("playback sequencer") {
    strings("Initializing a PlaybackSequencer in loaderNavigator, but it does not exist")
}

/**
 * Lets the extension start a video in the playback sequencer, which runs without a started activity.
 *
 * The watch request of an intent is played by the main activity only between its start and its stop, so a video
 * opened with an intent never plays while the app is in the background. YouTube itself starts a video there through
 * the sequencer, as when it resumes a video: the sequencer has a method that takes the item to play, which creates
 * a new sequence and loads the item into the player.
 * This adds a method to the sequencer that takes the watch request of an intent, as the extension creates it, and
 * plays the item inside it. The extension also gets the sequencer from its constructor.
 *
 * Everything is resolved before the app is changed, so a sequencer of an unknown shape is left as it is.
 *
 * @return If the sequencer was found and patched. Without it a video cannot start in the background.
 */
internal fun PatchRuntime.queuedVideoStartHook(): Boolean {
    val sequencerType = playbackSequencerMethods.all.map { it.owner }.distinct().singleOrNull() ?: return false
    val sequencer = bytecode.findClass(sequencerType) ?: return false

    val playItem = sequencer.methods.singleOrNull { it.delegatesToPlayItem() } ?: return false
    val playItemName = playItem.name
    val playItemProto = playItem.proto
    val itemType = playItem.parameterTypes.single()

    // The watch request holds the item to play, in its only field of that type.
    val requestType = intentParcelable.returnType
    val request = bytecode.findClass(requestType) ?: return false
    val itemField = request.instanceFields.singleOrNull { it.fieldType == itemType }?.ref ?: return false

    if (sequencer.methods.count { it.name == CONSTRUCTOR } != 1) return false

    val sequencerClass = klass(sequencerType)
    sequencerClass.classDef.addInterface(SEQUENCER_INTERFACE)
    sequencerClass.addMethod("patch_playQueuedVideo", "($PARCELABLE)V") {
        val item = param(0).cast(requestType).field(itemField)
        thisObject.callVirtual(sequencerType, playItemName, playItemProto, item)
        returnVoid()
    }
    sequencerClass.method(CONSTRUCTOR).after { LocalQueuePatch.setSequencer(thisObject.cast(SEQUENCER_INTERFACE)) }

    return true
}

/**
 * The method of the sequencer that plays an item with the default navigation options:
 * `play(item) { play(item, DEFAULT) }`, which is the only method of the class with that body.
 */
private fun Method.delegatesToPlayItem(): Boolean {
    val itemType = parameterTypes.singleOrNull() ?: return false
    if (returnType != "V" || !itemType.startsWith("L")) return false

    val body = instructions
    if (body.size != 3) return false

    val (loadOptions, call, end) = body
    val optionsField = loadOptions.fieldRef ?: return false
    val target = call.methodRef ?: return false

    return loadOptions.opcode == Opcode.SGET_OBJECT &&
            call.opcode == Opcode.INVOKE_VIRTUAL &&
            end.opcode == Opcode.RETURN_VOID &&
            target.definingClass == owner &&
            target.returnType == "V" &&
            target.parameterTypes == listOf(itemType, optionsField.fieldType)
}
