/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.OfflineWatchMetadata
import app.morphe.extension.music.patches.downloads.bindings.PlayerFallback
import app.reseam.patch.ClassTarget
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
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef

private const val REPLY = "${DOWNLOADS_PACKAGE}OfflineWatchMetadata\$Reply;"
internal const val LOCAL_WATCH_REQUEST = "rvxLocalWatchRequest"
private const val STRING_CONTEXT = "($DOWNLOAD_STRING$DOWNLOAD_OBJECT)V"

internal data class SavedWatchAbi(
    val host: String, val apply: String, val transportField: String, val request: String,
    val builder: String, val reply: String, val proto: String, val extract: String,
    val tabs: String, val reaction: String, val reactionType: String,
)

internal fun savedWatchAbi(version: String) = when (version) {
    "9.50.51" -> SavedWatchAbi("Libj;", "u", "G", "Labwv;", "Labwu;", "Lwjg;", "Lamrm;", "Lhdg;", "U", "J", "Lancj;")
    "9.45.51" -> SavedWatchAbi("Lhzx;", "v", "D", "Labpl;", "Labpk;", "Lwgw;", "Lamgw;", "Lhko;", "bq", "bf", "Lamrl;")
    "9.40.51" -> SavedWatchAbi("Liar;", "u", "D", "Labjm;", "Labjl;", "Lwbk;", "Lalvp;", "Lfgk;", "af", "U", "Lamgb;")
    "9.15.51" -> SavedWatchAbi("Lnyb;", "u", "D", "Lazmi;", "Lazmh;", "Laoyp;", "Lbspe;", "Lkrz;", "n", "d", "Lbtkp;")
    "8.30.54" -> SavedWatchAbi("Lnko;", "t", "c", "Lawgh;", "Lawgg;", "Lamrt;", "Lbnqt;", "Lkht;", "n", "d", "Lbojf;")
    "8.28.54" -> SavedWatchAbi("Lnjh;", "s", "c", "Lavxu;", "Lavxt;", "Lamlk;", "Lbnbl;", "Lkgn;", "n", "d", "Lbntp;")
    "8.12.54" -> SavedWatchAbi("Lncl;", "q", "c", "Latvj;", "Latvi;", "Lakph;", "Lbkrf;", "Lkac;", "o", "d", "Lblji;")
    else -> error("No Music Watch-next reply ABI for $version")
}

internal fun ClassTarget.watchField(name: String, type: String): FieldRef =
    checkNotNull(classDef.instanceFields.singleOrNull { it.name == name && it.fieldType == type }) {
        "Music Watch metadata: $descriptor->$name:$type"
    }.ref

internal fun ClassTarget.watchMethod(name: String, desc: String) =
    checkNotNull(classDef.method(name, desc)) { "Music Watch metadata: $descriptor->$name$desc" }.downloadTarget()

