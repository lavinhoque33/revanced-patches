/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-22.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.patches.youtube.shorts.components

import app.morphe.extension.youtube.patches.shorts.bindings.ShortsDownloadTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.alwaysReturn
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.regC
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val OPTIONAL = "Lj\$/util/Optional;"
private const val STRING = "Ljava/lang/String;"
private const val OPTIONAL_GET = "Lj\$/util/Optional;->get()Ljava/lang/Object;"
private const val OPTIONAL_OF = "Lj\$/util/Optional;->of(Ljava/lang/Object;)Lj\$/util/Optional;"
private const val REEL_WATCH_ENDPOINT_EXTENSION = 139608561L

/** The resume method of the Shorts watch fragment, and the call that tells if the fragment is resumed. */
private class ReelResume(val method: Method, val superIndex: Int, val receiver: Int, val resumedCheck: MethodRef)

/** The stock method that reads the selected item of the Shorts reel controller. */
private class ActiveReelIdentifier(val selector: MethodRef, val controller: FieldRef, val pageType: String)

private fun Instruction.isCallTo(descriptor: String) = methodRef?.descriptor == descriptor

private fun MethodRef.hasNoParameters(returnType: String) = parameterTypes.isEmpty() && this.returnType == returnType

private fun Method.matchResume(): ReelResume? {
    val code = instructions
    val resumeStrings = listOf("r_fr", "r_ipl", "ReelWatchFragment.initiatePlayback failed because the fragment is not resumed.")
    if (returnType != "V" || parameterTypes.isNotEmpty() || resumeStrings.any { text -> code.none { it.stringValue == text } }) {
        return null
    }

    for (firstString in code.indices.filter { code[it].stringValue == "r_fr" }) {
        val superIndex = (firstString + 1 until code.size).firstOrNull { index ->
            code[index].opcode == Opcode.INVOKE_SUPER && code[index].methodRef?.hasNoParameters("V") == true
        } ?: continue
        val receiver = code[superIndex].invokeRegisters?.firstOrNull() ?: continue

        for (tagIndex in (superIndex + 1 until code.size).filter { code[it].stringValue == "r_ipl" }) {
            val log = code.getOrNull(tagIndex + 1)
            val check = code.getOrNull(tagIndex + 2)
            if (log?.opcode != Opcode.INVOKE_VIRTUAL || log.methodRef?.let { it.parameterTypes == listOf(STRING) && it.returnType == "V" } != true) continue
            if (check?.opcode != Opcode.INVOKE_VIRTUAL || check.methodRef?.hasNoParameters("Z") != true) continue
            if (check.invokeRegisters?.firstOrNull() != receiver) continue
            if (code.drop(tagIndex + 3).none { it.stringValue == resumeStrings[2] }) continue

            return ReelResume(this, superIndex, receiver, checkNotNull(check.methodRef))
        }
    }
    return null
}

// This stock method returns the selected item's identifier, not its video ID.
// Match it only to recover the controller, its selected-item accessor and the item type.
private fun Method.matchActiveReelIdentifier(fragmentType: String): ActiveReelIdentifier? {
    if (returnType != OPTIONAL || parameterTypes.isNotEmpty()) return null
    val code = instructions

    val controllerRead = code.firstOrNull() ?: return null
    val controller = controllerRead.fieldRef ?: return null
    if (controllerRead.opcode != Opcode.IGET_OBJECT || controller.definingClass != fragmentType) return null

    for (getIndex in code.indices.filter { code[it].isCallTo(OPTIONAL_GET) }) {
        val cast = code.getOrNull(getIndex + 2)
        val identifier = code.getOrNull(getIndex + 3)
        val matches = code.getOrNull(getIndex + 1)?.opcode == Opcode.MOVE_RESULT_OBJECT &&
            cast?.opcode == Opcode.CHECK_CAST &&
            identifier?.opcode == Opcode.INVOKE_VIRTUAL && identifier.methodRef?.hasNoParameters(STRING) == true &&
            code.getOrNull(getIndex + 4)?.opcode == Opcode.MOVE_RESULT_OBJECT &&
            code.getOrNull(getIndex + 5)?.isCallTo(OPTIONAL_OF) == true
        if (!matches) continue

        val selectorIndex = (getIndex - 1 downTo 0).firstOrNull {
            code[it].opcode == Opcode.INVOKE_VIRTUAL && code[it].methodRef?.hasNoParameters(OPTIONAL) == true
        } ?: continue
        val selector = checkNotNull(code[selectorIndex].methodRef)
        if (controller.fieldType != selector.definingClass ||
            controllerRead.regA != code[selectorIndex].invokeRegisters?.firstOrNull()
        ) continue

        return ActiveReelIdentifier(selector, controller, checkNotNull(cast.typeRef))
    }
    return null
}

private fun sameField(first: FieldRef, second: FieldRef) =
    first.definingClass == second.definingClass && first.name == second.name && first.fieldType == second.fieldType

/**
 * The name of the string field of the reel endpoint that holds the video ID.
 * R8 builds the generated Object[] via const-string, const-index, aput-object.
 */
private fun Method.reelVideoIdFieldName(): String? {
    val code = instructions
    val metadataIndex = code.indexOfFirst { it.methodRef?.name == "newMessageInfo" }
    val metadataCall = code.getOrNull(metadataIndex) ?: return null
    val arguments = metadataCall.invokeRegisters ?: return null
    if (arguments.size != 3) return null

    val metadataLoad = code.getOrNull(metadataIndex - 1) ?: return null
    if (metadataLoad.regA != arguments[1]) return null
    val slot = reelVideoIdSlot(metadataLoad.stringValue ?: return null) ?: return null

    return code.subList(0, metadataIndex).windowed(3).mapNotNull { (name, index, store) ->
        if (store.opcode != Opcode.APUT_OBJECT) return@mapNotNull null
        if (store.regB != arguments[2] || store.regA != name.regA || store.regC != index.regA ||
            index.literal != slot.toLong()
        ) return@mapNotNull null

        name.stringValue
    }.singleOrNull()
}

