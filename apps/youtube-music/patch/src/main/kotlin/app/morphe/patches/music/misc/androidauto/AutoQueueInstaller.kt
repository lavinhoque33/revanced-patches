/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.misc.androidauto

import app.morphe.extension.music.patches.downloads.bindings.AndroidAutoQueue as Queue
import app.morphe.patches.music.utils.queue.classOf
import app.morphe.patches.music.utils.queue.decode
import app.morphe.patches.music.utils.queue.resolveNativeQueueOwner
import app.morphe.patches.music.utils.queue.resolveQueueOccurrenceIds
import app.morphe.patches.music.utils.queue.target
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.jumps
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.referencedRegisters
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.NewMethod

private const val PREFIX = "Lapp/morphe/extension/music/patches/downloads/AndroidAutoQueue"
private const val OWNER = "${PREFIX}\$Owner;"
private const val SESSION = "${PREFIX}\$Session;"
private const val OBSERVER = "${PREFIX}\$Observer;"
private const val JAVA_FUTURE = "Ljava/util/concurrent/Future;"
private const val SET = "Ljava/util/Set;"

/** Use the car session's own queue owner and the stock Play-next batch, including its complete reply command. */
internal fun PatchRuntime.prepareAutoQueue(): () -> Unit {
    val queue = resolveNativeQueueOwner()
    val (videoId, itemId) = resolveQueueOccurrenceIds(queue.remove.parameterTypes.single(), queue.command.type)
    val manager = klass(queue.manager.descriptor)
    val controller = method("Android Auto media session controller") {
        name("<clinit>")
        strings("com/google/android/apps/youtube/music/mediabrowser/MusicMediaSessionPlayerController")
        custom { classDef.methods.any { candidate -> candidate.instructions.any {
            it.opcode == Opcode.CHECK_CAST && it.typeRef == manager.descriptor
        } } }
    }.owner.let(::klass)
    // Several controller actions can read the provider; every cast must agree on the same field and getter.
    val (provider, get) = controller.classDef.methods.flatMap { candidate ->
        val code = candidate.instructions
        code.indices.mapNotNull { index ->
            val instruction = code[index]
            if (instruction.opcode != Opcode.CHECK_CAST || instruction.typeRef != manager.descriptor) {
                return@mapNotNull null
            }
            val read = code.take(index).mapNotNull { it.fieldRef }
                .lastOrNull { it.definingClass == controller.descriptor } ?: return@mapNotNull null
            val getter = code.take(index).mapNotNull { it.methodRef }
                .lastOrNull { it.definingClass == read.fieldType && it.parameterTypes.isEmpty() }
                ?: return@mapNotNull null
            read to getter
        }
    }.distinct().single()
    val play = method("Car start command entry") {
        inClass(controller)
        returns("V")
        paramCount(3)
        param(1, queue.command.type)
        param(2, BUNDLE)
    }
    val decision = method("Car start command decision") {
        inClass(controller)
        params(queue.command.type, BUNDLE)
    }
    val model = queue.storage.currentIndex.instructions.mapNotNull { it.fieldRef }
        .first { it.definingClass == queue.storage.type }
    val reuse = decision.points {
        invokeInterface { name("isEmpty"); params(); returns("Z") }
        then(within = 3) { opcode(Opcode.IF_NEZ) }
    }.all.single { point ->
        decision.method.instructions.subList(maxOf(0, point.index - 13), point.index).any {
            it.fieldRef?.definingClass == queue.storage.type
        }
    }
    val queueRequest = method("Music queue request constructor") { name("<init>"); strings("music/get_queue") }.owner
    val prepareBatch = prepareNativeBatch(queue.menu.dispatch, queueRequest)
    val storage = klass(queue.storage.type)
    val attach = storage.classDef.methods.single { candidate ->
        candidate.returnType == "V" && candidate.callsSet("add") &&
                candidate.parameterTypes.singleOrNull()?.let { type ->
                    bytecode.findClass(type)?.methods?.any(Method::isCurrentItemCallback)
                } == true
    }
    val detach = storage.classDef.methods.singleOrNull {
        it.parameterTypes == attach.parameterTypes && it.returnType == "V" && it.callsSet("remove")
    }
    val listener = attach.parameterTypes.single()
    val inverseDetach = if (detach == null) resolveInverseDetach(attach) else null
    val changed = classOf(listener).methods.single(Method::isCurrentItemCallback)
    val callback = queue.callback
    val modes = callback.constructor.instructions
    val playNextIndex = modes.indexOfFirst { it.stringValue == "PLAY_NEXT" }
    check(playNextIndex >= 0)
    val modeType = callback.constructor.parameterTypes[1]
    val playNext = modes.take(playNextIndex).mapNotNull { it.fieldRef }.last {
        it.definingClass == modeType && it.fieldType == modeType
    }

    log.info("Android Auto anchor: queue ${controller.descriptor}, owner ${manager.descriptor}, model $model, " +
            "decision ${decision.descriptor}@${reuse.index}, request ${queue.menu.dispatch.descriptor}")
    return {
        controller.classDef.addInterface(SESSION)
        val batch = prepareBatch().target()
        val chosen = decision.reserveLocal("rvxAutoQueueDecision", OBJECT)
        decision.before { local(chosen).assign(Queue.onDecision(thisObject, param(0), param(1))) }
        reuse.after { Queue.onReuse(local(chosen)) }
        controller.addMethod("rvxAutoQueueOwner", "()$OWNER") {
            returnValue(thisObject.field(provider).call(resolve(get).target()).cast(OWNER))
        }
        play.before { Queue.onSession(thisObject, param(0), param(1), param(2)) }

        val storageField = queue.storage.field
        val current = queue.storage.currentIndex.target()
        val items = queue.storage.items.target()
        val videoIdTarget = videoId.target()
        val itemIdTarget = itemId.target()
        val success = callback.success.target()
        expose(queue.menu.responseItems)
        expose(playNext)
        manager.classDef.addInterface(OWNER)
        manager.addMethod("rvxAutoExecutor", "()$EXECUTOR") { returnValue(thisObject.field(queue.executor)) }
        manager.addMethod("rvxAutoStorage", "()$OBJECT") { returnValue(thisObject.field(storageField)) }
        val modelGetter = storage.addMethod("rvxAutoQueueModel", "()$OBJECT") { returnValue(thisObject.field(model)) }
        manager.addMethod("rvxAutoModel", "()$OBJECT") {
            returnValue(thisObject.field(storageField).call(modelGetter))
        }
        manager.addMethod("rvxAutoCurrent", "()I") { returnValue(thisObject.field(storageField).call(current)) }
        manager.addMethod("rvxAutoItems", "()$LIST") { returnValue(thisObject.field(storageField).call(items, int(0))) }
        manager.addMethod("rvxAutoVideoId", "($OBJECT)$STRING") {
            returnValue(param(0).cast(videoIdTarget.owner).call(videoIdTarget))
        }
        manager.addMethod("rvxAutoItemId", "($OBJECT)J") {
            returnValue(param(0).cast(itemIdTarget.owner).call(itemIdTarget))
        }
        manager.addMethod("rvxAutoResolve", "([B$LIST)$JAVA_FUTURE") {
            val command = decode(queue.command, param(0))
            returnValue(thisObject.field(queue.menu.dispatcher).call(batch, command,
                thisObject.field(queue.executor), param(1)))
        }
        manager.addMethod("rvxAutoResolved", "($OBJECT)$LIST") {
            returnValue(param(0).cast(queue.menu.responseType).field(queue.menu.responseItems))
        }
        manager.addMethod("rvxAutoInsert", "($OBJECT)V") {
            val completion = newInstance(callback.type, callback.constructor.proto, thisObject, staticField(playNext))
            completion.call(success, param(0).cast(success.parameterTypes.single()))
            returnVoid()
        }
        klass(OBSERVER).let { observer ->
            observer.classDef.addInterface(listener)
            observer.addMethod(changed.name, changed.proto) {
                Queue.onChanged(thisObject, param(0))
                returnVoid()
            }
        }
        manager.addMethod("rvxAutoObserve", "($OBSERVER)V") {
            thisObject.field(storageField).call(attach.target(), param(0).cast(listener))
            returnVoid()
        }
        if (detach != null) {
            manager.addMethod("rvxAutoStopObserving", "($OBSERVER)V") {
                thisObject.field(storageField).call(detach.target(), param(0).cast(listener))
                returnVoid()
            }
        } else {
            val inverse = checkNotNull(inverseDetach)
            expose(inverse.observers)
            expose(inverse.delegate)
            val delegateRemove = inverse.delegateRemove.target()
            manager.addMethod("rvxAutoStopObserving", "($OBSERVER)V") {
                val observer = param(0).cast(listener)
                val store = thisObject.field(storageField)
                store.field(inverse.observers).callInterface(SET, "remove", "($OBJECT)Z", observer)
                store.field(inverse.delegate).call(delegateRemove, observer)
                returnVoid()
            }
        }
        Queue.supported.target.alwaysReturn(true)
    }
}

