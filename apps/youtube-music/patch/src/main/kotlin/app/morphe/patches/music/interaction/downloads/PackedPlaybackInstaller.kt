/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.PlayerFallback
import app.morphe.extension.music.patches.downloads.bindings.PlayerStreamRace
import app.reseam.patch.CodeScope
import app.reseam.patch.PatchRuntime
import app.reseam.patch.ValueRef
import app.reseam.patch.addMethod
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.klass
import app.reseam.patch.types.NewMethod

private const val RACE = "${DOWNLOADS_PACKAGE}PlayerStreamRace;"
private const val SUB = "${DOWNLOADS_PACKAGE}PlayerStreamRace\$Subscription;"
private const val FAILURE = "${DOWNLOADS_PACKAGE}PlayerStreamFailure;"
private const val THROWABLE = "Ljava/lang/Throwable;"
private const val CLASS = "Ljava/lang/Class;"

private data class PackedAbi(
    val stream: String, val resume: String, val function: String, val error: String,
    val map: String, val builder: String, val build: String, val copy: String,
    val player: String, val next: String, val keys: String?, val read: String, val write: String,
    val converter: String, val convert: String, val single: String, val observable: String,
    val observer: String, val disposable: String, val subscribe: String, val item: String, val complete: String,
    val subscribed: String = "d", val disposed: String = "f",
)

