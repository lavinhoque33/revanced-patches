/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.OfflineWatchMetadata
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.MethodRef

private const val REPLY = "${DOWNLOADS_PACKAGE}OfflineWatchMetadata\$Reply;"
private const val CANCELLATION = "${DOWNLOADS_PACKAGE}OfflineWatchMetadata\$TransportCancellation;"
private const val READ = "rvxReadWatchMetadata"
private const val START = "rvxStartWatchMetadata"
private const val FETCH = "rvxFetchWatchMetadata"

private data class WatchNativeTransport(
    val type: String, val start: String, val dispatch: String, val factory: String, val future: String,
    val contextName: String, val contextType: String, val packerName: String, val packerType: String,
    val serviceName: String, val serviceFieldType: String, val serviceType: String, val senderName: String,
    val senderType: String, val raw: MethodRef, val rawFlagOwner: String? = null, val extraContext: String? = null,
)

/** Use authenticated stock request construction, but do not publish into the native Watch-next queue cache. */
internal fun PatchRuntime.prepareSavedWatchTransport(watch: SavedWatchAbi, command: String): () -> Unit {
    val abi = when (manifest.versionName) {
        "9.50.51" -> WatchNativeTransport("Laijk;", "l", "n", "i", "Laagc;", "c", DOWNLOAD_OBJECT, "e", DOWNLOAD_OBJECT,
            "a", DOWNLOAD_OBJECT, "Lwxw;", "c", "Lwxu;", MethodRef("Lwqn;", "e", "(Lwot;Laagd;Lwos;)V"), "Lwnd;")
        "9.45.51" -> WatchNativeTransport("Lahzu;", "l", "n", "i", "Lzzy;", "c", DOWNLOAD_OBJECT, "e", DOWNLOAD_OBJECT,
            "a", DOWNLOAD_OBJECT, "Lwva;", "c", "Lwuy;", MethodRef("Lwns;", "e", "(Lwmf;Lzzz;Lwme;)V"), "Lwks;")
        "9.40.51" -> WatchNativeTransport("Lawzr;", "p", "r", "m", "Lzuz;", "b", DOWNLOAD_OBJECT, "a", DOWNLOAD_OBJECT,
            "d", DOWNLOAD_OBJECT, "Lwpw;", "c", "Lwpu;", MethodRef("Lwio;", "e", "(Lwgz;Lzva;Lwgy;)V"), "Lwfj;")
        "9.15.51" -> WatchNativeTransport("Lazua;", "f", "e", "a", "Lavxw;", "a", "Laiue;", "c", "Laqct;",
            "b", "Laqcr;", "Laqcr;", "a", "Laqcp;", MethodRef("Laplg;", "f", "(Lapim;Lavxx;Lapil;)V"),
            extraContext = "Lazkw;")
        "8.30.54" -> WatchNativeTransport("Lawpe;", "g", "e", "f", "Lastx;", "a", "Lagxv;", "c", "Lantg;",
            "b", "Lante;", "Lante;", "a", "Lantc;", MethodRef("Landb;", "f", "(Lanbe;Lasty;Lanbd;)V"))
        "8.28.54" -> WatchNativeTransport("Lawgr;", "g", "e", "f", "Lasmk;", "a", "Laguw;", "c", "Lanms;",
            "b", "Lanmq;", "Lanmq;", "a", "Lanmo;", MethodRef("Lamwp;", "f", "(Lamuu;Lasml;Lamut;)V"))
        "8.12.54" -> WatchNativeTransport("Lauef;", "g", "e", "f", "Laqma;", "a", "Lafjm;", "c", "Lalqg;",
            "b", "Lalqf;", "Lalqf;", "a", "Lalqd;", MethodRef("Lalak;", "f", "(Lakyp;Laqmb;Lakyo;)V"))
        else -> error("Unknown Music Watch metadata transport ${manifest.versionName}")
    }
    val transport = klass(abi.type)
    val host = klass(watch.host)
    val start = transport.classDef.methods.single {
        it.name == abi.start && it.parameterTypes.size == 3 && it.parameterTypes.first() == watch.request && it.returnType == "V"
    }
    val next = transport.classDef.methods.single {
        it.name == abi.dispatch && it.parameterTypes.size in 10..11 && it.returnType == "V"
    }
    val redirect = start.instructions.indices.single { start.instructions[it].methodRef == next.ref() }
    val pack = next.instructions.mapNotNull { it.methodRef }.single { it.definingClass == abi.type && it.name == abi.factory }
    val packMethod = transport.watchMethod(pack.name, pack.proto)
    check(packMethod.method.isStatic)
    val context = transport.watchField(abi.contextName, abi.contextType)
    val packer = transport.watchField(abi.packerName, abi.packerType)
    val hostTransport = host.watchField(watch.transportField, abi.type)
    val service = transport.watchField(abi.serviceName, abi.serviceFieldType)
    val sender = klass(abi.serviceType).watchField(abi.senderName, abi.senderType)
    val rawFlag = abi.rawFlagOwner?.let { klass(it).watchField("h", "Z") }
    val extra = abi.extraContext?.let { transport.watchField("d", it) }
    val argumentCount = next.parameterTypes.size - 5
    val callback = argumentCount
    check(pack.parameterTypes.size == 2 + argumentCount + 3 + 1 + if (extra == null) 0 else 1)
    val receiver = klass(abi.raw.definingClass)
    val raw = receiver.watchMethod(abi.raw.name, abi.raw.proto).method
    val schedules = raw.instructions.indices.filter { index ->
        val instruction = raw.instructions[index]
        instruction.opcode == Opcode.INVOKE_INTERFACE && instruction.methodRef?.let {
            it.parameterTypes == listOf(it.returnType)
        } == true
    }
    // 9.50 added a third branch that schedules before the callback is copied into its scratch register.
    val scheduleCount = if (manifest.versionName == "9.50.51") 3 else 2
    check(schedules.size == scheduleCount && schedules.all { !raw.instructions[it + 1].opcode!!.isMoveResult })
    val handle = schedules.map { raw.instructions[it].methodRef!!.returnType }.distinct().single()
    val cancel = when (manifest.versionName) {
        "9.50.51" -> "y"
        "9.45.51", "9.40.51" -> "w"
        "9.15.51" -> "x"
        else -> "r"
    }
    klass(handle).watchMethod(cancel, "()V")
    val future = klass(abi.future)
    future.watchMethod("<init>", "()V")
    val builder = klass(watch.builder)
    builder.watchMethod("<init>", "()V")
    val builderCommand = builder.watchField("a", command)
    val build = builder.watchMethod("a", "()${watch.request}")
    val commandDefault = downloadProtoDefault(command)
    val replyType = klass(watch.reply)
    val replyInit = replyType.watchMethod("<init>", "(${watch.proto})V")
    return {
        future.classDef.addInterface(CANCELLATION)
        future.addMethod("rvxCancelMetadataTransport", "($DOWNLOAD_OBJECT)V") {
            param(0).cast(handle).callInterface(handle, cancel, "()V")
            returnVoid()
        }
        val rawFetch = raw.clone("rvxDispatchWatchMetadata")
        for (index in schedules.asReversed()) {
            rawFetch.insertInstructions(index + 1, buildInstructions { moveResult(0, handle) })
        }
        val rawTarget = rawFetch.downloadTarget()
        val handles = rawTarget.points {
            opcode(Opcode.MOVE_RESULT_OBJECT)
        }.all.filter { it.index in schedules.mapIndexed { n, old -> old + n + 1 } }
        val nativeCallback = rawTarget.reserveLocal("rvxMetadataNativeCallback", abi.future)
        rawTarget.before { local(nativeCallback).assign(param(1).cast(abi.future)) }
        handles.forEach { point -> point.captureAs("metadataHandle", handle).after {
            val pending = local(nativeCallback)
            OfflineWatchMetadata.bindTransport(pending.cast(DOWNLOAD_FUTURE), pending.cast(CANCELLATION),
                capture("metadataHandle"))
        } }
        transport.addMethod(READ, next.proto) {
            val p0 = thisObject.field(context).cast(pack.parameterTypes[0])
            val p1 = thisObject.field(packer).cast(pack.parameterTypes[1])
            val args = listOf(p0, p1) + (0 until argumentCount).map { param(it) } +
                (1..3).map { param(callback + 1 + it) } + nullObject + listOfNotNull(extra?.let { thisObject.field(it) })
            val packed = call(packMethod, *args.toTypedArray())
            if (rawFlag != null) packed.cast(rawFlag.definingClass).set(rawFlag, bool(false))
            val lane = thisObject.field(service).cast(abi.serviceType).field(sender).cast(abi.raw.definingClass)
            lane.call(rawTarget, packed, param(callback), nullObject)
            returnVoid()
        }
        val metadataStart = start.clone(START)
        metadataStart.redirectDownloadCall(redirect, MethodRef(abi.type, READ, next.proto))
        val nativeStart = metadataStart.downloadTarget()
        val fetch = transport.addMethod(FETCH, "(${watch.request})$DOWNLOAD_FUTURE") {
            val pending = newInstance(abi.future)
            thisObject.call(nativeStart, param(0), pending, nullObject)
            returnValue(pending.cast(DOWNLOAD_FUTURE))
        }
        host.classDef.addInterface("${DOWNLOADS_PACKAGE}OfflineWatchMetadata\$Host;")
        host.addMethod(FETCH, "([B)$DOWNLOAD_FUTURE") {
            val root = parseDownloadProto(commandDefault, param(0))
            val request = newInstance(watch.builder)
            request.set(builderCommand, root)
            returnValue(thisObject.field(hostTransport).call(fetch, request.call(build)))
        }
        host.addMethod("rvxDecodeWatchMetadata", "($DOWNLOAD_OBJECT)$REPLY") {
            returnValue(newInstance(watch.reply, replyInit.proto, param(0).cast(watch.proto)).cast(REPLY))
        }
    }
}
