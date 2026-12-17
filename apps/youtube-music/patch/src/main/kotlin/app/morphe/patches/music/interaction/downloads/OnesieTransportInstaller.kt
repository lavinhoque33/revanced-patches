/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-14.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
@file:OptIn(ExperimentalUnsignedTypes::class)

package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.OnesieFallback
import app.reseam.patch.ClassTarget
import app.reseam.patch.MethodLocal
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.jumps
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.CatchHandler
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.NewField
import app.reseam.patch.types.NewMethod
import app.reseam.patch.types.TryItem

private const val EXCEPTION = "Ljava/lang/Exception;"
private const val THROWABLE = "Ljava/lang/Throwable;"
private const val ATOMIC = "Ljava/util/concurrent/atomic/AtomicBoolean;"
private const val FUTURE = "Ljava/util/concurrent/Future;"
private const val NETWORK = "Lorg/chromium/net/NetworkException;"
private const val CONTROLLER = "${DOWNLOADS_PACKAGE}OnesieFallback\$Controller;"
private const val FETCH = "${DOWNLOADS_PACKAGE}OnesieFallback\$Fetch;"

private data class Reader(val reader: String, val owner: String, val owners: Int)

private data class NetFetch(
    val factory: String, val task: String, val callback: String, val clock: String, val watchdog: String,
)

private data class OnesieTransportAbi(
    val controller: String, val source: String, val sourceFactory: String, val completer: String,
    val fail: String, val emit: String, val close: String, val start: String,
    val gate: String, val closed: String, val cancelled: String, val error: String,
    val fallback: String, val service: String, val request: String,
    val converter: String, val errorType: String, val requestBase: String, val forward: String,
    val reader: Reader, val netFetch: NetFetch? = null,
    val future: String = "n", val completion: String = "m", val atomicGate: Boolean = true,
    val fallbackMethod: String = "c",
)

internal fun PatchRuntime.prepareOnesieTransport(): () -> Unit {
    val abi = when (val version = manifest.versionName) {
        "9.50.51" -> OnesieTransportAbi("Lytc;", "Lytm;", "Lolu;", "Lyta;", "a", "p", "g", "n",
            "L", "O", "k", "P", "Lyuh;", "Ltgd;", "Lwon;", "Lszn;", "Lton;", "Ltmw;", "A",
            Reader("Lyvd;", "Lyve;", 1), NetFetch("Lyrx;", "Lyrw;", "Lyrv;", "i", "p"), "h", "G",
            fallbackMethod = "d")
        "9.45.51" -> OnesieTransportAbi("Lyqo;", "Lyqy;", "Lonz;", "Lyqm;", "a", "l", "d", "j",
            "I", "K", "j", "L", "Lyrp;", "Lteq;", "Lwlz;", "Ltvq;", "Ltmw;", "Ltlf;", "y",
            Reader("Lysn;", "Lyso;", 1), NetFetch("Lyph;", "Lypg;", "Lypf;", "k", "s"), "h", "D")
        "9.40.51" -> OnesieTransportAbi("Lylw;", "Lymj;", "Lonr;", "Lylu;", "a", "w", "e", "s",
            "W", "X", "r", "Y", "Lynv;", "Ltdf;", "Lwgt;", "Lsxk;", "Ltlh;", "Ltjq;", "y",
            Reader("Lypc;", "Lypd;", 2), NetFetch("Lykk;", "Lykj;", "Lyki;", "j", "q"))
        "9.15.51" -> OnesieTransportAbi("Latry;", "Latsu;", "Latrl;", "Latrw;", "hs", "v", "e", "r",
            "W", "X", "q", "Y", "Latvg;", "Laiza;", "Laphq;", "Lajal;", "Lajlb;", "Lajjf;", "z",
            Reader("Latxa;", "Latxb;", 2))
        "8.30.54" -> OnesieTransportAbi("Laqqe;", "Laqra;", "Laqpt;", "Laqqc;", "gM", "x", "f", "t",
            "X", "Y", "q", "Z", "Laqtn;", "Lahcp;", "Lanau;", "Lahec;", "Lahnb;", "Lahlh;", "t",
            Reader("Laqvd;", "Laqve;", 2))
        "8.28.54" -> OnesieTransportAbi("Laqiw;", "Laqjs;", "Laqil;", "Laqiu;", "gH", "x", "f", "t",
            "X", "Y", "q", "Z", "Laqmf;", "Lagzq;", "Lamuk;", "Lahbd;", "Lahkc;", "Lahii;", "t",
            Reader("Laqnv;", "Laqnw;", 2))
        "8.12.54" -> OnesieTransportAbi("Laoku;", "Laolv;", "Laokj;", "Laoks;", "fV", "g", "f", "s",
            "u", "V", "q", "D", "Laooh;", "Lafog;", "Lakyg;", "Lafpu;", "Lafyr;", "Lafwu;", "t",
            Reader("Laopp;", "Laopq;", 1), atomicGate = false)
        else -> error("Unsupported Music Onesie transport $version")
    }
    val controller = klass(abi.controller)
    val start = controller.watchMethod(abi.start, "()V")
    val installController = prepareOnesieController(controller, abi)
    val installSource = prepareOnesieSource(abi)
    val installReader = prepareOnesieReader(start, abi.reader)
    val installFetch = abi.netFetch?.let { prepareOnesieNetFetch(start, it) }
    val fallback = klass(abi.fallback)
        .watchMethod(abi.fallbackMethod, "(${abi.service}$DOWNLOAD_STRING${abi.request}$EXCEPTION)V")
    val convert = klass(abi.converter).classDef.methods.single {
        it.isStatic && it.proto == "($THROWABLE)${abi.errorType}"
    }.downloadTarget()
    val forward = klass(abi.requestBase).watchMethod(abi.forward, "(${abi.errorType})V")
    check(!fallback.method.isStatic && !forward.method.isStatic)

    return {
        installController()
        installSource()
        fallback.before {
            whenTrue(OnesieFallback.disconnected()) {
                param(2).call(forward, call(convert, param(3)))
                returnVoid()
            }
        }
        val startingController = start.reserveLocal("onesieStartingController", abi.controller)
        start.before { local(startingController).assign(thisObject) }
        installReader(startingController)
        installFetch?.invoke(startingController)
    }
}

