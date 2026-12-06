/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-05.
 * Written by lavinhoque33, 2026-11-26.
 */
package app.morphe.patches.music.interaction.smartshuffle

import app.morphe.extension.music.patches.smartshuffle.bindings.SmartShuffleKeep
import app.morphe.patches.music.utils.queue.EXECUTOR
import app.morphe.patches.music.utils.queue.OBJECT
import app.morphe.patches.music.utils.queue.classOf
import app.morphe.patches.music.utils.queue.target
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.points
import app.reseam.patch.types.Instruction

private const val KEEP_REQUEST = $$"Lapp/morphe/extension/music/patches/smartshuffle/SmartShuffleKeep$Request;"
private const val FUTURE = "Lcom/google/common/util/concurrent/ListenableFuture;"
private const val MESSAGE = "Lcom/google/protobuf/MessageLite;"
private const val BYTES = "[B"
private const val SUBMISSION_PARAMETERS = 3
private const val SUBMISSION_PATHS = 2

private val KeepRequestFingerprint = method("SmartShuffleKeepRequestFingerprint") {
    strings("browse/edit_playlist")
}

private val INVOKE_VIRTUAL_CALLS = setOf(Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE)

private fun Method.creates(type: String) = instructions.any { it.opcode == Opcode.NEW_INSTANCE && it.typeRef == type }

/** The words a method's parameters take, which the parameter registers at the end of its frame add up to. */
private fun Method.parameterWords() = parameterTypes.sumOf { if (it == "J" || it == "D") 2 else 1 }

/** One request submission to the network: where the request leaves the edit service, and which method does it. */
internal class KeepSubmission(val method: Method, val index: Int)

/** Matches the modern future and the legacy callback paths at their actual network submission. */
internal fun Method.keepRequestSubmissionIndex(requestBase: String, networkOwner: String): Int? {
    if (isStatic || parameterTypes.firstOrNull() != requestBase || (returnType != FUTURE && returnType != "V")) return null

    return keepSubmissionIndex(instructions, registersSize - parameterWords(), owner, returnType, requestBase, networkOwner)
}

/**
 * The index of the one call in [code] that hands the request to [networkOwner], or null when there is none. The call
 * must pass the request register it was given unchanged, and a completion closure over the same request must exist.
 */
internal fun keepSubmissionIndex(
    code: List<Instruction>,
    requestRegister: Int,
    owner: String,
    returnType: String,
    requestBase: String,
    networkOwner: String,
): Int? {
    val submissions = code.indices.filter { index ->
        code[index].opcode in INVOKE_VIRTUAL_CALLS && code[index].methodRef?.let {
            it.definingClass == networkOwner && it.parameterTypes.size == SUBMISSION_PARAMETERS &&
                it.parameterTypes.first() == requestBase && it.returnType == returnType
        } == true
    }
    if (submissions.isEmpty()) return null

    val submission = submissions.single()
    check(code[submission].invokeRegisters?.getOrNull(1) == requestRegister) {
        "Playlist edit submission does not preserve the original request identity"
    }
    check(code.any { instruction ->
        val constructor = instruction.methodRef
        constructor?.name == "<init>" && constructor.parameterTypes.firstOrNull() == owner &&
            constructor.parameterTypes.count { it == requestBase } == 1 &&
            instruction.invokeRegisters?.getOrNull(constructor.parameterTypes.indexOfFirst { it == requestBase } + 1) ==
            requestRegister
    }) { "Playlist edit completion does not capture the submitted request identity" }

    return submission
}

/** Resolves request serialization, submission and the matching response before any hook is installed. */
internal fun PatchRuntime.resolveSmartShuffleKeep(): () -> Unit {
    val request = KeepRequestFingerprint.method.classDef
    val requestType = request.descriptor
    val requestBase = request.superclass ?: error("Playlist edit request has no base")
    val builder = request.methods.single { method ->
        method.parameterTypes.isEmpty() && method.returnType.startsWith("L") && !method.isStatic &&
            method.instructions.any { it.methodRef?.name == "createBuilder" }
    }
    val build = classOf(builder.returnType).methods.single {
        it.name == "build" && it.parameterTypes.isEmpty() && it.returnType == MESSAGE
    }
    val serialize = classOf(MESSAGE).methods.single {
        it.name == "toByteArray" && it.parameterTypes.isEmpty() && it.returnType == BYTES
    }
    val service = bytecode.classes.filter { owner ->
        owner.methods.any { it.returnType == requestType && it.instructionCount > 0 && it.creates(requestType) }
    }.single()
    val callbacks = service.fields.mapNotNull { bytecode.findClass(it.fieldType) }.filter { callback ->
        callback.fields.any { it.fieldType == service.descriptor } && callback.methods.any {
            it.returnType == "V" && it.parameterTypes == listOf(requestBase, OBJECT)
        }
    }.distinctBy { it.descriptor }.single()
    val completed = callbacks.methods.single {
        it.returnType == "V" && it.parameterTypes == listOf(requestBase, OBJECT) && it.instructionCount > 0
    }
    check(!completed.isStatic) { "Playlist edit completion is static" }

    // The similarly shaped one-request callback reports network failures, not request submission.
    // Both success paths submit the populated request in the shared service and retain it in their completion closures.
    val shared = classOf(callbacks.superclass ?: error("Playlist edit callback has no shared service"))
    val networkOwner = shared.superclass ?: error("Playlist edit shared service has no network dispatcher")
    val submissions = shared.methods.mapNotNull { method ->
        method.keepRequestSubmissionIndex(requestBase, networkOwner)?.let { KeepSubmission(method, it) }
    }
    check(submissions.size == SUBMISSION_PATHS && submissions.map { it.method.returnType }.toSet() == setOf(FUTURE, "V")) {
        "Playlist edit future/callback submission paths are missing or ambiguous"
    }
    check(service.methods.any { method ->
        method.parameterTypes == listOf(requestType, EXECUTOR) && method.returnType == FUTURE &&
            method.instructions.any { instruction ->
                instruction.methodRef?.let { call ->
                    call.definingClass == shared.descriptor && call.parameterTypes == listOf(requestBase, EXECUTOR) &&
                        call.returnType == FUTURE
                } == true
            }
    }) { "Playlist edit service does not use the resolved future submission path" }

    return { installKeep(request, builder, build, serialize, submissions, completed) }
}

private fun PatchRuntime.installKeep(
    request: DexClass,
    builder: Method,
    build: Method,
    serialize: Method,
    submissions: List<KeepSubmission>,
    completed: Method,
) {
    val requestClass = klass(request.descriptor)
    requestClass.classDef.addInterface(KEEP_REQUEST)
    requestClass.addMethod("rvxKeepRequest", "()$BYTES", AccessFlags.PUBLIC) {
        val message = thisObject.call(builder.target())
        returnValue(message.call(build.target()).call(serialize.target()))
    }
    submissions.forEach(::installSubmissionHook)
    completed.target().before { SmartShuffleKeep.onEditCompleted(param(0), param(1)) }
}

/** Reports the request just before it leaves for the network; its register is the method's first parameter. */
private fun installSubmissionHook(submission: KeepSubmission) {
    val call = submission.method.instructions[submission.index]
    submission.method.target().points { where { methodRef == call.methodRef } }.all
        .single { it.index == submission.index }
        .captureArgumentAs("request", 1)
        .before { SmartShuffleKeep.onEditStarted(capture("request")) }
}
