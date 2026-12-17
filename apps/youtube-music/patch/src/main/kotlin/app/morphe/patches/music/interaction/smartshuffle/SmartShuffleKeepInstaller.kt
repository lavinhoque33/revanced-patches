/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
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
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.points
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction

private const val KEEP_REQUEST = $$"Lapp/morphe/extension/music/patches/smartshuffle/SmartShuffleKeep$Request;"
private const val KEEP_CREATE_REQUEST =
    $$"Lapp/morphe/extension/music/patches/smartshuffle/SmartShuffleKeep$CreateRequest;"
private const val KEEP_CREATE_RESPONSE =
    $$"Lapp/morphe/extension/music/patches/smartshuffle/SmartShuffleKeep$CreateResponse;"
private const val FUTURE = "Lcom/google/common/util/concurrent/ListenableFuture;"
private const val MESSAGE = "Lcom/google/protobuf/MessageLite;"
private const val BYTES = "[B"
private const val SUBMISSION_PARAMETERS = 3
private const val SUBMISSION_PATHS = 2

private val KeepRequestFingerprint = method("SmartShuffleKeepRequestFingerprint") {
    strings("browse/edit_playlist")
}

private val KeepCreateRequestFingerprint = method("SmartShuffleKeepCreateRequestFingerprint") {
    strings("playlist/create")
}

private val INVOKE_VIRTUAL_CALLS = setOf(Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE)
private val CALLBACK_INVOCATIONS = setOf(Opcode.INVOKE_INTERFACE, Opcode.INVOKE_INTERFACE_RANGE)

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
    val builder = requestBuilder(request)
    val build = builderBuild(builder)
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

    val create = resolveKeepCreate()

    return {
        installKeep(request, builder, build, serialize, submissions, completed)
        installKeepCreate(create, serialize)
    }
}

