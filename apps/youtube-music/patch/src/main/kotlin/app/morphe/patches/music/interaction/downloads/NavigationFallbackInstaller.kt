/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.PlaybackRequestIdentity
import app.morphe.extension.music.patches.downloads.bindings.PlayerFallback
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
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef

private const val ENUM = "Ljava/lang/Enum;"
private const val OFFLINE_QUEUE_ROW = "${DOWNLOADS_PACKAGE}PlayerFallback\$QueueRow;"
private data class NavigationSlots(
    val owner: String, val consumer: String, val navigation: String, val kind: String,
    val projection: String, val projectionField: String, val list: String,
    val provider: String, val providerField: String, val get: String, val storage: String,
    val playback: String, val playbackField: String, val requests: String, val requestsField: String,
    val cancel: String, val publisher: String, val stop: String,
    val publisherField: String = "i", val publish: String = "j", val privatePublish: String? = null,
)

internal fun PatchRuntime.prepareNavigationFallback(request: String): () -> Unit {
    val version = manifest.versionName
    val modern = version in setOf("9.50.51", "9.45.51", "9.40.51")
    val abi = when (version) {
        "9.50.51" -> NavigationSlots("Lieq;", "Liem;", "Lacdj;", "Lacdi;", "Lieu;", "e", "e",
            "Laxaw;", "d", "iR", "Labsz;", "Lacff;", "o", "Labyv;", "m", "e", "Lacoh;", "at", "C", "o", "aB")
        "9.45.51" -> NavigationSlots("Licy;", "Licu;", "Labvx;", "Labvw;", "Lidc;", "e", "e",
            "Lawug;", "d", "is", "Lablq;", "Labxq;", "o", "Labrl;", "m", "e", "Lacgv;", "ar", "B", "l", "ay")
        "9.40.51" -> NavigationSlots("Lidn;", "Lidj;", "Labpw;", "Labpv;", "Lidr;", "e", "e",
            "Lawgw;", "d", "hX", "Labfq;", "Labrl;", "o", "Labll;", "n", "e", "Lacaj;", "ak")
        "9.15.51" -> NavigationSlots("Loji;", "Loji;", "Lazzm;", "Lazzl;", "Lojp;", "b", "f",
            "Lckoh;", "h", "gG", "Lazbj;", "Lbacw;", "d", "Lazpx;", "p", "d", "Lbazk;", "c")
        "8.30.54" -> NavigationSlots("Lnun;", "Lnun;", "Lawvp;", "Lawvo;", "Lnuu;", "b", "f",
            "Lccoj;", "h", "fY", "Lavvb;", "Lawyy;", "d", "Lawkj;", "p", "d", "Laxsa;", "c")
        "8.28.54" -> NavigationSlots("Lntf;", "Lntf;", "Lawnc;", "Lawnb;", "Lntm;", "b", "f",
            "Lcbua;", "h", "fT", "Lavmq;", "Lawql;", "d", "Lawbw;", "p", "d", "Laxht;", "c")
        "8.12.54" -> NavigationSlots("Lnlq;", "Lnlq;", "Laukp;", "Lauko;", "Lnlx;", "b", "f",
            "Lbzau;", "h", "a", "Latkq;", "Lauob;", "d", "Latzk;", "p", "d", "Laven;", "c", publish = "i")
        else -> error("Unknown Music native queue navigation ABI")
    }
    val owner = klass(abi.owner)
    val consumerClass = klass(abi.consumer)
    val envelope = klass(abi.navigation)
    val nativePlayback = klass(abi.playback)
    val projection = owner.watchField(abi.projectionField, abi.projection)
    val items = klass(abi.projection).watchMethod(abi.list, "()$DOWNLOAD_LIST")
    val provider = owner.watchField(abi.providerField, abi.provider)
    val get = klass(abi.provider).watchMethod(abi.get, "()$DOWNLOAD_OBJECT")
    val index = klass(abi.storage).watchMethod("a", "()I")
    val playback = owner.watchField(abi.playbackField, abi.playback)
    val manager = nativePlayback.watchField(abi.requestsField, abi.requests)
    val managerType = klass(abi.requests)
    val cancel = managerType.watchMethod(abi.cancel, "()V")
    // The request manager keeps its watch-and-playback runner in `g` up to 9.45 and in `f` from 9.50.
    val runnerName = if (version == "9.50.51") "f" else "g"
    val runner = managerType.classDef.instanceFields.single { it.name == runnerName }.ref
    val activeRequest = klass(runner.fieldType).watchField("a", request)
    val rowAccess = when (version) {
        "9.50.51" -> listOf("Labto;", "t", "Labtp;", "m")
        "9.45.51" -> listOf("Labmf;", "t", "Labmg;", "m")
        "9.40.51" -> listOf("Labgf;", "t", "Labgg;", "m")
        "9.15.51" -> listOf("Lazcf;", "t", "Lazcj;", "m")
        "8.30.54" -> listOf("Lavvx;", "s", "Lavwb;", "o")
        "8.28.54" -> listOf("Lavnm;", "s", "Lmzn;", "o")
        else -> listOf("Latlm;", "r", "Lmte;", "n")
    }
    val (rowType, video, stableOwner, stable) = rowAccess
    val rowClass = klass(rowType)
    val videoId = rowClass.watchMethod(video, "()$DOWNLOAD_STRING")
    val stableId = klass(stableOwner)
        .watchMethod(stable, if (modern || version == "9.15.51") "()J" else "()Ljava/lang/Long;")
    val rowRequest = rowClass.classDef.methods.single {
        it.parameterTypes.isEmpty() && it.returnType == request
    }.downloadTarget()
    val paired = method("Music retained queue renderer") { strings("Counterpart renderer absent in response. ") }.owner
    val renderer = klass(paired).classDef.instanceFields.groupingBy { it.fieldType }.eachCount()
        .entries.single { it.value >= 4 }.key
    val rendererDefault = downloadProtoDefault(renderer)
    fun rowContract(type: String): Boolean =
        type == rowType || bytecode.findClass(type)?.interfaces?.any(::rowContract) == true
    val rowFields = bytecode.classes.filter { it.interfaces.any(::rowContract) }.mapNotNull { candidate ->
        val references = candidate.methods.asSequence().filter { it.parameterTypes.isEmpty() && it.returnType == request }
            .flatMap { it.instructions.asSequence() }.mapNotNull { it.fieldRef }
            .filter { it.definingClass == candidate.descriptor && it.fieldType == renderer }.distinct().toList()
        references.singleOrNull()
    }
    check(rowFields.size >= 2) { "Music retained artwork requires both native queue row shapes" }
    val copy = klass(request).classDef.methods.single { it.name == "f" && it.parameterTypes.isEmpty() }.downloadTarget()
    val builder = klass(copy.returnType)
    val position = builder.watchField(if (modern) "k" else "j", "J")
    val pause = builder.watchMethod("f", "(Z)V")
    val build = builder.watchMethod("a", "()$request")
    val jump = klass(abi.kind).classDef.staticFields.single { it.name == "e" && it.fieldType == abi.kind }.ref
    val kind = envelope.watchField("e", abi.kind)
    val init = envelope.classDef.methods.single {
        it.name == "<init>" && it.parameterTypes.size == 4 && it.parameterTypes[0] == abi.kind &&
            it.parameterTypes[1] == request && it.parameterTypes[3] == DOWNLOAD_MAP
    }.ref()
    val dispatch = owner.watchMethod(if (modern) "i" else "d", "(${abi.navigation})V")
    val stop = nativePlayback.watchMethod(abi.stop, if (modern) "(ZI)V" else "()V")
    val publisher = nativePlayback.watchField(abi.publisherField, abi.publisher)
    val publish = klass(abi.publisher).watchMethod(abi.publish, "(Z)V")
    val privatePublish = abi.privatePublish?.let { nativePlayback.watchMethod(it, "(Z)V") }
    // R8 renamed the Kotlin coroutine body `invokeSuspend` of every lambda to `gX` in 9.50.
    val coroutineBody = if (version == "9.50.51") "gX" else "invokeSuspend"
    val consumer = consumerClass.classDef.methods.single {
        if (modern) it.name == coroutineBody && it.parameterTypes == listOf(DOWNLOAD_OBJECT)
        else it.parameterTypes == listOf(abi.navigation) && it.returnType == "V"
    }.downloadTarget()
    val resolve = consumer.points {
        opcode(Opcode.INVOKE_INTERFACE)
        where { methodRef?.let { it.parameterTypes == listOf(abi.navigation) && it.returnType == "I" } == true }
    }.all.single()
    val selected = resolve.next { opcode(Opcode.MOVE_RESULT) }.captureAs("fallbackStockIndex", "I")
    val navRef = FieldRef(abi.navigation, "rvxRecovery", DOWNLOAD_OBJECT)
    val recovery = prepareNativePlayRecovery(abi.playback, get.method.ref())
    val watch = if (modern) prepareModernWatchCommit(abi.owner, abi.consumer, abi.storage, abi.navigation,
        provider, get, index, playback, manager, runner, resolve, request) else null
    return {
        owner.classDef.addInterface("${DOWNLOADS_PACKAGE}PlayerFallback\$Navigator;")
        owner.addMethod("rvxItems", "()$DOWNLOAD_LIST") { returnValue(thisObject.field(projection).call(items)) }
        owner.addMethod("rvxPlayback", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(playback)) }
        owner.addMethod("rvxCurrent", "()I") { returnValue(thisObject.field(provider).call(get).cast(abi.storage).call(index)) }
        owner.addMethod("rvxVideoId", "($DOWNLOAD_OBJECT)$DOWNLOAD_STRING") {
            returnValue(param(0).cast(rowType).call(videoId))
        }
        owner.addMethod("rvxItemId", "($DOWNLOAD_OBJECT)J") {
            val id = param(0).cast(stableOwner).call(stableId)
            returnValue(if (stableId.returnType == "J") id else id.callVirtual("Ljava/lang/Long;", "longValue", "()J"))
        }
        owner.addMethod("rvxOwnsRequest", "($DOWNLOAD_OBJECT)Z") {
            val active = thisObject.field(playback).field(manager).field(runner)
            whenNull(active) { returnFalse() }
            returnValue(PlaybackRequestIdentity.same(active.field(activeRequest), param(0)))
        }
        val cancelLoad = owner.addMethod("rvxCancelLoad", "()V") {
            thisObject.field(playback).field(manager).call(cancel)
            returnVoid()
        }
        owner.addMethod("rvxJump", "(${DOWNLOAD_OBJECT}Z)$DOWNLOAD_OBJECT") {
            val row = param(0).cast(rowType).call(rowRequest)
            whenTrue(param(1)) {
                val cloned = row.call(copy)
                cloned.set(position, long(0L))
                cloned.call(pause, bool(false))
                val time = callStatic("Ljava/lang/Long;", "valueOf", "(J)Ljava/lang/Long;", long(0L))
                val options = callStatic("Ljava/util/Collections;", "singletonMap", "($DOWNLOAD_OBJECT$DOWNLOAD_OBJECT)$DOWNLOAD_MAP",
                    string("avSwitchPlaybackStartTime"), time)
                returnValue(newInstance(abi.navigation, init.proto, staticField(jump), cloned.call(build), nullObject, options))
            }
            returnValue(newInstance(abi.navigation, init.proto, staticField(jump), row, nullObject, nullObject))
        }
        owner.addMethod("rvxDispatch", "($DOWNLOAD_OBJECT)V") {
            thisObject.call(dispatch, param(0).cast(abi.navigation))
            returnVoid()
        }
        val stopped = privatePublish?.let { method -> nativePlayback.addMethod("rvxPublishStopped", "()V") {
            thisObject.call(method, bool(false))
            returnVoid()
        } }
        owner.addMethod("rvxCancelAndStop", "()V") {
            thisObject.call(cancelLoad)
            val player = thisObject.field(playback)
            if (modern) player.call(stop, bool(false), int(1)) else player.call(stop)
            if (stopped != null) player.call(stopped) else player.field(publisher).call(publish, bool(false))
            returnVoid()
        }
        envelope.classDef.addInterface("${DOWNLOADS_PACKAGE}PlayerFallback\$Navigation;")
        envelope.classDef.addField(FieldRefField(navRef))
        envelope.addMethod("rvxRecovery", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(navRef)) }
        envelope.addMethod("rvxRecovery", "($DOWNLOAD_OBJECT)V") { thisObject.set(navRef, param(0)); returnVoid() }
        envelope.addMethod("rvxKind", "()$ENUM") { returnValue(thisObject.field(kind)) }
        val originalCommand = consumer.reserveLocal("rvxFallbackCommand", abi.navigation)
        val currentOwner = consumer.reserveLocal("rvxFallbackNavigationOwner", abi.owner)
        if (modern) {
            val ownerRead = consumer.points { where { opcode == Opcode.IGET_OBJECT && fieldRef?.fieldType == abi.owner } }
                .all.last { it.index < resolve.index }.captureAs("fallbackNavigationOwner", abi.owner)
            ownerRead.after { local(currentOwner).assign(capture("fallbackNavigationOwner")) }
        } else {
            // The legacy consumer is itself the navigator, including 8.12's move-object receiver prologue.
            consumer.before { local(currentOwner).assign(thisObject) }
        }
        resolve.captureArgumentAs("fallbackNativeCommand", 1, abi.navigation).before {
            local(originalCommand).assign(capture("fallbackNativeCommand"))
        }
        selected.after {
            val stock = capture("fallbackStockIndex")
            stock.assign(PlayerFallback.chooseIndex(local(currentOwner), local(originalCommand), stock))
        }
        watch?.invoke(currentOwner, selected)
        dispatch.before { PlayerFallback.navigationStarted(thisObject, param(0)) }
        owner.classDef.methods.filter { it.name == "<init>" }.forEach { it.downloadTarget().after {
            PlayerFallback.captureNavigator(thisObject)
        } }
        rowFields.forEach { field ->
            val row = klass(field.definingClass)
            val declaration = row.classDef.instanceFields.single { it.ref == field }
            row.classDef.setFieldAccessFlags(field.name,
                (declaration.accessFlags.toInt() and AccessFlags.FINAL.inv()) or AccessFlags.VOLATILE)
            row.classDef.addInterface(OFFLINE_QUEUE_ROW)
            row.addMethod("rvxQueueRenderer", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(field)) }
            row.addMethod("rvxParseArtworkRenderer", "([B)$DOWNLOAD_OBJECT") {
                returnValue(parseDownloadProto(rendererDefault, param(0)))
            }
            row.addMethod("rvxApplyArtworkRenderer", "($DOWNLOAD_OBJECT$DOWNLOAD_OBJECT)V") {
                whenEqual(thisObject.field(field), param(0)) { thisObject.set(field, param(1).cast(renderer)) }
                returnVoid()
            }
        }
        recovery()
    }
}

internal fun FieldRefField(ref: FieldRef) = app.reseam.patch.types.NewField(ref.name, ref.fieldType, AccessFlags.PRIVATE.toUInt())
