/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.utils.proto

import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.typeRef
import app.reseam.patch.methods

internal val protoStuffReflectionFingerprint = methods("protoStuffReflectionFingerprint") {
    flags(AccessFlags.PRIVATE or AccessFlags.STATIC)
    params()
    returns("Ljava/lang/reflect/Field;")
    strings("buf")
    calls { name("getDeclaredField") }
    calls { name("setAccessible") }
    custom {
        info.accessFlags.toInt() == (AccessFlags.PRIVATE or AccessFlags.STATIC) &&
                instructions.any { it.opcode == Opcode.INVOKE_VIRTUAL && it.methodRef?.name == "getDeclaredField" } &&
                instructions.any { it.opcode == Opcode.INVOKE_VIRTUAL && it.methodRef?.name == "setAccessible" }
    }
}

// The patch resolves this against the class of protoStuffReflectionFingerprint.
internal val newElementProtoParserFingerprint = methods("newElementProtoParserFingerprint") {
    inClass(classTarget("protoStuffReflectionFingerprint class") { protoStuffReflectionFingerprint.single().method.classDef })
    paramCount(1)
    returns("[B")
    flags(AccessFlags.STATIC)
    opcode(Opcode.CHECK_CAST)
    custom {
        parameterTypes[0].startsWith("L") &&
                instructions.any { it.opcode == Opcode.CHECK_CAST && it.typeRef == "[B" }
    }
}