/**
 * Music 9.50's queue storage has no wrapper that removes a current-item observer. The observer is then removed
 * from the [observers] set that the add wrapper fills, and from the [delegate] that it forwards the observer to,
 * through [delegateRemove].
 */
private class InverseDetach(val observers: FieldRef, val delegate: FieldRef, val delegateRemove: Method)

private fun PatchRuntime.resolveInverseDetach(attach: Method): InverseDetach {
    val fields = attach.instructions.mapNotNull { it.fieldRef }.distinct()
    val observers = fields.single { it.fieldType == SET }
    val forward = attach.instructions.mapNotNull { it.methodRef }.distinct().single {
        it.definingClass != SET && it.parameterTypes == attach.parameterTypes
    }
    val delegate = fields.single { it.fieldType == forward.definingClass }
    val delegateRemove = classOf(forward.definingClass).methods.single {
        it.name != forward.name && it.parameterTypes == attach.parameterTypes && it.returnType == "V"
    }
    return InverseDetach(observers, delegate, delegateRemove)
}

private fun Method.isCurrentItemCallback() =
    instructions.isEmpty() && returnType == "V" && parameterTypes.size == 2 && parameterTypes[0] == OBJECT

private fun Method.callsSet(operation: String) = instructions.any {
    it.methodRef?.let { call -> call.definingClass == SET && call.name == operation } == true
}