private fun PatchRuntime.installKeep(
    request: DexClass,
    builder: Method,
    build: Method,
    serialize: Method,
    submissions: List<KeepSubmission>,
    completed: Method,
) {
    exposeBytes(request, builder, build, serialize, KEEP_REQUEST, "rvxKeepRequest")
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

/** The request's builder accessor: the one instance method without parameters that starts a protobuf builder. */
private fun requestBuilder(request: DexClass) = request.methods.single { method ->
    method.parameterTypes.isEmpty() && method.returnType.startsWith("L") && !method.isStatic &&
        method.instructions.any { it.methodRef?.name == "createBuilder" }
}

private fun PatchRuntime.builderBuild(builder: Method) = classOf(builder.returnType).methods.single {
    it.name == "build" && it.parameterTypes.isEmpty() && it.returnType == MESSAGE
}

/** Gives a native request class an accessor for the bytes its builder would send, so hooks never mirror state. */
private fun PatchRuntime.exposeBytes(
    request: DexClass,
    builder: Method,
    build: Method,
    serialize: Method,
    accessorInterface: String,
    accessor: String,
) {
    val requestClass = klass(request.descriptor)
    requestClass.classDef.addInterface(accessorInterface)
    requestClass.addMethod(accessor, "()$BYTES", AccessFlags.PUBLIC) {
        val message = thisObject.call(builder.target())
        returnValue(message.call(build.target()).call(serialize.target()))
    }
}

/** One delivery of a parsed response to the callback, and the field of that delivery which holds its request. */
private class KeepCreateDelivery(val owner: DexClass, val method: Method, val request: FieldRef)

/**
 * The create-playlist request, the one method that submits it, the one message class its dispatcher parses, and every
 * delivery of the parsed response to the callback.
 */
private class KeepCreate(
    val request: DexClass,
    val builder: Method,
    val build: Method,
    val submit: Method,
    val response: DexClass,
    val deliveries: List<KeepCreateDelivery>,
)

/** Whether [code] hands a value to the callback's success method, which takes the parsed response as an Object. */
internal fun forwardsToCallback(code: List<Instruction>, callback: String) = code.any { instruction ->
    instruction.opcode in CALLBACK_INVOCATIONS && instruction.methodRef?.let { call ->
        call.definingClass == callback && call.returnType == "V" && call.parameterTypes == listOf(OBJECT)
    } == true
}

private fun Method.deliversTo(callback: String) =
    !isStatic && returnType == "V" && parameterTypes == listOf(MESSAGE) && instructionCount > 0 &&
        forwardsToCallback(instructions, callback)

/** The classes that hold the request being answered and its callback, and pass a parsed response to that callback. */
private fun PatchRuntime.keepCreateDeliveries(requestBase: String, callback: String): List<KeepCreateDelivery> =
    bytecode.classes.mapNotNull { owner ->
        val request = owner.instanceFields.singleOrNull { it.fieldType == requestBase } ?: return@mapNotNull null
        if (owner.instanceFields.none { it.fieldType == callback }) return@mapNotNull null
        val method = owner.methods.singleOrNull { it.deliversTo(callback) } ?: return@mapNotNull null

        KeepCreateDelivery(owner, method, request.ref)
    }.toList()

/** The field of the dispatcher [service] submits through: the one instance field [submit] reads from its own class. */
private fun dispatcherField(submit: Method, service: String): FieldRef = submit.instructions.mapNotNull { instruction ->
    instruction.fieldRef?.takeIf { instruction.opcode == Opcode.IGET_OBJECT && it.definingClass == service }
}.distinct().single()

/**
 * The message class that a constructor's code builds [field]'s dispatcher around: the type of the default instance,
 * the class's own static field, loaded last before the dispatcher is stored.
 */
internal fun defaultInstanceStoredInto(code: List<Instruction>, field: FieldRef): String? {
    var defaultInstance: String? = null
    for (instruction in code) {
        val ref = instruction.fieldRef ?: continue
        if (instruction.opcode == Opcode.SGET_OBJECT && ref.definingClass == ref.fieldType) {
            defaultInstance = ref.fieldType
        } else if (instruction.opcode == Opcode.IPUT_OBJECT && ref == field) {
            return defaultInstance
        }
    }
    return null
}

/**
 * Resolves the create-playlist submission and the parsed-response deliveries that answer it, by structure only. The
 * playlist service submits the request to a callback interface; the deliveries are the classes that hold both.
 */
private fun PatchRuntime.resolveKeepCreate(): KeepCreate {
    val request = KeepCreateRequestFingerprint.method.classDef
    val requestType = request.descriptor
    val requestBase = request.superclass ?: error("Playlist create request has no base")
    val builder = requestBuilder(request)
    val build = builderBuild(builder)
    val service = bytecode.classes.filter { owner ->
        owner.methods.any { it.returnType == requestType && it.instructionCount > 0 && it.creates(requestType) }
    }.single()
    val submit = service.methods.single { method ->
        !method.isStatic && method.returnType == "V" && method.instructionCount > 0 &&
            method.parameterTypes.size == 2 && method.parameterTypes[0] == requestType
    }
    val callback = submit.parameterTypes[1]
    check(classOf(callback).isInterface) { "Playlist create callback is not an interface" }
    // 9.50 passes one more (null) argument after the request and the callback.
    check(submit.instructions.any { instruction ->
        instruction.methodRef?.let { call ->
            call.returnType == "V" && call.parameterTypes.size in 2..3 &&
                call.parameterTypes.take(2) == listOf(requestBase, callback)
        } == true
    }) { "Playlist create submission does not hand its request and callback to a network dispatcher" }

    val dispatcher = dispatcherField(submit, service.descriptor)
    val responseType = service.methods.filter { it.name == "<init>" }.firstNotNullOfOrNull { constructor ->
        defaultInstanceStoredInto(constructor.instructions, dispatcher)
    } ?: error("Playlist create dispatcher is not built around a response default instance")
    check(responseType != requestType) { "Playlist create response is its own request" }

    // Siblings of one call base class: which of them answers a request is decided by native feature flags.
    val deliveries = keepCreateDeliveries(requestBase, callback)
    check(deliveries.isNotEmpty() && deliveries.map { it.owner.superclass }.toSet().size == 1) {
        "Playlist create response delivery is missing or spread over unrelated classes"
    }

    return KeepCreate(request, builder, build, submit, classOf(responseType), deliveries)
}

/** Reports the create request before it leaves, and the exact request again with the response that answers it. */
private fun PatchRuntime.installKeepCreate(create: KeepCreate, serialize: Method) {
    klass(create.response.descriptor).classDef.addInterface(KEEP_CREATE_RESPONSE)
    exposeBytes(create.request, create.builder, create.build, serialize, KEEP_CREATE_REQUEST, "rvxKeepCreateRequest")
    create.submit.target().before { SmartShuffleKeep.onCreateStarted(param(0)) }
    create.deliveries.forEach { delivery ->
        delivery.method.target().before {
            SmartShuffleKeep.onCreateCompleted(thisObject.field(delivery.request), param(0))
        }
    }
}