internal fun PatchRuntime.prepareSavedWatchReply(abi: SavedWatchAbi): () -> Unit {
    val reply = klass(abi.reply)
    val payload = reply.watchField("a", abi.proto)
    val videoId = reply.watchField("b", DOWNLOAD_STRING)
    val playlistId = reply.watchField("c", DOWNLOAD_STRING)
    val extractors = klass(abi.extract)
    val tabs = extractors.watchMethod(abi.tabs, "(${abi.proto})$DOWNLOAD_LIST")
    val reaction = extractors.watchMethod(abi.reaction, "(${abi.reply})${abi.reactionType}")
    val owner = klass(abi.host)
    val apply = owner.classDef.methods.single {
        it.name == abi.apply && it.returnType == "V" && it.parameterTypes.firstOrNull() == abi.reply
    }.downloadTarget()
    val observation = prepareStockWatchDelivery(abi)
    val request = FieldRef(abi.reply, "rvxMetadataRequest", DOWNLOAD_OBJECT)
    return {
        reply.classDef.addInterface(REPLY)
        reply.classDef.addField(app.reseam.patch.types.NewField(request.name, request.fieldType, AccessFlags.PRIVATE.toUInt()))
        reply.addMethod(LOCAL_WATCH_REQUEST, "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(request)) }
        reply.addMethod(LOCAL_WATCH_REQUEST, "($DOWNLOAD_OBJECT)V") {
            thisObject.set(request, param(0))
            returnVoid()
        }
        reply.addMethod("rvxMetadataVideoId", "()$DOWNLOAD_STRING") { returnValue(thisObject.field(videoId)) }
        reply.addMethod("rvxMetadataPlaylistId", "()$DOWNLOAD_STRING") { returnValue(thisObject.field(playlistId)) }
        reply.addMethod("rvxMetadataTabs", "()$DOWNLOAD_LIST") { returnValue(call(tabs, thisObject.field(payload))) }
        reply.addMethod("rvxMetadataReaction", "()$DOWNLOAD_OBJECT") { returnValue(call(reaction, thisObject)) }
        apply.after { OfflineWatchMetadata.applied(thisObject, param(0)) }
        observation?.invoke()
    }
}

private data class Delivery(val runner: String, val posted: String, val callback: String, val player: String)

/** Retain the exact accepted reply and player after stock delivery, not just a same-video observation. */
private fun PatchRuntime.prepareStockWatchDelivery(abi: SavedWatchAbi): (() -> Unit)? {
    val delivery = when (manifest.versionName) {
        "9.50.51" -> Delivery("Labzp;", "Labmb;", "Labzo;", "Lwmd;")
        "9.45.51" -> Delivery("Labsf;", "Labcg;", "Labse;", "Lwjt;")
        "9.40.51" -> Delivery("Labmf;", "Laazj;", "Labme;", "Lwei;")
        else -> return null
    }
    val runner = klass(delivery.runner)
    val postedClass = klass(delivery.posted)
    val posted = postedClass.watchMethod("run", "()V")
    val request = runner.watchField("a", abi.request)
    val reply = runner.watchField("i", abi.reply)
    val callback = runner.watchField("d", delivery.callback)
    val cancelled = runner.watchField("g", "Z")
    val code = posted.method.instructions
    val player = posted.points {
        opcode(Opcode.INVOKE_INTERFACE)
        where { methodRef?.let { it.definingClass == delivery.callback && it.name == "d" && it.proto == "(${delivery.player})V" } == true }
    }.all.single()
    val next = posted.points {
        opcode(Opcode.INVOKE_INTERFACE)
        where { methodRef?.let { it.definingClass == delivery.callback && it.name == "g" &&
            it.proto == "(${abi.reply}$DOWNLOAD_STRING)V" } == true }
    }.all.single()
    val runnerCasts = listOf(player.index - 1, next.index - 3).map { anchor ->
        val load = code[anchor]
        check(load.fieldRef == callback)
        val guard = (anchor - 1 downTo anchor - 6).first {
            code[it].fieldRef == cancelled && code[it].regB == load.regB
        }
        // The merged runnable stores Object fields. Capture the runner only on its stock delivery branches.
        posted.points {
            opcode(Opcode.CHECK_CAST)
            where { typeRef == delivery.runner && regA == code[guard].regB }
        }.all.last { it.index < guard }.captureAs("watchDeliveryRunner", delivery.runner)
    }
    return {
        runner.classDef.addInterface("${DOWNLOADS_PACKAGE}PlayerFallback\$WatchRunner;")
        runner.addMethod("rvxWatchRequest", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(request)) }
        runner.addMethod("rvxWatchReply", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(reply)) }
        val owner = posted.reserveLocal("retainedWatchRunner", delivery.runner)
        val value = posted.reserveLocal("retainedWatchResponse", DOWNLOAD_OBJECT)
        runnerCasts.forEach { point ->
            point.after { local(owner).assign(capture("watchDeliveryRunner")) }
        }
        player.captureArgumentAs("watchPlayer", 1, delivery.player).before { local(value).assign(capture("watchPlayer")) }
        player.after { PlayerFallback.watchPlayerDelivered(local(owner), local(value)) }
        next.captureArgumentAs("watchReply", 1, abi.reply).before { local(value).assign(capture("watchReply")) }
        next.after { PlayerFallback.watchPublished(local(owner), local(value)) }
    }
}
