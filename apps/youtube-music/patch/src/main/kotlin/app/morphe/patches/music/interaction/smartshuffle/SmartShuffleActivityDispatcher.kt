/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-05.
 * Written by lavinhoque33, 2026-11-26.
 */
package app.morphe.patches.music.interaction.smartshuffle

import app.morphe.patches.music.utils.queue.NativeQueueAbi
import app.morphe.patches.music.utils.queue.OBJECT
import app.morphe.patches.music.utils.queue.classOf
import app.morphe.patches.music.utils.queue.decode
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.dex.writers
import app.reseam.patch.klass
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val ACTIVITY = "Lcom/google/android/apps/youtube/music/activities/MusicActivity;"
private const val ACTIVITY_ACCESS =
    $$"Lapp/morphe/extension/music/patches/smartshuffle/SmartShuffleNative$ActivityAccess;"
private const val ROUTE_PRELUDE = 4

private val INTERFACE_CALLS = setOf(Opcode.INVOKE_INTERFACE, Opcode.INVOKE_INTERFACE_RANGE)

/** How MusicActivity reaches its current dispatcher: a peer object, a provider on it and the provider's getter. */
internal data class SmartActivityDispatcherRoute(
    val peer: FieldRef,
    val provider: FieldRef,
    val getter: MethodRef,
    val dispatch: MethodRef,
)

private fun MethodRef.matchesDispatch(nativeDispatch: Method) =
    name == nativeDispatch.name && returnType == nativeDispatch.returnType &&
        parameterTypes == nativeDispatch.parameterTypes

/** Resolves only a provider value that stock Activity code actually uses for the single-root dispatch. */
internal fun PatchRuntime.smartShuffleActivityRoute(activity: String, nativeDispatch: Method): SmartActivityDispatcherRoute {
    check(nativeDispatch.parameterTypes.size == 1 && nativeDispatch.returnType == "V") {
        "Smart Shuffle requires a single-root native dispatcher"
    }
    val owner = classOf(activity)
    val routes = owner.methods.filter { it.instructionCount > 0 }.flatMap { method ->
        val code = method.instructions
        code.indices.flatMap { index -> activityRoutesAt(owner.instanceFieldRefs(), method, code, index, nativeDispatch) }
    }.distinctBy { listOf(it.peer, it.provider, it.getter, it.dispatch) }

    check(routes.size == 1) { "Missing or ambiguous current MusicActivity dispatcher provider route (${routes.size})" }

    return routes.single()
}

private fun DexClass.instanceFieldRefs(): List<FieldRef> = instanceFields.map { it.ref }

private fun activityRoutesAt(
    peers: List<FieldRef>,
    method: Method,
    code: List<Instruction>,
    index: Int,
    nativeDispatch: Method,
): List<SmartActivityDispatcherRoute> {
    val read = code[index]
    val provider = read.fieldRef?.takeIf { read.opcode == Opcode.IGET_OBJECT } ?: return emptyList()
    val getterCall = code.getOrNull(index + 1)?.takeIf { it.opcode in INTERFACE_CALLS } ?: return emptyList()
    val getter = getterCall.methodRef ?: return emptyList()
    if (getter.parameterTypes.isNotEmpty() || getter.returnType != OBJECT || getter.definingClass != provider.fieldType ||
        getterCall.invokeRegisters?.firstOrNull() != read.regA) return emptyList()

    val result = code.getOrNull(index + 2) ?: return emptyList()
    val cast = code.getOrNull(index + 3) ?: return emptyList()
    if (result.opcode != Opcode.MOVE_RESULT_OBJECT || cast.opcode != Opcode.CHECK_CAST || cast.regA != result.regA) {
        return emptyList()
    }

    val dispatcherType = cast.typeRef ?: return emptyList()
    val receiver = result.regA ?: return emptyList()
    val dispatchIndex = observedDispatch(method, code, index + ROUTE_PRELUDE, receiver, dispatcherType, nativeDispatch)
        ?: return emptyList()
    val dispatch = checkNotNull(code[dispatchIndex].methodRef)

    return peers.filter { it.fieldType == provider.definingClass }.map {
        SmartActivityDispatcherRoute(it, provider, getter, dispatch)
    }
}

