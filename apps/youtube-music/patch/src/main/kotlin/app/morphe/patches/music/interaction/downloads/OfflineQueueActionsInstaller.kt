/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.OfflineQueueActions
import app.morphe.extension.music.patches.downloads.bindings.QueueAddTail
import app.morphe.extension.music.patches.jam.bindings.NativeQueueHooks
import app.morphe.patches.music.interaction.playlisttracktap.QueueAddEndpointCommandFingerprint
import app.morphe.patches.music.utils.queue.ref
import app.morphe.patches.music.utils.queue.resolveIsolatedMenuLookup
import app.reseam.patch.ClassTarget
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.skipWhen
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef
import app.reseam.patch.types.NewField

private const val ACTIONS = "${DOWNLOADS_PACKAGE}OfflineQueueActions"
private const val OWNER = "$ACTIONS\$Owner;"
private const val QUEUE = "$ACTIONS\$Queue;"
private const val TAIL_QUEUE = "$ACTIONS\$TailQueue;"
private const val CARRIER = "$ACTIONS\$Carrier;"
private const val ROW = "$ACTIONS\$Row;"
private const val LOOKUP = "$ACTIONS\$Lookup;"
private const val ISOLATED_LOOKUP = "$ACTIONS\$IsolatedLookup;"
private const val NOTICE = "$ACTIONS\$NoticeSource;"
private const val TAP_SOURCE = "$ACTIONS\$TapSource;"
private const val NAVIGATOR = "${DOWNLOADS_PACKAGE}PlayerFallback\$Navigator;"
private const val QUEUE_ROW = "${DOWNLOADS_PACKAGE}PlayerFallback\$QueueRow;"
private const val EXECUTOR = "Ljava/util/concurrent/Executor;"
private const val COLLECTION = "Ljava/util/Collection;"
private const val VIEW = "Landroid/view/View;"
private const val TAG = "com.google.android.libraries.youtube.innertube.endpoint.tag"
private const val CAST_MOVE = "Move performed instead of add while casting."

private data class QueueActionSlots(
    val manager: String, val enqueue: String, val lookup: String, val request: String,
    val callback: String, val success: String, val result: String, val wrapper: String,
    val fastInsertion: String = "k",
)

private val queueActionSlots = mapOf(
    "8.12.54" to QueueActionSlots("Lncy;", "b", "Lnjx;", "a", "Lncw;", "fW", DOWNLOAD_LIST, "Lnaz;"),
    "8.28.54" to QueueActionSlots("Lnju;", "b", "Lnrm;", "a", "Lnjr;", "gI", DOWNLOAD_LIST, "Lnhv;"),
    "8.30.54" to QueueActionSlots("Lnlb;", "b", "Lnsu;", "a", "Lnky;", "gN", DOWNLOAD_LIST, "Lnjc;"),
    "9.15.51" to QueueActionSlots("Lnyo;", "c", "Lohq;", "a", "Lnyl;", "ht", "Loil;", "Lnxf;"),
    "9.40.51" to QueueActionSlots("Liaw;", "c", "Ljlm;", "e", "Liau;", "b", "Lidb;", "Liag;"),
    "9.45.51" to QueueActionSlots("Liac;", "c", "Ljli;", "e", "Liaa;", "b", "Licm;", "Lhzm;"),
    "9.50.51" to QueueActionSlots("Libp;", "d", "Ljoq;", "m", "Libn;", "jx", "Lied;", "Liaz;", fastInsertion = "n"),
)

private data class QueueTapSlots(
    val click: String, val facade: String, val getter: String, val navigator: String,
    val navigatorImpl: String, val presenters: List<String>, val item: String, val itemField: String = "j",
)