/** Replace only the packed Player and Watch-next lanes; retain their lazy native stream and disposal protocol. */
internal fun PatchRuntime.preparePackedPlayback(holderType: String): () -> Unit {
    val abi = when (manifest.versionName) {
        "9.50.51" -> PackedAbi("Lavzl;", "S", "Lawbh;", "B", "Lahah;", "Lahwr;", "j", "g",
            "Labyr;", "Lacak;", null, "b", "l", "Luaj;", "b", "Lavzx;", "l", "Lavzr;", "Lawai;", "am", "c", "kZ",
            subscribed = "kW", disposed = "iA")
        "9.45.51" -> PackedAbi("Lavtg;", "Q", "Lavvc;", "A", "Lagqz;", "Lahnk;", "f", "h",
            "Labri;", "Labsx;", null, "b", "h", "Ltyj;", "c", "Lavts;", "l", "Lavtm;", "Lavud;", "ak", "kp", "ks")
        "9.40.51" -> PackedAbi("Lavgk;", "P", "Lavig;", "A", "Lagfi;", "Lahbu;", "f", "h",
            "Labli;", "Labmv;", null, "b", "h", "Ltwf;", "c", "Lavgv;", "k", "Lavgp;", "Lavhg;", "ak", "jV", "jY")
        "9.15.51" -> PackedAbi("Lcjld;", "U", "Lcjnc;", "D", "Lbihv;", "Lazvd;", "a", "i",
            "Lazpj;", "Lazud;", null, "a", "c", "Lakeh;", "b", "Lcjlo;", "k", "Lcjli;", "Lcjmb;", "at", "iU", "iX")
        "8.30.54" -> PackedAbi("Lcblt;", "V", "Lcbnp;", "D", "Lbeen;", "Lawrb;", "a", "i",
            "a", "b", "Lawre;", "a", "a", "Laifc;", "b", "Lcbme;", "j", "Lcbly;", "Lcbmq;", "at", "iE", "iH")
        "8.28.54" -> PackedAbi("Lcarj;", "V", "Lcatf;", "D", "Lbdrc;", "Lawio;", "a", "i",
            "a", "b", "Lawir;", "a", "a", "Laicc;", "b", "Lcaru;", "j", "Lcaro;", "Lcasg;", "at", "iy", "iB")
        "8.12.54" -> PackedAbi("Lbxyn;", "V", "Lbyaj;", "D", "Lbbhr;", "Laugb;", "a", "i",
            "a", "b", "Lauge;", "a", "a", "Lagpp;", "b", "Lbxyy;", "j", "Lbxys;", "Lbxzk;", "at", "ho", "hr")
        else -> error("No Music packed transport ABI for ${manifest.versionName}")
    }
    fun native(owner: String, name: String, proto: String) =
        checkNotNull(klass(owner).classDef.method(name, proto)) { "Packed playback: $owner->$name$proto" }
    val holder = klass(holderType)
    val builder = klass(abi.builder)
    val init = native(abi.builder, "<init>", "($holderType)V").ref()
    val build = native(abi.builder, abi.build, "()$holderType").downloadTarget()
    val copy = native(abi.map, abi.copy, "($DOWNLOAD_MAP)${abi.map}").downloadTarget()
    val resume = native(abi.stream, abi.resume, "(${abi.function})${abi.stream}").downloadTarget()
    val error = native(abi.stream, abi.error, "($THROWABLE)${abi.stream}").downloadTarget()
    val convert = native(abi.converter, abi.convert, "($DOWNLOAD_FUTURE)${abi.single}").downloadTarget()
    val asObservable = native(abi.single, abi.observable, "()${abi.stream}").downloadTarget()
    val mapField = if (holderType in setOf("Lacaz;", "Labtn;", "Labnk;")) holder.classDef.instanceFields.single {
        it.name == abi.read && it.fieldType == abi.map
    }.ref else null
    val mapRead = if (mapField == null) native(holderType, abi.read, "()${abi.map}").downloadTarget() else null
    val writeField = if (abi.keys != null) builder.classDef.instanceFields.single {
        it.name == abi.write && it.fieldType == abi.map
    }.ref else null
    val mapWrite = if (writeField == null) native(abi.builder, abi.write, "(${abi.map})V").downloadTarget() else null
    val streamCtor = native(abi.stream, "<init>", "()V").ref()
    val observer = abi.observer
    val disposable = abi.disposable
    val subscribe = native(abi.stream, abi.subscribe, "($observer)V").downloadTarget()
    native(abi.stream, "e", "($observer)V")
    native(observer, abi.subscribed, "($disposable)V")
    native(observer, abi.item, "($DOWNLOAD_OBJECT)V")
    native(observer, "b", "($THROWABLE)V")
    native(observer, abi.complete, "()V")
    native(disposable, "dispose", "()V")
    native(disposable, abi.disposed, "()Z")
    native(abi.function, "a", "($DOWNLOAD_OBJECT)$DOWNLOAD_OBJECT")
    fun key(name: String) = abi.keys?.let { type ->
        klass(type).classDef.staticFields.single { it.name == name && it.fieldType == type }.ref
    }
    val playerKey = key(abi.player)
    val nextKey = key(abi.next)
    fun keyBridge(name: String, type: String) = holder.classDef.addMethod(
        NewMethod(
            name, "()$CLASS", (AccessFlags.PRIVATE or AccessFlags.STATIC).toUInt(), 1u, 0u, 0u,
            buildInstructions { constClass(0, type); returnObject(0) }, emptyList(), emptyList(),
        ),
    ).downloadTarget()
    return {
        val race = PlayerStreamRace.target
        val subscription = klass(SUB)
        val failure = klass(FAILURE)
        val raceInit = native(RACE, "<init>", "(${DOWNLOAD_OBJECT}Z$DOWNLOAD_OBJECT)V")
        val superCall = raceInit.instructions.indices.single { index ->
            raceInit.instructions[index].methodRef?.let {
                it.definingClass == DOWNLOAD_OBJECT && it.name == "<init>" && it.proto == "()V"
            } == true
        }
        check(raceInit.instructions[superCall].invokeRegisters?.size == 1 && race.classDef.superclass == DOWNLOAD_OBJECT)
        race.classDef.setSuperclass(abi.stream)
        raceInit.redirectDownloadCall(superCall, streamCtor)
        race.classDef.addInterface("${DOWNLOADS_PACKAGE}PlayerStreamRace\$NativeCalls;")
        race.addMethod("e", "($observer)V") {
            thisObject.call(PlayerStreamRace.subscribe, param(0))
            returnVoid()
        }
        race.addMethod("rvxSubscribe", "($DOWNLOAD_OBJECT$DOWNLOAD_OBJECT)V") {
            param(0).cast(abi.stream).call(subscribe, param(1).cast(observer))
            returnVoid()
        }
        race.addMethod("rvxSubscribed", "($DOWNLOAD_OBJECT$DOWNLOAD_OBJECT)V") {
            param(0).cast(observer).callInterface(observer, abi.subscribed, "($disposable)V", param(1).cast(disposable))
            returnVoid()
        }
        race.addMethod("rvxNext", "($DOWNLOAD_OBJECT$DOWNLOAD_OBJECT)V") {
            param(0).cast(observer).callInterface(observer, abi.item, "($DOWNLOAD_OBJECT)V", param(1))
            returnVoid()
        }
        race.addMethod("rvxError", "($DOWNLOAD_OBJECT$THROWABLE)V") {
            param(0).cast(observer).callInterface(observer, "b", "($THROWABLE)V", param(1))
            returnVoid()
        }
        race.addMethod("rvxComplete", "($DOWNLOAD_OBJECT)V") {
            param(0).cast(observer).callInterface(observer, abi.complete, "()V")
            returnVoid()
        }
        race.addMethod("rvxDispose", "($DOWNLOAD_OBJECT)V") {
            param(0).cast(disposable).callInterface(disposable, "dispose", "()V")
            returnVoid()
        }
        race.addMethod("rvxDisposed", "($DOWNLOAD_OBJECT)Z") {
            returnValue(param(0).cast(disposable).callInterface(disposable, abi.disposed, "()Z"))
        }
        subscription.classDef.addInterface(observer)
        subscription.classDef.addInterface(disposable)
        subscription.addMethod(abi.subscribed, "($disposable)V") {
            thisObject.call(PlayerStreamRace.Subscription.stockSubscribe, param(0))
            returnVoid()
        }
        subscription.addMethod(abi.item, "($DOWNLOAD_OBJECT)V") {
            thisObject.call(PlayerStreamRace.Subscription.stockNext, param(0))
            returnVoid()
        }
        subscription.addMethod("b", "($THROWABLE)V") {
            thisObject.call(PlayerStreamRace.Subscription.stockError, param(0))
            returnVoid()
        }
        subscription.addMethod(abi.complete, "()V") {
            thisObject.call(PlayerStreamRace.Subscription.stockComplete)
            returnVoid()
        }
        subscription.addMethod(abi.disposed, "()Z") {
            returnValue(thisObject.call(PlayerStreamRace.Subscription.isDisposed))
        }
        failure.classDef.addInterface(abi.function)
        val request = failure.classDef.instanceFields.single { it.name == "request" && it.fieldType == DOWNLOAD_OBJECT }.ref
        val next = failure.classDef.instanceFields.single { it.name == "next" && it.fieldType == "Z" }.ref
        failure.addMethod("a", "($DOWNLOAD_OBJECT)$DOWNLOAD_OBJECT") {
            val cause = param(0).cast(THROWABLE)
            val owner = thisObject.field(request)
            whenFalse(PlayerFallback.replayFailure(owner, cause)) { returnValue(call(error, cause)) }
            returnValue(call(convert, PlayerFallback.recoverFuture(owner, thisObject.field(next), cause)).call(asObservable))
        }
        holder.classDef.addInterface("${DOWNLOADS_PACKAGE}PlayerFallback\$Packed;")
        val playerClass = if (playerKey == null) keyBridge("rvxPlayerStreamKey", abi.player) else null
        val nextClass = if (nextKey == null) keyBridge("rvxNextStreamKey", abi.next) else null
        holder.addMethod("rvxRecover", "($DOWNLOAD_OBJECT)$DOWNLOAD_OBJECT") {
            val nativeMap = if (mapField != null) thisObject.field(mapField) else thisObject.call(mapRead!!)
            val lanes = newInstance("Ljava/util/HashMap;", "($DOWNLOAD_MAP)V", nativeMap)
            fun CodeScope.lane(key: ValueRef, next: Boolean) {
                val source = lanes.callInterface(DOWNLOAD_MAP, "get", "($DOWNLOAD_OBJECT)$DOWNLOAD_OBJECT", key)
                whenNotNull(source) {
                    val stream = newInstance(RACE, "(${DOWNLOAD_OBJECT}Z$DOWNLOAD_OBJECT)V", param(0), bool(next), source)
                    val recover = newInstance(FAILURE, "(${DOWNLOAD_OBJECT}Z)V", param(0), bool(next))
                    val wrapped = stream.cast(abi.stream).call(resume, recover.cast(abi.function))
                    lanes.callInterface(DOWNLOAD_MAP, "put", "($DOWNLOAD_OBJECT$DOWNLOAD_OBJECT)$DOWNLOAD_OBJECT", key, wrapped)
                }
            }
            lane(if (playerKey != null) staticField(playerKey) else call(playerClass!!), false)
            lane(if (nextKey != null) staticField(nextKey) else call(nextClass!!), true)
            val replacement = call(copy, lanes)
            val packed = newInstance(builder.descriptor, init.proto, thisObject)
            if (writeField != null) packed.set(writeField, replacement) else packed.call(mapWrite!!, replacement)
            returnValue(packed.call(build))
        }
    }
}