/** Protobuf lite's generated metadata lists oneof/has-bit slots before its sorted field records. */
internal fun reelVideoIdSlot(metadata: String): Int? {
    val prefix = IntArray(12)
    var offset = 0
    for (index in prefix.indices) {
        var shift = 0
        while (true) {
            val unit = metadata.getOrNull(offset++)?.code ?: return null
            if (unit < 0xd800) {
                prefix[index] = prefix[index] or (unit shl shift)
                break
            }
            prefix[index] = prefix[index] or ((unit and 0x1fff) shl shift)
            shift += 13
            if (shift >= 32) return null
        }
    }

    // The first field must be wire field 1, a non-oneof string. Field 53 is the reel identifier.
    if (prefix[1] <= 0 || prefix[4] != 1 || prefix[10] != 1 || (prefix[11] and 0xff) != 8) return null
    return prefix[2] * 2 + prefix[3]
}

/**
 * If the Shorts reel that is open can be read from the app, so a download acts on the Short that is open.
 * It is set by the patch that hooks it, before the patches that depend on it run.
 */
internal var shortsDownloadTargetBound = false

/** Binds the Shorts watch fragment so the extension can read the video ID of the reel that the pager selected. */
internal fun PatchRuntime.hookShortsDownloadTarget(): Boolean {
    // Modern Shorts must not fall back to IDs observed in prefetched Litho or player responses.
    ShortsDownloadTarget.usesNativeSource.target.alwaysReturn(true)

    val fragmentType = methods("Shorts watch fragment static initializer") {
        name("<clinit>")
        strings("\$ReelSequenceControllerStateKey")
    }.all.firstOrNull()?.method?.owner ?: return false
    val fragment = klass(fragmentType)
    val fragmentMethods = fragment.classDef.methods

    val resume = fragmentMethods.firstNotNullOfOrNull { it.matchResume() } ?: return false
    val identifier = fragmentMethods.firstNotNullOfOrNull { it.matchActiveReelIdentifier(fragmentType) } ?: return false
    val page = bytecode.findClass(identifier.pageType) ?: return false

    val endpointInitializer = methods("Shorts reel watch endpoint static initializer") {
        name("<clinit>")
        literals(REEL_WATCH_ENDPOINT_EXTENSION)
        calls { name("newSingularGeneratedExtension") }
    }.all.firstOrNull()?.method ?: return false
    val endpointType = endpointInitializer.owner
    val initializerCode = endpointInitializer.instructions
    val literalIndex = initializerCode.indexOfFirst { it.literal == REEL_WATCH_ENDPOINT_EXTENSION }
    val extensionCall = initializerCode.withIndex().firstOrNull {
        it.index > literalIndex && it.value.methodRef?.name == "newSingularGeneratedExtension"
    } ?: return false
    val extensionStore = initializerCode.getOrNull(extensionCall.index + 2) ?: return false
    val extension = extensionStore.fieldRef ?: return false
    if (extensionStore.opcode != Opcode.SPUT_OBJECT || extension.definingClass != endpointType) return false

    val getEndpoint = page.methods.singleOrNull { method ->
        method.parameterTypes.isEmpty() && method.returnType == endpointType &&
            AccessFlags.PUBLIC.isSet(method.info.accessFlags) && !AccessFlags.STATIC.isSet(method.info.accessFlags) &&
            method.instructions.any { it.opcode == Opcode.SGET_OBJECT && it.fieldRef?.let { ref -> sameField(ref, extension) } == true }
    } ?: return false

    val endpointClass = bytecode.findClass(endpointType) ?: return false
    val videoIdName = endpointClass.methods.singleOrNull { it.name == "dynamicMethod" }?.reelVideoIdFieldName() ?: return false
    val videoIdField = endpointClass.fields.singleOrNull {
        it.name == videoIdName && it.fieldType == STRING && AccessFlags.PUBLIC.isSet(it.accessFlags) &&
            !AccessFlags.STATIC.isSet(it.accessFlags)
    } ?: return false
    val videoId = FieldRef(endpointType, videoIdField.name, STRING)

    fragment.classDef.addInterface(ShortsDownloadTarget.Source.descriptor)
    fragment.addMethod("patch_getActiveShortDownloadId", "()$STRING") {
        val resumedCheck = resume.resumedCheck
        whenTrue(thisObject.callVirtual(resumedCheck.definingClass, resumedCheck.name, resumedCheck.proto)) {
            val controller = thisObject.field(identifier.controller)
            whenNotNull(controller) {
                val selector = identifier.selector
                val selected = controller.callVirtual(selector.definingClass, selector.name, selector.proto)
                val reel = selected.callVirtual(OPTIONAL, "orElse", "(Ljava/lang/Object;)Ljava/lang/Object;", nullObject)
                whenNotNull(reel) {
                    val endpoint = reel.cast(identifier.pageType)
                        .callVirtual(page.descriptor, getEndpoint.name, getEndpoint.proto)
                    whenNotNull(endpoint) { returnValue(endpoint.field(videoId)) }
                }
            }
        }
        returnNull()
    }

    // This precedes the flag-controlled native provider and runs for either flyout renderer.
    resume.method.insertInstructions(
        resume.superIndex + 1,
        buildInstructions {
            invokeRange(Opcode.INVOKE_STATIC_RANGE, ShortsDownloadTarget.onReelResumed.ref, resume.receiver, 1)
        },
    )
    return true
}