private val queueTapSlots = mapOf(
    "8.12.54" to QueueTapSlots("Laxck;", "Lauof;", "q", "Launh;", "Lnlq;", listOf("Lptb;", "Lpui;"), "Lmss;"),
    "8.28.54" to QueueTapSlots("Lazix;", "Lawqp;", "t", "Lawpr;", "Lntf;", listOf("Lqcu;"), "Lmzd;"),
    "8.30.54" to QueueTapSlots("Lazvn;", "Lawzc;", "t", "Lawye;", "Lnun;", listOf("Lqec;"), "Lnan;"),
    "9.15.51" to QueueTapSlots("Lbdlu;", "Lbacz;", "w", "Lbacc;", "Loji;", listOf("Lqtp;"), "Lnoq;", "k"),
    "9.40.51" to QueueTapSlots("Ladhh;", "Labro;", "n", "Labrd;", "Lidn;", listOf("Ljet;"), "Lhxj;"),
    "9.45.51" to QueueTapSlots("Ladov;", "Labxt;", "n", "Labxi;", "Licy;", listOf("Ljeo;"), "Lhwm;"),
    "9.50.51" to QueueTapSlots("Ladyw;", "Lacfi;", "p", "Lacew;", "Lieq;", listOf("Ljhl;"), "Lhxz;"),
)

/** Install after Downloads replay and saved song menus, and after optional queue patches' execute blocks. */
internal fun PatchRuntime.installOfflineQueueActions(commandType: String) {
    val version = manifest.versionName.orEmpty()
    val abi = queueActionSlots[version] ?: return
    val tap = queueTapSlots.getValue(version)
    val tail = prepareQueueAddTail()
    val manager = klass(abi.manager)
    val enqueue = manager.watchMethod(abi.enqueue, "($commandType)V")
    val client = klass(abi.lookup)
    val nativeLookup = client.watchMethod(abi.request, "($commandType$EXECUTOR)$DOWNLOAD_FUTURE")
    val lookupRef = nativeLookup.method.ref()
    val enqueueCode = enqueue.method.instructions
    val lookup = enqueueCode.indices.single { enqueueCode[it].methodRef == lookupRef }
    val lookupArgs = enqueueCode[lookup].queueRegisters()
    val lookupRegisters = listOf(enqueue.method.queueReceiver()) + lookupArgs
    check(enqueueCode[lookup].opcode == Opcode.INVOKE_VIRTUAL && lookupArgs.size == 3 &&
        enqueueCode[lookup + 1].opcode == Opcode.MOVE_RESULT_OBJECT && lookupRegisters.all { it < 16 }) {
        "Music: expected one native asynchronous queue metadata call"
    }
    val jamClaims = enqueue.points { where { methodRef == NativeQueueHooks.claims.ref } }.all.singleOrNull()
    val factory = client.watchMethod("rvxRestoreSong", "([B)$DOWNLOAD_OBJECT").method.instructions
        .mapNotNull { it.methodRef }.last()
    val row = klass(factory.returnType)
    check(factory.parameterTypes.size == 1 && QUEUE_ROW in row.classDef.interfaces) {
        "Music: saved song factory does not restore the native watch-next row"
    }
    // SavedSongMenus installs this in place; Smart Shuffle may already share it. No clone or duplicate hook.
    val isolate = resolveIsolatedMenuLookup(nativeLookup.method)
    val result = if (abi.result == DOWNLOAD_LIST) null else klass(abi.result)
    val constructor = result?.classDef?.methods?.single {
        it.name == "<init>" && it.parameterTypes.size == 2 && it.parameterTypes.first() == DOWNLOAD_LIST &&
            it.parameterTypes.last().startsWith('L') && !AccessFlags.PRIVATE.isSet(it.info.accessFlags)
    }
    val rows = result?.classDef?.instanceFields?.single { it.fieldType == DOWNLOAD_LIST }?.ref
    val complete = prepareQueueCompletion(abi, rows)
    val scope = prepareQueueResolverScope(enqueue, commandType, abi.fastInsertion)
    val owner = prepareQueueOwnership(manager, abi.wrapper, tap.navigatorImpl, tail.model)
    val occurrence = prepareNativeOccurrence(tail.base)
    val click = prepareQueueOccurrenceTap(tap, commandType)
    val command = klass(commandType)

    owner()
    command.addQueueAttachment(CARRIER, "rvxQueueTicket", "rvxOfflineQueueTicket")
    row.addQueueAttachment(ROW, "rvxOfflineInsertion", "rvxOfflineInsertionOwner")
    client.classDef.addInterface(LOOKUP)
    val stock = client.addMethod("rvxStockQueueLookup", "($DOWNLOAD_OBJECT$EXECUTOR)$DOWNLOAD_FUTURE") {
        returnValue(thisObject.call(nativeLookup, param(0).cast(commandType), param(1)))
    }
    client.addMethod("rvxOfflineResult", "($DOWNLOAD_LIST)$DOWNLOAD_OBJECT") {
        if (constructor == null) returnValue(param(0))
        else returnValue(newInstance(abi.result, constructor.proto, param(0), nullObject))
    }
    isolate()
    client.addMethod("rvxIsolatedQueueLookup", "($DOWNLOAD_OBJECT$EXECUTOR)$DOWNLOAD_FUTURE") {
        // OfflineQueueActions enters the shared token-free scope before making this call.
        returnValue(thisObject.call(stock, param(0), param(1)))
    }
    client.addMethod("rvxIsolatedQueueRows", "($DOWNLOAD_OBJECT)$DOWNLOAD_LIST") {
        returnValue(if (rows == null) param(0).cast(DOWNLOAD_LIST) else param(0).cast(abi.result).field(rows))
    }
    client.classDef.addInterface(ISOLATED_LOOKUP)
    val substitute = manager.addMethod("rvxOfflineLookup", "(${abi.lookup}$commandType$EXECUTOR)$DOWNLOAD_FUTURE") {
        returnValue(OfflineQueueActions.lookup(thisObject, param(0).cast(LOOKUP), param(1), param(2)))
    }
    enqueue.method.replaceQueueInvoke(lookup, Opcode.INVOKE_VIRTUAL, substitute.method.ref(), lookupRegisters)
    jamClaims?.before {
        whenTrue(OfflineQueueActions.localTicket(thisObject, param(0))) { NativeQueueHooks.beginLocal() }
    }
    scope()
    complete()
    occurrence()
    click()
    tail.install()
    OfflineQueueActions.supported.target.alwaysReturn(true)
    log.info("OfflineQueueActions: native resolver, isolated lookup, completion and Up Next occurrences on $version.")
}

