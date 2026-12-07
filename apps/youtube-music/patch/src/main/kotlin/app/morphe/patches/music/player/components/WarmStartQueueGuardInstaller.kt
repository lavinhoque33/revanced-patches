/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.player.components

import app.morphe.extension.music.patches.player.bindings.WarmStartQueueGuard
import app.morphe.patches.music.utils.queue.target
import app.reseam.patch.CodeScope
import app.reseam.patch.PatchRuntime
import app.reseam.patch.ValueRef
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.point
import app.reseam.patch.reserveLocal

private const val SKIPPED = "shouldRestoreQueue() is false after warm-start resume queue was fetched."
private const val EMPTY = "Server queue has a non-null response but is empty."
private const val FINISHED = "onWarmStartResumeQueueFinished"
private val successCallbacks = methods("warm start queue response") {
    returns("V")
    params("Ljava/lang/Object;")
    strings(SKIPPED)
}
private val emptyChecks = methods("stock empty warm queue check") { strings(EMPTY) }
private val homepageRestore = methods("warm start queue from other device") {
    strings("warmStartResumeQueueFromOtherDevice")
}

/** Leave a usable, paused local queue when the server restore fails or returns an empty queue. */
internal fun PatchRuntime.installWarmStartQueueGuard() {
    val success = successCallbacks.all.singleOrNull()
    if (success == null) {
        log.warn("Warm-start queue recovery: native server queue callback not available. Skipping.")
        return
    }
    val callback = success.method.classDef
    val finish = callback.methods.single { method ->
        method.returnType == "V" && method.parameterTypes.size == 2 && method.parameterTypes[1] == "Z" &&
            method.instructions.any { it.stringValue == FINISHED }
    }.target()
    val responseType = finish.parameterTypes.first()
    val gate = success.point { string(SKIPPED) }.previous { opcode(Opcode.IF_NEZ) }.captureAs("restore", "Z")
    val code = success.method.instructions
    val register = gate.instruction.regA
    val gateResult = (gate.index - 1 downTo 1).first { code[it].opcode == Opcode.MOVE_RESULT && code[it].regA == register }
    val controllerType = checkNotNull(code[gateResult - 1].methodRef).definingClass
    val controllerField = finish.method.instructions.firstNotNullOf { insn ->
        insn.fieldRef?.takeIf { insn.opcode == Opcode.IGET_OBJECT && it.definingClass == callback.descriptor }
    }
    val entry = homepageRestore.single().method.instructions
    val (restore, startPaused) = entry.withIndex().mapNotNull { (index, insn) ->
        val call = insn.methodRef ?: return@mapNotNull null
        if (insn.opcode != Opcode.INVOKE_VIRTUAL || call.definingClass != controllerType ||
            call.returnType != "Z" || call.parameterTypes.size != 2 || call.parameterTypes[1] != "Z") {
            return@mapNotNull null
        }
        val modeRegister = checkNotNull(insn.invokeRegisters)[1]
        val mode = entry.take(index).lastOrNull { it.opcode == Opcode.SGET_OBJECT && it.regA == modeRegister }
            ?.fieldRef?.takeIf { it.fieldType == call.parameterTypes[0] } ?: return@mapNotNull null
        call to mode
    }.last()
    val checkEmpty = resolveEmptyQueueCheck(callback.descriptor, responseType)

    // Stock's finish helper clears its outstanding request before we start the paused local restore.
    val savedThis = finish.reserveLocal("queueRestoreReceiver", callback.descriptor)
    val savedResponse = finish.reserveLocal("queueRestoreResponse", responseType)
    val savedAbandoned = finish.reserveLocal("queueRestoreAbandoned", "Z")
    finish.before {
        local(savedThis).assign(thisObject)
        local(savedResponse).assign(param(0))
        local(savedAbandoned).assign(param(1))
    }
    finish.after {
        whenNull(local(savedResponse)) {
            whenFalse(local(savedAbandoned)) {
                local(savedThis).field(controllerField).cast(controllerType)
                    .callVirtual(controllerType, restore.name, restore.proto, staticField(startPaused), bool(true))
            }
        }
    }
    val receiver = success.reserveLocal("warmStartCallback", callback.descriptor)
    val response = success.reserveLocal("warmStartResponse", "Ljava/lang/Object;")
    success.before {
        local(receiver).assign(thisObject)
        local(response).assign(param(0))
    }
    gate.before {
        whenTrue(capture("restore")) {
            // R8 can share this callback with other response types. Only the stock restore arm owns this cast.
            whenTrue(WarmStartQueueGuard.shouldSkipRestore(checkEmpty(local(response).cast(responseType)))) {
                local(receiver).call(finish, nullObject, bool(false))
                returnVoid()
            }
        }
    }
}

private fun PatchRuntime.resolveEmptyQueueCheck(
    callbackType: String,
    responseType: String,
): CodeScope.(ValueRef) -> ValueRef {
    val sites = emptyChecks.all.map { target ->
        val code = target.method.instructions
        code.take(code.indexOfFirst { it.stringValue == EMPTY })
    }
    val matching = sites.mapNotNull { code ->
        code.lastOrNull { insn -> insn.opcode == Opcode.INVOKE_STATIC && insn.methodRef?.let {
            it.returnType == "Z" && it.parameterTypes == listOf(responseType)
        } == true }?.methodRef
    }.distinct()
    if (matching.size == 1) {
        val ref = matching.single()
        val target = klass(ref.definingClass).classDef.methods.single {
            it.name == ref.name && it.info.proto == ref.proto
        }
        target.setAccessFlags((target.info.accessFlags.toInt() and AccessFlags.PRIVATE.inv()) or AccessFlags.PUBLIC)
        return { response -> callStatic(ref.definingClass, ref.name, ref.proto, response) }
    }
    check(matching.isEmpty()) { "Ambiguous server-queue empty check" }
    val code = sites.first()
    val listTest = code.indexOfLast { it.methodRef?.let { ref ->
        ref.definingClass == "Ljava/util/List;" && ref.name == "isEmpty"
    } == true }
    val entries = checkNotNull(code[listTest - 1].fieldRef)
    val factoryIndex = (listTest - 2 downTo 0).first { code[it].opcode == Opcode.INVOKE_STATIC &&
        code[it].methodRef?.returnType == entries.definingClass }
    val factory = checkNotNull(code[factoryIndex].methodRef)
    val holder = (factoryIndex - 1 downTo 0).firstNotNullOf { code[it].fieldRef?.takeIf { f ->
        code[it].opcode == Opcode.IGET_OBJECT && f.definingClass == responseType
    } }
    val helper = klass(callbackType).addMethod("rvxIsServerQueueEmpty", "($responseType)Z",
        AccessFlags.PRIVATE or AccessFlags.STATIC) {
        val response = param(0)
        whenNull(response) { returnTrue() }
        val queue = callStatic(factory.definingClass, factory.name, factory.proto, response.field(holder))
        whenNull(queue) { returnTrue() }
        returnValue(queue.field(entries).callInterface("Ljava/util/List;", "isEmpty", "()Z"))
    }
    return { response -> call(helper, response) }
}
