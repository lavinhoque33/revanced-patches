package app.morphe.patches.shared.opus

import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.paramsLike
import app.morphe.patches.shared.returnsLike
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.typeRef
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.types.Instruction

internal val codecReferenceFingerprint = method("codecReferenceFingerprint") {
    returns("J")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    paramsLike("L")
    opcode(Opcode.INVOKE_SUPER)
    stringsContaining("itag")
}

// Until 21.48 the codec set is built by a static method. Empty in 21.49+.
internal val codecSelectorFingerprint = methods("codecSelectorFingerprint") {
    returnsLike("L")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
    opcodeSequence(
        Opcode.NEW_INSTANCE,
        Opcode.NEW_INSTANCE,
        Opcode.INVOKE_STATIC,
        Opcode.MOVE_RESULT_OBJECT
    )
    // YouTube 21.39 removed the "Audio track id %s not in audio streams" string, so match either the
    // string (older versions) or the (..., String)L static method that builds a HashSet from a codec set.
    custom {
        instructions.any { it.stringValue == "Audio track id %s not in audio streams" } ||
            (hasCodecSelectorParameters(parameterTypes) && instructions.any(::copiesCollectionIntoHashSet))
    }
}

/**
 * 21.49+ reads the codec set from a supplier field instead of a static method.
 * The match ends at the cast of the set the default codecs are copied from.
 */
internal val CodecSelectorSupplierFingerprint = method("CodecSelectorSupplierFingerprint") {
    returnsLike("L")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
    opcodeSequence(
        Opcode.NEW_INSTANCE,
        Opcode.NEW_INSTANCE,
        Opcode.SGET_OBJECT,
        Opcode.INVOKE_VIRTUAL,
        Opcode.MOVE_RESULT_OBJECT,
        Opcode.CHECK_CAST,
        Opcode.INVOKE_DIRECT
    )
    custom {
        hasCodecSelectorParameters(parameterTypes) && instructions.indices.any { index ->
            instructions[index].opcode == Opcode.CHECK_CAST &&
                instructions[index].typeRef == "Ljava/util/Set;" &&
                copiesCollectionIntoHashSet(instructions.getOrNull(index + 1) ?: return@any false)
        }
    }
}

private fun hasCodecSelectorParameters(types: List<String>) =
    types.size == 5 && types.last() == "Ljava/lang/String;"

private fun copiesCollectionIntoHashSet(instruction: Instruction): Boolean {
    val ref = instruction.methodRef
    return instruction.opcode == Opcode.INVOKE_DIRECT &&
        ref?.definingClass == "Ljava/util/HashSet;" &&
        ref.name == "<init>" &&
        ref.parameterTypes == listOf("Ljava/util/Collection;")
}