/** Only the populated non-Cast resolver arm admits local or isolated metadata substitution. */
private fun PatchRuntime.prepareQueueResolverScope(
    enqueue: MethodTarget, commandType: String, fastInsertion: String,
): () -> Unit {
    val resolver = QueueAddEndpointCommandFingerprint.method.downloadTarget()
    val code = resolver.method.instructions
    check(resolver.parameterTypes == listOf(commandType, DOWNLOAD_MAP))
    val slow = code.indices.single { code[it].methodRef == enqueue.method.ref() }
    val manager = enqueue.owner
    val fast = code.indices.single { index -> code[index].methodRef?.let {
        it.definingClass == manager && it.name == fastInsertion && it.parameterTypes.size == 2 && it.returnType == "Z"
    } == true }
    val (ownerRegister, rootRegister) = code[slow].queueRegisters()
    val metadata = code.indices.single { code[it].stringValue == TAG }
    val cast = code.indices.single { code[it].stringValue == CAST_MOVE }
    val notify = code.subList(cast, metadata).mapNotNull { it.methodRef }.first {
        it.definingClass == resolver.owner && it.name == "e" && it.parameterTypes.size == 1 && it.returnType == "V"
    }
    val stockNotices = code.indices.filter { code[it].methodRef == notify }
    val local = stockNotices.last { it < metadata }
    val nativeReceiver = resolver.method.queueReceiver()
    val mapRead = code[metadata + 1]
    check(cast < local && local < metadata && metadata < fast && fast < slow && slow < stockNotices.last() &&
        code[fast].queueRegisters().first() == ownerRegister && rootRegister == nativeReceiver + 1 &&
        mapRead.methodRef == MethodRef(DOWNLOAD_MAP, "get", "($DOWNLOAD_OBJECT)$DOWNLOAD_OBJECT") &&
        mapRead.queueRegisters().first() == nativeReceiver + 2 && code[local].opcode == Opcode.INVOKE_DIRECT &&
        code[local].queueRegisters().first() == nativeReceiver) { "Music: unrecognized local queue resolver arm" }

    // FIFO can prepend its origin checks to the stock local notice, and the branch targets those checks first.
    val localEntryRange = (code.subList(0, local).indexOfLast { it.opcode == Opcode.RETURN_VOID } + 1)..local
    val castGate = (0 until cast).last {
        code[it].opcode == Opcode.IF_EQZ && code.forwardBranchDestination(it) in localEntryRange
    }
    val beforePlayerGates = (0 until castGate).first { index -> code[index].methodRef?.let {
        it.definingClass == manager && it.proto == "()Z" && code[index].opcode == Opcode.INVOKE_VIRTUAL &&
            code[index].queueRegisters() == listOf(ownerRegister)
    } == true }
    val early = resolver.points { where { methodRef == code[beforePlayerGates].methodRef } }.all
        .single { it.index == beforePlayerGates }.captureArgumentAs("offlineQueueManager", 0, manager)
    val castDecision = resolver.points { opcode(Opcode.IF_EQZ) }.all.single { it.index == castGate }
    val localNotice = resolver.points { where { methodRef == notify } }.all.single { it.index == local }
        .captureArgumentAs("offlineQueueNotifier", 0, resolver.owner)
        .captureArgumentAs("offlineQueueEndpoint", 1, notify.parameterTypes.single())
    val fastResult = resolver.points { where { methodRef == code[fast].methodRef } }.all.single { it.index == fast }
        .next { opcode(Opcode.MOVE_RESULT) }.captureAs("offlineQueueFastInserted", "Z")
    check(fastResult.index == fast + 1 && fastResult.instruction.regA != rootRegister)
    val source = klass(resolver.owner)
    val nativeNotice = source.watchMethod(notify.name, notify.proto)

    return {
        source.classDef.addInterface(NOTICE)
        source.addMethod("rvxQueueNotice", "($DOWNLOAD_OBJECT)V") {
            thisObject.call(nativeNotice, param(0).cast(notify.parameterTypes.single()))
            returnVoid()
        }
        val owner = resolver.reserveLocal("rvxOfflineQueueManager", manager)
        early.before {
            val native = capture("offlineQueueManager")
            local(owner).assign(native)
            whenNull(OfflineQueueActions.checkPlayerCommand(native, param(0), param(1))) { returnVoid() }
        }
        castDecision.after {
            whenNull(OfflineQueueActions.castCommand(param(0))) { returnVoid() }
        }
        localNotice.skipWhen {
            val notifier = capture("offlineQueueNotifier").cast(NOTICE)
            val endpoint = capture("offlineQueueEndpoint")
            val scoped = OfflineQueueActions.prepare(local(owner), param(0), param(1), notifier, endpoint)
            whenNull(scoped) { returnVoid() }
            // This is still the Root read by stock slow enqueue and FIFO's existing dispatch hook.
            param(0).assign(scoped.cast(commandType))
            OfflineQueueActions.noticeIfUnscoped(notifier, endpoint, scoped)
            bool(true)
        }
        fastResult.after {
            whenTrue(capture("offlineQueueFastInserted")) { OfflineQueueActions.fastInsertionCommitted(param(0)) }
        }
    }
}