/** The dispatch call on the cast dispatcher, provided no instruction between them writes the dispatcher register. */
private fun observedDispatch(
    method: Method,
    code: List<Instruction>,
    start: Int,
    receiver: Int,
    dispatcherType: String,
    nativeDispatch: Method,
): Int? {
    val dispatch = (start until code.size).firstOrNull { index ->
        code[index].opcode in INTERFACE_CALLS && code[index].methodRef?.let {
            it.definingClass == dispatcherType && it.matchesDispatch(nativeDispatch)
        } == true && code[index].invokeRegisters?.firstOrNull() == receiver
    } ?: return null
    val writers = method.writers(dispatch, receiver) ?: return null

    return dispatch.takeIf { !writers.fromEntry && writers.indices == listOf(start - 1) }
}

/** Resolves every reference and both added methods before the caller changes anything native. */
internal fun PatchRuntime.resolveSmartShuffleActivityDispatcher(queue: NativeQueueAbi, nativeDispatch: Method): () -> Unit {
    check(nativeDispatch.parameterTypes == listOf(queue.command.type)) {
        "MusicActivity dispatcher does not accept the Smart Shuffle root proto"
    }
    val activity = bytecode.findClass(ACTIVITY) ?: error("Missing native MusicActivity")
    val route = smartShuffleActivityRoute(ACTIVITY, nativeDispatch)
    check(activity.methods.none { it.name == "smartCurrentDispatcher" || it.name == "smartDispatch" }) {
        "MusicActivity Smart Shuffle dispatcher bridge already exists"
    }

    val peerClass = classOf(route.provider.definingClass)
    val provider = peerClass.instanceFields.single { it.name == route.provider.name && it.fieldType == route.provider.fieldType }
    check(AccessFlags.PUBLIC.isSet(peerClass.info.accessFlags) && AccessFlags.PUBLIC.isSet(provider.accessFlags)) {
        "MusicActivity dispatcher provider is not publicly readable"
    }
    for (reference in listOf(route.getter, route.dispatch)) {
        val owner = classOf(reference.definingClass)
        val declared = owner.methods.single { it.name == reference.name && it.proto == reference.proto }
        check(owner.isInterface && AccessFlags.PUBLIC.isSet(owner.info.accessFlags) &&
            AccessFlags.PUBLIC.isSet(declared.info.accessFlags) && !declared.isStatic) {
            "MusicActivity dispatcher method is not a public interface call: $reference"
        }
    }

    val target = klass(ACTIVITY)
    return {
        target.classDef.addInterface(ACTIVITY_ACCESS)
        // The peer and its provider are read afresh: a destroyed or not yet initialized Activity has no dispatcher.
        target.addMethod("smartCurrentDispatcher", "()$OBJECT", AccessFlags.PUBLIC or AccessFlags.FINAL) {
            val peer = thisObject.field(route.peer)
            whenNull(peer) { returnNull() }
            val owner = peer.field(route.provider)
            whenNull(owner) { returnNull() }
            returnValue(owner.callInterface(route.getter.definingClass, route.getter.name, route.getter.proto))
        }
        // Uses stock's single-root entry point, which keeps its native default command context.
        target.addMethod("smartDispatch", "([B)V", AccessFlags.PUBLIC or AccessFlags.FINAL) {
            val dispatcher = thisObject.callVirtual(ACTIVITY, "smartCurrentDispatcher", "()$OBJECT")
            dispatcher.cast(route.dispatch.definingClass).callInterface(route.dispatch.definingClass, route.dispatch.name,
                route.dispatch.proto, decode(queue.command, param(0)))
            returnVoid()
        }
    }
}