/** Copy the stateful native lookup, replacing only its single-song argument with the ordered batch. */
private fun PatchRuntime.prepareNativeBatch(lookup: Method, requestType: String): () -> Method {
    val code = lookup.instructions
    val constructor = code.indices.single { index ->
        code[index].methodRef?.let { it.definingClass == requestType && it.name == "<init>" } == true
    }
    val request = code[constructor].methodRef!!
    check(request.parameterTypes.size == 8 && request.parameterTypes[3] == LIST)
    val listRegister = code[constructor].invokeRegisters!![4]
    val move = (0 until constructor).last {
        (code[it].isObjectMove() || code[it].opcode == Opcode.MOVE_RESULT_OBJECT) && code[it].regA == listRegister
    }
    val copied = code[move].isObjectMove()
    val output = if (copied) code[move].regB!! else listRegister
    val result = if (copied) (0 until move).last {
        code[it].opcode == Opcode.MOVE_RESULT_OBJECT && code[it].regA == output
    } else move
    val singleton = code[result - 1].methodRef!!
    check(singleton.parameterTypes == listOf(OBJECT) && singleton.returnType.startsWith("L"))
    val input = code[result - 1].invokeRegisters!!.single()
    val read = (0 until result - 1).last {
        code[it].opcode == Opcode.IGET_OBJECT && code[it].regA == input && code[it].fieldRef?.fieldType == STRING
    }
    check(code.subList(read, move).mapNotNull { it.methodRef }.all { it == singleton || it.proto == "($STRING)Z" })
    fun needed(register: Int) = code.asSequence().drop(move + 1).firstOrNull { register in it.referencedRegisters }
        ?.let { !it.onlyWrites(register) } ?: false
    val start = if (input != output && needed(input)) read + 1 else read
    val removed = start..move
    check(code.indices.filterNot { it in removed }.none { index ->
        val jumps = lookup.jumps(index)
        jumps?.branch in removed || jumps?.cases.orEmpty().values.any { it in removed }
    }) { "The car batch request scalar construction has a branch entry" }

    val listParameter = lookup.registersSize
    val replacement = buildInstructions {
        if (output != listRegister && needed(output)) {
            move(output, listParameter, LIST)
            move(listRegister, output, LIST)
        } else {
            move(listRegister, listParameter, LIST)
        }
    }
    return {
        val clone = classOf(lookup.owner).addMethod(NewMethod("rvxResolveAutoQueueBatch",
            "(${lookup.parameterTypes.joinToString("")}$LIST)${lookup.returnType}",
            lookup.info.accessFlags.toInt().publicAccess().toUInt(), (lookup.registersSize + 1).toUShort(),
            (lookup.insSize + 1).toUShort(), lookup.outsSize.toUShort(), code, emptyList(), emptyList()))
        clone.removeInstructions(start, removed.count())
        clone.insertInstructions(start, replacement)
        clone
    }
}

private fun Instruction.isObjectMove() = when (opcode) {
    Opcode.MOVE_OBJECT, Opcode.MOVE_OBJECT_FROM16, Opcode.MOVE_OBJECT_16 -> true
    else -> false
}

private fun Instruction.onlyWrites(register: Int): Boolean = regA == register && regB != register &&
    (isObjectMove() || opcode in setOf(Opcode.IGET_OBJECT, Opcode.SGET_OBJECT, Opcode.MOVE_RESULT_OBJECT,
        Opcode.NEW_INSTANCE, Opcode.CONST_4, Opcode.CONST_16, Opcode.CONST))