/** Guard the native callback at entry, and notify only from the original completion return. */
private fun PatchRuntime.prepareQueueCompletion(abi: QueueActionSlots, rows: FieldRef?): () -> Unit {
    val callback = klass(abi.callback)
    val success = callback.watchMethod(abi.success, "($DOWNLOAD_OBJECT)V")
    val code = success.method.instructions
    check(code.any { it.opcode == Opcode.CHECK_CAST && it.typeRef == abi.result } && code.any {
        it.methodRef?.let { call -> call.name == "addAll" && call.parameterTypes == listOf("I", COLLECTION) } == true
    }) { "Music: the native metadata success method does not insert the reply" }
    val finish = success.points { opcode(Opcode.RETURN_VOID) }.all.single()
    val managerField = callback.classDef.instanceFields.single { it.fieldType == abi.manager }.ref
    return {
        val manager = success.reserveLocal("rvxOfflineCompletionOwner", abi.manager)
        val items = success.reserveLocal("rvxOfflineCompletionRows", DOWNLOAD_LIST)
        success.before {
            val reply = param(0)
            whenNotNull(reply) {
                val native = thisObject.field(managerField)
                val list = if (rows == null) reply.cast(DOWNLOAD_LIST) else reply.cast(abi.result).field(rows)
                whenFalse(OfflineQueueActions.allowsReply(native, list)) { returnVoid() }
                local(manager).assign(native)
                local(items).assign(list)
            }
        }
        finish.before {
            val list = local(items)
            whenNotNull(list) {
                OfflineQueueActions.insertionCommitted(list)
                QueueAddTail.committed(local(manager), list)
            }
        }
    }
}