private fun PatchRuntime.prepareOnesieController(controller: ClassTarget, abi: OnesieTransportAbi): () -> Unit {
    val gate = controller.onesieField(abi.gate, if (abi.atomicGate) ATOMIC else "Z")
    val closed = controller.onesieField(abi.closed, "Z")
    val cancelled = controller.onesieField(abi.cancelled, ATOMIC)
    val error = controller.onesieField(abi.error, "Z")
    val future = controller.onesieField(abi.future, DOWNLOAD_FUTURE)
    val completer = controller.onesieField(abi.completion, abi.completer)
    val fail = klass(abi.completer).watchMethod(abi.fail, "($THROWABLE)V")
    val emit = controller.watchMethod(abi.emit, "($EXCEPTION)V")
    val close = controller.watchMethod(abi.close, "()V")

    return {
        controller.classDef.addInterface(CONTROLLER)
        val claim = controller.addMethod("rvxTryClaimFailure", "()Z", AccessFlags.PRIVATE) {
            whenTrue(thisObject.field(closed)) { returnFalse() }
            whenTrue(thisObject.field(cancelled).callVirtual(ATOMIC, "get", "()Z")) { returnFalse() }
            whenTrue(thisObject.field(future).callInterface(FUTURE, "isDone", "()Z")) { returnFalse() }
            val response = thisObject.field(gate)
            if (abi.atomicGate) {
                whenFalse(response.callVirtual(ATOMIC, "compareAndSet", "(ZZ)Z", bool(false), bool(true))) {
                    returnFalse()
                }
            } else {
                whenTrue(response) { returnFalse() }
                thisObject.set(gate, bool(true))
            }
            thisObject.set(error, bool(true))
            returnTrue()
        }
        // Unlock before either result can run subscribers. The catch-all covers the native claim, not monitor-enter.
        controller.classDef.addMethod(NewMethod(
            "rvxClaimFailure", "()Z", AccessFlags.PUBLIC.toUInt(), 2u, 1u, 1u,
            buildInstructions {
                reg1(Opcode.MONITOR_ENTER, 1)
                invokeDirect(controller.descriptor, claim.name, claim.proto, 1)
                moveResult(0, "Z")
                reg1(Opcode.MONITOR_EXIT, 1)
                returnValue(0)
                moveException(0)
                reg1(Opcode.MONITOR_EXIT, 1)
                throwValue(0)
            }, listOf(TryItem(1u, 4u, 0u)), listOf(CatchHandler(emptyList(), 7u)),
        ))
        controller.addMethod("rvxFailureLive", "()Z") {
            whenTrue(thisObject.field(closed)) { returnFalse() }
            whenTrue(thisObject.field(cancelled).callVirtual(ATOMIC, "get", "()Z")) { returnFalse() }
            whenTrue(thisObject.field(future).callInterface(FUTURE, "isCancelled", "()Z")) { returnFalse() }
            returnTrue()
        }
        controller.addMethod("rvxFailFuture", "($EXCEPTION)V") {
            thisObject.field(completer).call(fail, param(0))
            returnVoid()
        }
        controller.addMethod("rvxFailPacked", "($EXCEPTION)V") {
            thisObject.call(emit, param(0))
            returnVoid()
        }
        controller.addMethod("rvxCloseFailure", "()V") {
            thisObject.call(close)
            returnVoid()
        }
    }
}

