/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.utils.queue

import app.morphe.extension.music.patches.utils.queue.bindings.IsolatedMenuLookup
import app.reseam.patch.PatchRuntime
import app.reseam.patch.RunList
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.skipWhen
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef

private const val QUEUE_REQUEST_URL = "music/get_queue"
private const val QUEUE_REQUEST_PARAMETERS = 8
private const val CONTEXT_FIRST_OPTIONAL = 5
private const val RAW_TRANSPORT_PARAMETERS = 3
private val isolatedLookups = RunList<MethodRef>()

/** The native lookup's calls that the isolation changes, found from the lookup's own shape. */
internal class IsolatedMenuLookupShape(
    val lookup: Method,
    val request: MethodRef,
    val contextArgument: Int,
    val requestIndex: Int,
    val send: Method,
    val raw: RawTransport,
    val registration: MethodRef,
    val registrationIndex: Int,
)

/** The transport call that skips the stock wrapper, which writes the shared queue context. */
internal class RawTransport(val lower: Method, val receiver: FieldRef?)

/**
 * Resolves the native menu lookup of [queue] once, without changing anything. The lookup builds a request
 * with the live queue context, sends it, registers a reply observer on the future and maps the reply.
 */
internal fun PatchRuntime.resolveIsolatedMenuLookupShape(queue: NativeQueueAbi): IsolatedMenuLookupShape =
    resolveIsolatedMenuLookupShape(queue.menu.dispatch)

private fun PatchRuntime.resolveIsolatedMenuLookupShape(lookup: Method): IsolatedMenuLookupShape {
    val code = lookup.instructions
    val requestIndex = code.indices.single { index ->
        val instruction = code[index]
        instruction.methodRef?.let { call ->
            call.isMenuRequestConstructor() || call.parameterTypes == listOf(STRING, LIST, STRING, "I", OPTIONAL) &&
                (instruction.opcode == Opcode.INVOKE_VIRTUAL || instruction.opcode == Opcode.INVOKE_VIRTUAL_RANGE)
        } == true
    }
    val request = checkNotNull(code[requestIndex].methodRef)
    val context = if (request.name == "<init>") CONTEXT_FIRST_OPTIONAL + 1 else 5
    val sendIndex = (requestIndex + 1 until code.size).first { index ->
        code[index].methodRef?.let { call ->
            call.parameterTypes.size == 2 && call.parameterTypes[1] == EXECUTOR && call.returnType == lookup.returnType
        } == true
    }
    val send = checkNotNull(code[sendIndex].methodRef)
    check(code[sendIndex + 1].opcode == Opcode.MOVE_RESULT_OBJECT) { "The menu request send has no future result" }
    val future = code[sendIndex + 1].regA
    val sendOwner = classOf(send.definingClass)
    val sendMethod = sendOwner.methods.singleOrNull { it.name == send.name && it.proto == send.proto }
        ?: error("The menu request send is not declared by ${send.definingClass}")
    val registrationIndex = (sendIndex + 2 until code.size).single { index ->
        code[index].methodRef?.let { call ->
            call.returnType == "V" && call.parameterTypes.size == 3 &&
                call.parameterTypes[0] == lookup.returnType && call.parameterTypes[2] == EXECUTOR &&
                code[index].invokeRegisters?.firstOrNull() == future
        } == true
    }
    val registration = checkNotNull(code[registrationIndex].methodRef)
    val mapper = code.drop(registrationIndex + 1).mapNotNull { it.methodRef }.single {
        it.parameterTypes.size == 3 && it.parameterTypes[0] == lookup.returnType &&
            it.parameterTypes[2] == EXECUTOR && it.returnType == lookup.returnType
    }
    check(mapper.definingClass == registration.definingClass) { "The menu item mapping is not independent of its observer" }

    return IsolatedMenuLookupShape(lookup, request, context, requestIndex, sendMethod, resolveRawTransport(send), registration,
        registrationIndex)
}

private fun MethodRef.isMenuRequestConstructor() = name == "<init>" && parameterTypes.size == QUEUE_REQUEST_PARAMETERS &&
    parameterTypes.drop(CONTEXT_FIRST_OPTIONAL).all { it == OPTIONAL }

/**
 * The raw transport is the superclass method taking the request and the executor like the send and one more
 * object, which the send fills with the stock call state. Some versions delegate the send to another object.
 */