/** Follow the navigator's native storage, not the projected Up Next list or a remembered model. */
private fun PatchRuntime.prepareQueueOwnership(
    manager: ClassTarget, wrapperType: String, navigationType: String, model: ClassTarget,
): () -> Unit {
    val nav = klass(navigationType)
    check(NAVIGATOR in nav.classDef.interfaces && QUEUE in model.classDef.interfaces &&
        TAIL_QUEUE in model.classDef.interfaces) { "Music: install replay, navigation and saved shuffle first" }
    val current = nav.watchMethod("rvxCurrent", "()I").method.instructions
    val provider = current.mapNotNull { it.fieldRef }.single()
    val calls = current.mapNotNull { it.methodRef }
    val get = calls.first()
    val index = calls.last()
    val storage = klass(index.definingClass)
    val store = manager.classDef.instanceFields.single { it.fieldType == storage.descriptor }.ref
    val nativeModel = storage.watchMethod(index.name, index.proto).method.instructions.mapNotNull { it.fieldRef }
        .single()
    val mode = storage.classDef.methods.single {
        it.name == "f" && it.parameterTypes.isEmpty() && it.returnType.startsWith('L')
    }
    val readMode = mode.instructions.mapNotNull { it.methodRef }.single {
        it.definingClass == nativeModel.fieldType && it.proto == mode.proto
    }
    val modeClass = klass(mode.returnType)
    val modes = modeClass.classDef.methods.single { it.name == "<clinit>" }.instructions
    val local = modes.indices.single { modes[it].stringValue == "LOCAL" }
    val localMode = checkNotNull(modes.drop(local + 1).first { it.opcode == Opcode.SPUT_OBJECT }.fieldRef)
    check(localMode.definingClass == modeClass.descriptor && localMode.fieldType == modeClass.descriptor)
    val wrapper = klass(wrapperType)
    val wrapperParent = klass(checkNotNull(wrapper.classDef.superclass))
    val delegate = wrapperParent.classDef.instanceFields.single {
        it.fieldType == nativeModel.fieldType && AccessFlags.PUBLIC.isSet(it.accessFlags) &&
            AccessFlags.FINAL.isSet(it.accessFlags)
    }.ref
    check(wrapper.classDef.methods.any { constructor -> constructor.name == "<init>" &&
        model.descriptor in constructor.parameterTypes && constructor.instructions.any { step ->
            step.methodRef?.let { it.name == "<init>" && it.definingClass == wrapperParent.descriptor &&
                delegate.fieldType in it.parameterTypes } == true
        } }) { "Music: native local queue decorator does not wrap the replay model" }
    val getter = klass(get.definingClass).watchMethod(get.name, get.proto)
    val modeGetter = klass(readMode.definingClass).watchMethod(readMode.name, readMode.proto)
    return {
        storage.classDef.addInterface(OWNER)
        // Do not take the storage monitor under the replay model's monitor (the inverse of native lock order).
        val access = storage.addMethod("rvxOfflineQueue", "()$DOWNLOAD_OBJECT") {
            val saved = thisObject.field(nativeModel)
            whenNull(saved) { returnNull() }
            whenNotEqual(saved.call(modeGetter), staticField(localMode)) { returnNull() }
            whenInstanceOf(saved, wrapperType) {
                val core = saved.cast(wrapperType).field(delegate)
                whenInstanceOf(core, model.descriptor) { returnValue(core) }
                returnNull()
            }
            whenInstanceOf(saved, model.descriptor) { returnValue(saved) }
            returnNull()
        }
        manager.classDef.addInterface(OWNER)
        manager.addMethod("rvxOfflineQueue", "()$DOWNLOAD_OBJECT") {
            returnValue(thisObject.field(store).call(access))
        }
        nav.classDef.addInterface(OWNER)
        nav.addMethod("rvxOfflineQueue", "()$DOWNLOAD_OBJECT") {
            val live = thisObject.field(provider).call(getter)
            whenNull(live) { returnNull() }
            returnValue(live.cast(storage.descriptor).call(access))
        }
    }
}

