/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-08.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.OfflineReplayHooks
import app.morphe.extension.music.patches.downloads.bindings.PlaybackRequestIdentity
import app.morphe.extension.music.patches.downloads.bindings.PlayerFallback
import app.morphe.patches.shared.overrideResult
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.MethodTarget
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.NewField

private const val GATE_EXPERIMENT = 0x02b88604L
private const val PAIR = "Landroid/util/Pair;"
private const val EXECUTOR = "Ljava/util/concurrent/Executor;"
private const val SCHEDULED_EXECUTOR = "Ljava/util/concurrent/ScheduledExecutorService;"
private const val EXCEPTION = "Ljava/lang/Exception;"
private const val UNPLAYABLE_VIDEO = "Unplayable Video"

internal fun PatchRuntime.prepareOfflineReplay(command: String, factory: SavedPlayerFactory): () -> Unit {
    val gate = method("Music saved Watch endpoint gate") {
        returns("V")
        params(command, DOWNLOAD_MAP)
        strings("PPSV", "PPSE", "PPAD", "PPSDST")
        literals(GATE_EXPERIMENT)
    }
    val literal = gate.points { literal(GATE_EXPERIMENT) }.all.single()
    val cast = literal.previous { opcode(Opcode.CHECK_CAST) }
    val watch = checkNotNull(cast.instruction.typeRef)
    val flag = literal.next {
        where { methodRef?.let { it.returnType == "Z" && it.parameterTypes in
            listOf(listOf("J", "Z"), listOf("I", "J", "Z")) } == true }
    }.next { opcode(Opcode.MOVE_RESULT) }
    val watchId = gate.method.instructions.drop(literal.index).firstNotNullOf { instruction ->
        instruction.fieldRef?.takeIf { it.definingClass == watch && it.fieldType == DOWNLOAD_STRING }
    }
    val handler = klass(gate.owner).classDef.methods.single {
        it.returnType == "V" && it.parameterTypes == listOf(command, watch, DOWNLOAD_MAP) &&
            gate.method.instructions.any { instruction -> instruction.methodRef == it.ref() }
    }.downloadTarget()
    val lookup = findReplayLookup()
    val request = lookup.request
    val playerCallback = lookup.callback
    val requestClass = klass(request)
    val requestCalls = lookup.target.method.instructions.mapNotNull { it.methodRef }.filter {
        it.definingClass == request && it.parameterTypes.isEmpty()
    }
    val id = requestCalls.first { it.returnType == DOWNLOAD_STRING }
    val offline = requestCalls.first { it.returnType == "Z" }
    val callback = lookup.target.method.instructions.mapNotNull { it.methodRef }.filter {
        it.definingClass == playerCallback
    }
    val success = callback.distinct().single { it.proto == "($DOWNLOAD_OBJECT$DOWNLOAD_OBJECT)V" }
    val fail = callback.distinct().single { it.proto == "($DOWNLOAD_OBJECT$EXCEPTION)V" }
    val requestCommand = requestClass.classDef.instanceFields.single { it.fieldType == command }.ref
    val reply = bytecode.classes.asSequence().flatMap { it.methods.asSequence() }.filter {
        it.returnType == DOWNLOAD_FUTURE && it.parameterTypes.size == 4 && it.parameterTypes.first() == request &&
            it.parameterTypes[2] == DOWNLOAD_LIST && it.parameterTypes[3].startsWith('L')
    }.map { it.parameterTypes[3] }.distinct().single()
    val replyInit = klass(reply).classDef.methods.single { it.name == "<init>" && it.parameterTypes.size == 1 }
    val watchAbi = savedWatchAbi(checkNotNull(manifest.versionName))
    check(watchAbi.request == request && watchAbi.reply == reply)
    val watchReply = prepareSavedWatchReply(watchAbi)
    val watchMetadata = prepareSavedWatchTransport(watchAbi, command)
    val watchTabs = prepareSavedWatchTabs(watchAbi, command)
    val watchReconnect = prepareReconnectSurfaces(watchAbi, command)
    val watchReaction = prepareSavedWatchReaction(watchAbi)
    val shuffle = prepareSavedShuffle(watchAbi, id)
    val shuffleRequest = prepareShuffleRequestBinding(handler, command, request)
    val navigation = prepareNavigationFallback(request)
    val sheet = prepareOfflinePlaybackSheet()
    val replyProto = downloadProtoDefault(replyInit.parameterTypes.single())
    val next = method("Music deferred offline Watch-next") {
        returns(DOWNLOAD_FUTURE)
        params(request, "Z")
        custom {
            !isStatic && instructions.filterNot { it.opcode?.name?.startsWith("CONST") == true }.map { it.opcode } ==
                listOf(
                Opcode.NEW_INSTANCE, Opcode.INVOKE_DIRECT, Opcode.IGET_OBJECT, Opcode.INVOKE_STATIC,
                Opcode.MOVE_RESULT_OBJECT, Opcode.RETURN_OBJECT,
            ) && instructions.any { it.fieldRef?.fieldType == SCHEDULED_EXECUTOR }
        }
    }.also { it.method }
    val installTransport = prepareReplayTransport(request, offline.name, reply)

    return {
        val watchPayload = gate.reserveLocal("savedWatchEndpoint", watch)
        cast.captureAs("watch", watch).after { local(watchPayload).assign(capture("watch")) }
        flag.captureAs("stockWatchFlag", "Z").after {
            OfflineReplayHooks.noteGateFlag(capture("stockWatchFlag"))
            val payload = local(watchPayload)
            whenTrue(OfflineReplayHooks.holdsForGate(param(0), payload.field(watchId))) {
                thisObject.call(handler, param(0), payload, param(1))
                returnVoid()
            }
        }
        requestClass.classDef.addInterface("${DOWNLOADS_PACKAGE}PlayerFallback\$Request;")
        requestClass.addMethod("rvxVideoId", "()$DOWNLOAD_STRING") {
            returnValue(thisObject.callVirtual(request, id.name, id.proto))
        }
        requestClass.addMethod("rvxPlayerResponse", "([B)$DOWNLOAD_OBJECT") { returnValue(factory.create(this, param(0))) }
        requestClass.addMethod("rvxCancelPlayer", "($DOWNLOAD_OBJECT)V") {
            val cause = newInstance("Ljava/util/concurrent/CancellationException;", "()V")
            param(0).cast(playerCallback).callInterface(playerCallback, fail.name, fail.proto, nullObject, cause)
            returnVoid()
        }
        lookup.target.before {
            // A fused lookup holds its request and callback in fields of the task.
            val input = lookup.requestField?.let { thisObject.field(it) } ?: param(0)
            val sink = lookup.callbackField?.let { thisObject.field(it) } ?: param(1)
            val videoId = input.callVirtual(request, id.name, id.proto)
            val localLane = PlayerFallback.offlineLane(input, input.callVirtual(request, offline.name, offline.proto))
            val bytes = OfflineReplayHooks.storedForPlayer(videoId, localLane)
            whenNotNull(bytes) {
                val saved = OfflineReplayHooks.finishPlayer(factory.create(this, bytes), videoId)
                whenNotNull(saved) {
                    PlayerFallback.markLocalPlayer(saved, PlayerFallback.localPlayerOwner(input))
                    sink.callInterface(playerCallback, success.name, success.proto, nullObject, saved)
                    returnVoid()
                }
            }
            whenTrue(PlayerFallback.rejectPlayer(input, sink)) { returnVoid() }
        }
        requestClass.classDef.addInterface("${DOWNLOADS_PACKAGE}OfflineReplay\$NextRequest;")
        requestClass.addMethod("rvxCommand", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(requestCommand)) }
        requestClass.addMethod("rvxNextResponse", "([BZ$DOWNLOAD_OBJECT)$DOWNLOAD_OBJECT") {
            val response = newInstance(reply, replyInit.proto, parseDownloadProto(replyProto, param(0)))
            response.set(shuffle.marker, param(1))
            response.set(shuffle.token, param(2))
            response.callVirtual(reply, LOCAL_WATCH_REQUEST, "($DOWNLOAD_OBJECT)V", thisObject)
            returnValue(response)
        }
        next.before {
            val future = OfflineReplayHooks.localNext(param(0))
            whenNotNull(future) { returnValue(future) }
        }
        next.after { result.assign(OfflineReplayHooks.wrapNext(param(0), result)) }
        installTransport()
        shuffle.install()
        shuffleRequest()
        watchReply()
        watchMetadata()
        watchTabs()
        watchReconnect?.invoke()
        watchReaction()
        navigation()
        sheet()
    }
}

