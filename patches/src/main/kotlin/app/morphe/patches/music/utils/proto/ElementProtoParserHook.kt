/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-02.
 */
package app.morphe.patches.music.utils.proto

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.checkCast
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.methodCall
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.string
import app.morphe.util.Utils.printWarn
import app.morphe.util.cloneMutable
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode

/** The proto helper class reads the buffer of a byte array stream by reflection to avoid copying it. */
private object ProtoStuffReflectionFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PRIVATE, AccessFlags.STATIC),
    parameters = listOf(),
    returnType = "Ljava/lang/reflect/Field;",
    filters = listOf(
        string("buf"),
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, name = "getDeclaredField"),
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, name = "setAccessible"),
    ),
)

/** The method of that class that returns the serialized bytes of a message, such as a Litho element. */
private object NewElementProtoParserFingerprint : Fingerprint(
    parameters = listOf("L"),
    returnType = "[B",
    filters = listOf(
        checkCast("[B"),
    ),
    custom = { method, _ -> AccessFlags.STATIC.isSet(method.accessFlags) },
)

/**
 * Lets the extension replace the serialized bytes of every message the app turns into bytes through its proto helper,
 * for example the Litho elements of a menu. The extension method takes the bytes and returns the bytes to use.
 *
 * Returns false, and leaves the app alone, when the proto helper has another shape.
 */
internal fun BytecodePatchContext.hookElementProtoParser(hookDescriptor: String): Boolean {
    val protoHelper = ProtoStuffReflectionFingerprint.matchOrNull()
        ?: return skipElementProtoParserHook("the proto helper class was not found.")
    val parser = NewElementProtoParserFingerprint.matchOrNull(protoHelper.classDef)
        ?: return skipElementProtoParserHook("the proto helper has no element bytes method.")

    parser.method.apply {
        // The method has too few registers for the hook, and several returns. Run the original code as a helper
        // method, and let the original method pass the bytes it returns through the hook.
        val helperMethod = cloneMutable(name = "patch_parseNewElement")
        parser.classDef.methods.add(helperMethod)

        addInstructions(
            0,
            """
                invoke-static {p0}, $helperMethod
                move-result-object p0
                invoke-static {p0}, $hookDescriptor
                move-result-object p0
                return-object p0
            """
        )
    }

    return true
}

private fun BytecodePatchContext.skipElementProtoParserHook(reason: String): Boolean {
    printWarn("Hide Premium offer in menus: skipped on ${packageMetadata.versionName}, $reason")
    return false
}