/** Keep native lane coordinates and cursor writes; distinguish duplicates only at the owned occurrence edges. */
private fun PatchRuntime.prepareNativeOccurrence(base: ClassTarget): () -> Unit {
    val indexOf = MethodRef(DOWNLOAD_LIST, "indexOf", "($DOWNLOAD_OBJECT)I")
    val find = base.classDef.methods.single { candidate ->
        candidate.parameterTypes.size == 2 && candidate.parameterTypes.first() == "I" &&
            candidate.parameterTypes.last().startsWith('L') && candidate.returnType == "I" &&
            candidate.instructions.any { it.methodRef == indexOf }
    }
    val lane = find.instructions
    val lookup = lane.indices.single { lane[it].methodRef == indexOf }
    val search = lane[lookup].queueRegisters()
    val laneReceiver = find.queueReceiver()
    check(lane.first().opcode == Opcode.MONITOR_ENTER && lane.first().regA == laneReceiver &&
        lane.take(lookup).any { it.methodRef == MethodRef("Landroid/util/SparseArray;", "get", "(I)$DOWNLOAD_OBJECT") } &&
        lane[lookup].opcode == Opcode.INVOKE_INTERFACE && search.last() == laneReceiver + 2)
    val name = if (manifest.versionName == "8.12.54") "j" else "h"
    val publisher = base.classDef.methods.single { it.name == name && it.parameterTypes.size == 1 && it.returnType == "V" }
    val publish = publisher.instructions
    val compare = publish.indices.single { index -> publish[index].opcode == Opcode.INVOKE_VIRTUAL &&
        publish[index].methodRef?.let { it.parameterTypes == find.parameterTypes.drop(1) && it.returnType == "Z" } == true
    }
    val stockCompare = checkNotNull(publish[compare].methodRef)
    val holder = klass(stockCompare.definingClass)
    val comparator = holder.watchMethod(stockCompare.name, stockCompare.proto).method.instructions
    val previous = checkNotNull(comparator.first().fieldRef)
    val modelRegister = publisher.queueReceiver()
    val (carrier, item) = publish[compare].queueRegisters()
    check(publish.first().opcode == Opcode.MONITOR_ENTER && publish.first().regA == modelRegister &&
        publish[compare + 1].opcode == Opcode.MOVE_RESULT && comparator.first().opcode == Opcode.IGET_OBJECT &&
        previous.definingClass == holder.descriptor && comparator[1].opcode == Opcode.INVOKE_STATIC &&
        comparator[1].methodRef?.proto == "($DOWNLOAD_OBJECT$DOWNLOAD_OBJECT)Z" &&
        publish.drop(compare + 2).any { it.opcode == Opcode.IPUT_OBJECT && it.fieldRef == previous } &&
        publish.drop(compare + 2).any { it.opcode == Opcode.INVOKE_INTERFACE &&
            it.methodRef?.parameterTypes == listOf(DOWNLOAD_OBJECT, publisher.parameterTypes.single()) }) {
        "Music: unrecognized native current-row publisher"
    }
    val findRegisters = listOf(laneReceiver) + search
    val publishRegisters = listOf(carrier, modelRegister, item)
    check((findRegisters + publishRegisters).all { it < 16 })
    return {
        val same = holder.addMethod("rvxSamePublishedOccurrence", "(${base.descriptor}${previous.fieldType})Z") {
            returnValue(OfflineQueueActions.samePublishedOccurrence(param(0), thisObject.field(previous), param(1)))
        }
        find.replaceQueueInvoke(lookup, Opcode.INVOKE_STATIC, OfflineQueueActions.nativeCommitIndex.ref, findRegisters)
        publisher.replaceQueueInvoke(compare, Opcode.INVOKE_VIRTUAL, same.method.ref(), publishRegisters)
    }
}