/**
 * The player lookup: a method of the request and its callback, or, where R8 fused it into the task its executor
 * runs (9.50), the `run` of that task and the fields of it that hold the request and the callback.
 */
private class ReplayLookup(
    val target: MethodTarget,
    val request: String,
    val callback: String,
    val requestField: FieldRef? = null,
    val callbackField: FieldRef? = null,
)

private fun PatchRuntime.findReplayLookup(): ReplayLookup {
    val direct = methods("Music offline player lookup") {
        returns("V")
        strings(UNPLAYABLE_VIDEO)
        custom { !isStatic && parameterTypes.size == 2 && parameterTypes.all { it.startsWith('L') } }
    }.all.singleOrNull()
    if (direct != null) return ReplayLookup(direct, direct.parameterTypes[0], direct.parameterTypes[1])

    val task = method("Music fused offline player lookup") {
        name("run")
        returns("V")
        params()
        strings(UNPLAYABLE_VIDEO)
    }
    val code = task.method.instructions
    val callbackType = code.filter { it.opcode == Opcode.INVOKE_INTERFACE }.mapNotNull { it.methodRef }
        .filter { it.returnType == "V" && it.parameterTypes == listOf(DOWNLOAD_OBJECT, EXCEPTION) }
        .map { it.definingClass }.distinct().single()
    val fields = klass(task.owner).classDef.instanceFields
    val callback = fields.single {
        it.fieldType == callbackType || bytecode.findClass(it.fieldType)?.interfaces?.contains(callbackType) == true
    }
    fun answers(type: String, returnType: String) = code.any { step ->
        step.methodRef?.let {
            it.definingClass == type && it.parameterTypes.isEmpty() && it.returnType == returnType
        } == true
    }
    val request = fields.single {
        it != callback && answers(it.fieldType, "Z") && answers(it.fieldType, DOWNLOAD_STRING)
    }
    return ReplayLookup(task, request.fieldType, callbackType, request.ref, callback.ref)
}

