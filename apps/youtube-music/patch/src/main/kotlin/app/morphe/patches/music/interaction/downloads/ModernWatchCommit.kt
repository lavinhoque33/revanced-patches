/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.PlayerFallback
import app.reseam.patch.MethodLocal
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.points
import app.reseam.patch.skipWhen
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef
import app.reseam.patch.types.NewMethod

private const val RUNNER = "${DOWNLOADS_PACKAGE}PlayerFallback\$WatchRunner;"
private data class CommitSlots(
    val result: String, val success: String, val queue: String, val row: String,
    val decorator: String, val delegateOwner: String, val delegate: String,
    val retainedHandler: String, val retainedResult: String, val event: String, val playbackBuilder: String,
    val dispatcher: String, val dispatch: String, val requestDecorator: String,
    val cursorWrite: String = "M", val publishModel: String = "x",
)

internal fun PatchRuntime.prepareModernWatchCommit(
    ownerType: String, continuationType: String, storageType: String, command: String, provider: FieldRef,
    get: MethodTarget, current: MethodTarget, playback: FieldRef, manager: FieldRef, runner: FieldRef,
    resolve: PointTarget, request: String,
): (MethodLocal, PointTarget) -> Unit {
    val slots = when (manifest.versionName) {
        "9.50.51" -> CommitSlots("Lacef;", "Lacfx;", "Labsp;", "Labto;", "Liaz;", "Labsk;", "Labsw;",
            "Lifd;", "Lifj;", "Lacdu;", "Lacel;", "Lacfz;", "j", "Lacds;", cursorWrite = "hB", publishModel = "w")
        "9.45.51" -> CommitSlots("Labwt;", "Labyj;", "Lablf;", "Labmf;", "Lhzm;", "Labla;", "Lablm;",
            "Lidm;", "Lidr;", "Labwh;", "Labwz;", "Labyo;", "j", "Labwf;")
        "9.40.51" -> CommitSlots("Labqp;", "Labsd;", "Labff;", "Labgf;", "Liag;", "Labfa;", "Labfm;",
            "Liec;", "Lieh;", "Labqe;", "Labqv;", "Labsj;", "k", "Labqc;")
        else -> error("Unknown Music modern Watch commit ABI")
    }
    val owner = klass(ownerType)
    val continuation = klass(continuationType)
    val stock = owner.watchMethod("j", "(I${slots.result})V")
    val storage = klass(storageType)
    val model = current.method.instructions.mapNotNull { it.fieldRef }.single()
    check(model.definingClass == storageType && model.fieldType == slots.delegate)
    val delegate = klass(slots.delegateOwner).watchField("k", slots.delegate)
    val publish = storage.classDef.methods.single {
        it.name == slots.publishModel && it.parameterTypes.firstOrNull() == model.fieldType && it.returnType == "V"
    }.downloadTarget()
    val publishSite = publish.points { opcode(Opcode.IPUT_OBJECT); where { fieldRef == model } }.all.single()
    // R8 renamed the Kotlin coroutine body `invokeSuspend` of every lambda to `gX` in 9.50.
    val coroutineBody = if (manifest.versionName == "9.50.51") "gX" else "invokeSuspend"
    val consume = continuation.classDef.methods.single {
        it.name == coroutineBody && it.parameterTypes == listOf(DOWNLOAD_OBJECT)
    }.downloadTarget()
    val commit = consume.points { where { methodRef == stock.method.ref() } }.all.single()
        .captureArgumentAs("watchCommitHost", 0, ownerType).captureArgumentAs("watchCommitIndex", 1, "I")
        .captureArgumentAs("watchCommitResult", 2, slots.result)
    val start = owner.classDef.methods.single {
        it.name == "b" && it.returnType == DOWNLOAD_OBJECT && it.parameterTypes.size == 3 &&
            it.parameterTypes.first() == request
    }.downloadTarget()
    val requestGetter = MethodRef(slots.success, "a", "()$request")
    val writeRef = MethodRef(slots.queue, slots.cursorWrite, "(${slots.row})I")
    val tokenField = FieldRef(continuationType, "rvxWatchSelection", DOWNLOAD_OBJECT)
    val sourceField = FieldRef(request, "rvxWatchRequestSource", DOWNLOAD_OBJECT)
    val retained = klass(slots.retainedHandler).watchMethod("b", "(${slots.result}${slots.event})V")
    val assignment = MethodRef(slots.playbackBuilder, "b", "($request)V")
    val copySite = retained.points { where { methodRef == assignment } }.all.single()
        .captureArgumentAs("retainedWatchCopy", 1, request)
    val sourceGetter = MethodRef(slots.retainedResult, "a", "()$request")
    val original = copySite.previous { where { methodRef == sourceGetter } }.next { opcode(Opcode.MOVE_RESULT_OBJECT) }
        .captureAs("retainedOriginalWatchRequest", request)
    val dispatcher = klass(slots.dispatcher)
        .watchMethod(slots.dispatch, "(${slots.success}${slots.event}Ljava/util/function/Predicate;)V")
    val decorator = MethodRef(slots.requestDecorator, "b", "($request)$request")
    val decoration = dispatcher.points { where { methodRef == decorator } }.all.single()
        .captureArgumentAs("watchBeforeDecoration", 1, request)
    val decorated = decoration.next { opcode(Opcode.MOVE_RESULT_OBJECT) }.captureAs("watchAfterDecoration", request)
    return { selectedOwner, selected ->
        val nativeRequest = klass(request)
        nativeRequest.classDef.addInterface("${DOWNLOADS_PACKAGE}PlayerFallback\$WatchRequestCopy;")
        nativeRequest.classDef.addField(FieldRefField(sourceField))
        nativeRequest.addMethod(sourceField.name, "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(sourceField)) }
        nativeRequest.addMethod(sourceField.name, "($DOWNLOAD_OBJECT)V") {
            thisObject.set(sourceField, param(0)); returnVoid()
        }
        val retainedOriginal = retained.reserveLocal("rvxRetainedOriginalWatchRequest", request)
        original.after { local(retainedOriginal).assign(capture("retainedOriginalWatchRequest")) }
        copySite.before { PlayerFallback.noteWatchRequestCopy(capture("retainedWatchCopy"), local(retainedOriginal)) }
        val decorationSource = dispatcher.reserveLocal("rvxWatchDecorationSource", request)
        decoration.before { local(decorationSource).assign(capture("watchBeforeDecoration")) }
        decorated.after { PlayerFallback.noteWatchRequestCopy(capture("watchAfterDecoration"), local(decorationSource)) }
        val continuationField = consume.reserveLocal("rvxWatchOriginContinuation", continuationType)
        consume.before { local(continuationField).assign(thisObject) }
        continuation.classDef.addField(FieldRefField(tokenField))
        selected.after {
            local(continuationField).set(tokenField, PlayerFallback.watchSelection(local(selectedOwner)))
        }
        start.before { PlayerFallback.captureNavigator(thisObject) }
        val modelGetter = storage.addMethod("rvxWatchQueue", "()$DOWNLOAD_OBJECT") {
            val queue = thisObject.field(model)
            whenInstanceOf(queue, slots.decorator) { returnValue(queue.cast(slots.decorator).field(delegate)) }
            returnValue(queue)
        }
        val publisher = publish.reserveLocal("rvxWatchQueueStorage", storageType)
        publish.before { local(publisher).assign(thisObject) }
        publishSite.after { PlayerFallback.watchQueuePublished(local(publisher).call(modelGetter)) }
        owner.classDef.addInterface("${DOWNLOADS_PACKAGE}PlayerFallback\$WatchNavigator;")
        owner.addMethod("rvxCurrentWatchRunner", "()$RUNNER") {
            val player = thisObject.field(playback)
            whenNull(player) { returnNull() }
            val requests = player.field(manager)
            whenNull(requests) { returnNull() }
            returnValue(requests.field(runner).cast(RUNNER))
        }
        owner.addMethod("rvxCurrentWatchQueue", "()$DOWNLOAD_OBJECT") {
            val storage = thisObject.field(provider).call(get).cast(storageType)
            whenNull(storage) { returnNull() }
            returnValue(storage.call(modelGetter))
        }
        val observer = owner.addMethod("rvxObserveWatchCommit", "(${slots.queue}${slots.row}$request$DOWNLOAD_OBJECT)V") {
            val queue = param(0)
            whenInstanceOf(queue, slots.decorator) {
                PlayerFallback.watchCommitted(thisObject, queue.cast(slots.decorator).field(delegate), param(1), param(2), param(3))
                returnVoid()
            }
            PlayerFallback.watchCommitted(thisObject, queue, param(1), param(2), param(3))
            returnVoid()
        }
        val method = stock.method
        val observed = owner.classDef.addMethod(NewMethod("rvxWatchCommit", "(I${slots.result}$DOWNLOAD_OBJECT)V",
            method.info.accessFlags, (method.registersSize + 1).toUShort(), (method.insSize + 1).toUShort(),
            method.outsSize.toUShort(), method.instructions, emptyList(), emptyList())).downloadTarget()
        val fromRequest = observed.points { where { methodRef == requestGetter } }.all.single()
            .next { opcode(Opcode.MOVE_RESULT_OBJECT) }.captureAs("watchCommitRequest", request)
        val cursor = observed.points { where { methodRef == writeRef } }.all.single()
            .captureArgumentAs("watchAppliedQueue", 0, slots.queue).captureArgumentAs("watchAppliedRow", 1, slots.row)
        val exactOwner = observed.reserveLocal("rvxWatchCommittedOwner", ownerType)
        val exactToken = observed.reserveLocal("rvxWatchCommittedToken", DOWNLOAD_OBJECT)
        val exactRequest = observed.reserveLocal("rvxWatchCommittedRequest", request)
        val exactQueue = observed.reserveLocal("rvxWatchCommittedQueue", slots.queue)
        val exactRow = observed.reserveLocal("rvxWatchCommittedRow", slots.row)
        observed.before {
            local(exactOwner).assign(thisObject)
            local(exactToken).assign(param(2))
        }
        fromRequest.after { local(exactRequest).assign(capture("watchCommitRequest")) }
        cursor.before {
            local(exactQueue).assign(capture("watchAppliedQueue"))
            local(exactRow).assign(capture("watchAppliedRow"))
        }
        cursor.after {
            local(exactOwner).call(observer, local(exactQueue), local(exactRow), local(exactRequest), local(exactToken))
        }
        val replaced = consume.reserveLocal("rvxWatchCommitReplaced", "Z")
        commit.skipWhen {
            local(replaced).assign(bool(false))
            val token = local(continuationField).field(tokenField)
            whenNotNull(token) {
                capture("watchCommitHost").call(observed, capture("watchCommitIndex"), capture("watchCommitResult"), token)
                local(replaced).assign(bool(true))
            }
            local(replaced)
        }
    }
}
