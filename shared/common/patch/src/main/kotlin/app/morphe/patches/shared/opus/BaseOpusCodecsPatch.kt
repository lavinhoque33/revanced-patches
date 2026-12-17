package app.morphe.patches.shared.opus

import app.morphe.extension.shared.patches.bindings.OpusCodecPatch
import app.reseam.patch.PointTarget
import app.reseam.patch.after
import app.reseam.patch.dex.Opcode
import app.reseam.patch.patch
import app.reseam.patch.point

fun baseOpusCodecsPatch() = patch {
    execute {
        val opusCodecs = codecReferenceFingerprint.point { invokeStatic { returns("Ljava/util/Set;") } }.callee()

        codecSetPoint().captureAs("codecs").after {
            whenTrue(OpusCodecPatch.enableOpusCodec()) { capture("codecs").assign(call(opusCodecs)) }
        }
    }
}

// The set the default codecs are copied from: the static result until 21.48, the cast supplier value in 21.49+.
private fun codecSetPoint(): PointTarget {
    val staticSelectors = codecSelectorFingerprint.all
    if (staticSelectors.isNotEmpty()) {
        return staticSelectors.single().point {
            opcode(Opcode.NEW_INSTANCE)
            then { opcode(Opcode.NEW_INSTANCE) }
            then { opcode(Opcode.INVOKE_STATIC) }
            then { opcode(Opcode.MOVE_RESULT_OBJECT) }
        }
    }

    return CodecSelectorSupplierFingerprint.point {
        opcode(Opcode.NEW_INSTANCE)
        then { opcode(Opcode.NEW_INSTANCE) }
        then { opcode(Opcode.SGET_OBJECT) }
        then { opcode(Opcode.INVOKE_VIRTUAL) }
        then { opcode(Opcode.MOVE_RESULT_OBJECT) }
        then { checkCast("Ljava/util/Set;") }
    }
}