/** Pin the changing packer and Watch-next envelope; follow their calls for the actual entry methods. */
private data class Transport(
    val selector: String, val packed: String, val packer: String, val pack: String,
    val nextOwner: String, val next: String, val onlyNext: String,
)

private fun PatchRuntime.prepareReplayTransport(request: String, offline: String, reply: String): () -> Unit {
    val abi = when (manifest.versionName) {
        "9.50.51" -> Transport("Labyr;", "Lacaz;", "Ladbc;", "i", "Laijk;", "m", "j")
        "9.45.51" -> Transport("Labri;", "Labtn;", "Lacst;", "i", "Lahzu;", "m", "j")
        "9.40.51" -> Transport("Labli;", "Labnk;", "Lacmb;", "g", "Lawzr;", "q", "n")
        "9.15.51" -> Transport("Lazpj;", "Lazvg;", "Lazqv;", "e", "Lazua;", "b", "c")
        "8.30.54" -> Transport("", "Lawrf;", "Lawlq;", "h", "Lawpe;", "b", "c")
        "8.28.54" -> Transport("", "Lawis;", "Lawdd;", "h", "Lawgr;", "b", "c")
        "8.12.54" -> Transport("", "Laugf;", "Lauar;", "g", "Lauef;", "b", "c")
        else -> error("Unsupported Music Watch transport ${manifest.versionName}")
    }
    val selector = method("Music paired playback selector") {
        returns(DOWNLOAD_FUTURE)
        custom {
            parameterTypes.size == 5 && parameterTypes.take(3) == listOf(request, DOWNLOAD_STRING, "I") &&
                instructions.any { it.methodRef?.let { ref -> ref.definingClass == request && ref.name == offline } == true }
        }
    }.owner
    val paired = klass(selector).classDef.methods.single {
        it.returnType == PAIR && it.parameterTypes.size == 4 && it.parameterTypes.first() == request
    }
    val pairRef = paired.instructions.mapNotNull { it.methodRef }.single {
        it.definingClass != selector && it.parameterTypes == paired.parameterTypes && it.returnType == PAIR
    }
    val delegate = klass(pairRef.definingClass).classDef
    val pair = checkNotNull(delegate.method(pairRef.name, pairRef.proto)).downloadTarget()
    val packed = delegate.methods.single {
        it.parameterTypes == paired.parameterTypes && it.returnType == abi.packed
    }.downloadTarget()
    val packer = klass(abi.packer).classDef
    val pack = checkNotNull(packer.method(abi.pack, "($DOWNLOAD_FUTURE$DOWNLOAD_FUTURE)${abi.packed}")).downloadTarget()
    check(pack.method.isStatic)
    val copy = packer.methods.single {
        it.parameterTypes.size == 3 && it.parameterTypes.take(2) == listOf(reply, request) && it.returnType == request
    }.downloadTarget()
    val regular = delegate.methods.single {
        it.returnType == DOWNLOAD_FUTURE && it.parameterTypes.size == 5 &&
            it.parameterTypes.take(3) == listOf(request, DOWNLOAD_STRING, "I")
    }
    // 9.50 appended an integer flag to the URL producer, and its normal path calls the producer twice.
    val producerArity = if (manifest.versionName == "9.50.51") 8 else 7
    val producer = regular.instructions.mapNotNull { it.methodRef }.distinct().single {
        it.returnType == DOWNLOAD_FUTURE && it.parameterTypes.size == producerArity &&
            it.parameterTypes.first() == request
    }
    val producerClass = klass(producer.definingClass).classDef
    val scalar = producerClass.methods.filter {
        it.returnType == DOWNLOAD_FUTURE && it.parameterTypes.firstOrNull() == request &&
            it.parameterTypes.size in setOf(5, producerArity)
    }.map { it.downloadTarget() }
    val networkNext = klass(abi.nextOwner).classDef.methods.filter {
        it.name in setOf(abi.next, abi.onlyNext) && it.returnType == DOWNLOAD_FUTURE &&
            it.parameterTypes.firstOrNull() == request && it.parameterTypes.size in 1..2
    }.map { it.downloadTarget() }
    check(networkNext.size == 2 && scalar.size in 2..3)
    val installPacked = preparePackedPlayback(abi.packed)
    val installOnesie = prepareOnesieTransport()
    val transport = producer.parameterTypes[4]
    val requestParams = paired.parameterTypes[2]
    val prefetch = producerClass.methods.single {
        it.proto == "($request$DOWNLOAD_STRING$EXECUTOR$requestParams)V"
    }.downloadTarget()
    val prepare = method("Music Onesie request preparation") {
        returns("V")
        params(request, requestParams, DOWNLOAD_STRING)
        custom { instructions.any { it.methodRef?.let { ref ->
            ref.returnType == transport && "[B" in ref.parameterTypes
        } == true } }
    }
    val offlineReads = klass(selector).classDef.methods.flatMap { m ->
        if (m.instructionCount == 0) emptyList() else m.downloadTarget().points {
            where { methodRef?.let { it.definingClass == request && it.name == offline && it.proto == "()Z" } == true }
        }.all
    }
    check(offlineReads.size == 13) { "Music playback selector has ${offlineReads.size} offline reads; expected 13" }
    val requestClass = klass(request)
    val origin = FieldRef(request, "rvxRequestOrigin", DOWNLOAD_OBJECT)
    val first = FieldRef(PAIR, "first", DOWNLOAD_OBJECT)
    val second = FieldRef(PAIR, "second", DOWNLOAD_OBJECT)

    return {
        installPacked()
        prefetch.before { whenTrue(PlayerFallback.routeOffline(param(0))) { returnVoid() } }
        prepare.before { whenTrue(PlayerFallback.skipOnesiePreparation(param(0))) { returnVoid() } }
        installOnesie()
        requestClass.classDef.addInterface("${DOWNLOADS_PACKAGE}PlaybackRequestIdentity\$Request;")
        requestClass.classDef.addField(NewField(origin.name, DOWNLOAD_OBJECT, AccessFlags.PRIVATE.toUInt()))
        requestClass.addMethod(origin.name, "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(origin)) }
        requestClass.addMethod(origin.name, "($DOWNLOAD_OBJECT)V") {
            thisObject.set(origin, param(0))
            returnVoid()
        }
        copy.after {
            PlaybackRequestIdentity.inherit(result, param(1))
            PlayerFallback.seedLocalPlayer(param(1), param(0))
        }
        offlineReads.forEach { read ->
            val receiver = read.method.reserveLocal("offlineReplayRequest${read.index}", request)
            read.captureArgumentAs("request", 0, request).before { local(receiver).assign(capture("request")) }
            read.next { opcode(Opcode.MOVE_RESULT) }.overrideResult {
                PlayerFallback.offlineLane(local(receiver), it)
            }
        }
        pair.before {
            val local = PlayerFallback.localPair(param(0))
            whenNotNull(local) { returnValue(local) }
        }
        pair.after { result.assign(PlayerFallback.wrapPair(param(0), result)) }
        packed.before {
            val local = PlayerFallback.localPair(param(0))
            whenNotNull(local) {
                returnValue(call(pack, local.field(first).cast(DOWNLOAD_FUTURE), local.field(second).cast(DOWNLOAD_FUTURE)))
            }
        }
        packed.after { result.assign(PlayerFallback.wrapPacked(param(0), result).cast(abi.packed)) }
        scalar.forEach { m ->
            m.before {
                val local = PlayerFallback.localPlayer(param(0))
                whenNotNull(local) { returnValue(local) }
            }
            m.after { result.assign(PlayerFallback.wrapPlayer(param(0), result)) }
        }
        networkNext.forEach { m ->
            m.before {
                val local = OfflineReplayHooks.localNext(param(0))
                whenNotNull(local) { returnValue(local) }
            }
            m.after { result.assign(OfflineReplayHooks.wrapNext(param(0), result)) }
        }
    }
}
