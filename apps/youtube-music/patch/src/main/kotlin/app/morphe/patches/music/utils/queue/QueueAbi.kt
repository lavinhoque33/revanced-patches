/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3014
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.utils.queue

import app.reseam.patch.CodeScope
import app.reseam.patch.PatchRuntime
import app.reseam.patch.ValueRef
import app.reseam.patch.after
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.method
import app.reseam.patch.methodTarget
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef

internal const val LIST = "Ljava/util/List;"
internal const val OBJECT = "Ljava/lang/Object;"
private const val REGISTRY = "Lcom/google/protobuf/ExtensionRegistryLite;"

internal fun Method.target() = methodTarget(descriptor) { this@target }
internal fun DexClass.target() = classTarget(descriptor) { this@target }
internal fun String.isReferenceType() = startsWith("L") || startsWith("[")

internal val QueueEnqueueFingerprint = method("QueueEnqueueFingerprint") {
    returns("V")
    paramCount(1)
    strings(
        "com/google/android/apps/youtube/music/player/queue/MusicPlaybackQueueOperationsManager",
        "enqueue",
        "enqueue item, QueueTarget: %s, position: %s",
    )
    custom { parameterTypes.single().startsWith("L") }
}

internal data class ProtoAbi(val type: String, val defaultInstance: FieldRef, val parser: Method)

internal data class QueueStorageAbi(
    val field: FieldRef,
    val type: String,
    val items: Method,
    val lane: Method,
    val currentIndex: Method,
    val mode: Method,
    val localMode: FieldRef,
    val laneType: String,
    val laneMove: Method,
    val listenerType: String,
    val attachListener: Method,
    val detachListener: Method,
)

internal fun PatchRuntime.interfaceClosure(type: String): Set<String> = buildSet {
    fun visit(type: String) {
        if (!add(type) || type == OBJECT) return
        val definition = bytecode.findClass(type) ?: return
        definition.interfaces.forEach(::visit)
        definition.superclass?.let(::visit)
    }
    visit(type)
}

internal fun PatchRuntime.resolveProto(type: String?, concept: String): ProtoAbi {
    require(type != null && type.startsWith("L")) { "Missing $concept proto type" }
    val message = checkNotNull(bytecode.findClass(type)) { "Missing $concept proto class" }
    val defaultInstance = message.staticFields.single {
        it.fieldType == type && AccessFlags.PUBLIC.isSet(it.accessFlags)
    }.ref
    val parser = interfaceClosure(type).mapNotNull(bytecode::findClass).flatMap { it.methods }.single {
        it.isStatic && it.name == "parseFrom" && it.returnType == it.owner &&
            it.parameterTypes == listOf(it.owner, "[B", REGISTRY)
    }
    return ProtoAbi(type, defaultInstance, parser)
}

internal fun CodeScope.decode(command: ProtoAbi, bytes: ValueRef): ValueRef {
    val registry = callStatic(REGISTRY, "getGeneratedRegistry", "()$REGISTRY")
    return call(command.parser.target(), staticField(command.defaultInstance).cast(command.parser.owner),
        bytes, registry).cast(command.type)
}

internal fun PatchRuntime.resolveStorage(manager: DexClass, enqueue: Method): QueueStorageAbi {
    val (field, store, lane) = manager.fields.mapNotNull { field ->
        val store = bytecode.findClass(field.fieldType) ?: return@mapNotNull null
        if (store.methods.none { it.parameterTypes == listOf("I") && it.returnType == LIST }) return@mapNotNull null
        val lane = store.methods.singleOrNull { getter ->
            if (getter.parameterTypes != listOf("I") || !getter.returnType.startsWith("L")) return@singleOrNull false
            val methods = bytecode.findClass(getter.returnType)?.methods ?: return@singleOrNull false
            methods.any { it.parameterTypes == listOf("I", "I") && it.returnType == "V" } &&
                methods.any { it.parameterTypes == listOf("I", "I") && it.returnType == LIST }
        } ?: return@mapNotNull null
        Triple(field.ref, store, lane)
    }.single()

    val items = store.methods.single { it.parameterTypes == listOf("I") && it.returnType == LIST }
    val laneClass = checkNotNull(bytecode.findClass(lane.returnType))
    val laneMove = laneClass.methods.single { it.parameterTypes == listOf("I", "I") && it.returnType == "V" }
    val fieldTypes = store.fields.map { it.fieldType }.toSet()
    fun Method.forwardedState(): Boolean = parameterTypes.isEmpty() && instructions.any {
        val call = it.methodRef
        it.opcode in setOf(Opcode.INVOKE_INTERFACE, Opcode.INVOKE_INTERFACE_RANGE) &&
            call != null && call.definingClass in fieldTypes && call.returnType == returnType &&
            call.parameterTypes.isEmpty()
    }
    val current = store.methods.single { it.returnType == "I" && it.forwardedState() }
    val mode = store.methods.single { candidate ->
        candidate.returnType.startsWith("L") && candidate.forwardedState() &&
            bytecode.findClass(candidate.returnType)?.let { AccessFlags.ENUM.isSet(it.info.accessFlags) } == true
    }
    val enumType = mode.returnType
    val init = checkNotNull(bytecode.findClass(enumType)).methods.single { it.name == "<clinit>" }.instructions
    val localName = init.indexOfFirst { it.stringValue == "LOCAL" }
    check(localName >= 0)
    val localMode = init.drop(localName + 1).firstNotNullOf { insn ->
        insn.fieldRef?.takeIf { insn.opcode == Opcode.SPUT_OBJECT && it.definingClass == enumType }
    }
    val listeners = manager.fields.flatMap { bytecode.findClass(it.fieldType)?.interfaces.orEmpty() }.toSet()
    val ops = laneClass.methods.filter { it.returnType == "V" && it.parameterTypes.singleOrNull() in listeners }
    val listenerType = ops.map { it.parameterTypes.single() }.distinct().single()
    val implementations = bytecode.classesImplementing(laneClass.descriptor)
    fun listenerOperation(operation: String) = ops.single { declaration ->
        implementations.any { owner ->
            owner.methods.any { method -> method.name == declaration.name && method.proto == declaration.proto &&
                method.instructions.any { insn ->
                    insn.methodRef == MethodRef("Ljava/util/Set;", operation, "(Ljava/lang/Object;)Z")
                }
            }
        }
    }
    check(enqueue.classDef.methods.any { method -> method.instructions.any { it.fieldRef == field } })
    return QueueStorageAbi(field, store.descriptor, items, lane, current, mode, localMode,
        laneClass.descriptor, laneMove, listenerType, listenerOperation("add"), listenerOperation("remove"))
}

internal fun installQueueConstructorCapture(constructor: Method, capture: CodeScope.() -> Unit) {
    constructor.target().after { capture() }
}