private fun PatchRuntime.prepareOnesieSource(abi: OnesieTransportAbi): () -> Unit {
    val source = klass(abi.source)
    val ownerField = source.onesieOwnerRef()
    val factory = klass(abi.sourceFactory).classDef.methods.single { method ->
        method.instructions.any { it.isOnesieConstructor(source.descriptor) }
    }.downloadTarget()
    val constructed = factory.onesieConstructors(source.descriptor).single()
    val owner = factory.points {
        where { (opcode == Opcode.CHECK_CAST && typeRef == abi.controller) ||
            (opcode == Opcode.IGET_OBJECT && fieldRef?.fieldType == abi.controller) }
    }.all.last { it.index < constructed.index }.captureAs("onesieController", abi.controller)
    val retry = source.classDef.methods.single {
        it.name == "b" && it.parameterTypes.size == 1 && it.returnType == "J"
    }.downloadTarget()
    val network = retry.point("Onesie open network failure") { opcode(Opcode.INSTANCE_OF); type(NETWORK) }
    val handler = retry.points { opcode(Opcode.MOVE_EXCEPTION) }.all.last { it.index < network.index }
    val guard = retry.points { opcode(Opcode.IF_EQZ) }.all.single { it.index == network.index + 1 }
    check(guard.instruction.regA == network.instruction.regA)
    val throwIndex = checkNotNull(retry.method.jumps(guard.index)?.branch)
    val rethrow = retry.points { opcode(Opcode.THROW) }.all.single { it.index == throwIndex }
    check(rethrow.instruction.regA == handler.instruction.regA)
    val failure = handler.captureAs("onesieOpenFailure", EXCEPTION)

    return {
        source.addOnesieOwnerField(ownerField)
        val controller = factory.reserveLocal("onesieSourceController", abi.controller)
        owner.after { local(controller).assign(capture("onesieController")) }
        constructed.captureArgumentAs("onesieSource", 0, source.descriptor).after {
            capture("onesieSource").set(ownerField, local(controller))
        }
        val caught = retry.reserveLocal("onesieOpenException", EXCEPTION)
        failure.after { local(caught).assign(capture("onesieOpenFailure")) }
        // Keep the non-network edge and rethrow the same IOException through stock cleanup on takeover.
        guard.after {
            whenTrue(OnesieFallback.failed(thisObject.field(ownerField), local(caught))) { jumpTo(rethrow) }
        }
    }
}

private fun PatchRuntime.prepareOnesieReader(start: MethodTarget, abi: Reader): (MethodLocal) -> Unit {
    val owner = klass(abi.owner)
    val ownerField = owner.onesieOwnerRef()
    val owners = start.onesieConstructors(abi.owner)
    check(owners.size == abi.owners)
    val reader = klass(abi.reader)
    val readerOwner = reader.onesieField("a", abi.owner)
    val run = reader.watchMethod("run", "()V")
    val ioError = run.point("Onesie read error") { string("IO error ") }
    val handler = run.points { opcode(Opcode.MOVE_EXCEPTION) }.all.last { it.index < ioError.index }
        .captureAs("onesieReadFailure", EXCEPTION)
    val notify = ioError.next {
        opcode(Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE, Opcode.INVOKE_INTERFACE, Opcode.INVOKE_INTERFACE_RANGE)
        where { methodRef?.proto == "($EXCEPTION)V" }
    }
    val cleanup = notify.next { opcode(Opcode.IGET_OBJECT); where { fieldRef == readerOwner } }

    return { controller ->
        owner.addOnesieOwnerField(ownerField)
        owners.forEach { construct ->
            construct.captureArgumentAs("onesieReaderOwner", 0, abi.owner).after {
                capture("onesieReaderOwner").set(ownerField, local(controller))
            }
        }
        val networkCause = reader.addOnesieNetworkCause()
        handler.after {
            val failure = capture("onesieReadFailure")
            whenTrue(call(networkCause, failure)) {
                val transportOwner = thisObject.field(readerOwner).field(ownerField)
                whenTrue(OnesieFallback.failed(transportOwner, failure)) { jumpTo(cleanup) }
            }
        }
    }
}

