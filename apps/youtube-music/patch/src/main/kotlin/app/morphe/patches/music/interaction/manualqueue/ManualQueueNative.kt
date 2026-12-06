/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-05.
 * Written by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.interaction.manualqueue

import app.morphe.extension.music.patches.manualqueue.bindings.ManualQueue
import app.morphe.patches.music.utils.queue.QueueStorageAbi
import app.morphe.patches.music.utils.queue.interfaceClosure
import app.morphe.patches.music.utils.queue.resolveStorage
import app.morphe.patches.music.utils.queue.target
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.NewField

internal class ManualNativeQueue(val modeType: String, val install: () -> Unit)

internal fun PatchRuntime.resolveManualQueue(enqueue: Method, resolver: Method): ManualNativeQueue {
    val command = enqueue.parameterTypes.single()
    val manager = enqueue.classDef.target()
    val storage = resolveStorage(enqueue.classDef, enqueue)
    val constructor = enqueue.instructions.mapNotNull { it.methodRef }.singleOrNull { call ->
        call.name == "<init>" && bytecode.findClass(call.definingClass)?.fields?.any { field ->
            field.fieldType == manager.classDef.descriptor
        } == true
    } ?: error("Cannot identify the native queue callback constructor")
    val mode = constructor.parameterTypes[1]
    val callback = klass(constructor.definingClass).classDef.methods.single { method ->
        method.instructions.any { it.stringValue?.startsWith("MusicQueueCallback onSuccess, numItems") == true }
    }
    val move = resolver.instructions.mapNotNull { it.methodRef }.single {
        it.definingClass == manager.classDef.descriptor && it.parameterTypes.size == 2 &&
            it.parameterTypes[1] == mode && it.returnType == "Z"
    }
    val item = move.parameterTypes.first()
    val occurrence = interfaceClosure(item).asSequence().mapNotNull { bytecode.findClass(it) }.filter { type ->
        type.methods.any { it.returnType == command && it.parameterTypes.isEmpty() }
    }.flatMap { it.methods.asSequence() }.single { it.returnType == "J" && it.parameterTypes.isEmpty() }
    val installStorage = resolveStorageBridges(storage, item, occurrence)
    val nativeEnqueue = enqueue.target()
    val create = nativeEnqueue.point { where { methodRef == constructor } }
    val subscribe = nativeEnqueue.points {
        where { methodRef?.let { it.returnType == "V" && it.parameterTypes.lastOrNull() == EXECUTOR } == true }
    }.all.single { it.index > create.index }
    val executorWord = checkNotNull(subscribe.instruction.invokeRegisters).lastIndex
    val success = callback.target()
    val commit = success.point {
        where {
            methodRef?.let {
                it.definingClass == storage.laneType && it.name == "addAll" &&
                    it.parameterTypes == listOf("I", COLLECTION) && it.returnType == "Z"
            } == true
        }
    }
    check(callback.instructions[commit.index + 1].opcode != Opcode.MOVE_RESULT)
    return ManualNativeQueue(mode) {
        manager.classDef.addInterface(ACCESS)
        manager.addMethod("rvxManualQueue", "()$QUEUE") { returnValue(thisObject.field(storage.field).cast(QUEUE)) }
        manager.addMethod("rvxManualDispatch", "($OBJECT)V") {
            thisObject.call(nativeEnqueue, param(0).cast(command))
            returnVoid()
        }
        installStorage()
        create.captureArgumentAs("callback", 0).after { ManualQueue.bindCallback(capture("callback")) }
        subscribe.captureArgumentAs("executor", executorWord, EXECUTOR).before {
            capture("executor").assign(ManualQueue.completionExecutor(capture("executor")))
        }
        // addAll's stock result is discarded. Materialize it before the typed result hook is emitted.
        val resultRegister = checkNotNull(commit.instruction.invokeRegisters)[1]
        callback.insertInstructions(commit.index + 1, buildInstructions { moveResult(resultRegister, "Z") })
        val receiver = success.reserveLocal("manualCallback", callback.classDef.descriptor)
        val insertedItems = success.reserveLocal("manualQueueInsertedItems", COLLECTION)
        success.before { local(receiver).assign(thisObject) }
        commit.captureArgumentAs("lane", 0).captureArgumentAs("index", 1, "I")
            .captureArgumentAs("items", 2, COLLECTION).before {
                local(insertedItems).assign(capture("items"))
                capture("index").assign(ManualQueue.insertionIndex(
                    local(receiver), capture("lane"), capture("index"), capture("items"),
                ))
            }
        commit.next { opcode(Opcode.MOVE_RESULT) }.captureAs("inserted", "Z").after {
            ManualQueue.committed(local(receiver), local(insertedItems), capture("inserted"))
        }
    }
}

