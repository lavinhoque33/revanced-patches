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
private const val ROUTE_CAST = 3
private const val ROUTE_PRELUDE = 4

private val INTERFACE_CALLS = setOf(Opcode.INVOKE_INTERFACE, Opcode.INVOKE_INTERFACE_RANGE)

/** How MusicActivity reaches its current dispatcher: a peer object, a provider on it and the provider's getter. */
internal data class SmartActivityDispatcherRoute(
    val peer: FieldRef,
    val provider: FieldRef,
    val getter: MethodRef,
    val dispatch: MethodRef,
)

/** The dispatch call that the activity makes, by what identifies it across versions: name, parameters and return. */
internal class DispatchShape(val name: String, val returnType: String, val parameterTypes: List<String>)

private fun MethodRef.matchesDispatch(shape: DispatchShape) =
    name == shape.name && returnType == shape.returnType && parameterTypes == shape.parameterTypes

/** Resolves only a provider value that stock Activity code actually uses for the single-root dispatch. */
internal fun PatchRuntime.smartShuffleActivityRoute(activity: String, nativeDispatch: Method): SmartActivityDispatcherRoute {
    check(nativeDispatch.parameterTypes.size == 1 && nativeDispatch.returnType == "V") {
        "Smart Shuffle requires a single-root native dispatcher"
    }
    val owner = classOf(activity)
    val shape = DispatchShape(nativeDispatch.name, nativeDispatch.returnType, nativeDispatch.parameterTypes)
    val routes = owner.methods.filter { it.instructionCount > 0 }.flatMap { method ->
        val code = method.instructions
        code.indices.flatMap { index -> activityRoutesAt(owner.instanceFieldRefs(), method, code, index, shape) }
    }.distinctBy { listOf(it.peer, it.provider, it.getter, it.dispatch) }

    check(routes.size == 1) { "Missing or ambiguous current MusicActivity dispatcher provider route (${routes.size})" }

    return routes.single()
}

private fun DexClass.instanceFieldRefs(): List<FieldRef> = instanceFields.map { it.ref }

/** One activity code sequence that reads a provider, calls its getter, casts it and dispatches on the result. */
internal class ActivityDispatchMatch(
    val provider: FieldRef,
    val getter: MethodRef,
    val dispatch: MethodRef,
    val castIndex: Int,
    val dispatchIndex: Int,
    val receiver: Int,
)

/**
 * The dispatcher route that starts at [index] of [code]: an `iget-object` of the provider, a no-argument interface
 * call on it, the cast of the result and a later dispatch call of [shape] on the cast value. Instruction shape only;
 * that nothing writes the cast register in between is left to the caller, which has the method's flow.
 */
internal fun activityDispatchMatchAt(code: List<Instruction>, index: Int, shape: DispatchShape): ActivityDispatchMatch? {
    val read = code[index]
    val provider = read.fieldRef?.takeIf { read.opcode == Opcode.IGET_OBJECT } ?: return null
    val getterCall = code.getOrNull(index + 1)?.takeIf { it.opcode in INTERFACE_CALLS } ?: return null
    val getter = getterCall.methodRef ?: return null
    if (getter.parameterTypes.isNotEmpty() || getter.returnType != OBJECT || getter.definingClass != provider.fieldType ||
        getterCall.invokeRegisters?.firstOrNull() != read.regA) return null

    val result = code.getOrNull(index + 2) ?: return null
    val cast = code.getOrNull(index + ROUTE_CAST) ?: return null
    if (result.opcode != Opcode.MOVE_RESULT_OBJECT || cast.opcode != Opcode.CHECK_CAST || cast.regA != result.regA) {
        return null
    }

    val receiver = result.regA ?: return null
    val dispatcherType = cast.typeRef ?: return null
    val dispatchIndex = (index + ROUTE_PRELUDE until code.size).firstOrNull { at ->
        code[at].opcode in INTERFACE_CALLS && code[at].methodRef?.let {
            it.definingClass == dispatcherType && it.matchesDispatch(shape)
        } == true && code[at].invokeRegisters?.firstOrNull() == receiver
    } ?: return null

    return ActivityDispatchMatch(provider, getter, checkNotNull(code[dispatchIndex].methodRef), index + ROUTE_CAST,
        dispatchIndex, receiver)
}

private fun activityRoutesAt(
    peers: List<FieldRef>,
    method: Method,
    code: List<Instruction>,
    index: Int,
    shape: DispatchShape,
): List<SmartActivityDispatcherRoute> {
    val match = activityDispatchMatchAt(code, index, shape) ?: return emptyList()
    val writers = method.writers(match.dispatchIndex, match.receiver) ?: return emptyList()
    // Only the call result and its cast may define the dispatcher register: no later write replaced it.
    if (writers.fromEntry || writers.indices.isEmpty() ||
        !writers.indices.all { it == match.castIndex || it == match.castIndex - 1 }) return emptyList()

    return peers.filter { it.fieldType == match.provider.definingClass }.map {
        SmartActivityDispatcherRoute(it, match.provider, match.getter, match.dispatch)
    }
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
