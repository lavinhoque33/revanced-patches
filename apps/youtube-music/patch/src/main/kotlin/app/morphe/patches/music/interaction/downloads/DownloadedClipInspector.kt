/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.OnlineVideoHybrid
import app.morphe.extension.music.patches.downloads.bindings.PlaybackSourceInspector
import app.morphe.extension.music.patches.downloads.bindings.StreamSwapDataSource
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.points
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.NewField

private const val INSPECTOR = "${DOWNLOADS_PACKAGE}PlaybackSourceInspector"
private const val PLAYBACK = "$INSPECTOR\$Playback;"
private const val LOCAL_FORMAT = "$INSPECTOR\$LocalFormat;"
internal const val FILE_READ_WITNESS = "$INSPECTOR\$Read;"
private const val URI = "Landroid/net/Uri;"

/** [setter] is the coordinator's active-clip setter; R8 renamed it from `e` to `f` in 9.50. */
private data class Clip(val coordinator: String, val field: String, val playback: String, val event: String,
                        val video: String, val audio: String, val setter: String = "e")

/** The stock active-clip coordinator and format event move independently of the response wrapper. */
internal fun PatchRuntime.prepareDownloadedClip(streaming: String): () -> Unit {
    val abi = when (manifest.versionName) {
        "9.50.51" -> Clip("Lzam;", "m", "Lzhp;", "y", "G", "r", setter = "f")
        "9.45.51" -> Clip("Lyxv;", "m", "Lzbx;", "x", "F", "q")
        "9.40.51" -> Clip("Lyun;", "m", "Lyyk;", "w", "E", "q")
        "9.15.51" -> Clip("Laugf;", "o", "Lauoc;", "w", "F", "r")
        "8.30.54" -> Clip("Lardt;", "p", "Larpz;", "u", "F", "r")
        "8.28.54" -> Clip("Laqwk;", "p", "Larin;", "t", "F", "r")
        "8.12.54" -> Clip("Laoxp;", "p", "Lapjj;", "t", "G", "r")
        else -> error("No verified Music clip ABI for ${manifest.versionName}")
    }
    val coordinator = klass(abi.coordinator)
    val playback = klass(abi.playback)
    val setter = checkNotNull(coordinator.classDef.method(abi.setter, "(${abi.playback})V")).downloadTarget()
    val active = coordinator.classDef.instanceFields.single { it.name == abi.field && it.fieldType == abi.playback }.ref
    val select = setter.points { opcode(Opcode.IPUT_OBJECT); where { fieldRef == active } }.all.single()
    val streams = playback.classDef.instanceFields.single { it.fieldType == streaming }.ref
    val writers = playback.classDef.methods.filter { m -> m.instructions.any { it.fieldRef == streams && it.opcode == Opcode.IPUT_OBJECT } }
    check(writers.isNotEmpty() && writers.all { it.name == "<init>" })
    val nonce = playback.classDef.instanceFields.single { it.fieldType == DOWNLOAD_STRING && it.name == "a" }.ref
    val events = method("Music selected format event") { strings("currentVideoFormat=", " currentAudioFormat=") }.owner
    val formatType = klass(events).classDef.instanceFields.single { it.name == "c" }.fieldType
    val format = klass(formatType)
    val itag = checkNotNull(format.classDef.method("e", "()I")).downloadTarget()
    check(itag.method.instructions.map { it.opcode } == listOf(Opcode.IGET_OBJECT, Opcode.IGET, Opcode.RETURN))
    val uri = format.classDef.instanceFields.single { it.name == "e" && it.fieldType == URI }.ref
    val audio = playback.classDef.instanceFields.single { it.name == abi.audio && it.fieldType == formatType }.ref
    val video = playback.classDef.instanceFields.single { it.name == abi.video && it.fieldType == formatType }.ref
    val publish = playback.classDef.methods.single { m ->
        m.name == abi.event && m.instructions.any { i -> i.methodRef?.let {
            it.name == "<init>" && it.definingClass == events && it.parameterTypes.take(2) == listOf(formatType, formatType)
        } == true } && m.instructions.any { it.fieldRef == audio } && m.instructions.any { it.fieldRef == video }
    }.downloadTarget()
    val responseStreams = klass(streaming)
    val hybrid = FieldRef(streaming, "rvxHybrid", DOWNLOAD_OBJECT)
    return {
        playback.classDef.addInterface(PLAYBACK)
        playback.classDef.addInterface("$INSPECTOR\$StreamsPlayback;")
        playback.addMethod("rvxPlaybackNonce", "()$DOWNLOAD_STRING") { returnValue(thisObject.field(nonce)) }
        playback.addMethod("rvxPlaybackStreams", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(streams)) }
        val getLocal = playback.addMethod("rvxSelectedLocalFormat", "($formatType)$LOCAL_FORMAT", AccessFlags.STATIC) {
            whenNull(param(0)) { returnNull() }
            returnValue(StreamSwapDataSource.inspectionFormat(param(0).field(uri)))
        }
        val getItag = playback.addMethod("rvxSelectedItag", "($formatType)I", AccessFlags.STATIC) {
            whenNull(param(0)) { returnValue(int(-1)) }
            returnValue(param(0).call(itag))
        }
        val inspect = playback.addMethod("rvxInspectSelectedFormats", "()V") {
            val a = thisObject.field(audio)
            val v = thisObject.field(video)
            val local = call(getLocal, a)
            PlaybackSourceInspector.selectFormats(thisObject.cast(PLAYBACK), local, call(getLocal, v),
                call(getItag, a), call(getItag, v))
            PlaybackSourceInspector.traceAudioVariant(thisObject, a, local)
            returnVoid()
        }
        select.captureAs("activeDownloadClip", abi.playback).after {
            val clip = capture("activeDownloadClip")
            PlaybackSourceInspector.selectPlayback(thisObject, clip.cast(PLAYBACK))
            whenNotNull(clip) { clip.call(inspect) }
        }
        publish.before { thisObject.call(inspect) }

        responseStreams.classDef.addInterface("${DOWNLOADS_PACKAGE}OnlineVideoHybrid\$Streams;")
        responseStreams.classDef.addField(NewField(hybrid.name, DOWNLOAD_OBJECT, AccessFlags.PRIVATE.toUInt()))
        responseStreams.addMethod("rvxHybrid", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(hybrid)) }
        responseStreams.addMethod("rvxSetHybrid", "($DOWNLOAD_OBJECT)V") {
            thisObject.set(hybrid, param(0))
            returnVoid()
        }
        PlaybackSourceInspector.supported.target.alwaysReturn(true)
        OnlineVideoHybrid.supported.target.alwaysReturn(true)
    }
}