/** The stock click guard still runs first; only presenters bound to an Up Next occurrence opt into this route. */
private fun PatchRuntime.prepareQueueOccurrenceTap(abi: QueueTapSlots, commandType: String): () -> Unit {
    val navigator = klass(abi.facade).watchMethod(abi.getter, "()${abi.navigator}")
    val click = klass(abi.click).watchMethod("onClick", "($VIEW)V")
    val steps = click.method.instructions
    val handler = checkNotNull(steps.first().fieldRef)
    val guard = checkNotNull(steps[1].methodRef)
    val dispatch = steps.indices.single { steps[it].methodRef?.let {
        it.parameterTypes == listOf(commandType, DOWNLOAD_MAP) && it.returnType == "V"
    } == true }
    val merge = steps.indices.single {
        steps[it].methodRef == MethodRef("Ljava/util/HashMap;", "putAll", "($DOWNLOAD_MAP)V")
    }
    check(steps.first().opcode == Opcode.IGET_OBJECT && steps.first().regB == click.method.queueReceiver() &&
        guard.definingClass == handler.fieldType && guard.proto == "($VIEW)Z" &&
        steps[1].queueRegisters().first() == steps.first().regA && steps[3].opcode == Opcode.IF_NEZ &&
        dispatch == merge + 3 && steps[dispatch + 1].opcode == Opcode.RETURN_VOID) {
        "Music: unrecognized native Up Next click route"
    }
    val read = click.points { opcode(Opcode.IGET_OBJECT); where { fieldRef == handler } }.all
        .single { it.index == 0 }.captureAs("offlineQueueClickHandler", handler.fieldType)
    val endpointArgument = if (steps[dispatch].opcode == Opcode.INVOKE_STATIC) 0 else 1
    val invoke = click.points { where { methodRef == steps[dispatch].methodRef } }.all.single()
        .captureArgumentAs("offlineQueueClickEndpoint", endpointArgument, commandType)
    val sources = abi.presenters.map { type ->
        val presenter = klass(type)
        val occurrence = presenter.watchField(abi.itemField, abi.item)
        val facade = presenter.classDef.instanceFields.single { it.fieldType == abi.facade }.ref
        check(handler.fieldType in presenter.classDef.interfaces && presenter.classDef.methods.any { method ->
            method.instructions.any { it.opcode == Opcode.IPUT_OBJECT && it.fieldRef == occurrence }
        }) { "Music: missing native Up Next presenter binding for $type" }
        Triple(presenter, occurrence, facade)
    }
    return {
        sources.forEach { (presenter, occurrence, facade) ->
            presenter.classDef.addInterface(TAP_SOURCE)
            presenter.addMethod("rvxBoundQueueRow", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(occurrence)) }
            presenter.addMethod("rvxBoundQueueNavigator", "()$DOWNLOAD_OBJECT") {
                returnValue(thisObject.field(facade).call(navigator))
            }
        }
        val source = click.reserveLocal("rvxOfflineQueueClickSource", handler.fieldType)
        read.after { local(source).assign(capture("offlineQueueClickHandler")) }
        invoke.before {
            val endpoint = capture("offlineQueueClickEndpoint")
            whenTrue(OfflineQueueActions.onQueueRowClick(local(source), endpoint)) { returnVoid() }
        }
    }
}

private fun ClassTarget.addQueueAttachment(contract: String, accessor: String, fieldName: String) {
    classDef.addInterface(contract)
    val field = FieldRef(descriptor, fieldName, DOWNLOAD_OBJECT)
    classDef.addField(NewField(fieldName, DOWNLOAD_OBJECT, (AccessFlags.PRIVATE or AccessFlags.VOLATILE).toUInt()))
    addMethod(accessor, "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(field)) }
    addMethod(accessor, "($DOWNLOAD_OBJECT)V") { thisObject.set(field, param(0)); returnVoid() }
}

private fun Method.queueReceiver() = registersSize - insSize

private fun Instruction.queueRegisters() = checkNotNull(invokeRegisters)

/** Replace an invoke without consuming its native move-result or changing the surrounding monitor/try range. */
private fun Method.replaceQueueInvoke(index: Int, opcode: Opcode, call: MethodRef, registers: List<Int>) {
    ensureOutsSize(registers.size)
    replaceInstruction(index, buildInstructions { invoke(opcode, call, registers) }.single())
}

private fun List<Instruction>.forwardBranchDestination(start: Int): Int {
    var remaining = (this[start] as Instruction.Branch).field0.offset
    if (remaining <= 0) return -1
    for (index in start until size) {
        if (remaining == 0) return index
        remaining -= this[index].musicCodeUnits()
        if (remaining < 0) break
    }
    return -1
}