/** Inspect the causal chain without losing the original I/O exception or spinning on a cyclic cause. */
private fun ClassTarget.addOnesieNetworkCause() = classDef.addMethod(NewMethod(
    "rvxHasNetworkCause", "($THROWABLE)Z", (AccessFlags.PRIVATE or AccessFlags.STATIC).toUInt(), 4u, 1u, 1u,
    buildInstructions {
        move(0, 3, THROWABLE)
        constInt(1, 16)
        instanceOf(2, 0, NETWORK) // +3
        ifNez(2, 12) // return at +17
        literal(Opcode.ADD_INT_LIT8, 1, -1, 1)
        ifEqz(1, 8)
        invokeVirtual(THROWABLE, "getCause", "()$THROWABLE", 0)
        moveResult(0, THROWABLE)
        ifNez(0, -12)
        returnValue(2)
    }, emptyList(), emptyList(),
)).downloadTarget()

private fun PatchRuntime.prepareOnesieNetFetch(start: MethodTarget, abi: NetFetch): (MethodLocal) -> Unit {
    val factory = klass(abi.factory)
    val task = klass(abi.task)
    val factoryOwner = factory.onesieOwnerRef()
    val taskOwner = task.onesieOwnerRef()
    val startFactory = start.onesieConstructors(abi.factory).single()
    val startTask = factory.classDef.methods.single { it.name == "startFetchTask" }.downloadTarget()
    val constructTask = startTask.onesieConstructors(abi.task).single()
    val callback = klass(abi.callback)
    val cronet = "Lorg/chromium/net/"
    val failed = callback.watchMethod(
        "onFailed", "(${cronet}UrlRequest;${cronet}UrlResponseInfo;${cronet}CronetException;)V",
    )
    val callbackTask = callback.onesieField("a", abi.task)
    val taskRead = failed.point("Onesie NetFetch task") { opcode(Opcode.IGET_OBJECT); where { fieldRef == callbackTask } }
        .captureAs("onesieFetchTask", abi.task)
    val clockRead = failed.point("Onesie NetFetch live failure") {
        opcode(Opcode.IGET_OBJECT)
        where { fieldRef?.let { it.definingClass == abi.task && it.name == abi.clock } == true }
    }
    check(taskRead.index == 0 && clockRead.instruction.regB == taskRead.instruction.regA)
    val watchdog = task.classDef.instanceFields.single { it.name == abi.watchdog }.ref
    val stop = klass(watchdog.fieldType).watchMethod("d", "()V")
    val cancel = task.watchMethod("cancel", "()V")

    return { controller ->
        factory.addOnesieOwnerField(factoryOwner)
        task.addOnesieOwnerField(taskOwner)
        task.classDef.addInterface(FETCH)
        task.addMethod("rvxController", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(taskOwner)) }
        task.addMethod("rvxCancelFetch", "()V") {
            thisObject.field(watchdog).call(stop)
            thisObject.call(cancel)
            returnVoid()
        }
        startFactory.captureArgumentAs("onesieFetchFactory", 0, abi.factory).after {
            capture("onesieFetchFactory").set(factoryOwner, local(controller))
        }
        val retained = startTask.reserveLocal("onesieFetchOwner", DOWNLOAD_OBJECT)
        startTask.before { local(retained).assign(thisObject.field(factoryOwner)) }
        constructTask.captureArgumentAs("onesieConstructedTask", 0, abi.task).after {
            capture("onesieConstructedTask").set(taskOwner, local(retained))
        }
        val active = failed.reserveLocal("onesieFailedTask", abi.task)
        taskRead.after { local(active).assign(capture("onesieFetchTask")) }
        clockRead.after {
            val failure = param(2)
            whenInstanceOf(failure, NETWORK) {
                whenTrue(OnesieFallback.failedFetch(local(active), failure)) { returnVoid() }
            }
        }
    }
}

private fun MethodTarget.onesieConstructors(type: String) = points { where { isOnesieConstructor(type) } }.all

private fun app.reseam.patch.types.Instruction.isOnesieConstructor(type: String) =
    (opcode == Opcode.INVOKE_DIRECT || opcode == Opcode.INVOKE_DIRECT_RANGE) &&
        methodRef?.let { it.definingClass == type && it.name == "<init>" } == true

private fun ClassTarget.onesieField(name: String, type: String) = classDef.instanceFields.single {
    it.name == name && it.fieldType == type
}.ref

private fun ClassTarget.onesieOwnerRef() = FieldRef(descriptor, "rvxController", DOWNLOAD_OBJECT)

private fun ClassTarget.addOnesieOwnerField(field: FieldRef) {
    classDef.addField(NewField(field.name, field.fieldType, AccessFlags.PUBLIC.toUInt()))
}
