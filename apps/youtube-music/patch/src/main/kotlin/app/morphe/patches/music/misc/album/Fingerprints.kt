package app.morphe.patches.music.misc.album

import app.morphe.patches.music.player.components.AUDIO_VIDEO_SWITCHER_TOGGLE_VIEW
import app.morphe.patches.music.utils.resourceid.musicSnackbarActionColor
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.paramsLike
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.methods
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val AUDIO_VIDEO_SWITCH_SET_ON_CLICK_LISTENER =
    "/AudioVideoSwitcherToggleView;->setOnClickListener(Landroid/view/View${'$'}OnClickListener;)V"

/** Optional: a version without a matching Song/Video toggle skips the patch with a warning. */
internal val audioVideoSwitchToggleConstructorFingerprint = methods("audioVideoSwitchToggleConstructorFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.CONSTRUCTOR)
    returns("V")
    opcodeSequence(Opcode.INVOKE_DIRECT)
    calls(MethodRef(AUDIO_VIDEO_SWITCHER_TOGGLE_VIEW, "setOnClickListener", "(Landroid/view/View${'$'}OnClickListener;)V"))
}

internal fun isAudioVideoSwitchSetOnClickListener(instruction: Instruction) =
    instruction.opcode == Opcode.INVOKE_VIRTUAL &&
        instruction.methodRef?.descriptor?.endsWith(AUDIO_VIDEO_SWITCH_SET_ON_CLICK_LISTENER) == true

/** Optional: snackbar suppression is cosmetic, so a missing attribute leaves the stock snackbar alone. */
internal val snackBarAttributeFingerprint = methods("snackBarAttributeFingerprint") {
    returns("V")
    exactFlags(AccessFlags.PRIVATE or AccessFlags.FINAL)
    paramsLike("L", "Z", "I")
    custom { musicSnackbarActionColor >= 0 && instructions.any { it.literal == musicSnackbarActionColor } }
}

private const val PUBLIC_FINAL = AccessFlags.PUBLIC or AccessFlags.FINAL

internal fun isSnackBarShow(method: Method) =
    (method.info.accessFlags.toInt() and PUBLIC_FINAL) == PUBLIC_FINAL && method.returnType == "V" &&
        method.parameterTypes.size == 1 && method.parameterTypes[0].startsWith("L") &&
        method.instructions.any {
            it.opcode == Opcode.INVOKE_VIRTUAL && it.methodRef?.name == "addOnAttachStateChangeListener"
        }