private fun PatchRuntime.resolveRawTransport(send: MethodRef): RawTransport {
    val direct = rawTransportCandidates(send)
    if (direct.isNotEmpty()) return RawTransport(direct.single().publicOrFail(), null)

    val delegate = classOf(send.definingClass).methods.single {
        it.name == send.name && it.parameterTypes == send.parameterTypes && it.returnType == send.returnType
    }
    val code = delegate.instructions
    check(code.map { it.opcode } == listOf(Opcode.IGET_OBJECT, Opcode.INVOKE_VIRTUAL, Opcode.MOVE_RESULT_OBJECT,
        Opcode.RETURN_OBJECT)) { "The menu send is not a direct transport delegate" }
    val receiver = checkNotNull(code[0].fieldRef)
    val nested = checkNotNull(code[1].methodRef)
    val p0 = delegate.registersSize - delegate.insSize
    check(receiver.definingClass == send.definingClass && code[0].regB == p0 &&
        code[1].invokeRegisters == listOf(code[0].regA, p0 + 1, p0 + 2) && nested.returnType == send.returnType) {
        "The menu transport delegate does not retain its request and executor"
    }
    val lower = rawTransportCandidates(nested).singleOrNull() ?: error("The delegated raw menu transport is missing")

    return RawTransport(lower.publicOrFail(), receiver)
}

private fun Method.publicOrFail(): Method {
    check(AccessFlags.PUBLIC.isSet(info.accessFlags)) { "The raw menu transport is not accessible" }
    return this
}

private fun PatchRuntime.rawTransportCandidates(send: MethodRef): List<Method> {
    val candidates = mutableListOf<Method>()
    var parent = bytecode.findClass(send.definingClass)?.superclass
    while (parent != null) {
        val owner = bytecode.findClass(parent) ?: break
        candidates += owner.methods.filter { method ->
            method.parameterTypes.size == RAW_TRANSPORT_PARAMETERS && method.parameterTypes.take(2) == send.parameterTypes &&
                method.parameterTypes[2].startsWith("L") && method.returnType == send.returnType && !method.isStatic &&
                method.readsFieldOfThis()
        }
        parent = owner.superclass
    }
    return candidates
}

private fun Method.readsFieldOfThis(): Boolean {
    val p0 = registersSize - insSize
    return instructions.any { it.opcode == Opcode.IGET_OBJECT && it.regB == p0 }
}

/**
 * Makes the native menu [lookup] isolated while [IsolatedMenuLookup.isolating] is true on the calling
 * thread, and unchanged otherwise: it sends an empty queue context, does not register the reply observer and sends
 * through the raw transport. The lookup is changed in place, so no copy of it has to take extra parameters.
 */
internal fun PatchRuntime.resolveIsolatedMenuLookup(queue: NativeQueueAbi): () -> Unit =
    resolveIsolatedMenuLookup(queue.menu.dispatch)

internal fun PatchRuntime.resolveIsolatedMenuLookup(lookup: Method): () -> Unit {
    val identity = lookup.ref()
    if (identity in isolatedLookups.values) return {}
    val shape = resolveIsolatedMenuLookupShape(lookup)
    val requestType = if (shape.request.name == "<init>") shape.request.definingClass else shape.request.returnType
    check(classOf(requestType).methods.any { method ->
        method.name == "<init>" && method.instructions.any { it.stringValue == QUEUE_REQUEST_URL }
    }) { "The menu request is not the queue request" }
    val target = shape.lookup.target()
    val send = shape.send.target()
    val raw = shape.raw
    val construction = target.points { where { methodRef == shape.request } }.all.single { it.index == shape.requestIndex }
    val registration = target.points { where { methodRef == shape.registration } }.all
        .single { it.index == shape.registrationIndex }

    return install@{
        if (identity in isolatedLookups.values) return@install
        isolatedLookups.add(identity)
        construction.captureArgumentAs("context", shape.contextArgument, OPTIONAL).before {
            whenTrue(IsolatedMenuLookup.omitContext()) {
                capture("context").assign(callStatic(OPTIONAL, "empty", "()$OPTIONAL"))
            }
        }
        registration.skipWhen { IsolatedMenuLookup.isolating() }
        send.before {
            whenTrue(IsolatedMenuLookup.isolating()) {
                val transport = raw.receiver?.let { thisObject.field(it) } ?: thisObject
                returnValue(transport.cast(raw.lower.owner)
                    .callVirtual(raw.lower.owner, raw.lower.name, raw.lower.proto, param(0), param(1), nullObject))
            }
        }
    }
}