private fun PatchRuntime.resolveStorageBridges(
    storage: QueueStorageAbi,
    item: String,
    occurrence: Method,
): () -> Unit {
    val store = klass(storage.type)
    val lane = klass(storage.laneType)
    check(lane.classDef.methods.any { it.name == "get" && it.proto == "(I)$OBJECT" })
    val shuffle = store.classDef.methods.single { method ->
        method.parameterTypes.isEmpty() && method.instructions.any {
            it.stringValue == "Trying to call getShuffleType on a non shuffleable queue."
        }
    }.target()
    val initializer = klass(shuffle.returnType).method("<clinit>").method.instructions
    val enumLabel = initializer.indexOfFirst { it.stringValue == "SHUFFLE_TYPE_UNDEFINED" }
    check(enumLabel >= 0)
    val unshuffled = checkNotNull(initializer.drop(enumLabel + 1).first { it.opcode == Opcode.SPUT_OBJECT }.fieldRef)
    val state = FieldRef(storage.type, "rvxManualQueueState", STATE)
    val model = storage.currentIndex.instructions.mapNotNull { it.fieldRef }.single { it.definingClass == storage.type }
    val resets = store.classDef.methods.filter { it.name != "<init>" }.mapNotNull { method ->
        val code = method.instructions
        if (code.none { it.opcode == Opcode.IPUT_OBJECT && it.fieldRef == model }) return@mapNotNull null
        method.target().points { opcode(Opcode.IPUT_OBJECT); where { fieldRef == model } }.all
    }.flatten()
    check(resets.isNotEmpty()) { "Native queue model replacement is unavailable" }
    val clear = store.classDef.methods.singleOrNull { method ->
        // Other queue observers can add code before the return without changing the native clear delegation.
        val code = method.instructions
        val call = code.getOrNull(1)
        method.proto == "()V" && code.firstOrNull()?.fieldRef == model &&
            call?.opcode == Opcode.INVOKE_INTERFACE && call.methodRef?.let {
                it.definingClass == model.fieldType && it.proto == "()V"
            } == true && code.last().opcode == Opcode.RETURN_VOID
    }?.target() ?: error("Native queue clear method is missing or ambiguous")
    val replace = store.classDef.methods.single { method ->
        method.instructions.any { it.stringValue?.contains("replaceQueueContents") == true }
    }.target().point {
        where { methodRef?.parameterTypes?.let { it.size == 4 && it.take(3) ==
            listOf("Ljava/util/List;", "Ljava/util/List;", "I") } == true }
    }
    val result = replace.instruction.methodRef!!.returnType
    check(result == "V" || result == "Z")
    return {
        store.classDef.addInterface(QUEUE)
        lane.classDef.addInterface(LANE)
        store.classDef.addField(NewField(state.name, STATE, (AccessFlags.PRIVATE or AccessFlags.VOLATILE).toUInt()))
        store.addMethod("rvxManualState", "()$STATE") { returnValue(thisObject.field(state)) }
        store.addMethod("rvxManualState", "($STATE)V") {
            thisObject.set(state, param(0))
            returnVoid()
        }
        store.addMethod("rvxManualLane", "()$LANE") {
            returnValue(thisObject.call(storage.lane.target(), bool(false)).cast(LANE))
        }
        store.addMethod("rvxManualCurrent", "()I") { returnValue(thisObject.call(storage.currentIndex.target())) }
        store.addMethod("applyAsLong", "($OBJECT)J") {
            whenInstanceOf(param(0), item) {
                val type = occurrence.classDef.descriptor
                returnValue(param(0).cast(type).callInterface(type, occurrence.name, occurrence.proto))
            }
            returnValue(long(Long.MIN_VALUE))
        }
        store.addMethod("rvxManualLocal", "()Z") {
            whenEqual(thisObject.call(storage.mode.target()), staticField(storage.localMode)) { returnTrue() }
            returnFalse()
        }
        store.addMethod("rvxManualUnshuffled", "()Z") {
            whenEqual(thisObject.call(shuffle), staticField(unshuffled)) { returnTrue() }
            returnFalse()
        }
        resets.forEach {
            it.captureArgumentAs("store", 0).after { ManualQueue.replaced(capture("store").cast(QUEUE)) }
        }
        clear.before { ManualQueue.replaced(thisObject.cast(QUEUE)) }
        if (result == "V") {
            replace.after { ManualQueue.replaced(thisObject.cast(QUEUE)) }
        } else {
            replace.next { opcode(Opcode.MOVE_RESULT) }.captureAs("updated", "Z").after {
                whenTrue(capture("updated")) { ManualQueue.replaced(thisObject.cast(QUEUE)) }
            }
        }
    }
}
