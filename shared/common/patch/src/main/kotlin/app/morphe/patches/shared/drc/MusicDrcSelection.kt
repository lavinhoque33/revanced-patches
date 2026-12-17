/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-11-23.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.shared.drc

import app.morphe.extension.music.patches.bindings.MusicDrcSelection
import app.reseam.patch.ExtMethod
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.methodTarget
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef

private const val FORMAT_BRIDGE = "Lapp/morphe/extension/music/patches/MusicDrcSelection\$Format;"
private const val LIST = "Ljava/util/List;"
private const val STRING = "Ljava/lang/String;"
private const val REQUEST = "Lcom/google/android/libraries/youtube/media/interfaces/PlaybackAgnosticUserPreferences;"

private val FieldRef.signature: String
    get() = "$definingClass->$name:$fieldType"

private data class Model(
    val type: String,
    val drcAccessor: String,
    val proto: String,
    val drcField: String,
    val trackAccessor: String,
)
private data class Filters(val type: String, val name: String, val gate: String, val predicate: String)
private data class Chunk(val type: String, val name: String, val uriBuilder: String)
private data class Media(val capabilityBuilder: String, val abrBuilder: String, val abrPreference: String)
private data class MusicDrcAbi(val model: Model, val selector: Filters, val chunk: Chunk, val media: Media)

// The format accessors below produce the same DRC variant bit the stock player uses for track selection.
private val musicDrcAbis = mapOf(
    "9.50.51" to MusicDrcAbi(Model("Lwjq;", "O", "Lalrr;", "L", "v"),
        Filters("Lyrh;", "k", "Lzph;->fz()Z", "Lyqz;"), Chunk("Lzea;", "i", "ao"),
        Media("Lzhd;", "Lzjr;", "Lyre;->c()Z")),
    "9.45.51" to MusicDrcAbi(Model("Lwhg;", "P", "Lalhj;", "L", "v"),
        Filters("Lyou;", "k", "Lzjm;->fn()Z", "Lyon;"), Chunk("Lzbe;", "i", "ap"),
        Media("Lzbo;", "Lzea;", "Lyos;->c()Z")),
    "9.40.51" to MusicDrcAbi(Model("Lwbv;", "Q", "Lakwg;", "L", "w"),
        Filters("Lyjx;", "a", "Lzfs;->eC()Z", "Lyjq;"), Chunk("Lyxr;", "i", "aq"),
        Media("Lyyb;", "Lzam;", "Lyjv;->c()Z")),
    "9.15.51" to MusicDrcAbi(Model("Laozl;", "P", "Lbqoz;", "L", "v"),
        Filters("Latoi;", "b", "Lauwk;->ai()Z", "Latoc;"), Chunk("Laumu;", "e", "p"),
        Media("Launf;", "Laurh;", "Latob;->d()Z")),
    "8.30.54" to MusicDrcAbi(Model("Lamsp;", "P", "Lblvt;", "K", "v"),
        Filters("Laqmi;", "b", "Larxu;->af()Z", "Laqmc;"), Chunk("Larjl;", "e", "p"),
        Media("Larpc;", "Lartg;", "Laqmb;->d()Z")),
    "8.28.54" to MusicDrcAbi(Model("Lammg;", "P", "Lblgz;", "K", "v"),
        Filters("Laqfa;", "b", "Larqi;->af()Z", "Laqeu;"), Chunk("Larcb;", "e", "p"),
        Media("Larhq;", "Larlu;", "Laqet;->d()Z")),
    "8.12.54" to MusicDrcAbi(Model("Lakqc;", "L", "Lbixg;", "K", "u"),
        Filters("Laohe;", "b", "Laprd;->W()Z", "Laogy;"), Chunk("Lapcv;", "e", "p"),
        Media("Lapim;", "Lapmq;", "Laogx;->e:Z")),
)

/** Resolve the complete Music selector before writing any patches. */
fun PatchRuntime.installMusicDrcSelection(): Boolean {
    val version = manifest.versionName
    val abi = musicDrcAbis[version]
    if (abi == null) {
        log.warn("Prefer original audio stream: no verified audio selector for YouTube Music $version; skipped.")
        return false
    }
    val edits = try {
        listOf(prepareFormatBridge(abi.model), prepareSelector(abi), prepareRequest(), prepareAbr(abi.media),
            prepareCapability(abi), prepareReaderTrace(abi))
    } catch (ex: Exception) {
        log.warn("Prefer original audio stream: stock DRC path changed on YouTube Music $version; skipped: ${ex.message}")
        return false
    }
    edits.forEach { it() }
    log.info("Prefer original audio stream: ${abi.selector.type}->${abi.selector.name} and native DRC request hooked.")
    return true
}

private fun PatchRuntime.prepareFormatBridge(abi: Model): () -> Unit {
    val model = klass(abi.type)
    fun Method.getsField(name: String, type: String) = returnType == type && parameterTypes.isEmpty() &&
        instructions.size == 3 && instructions[0].fieldRef?.signature == "${abi.type}->b:${abi.proto}" &&
        instructions[1].fieldRef?.signature == "${abi.proto}->$name:$type"

    val drc = model.classDef.methods.single { it.name == abi.drcAccessor && it.getsField(abi.drcField, "Z") }
    val mime = model.classDef.methods.single { it.getsField("g", STRING) }
    val track = model.classDef.methods.single {
        it.name == abi.trackAccessor && it.returnType == STRING && it.parameterTypes.isEmpty()
    }
    val trackCode = track.instructions
    val trackProto = checkNotNull(trackCode[1].fieldRef)
    check(trackCode[0].fieldRef?.signature == "${abi.type}->b:${abi.proto}" &&
        trackProto.definingClass == abi.proto && trackProto.name == "y" &&
        trackCode[4].fieldRef?.signature == "${trackProto.fieldType}->d:$STRING")

    return {
        model.classDef.addInterface(FORMAT_BRIDGE)
        listOf("rvxIsDrc" to drc, "rvxMimeType" to mime, "rvxAudioTrackId" to track).forEach { (name, getter) ->
            model.addMethod(name, getter.info.proto, AccessFlags.PUBLIC or AccessFlags.FINAL) {
                returnValue(thisObject.callVirtual(abi.type, getter.name, getter.info.proto))
            }
        }
    }
}

private fun PatchRuntime.prepareSelector(abi: MusicDrcAbi): () -> Unit {
    val selector = klass(abi.selector.type).classDef
    val bit = "${abi.model.type}->${abi.model.drcAccessor}()Z"
    val filter = selector.methods.single { method ->
        method.name == abi.selector.name && method.instructions.any { it.methodRef?.descriptor == bit }
    }
    val code = filter.instructions
    val gate = code.indices.single { code[it].methodRef?.descriptor == abi.selector.gate }
    val result = code[gate + 1]
    val branch = code[gate + 2 + if (abi.selector.type == "Lyjx;") 1 else 0]
    check(result.opcode == Opcode.MOVE_RESULT && branch.opcode == Opcode.IF_EQZ && result.regA == branch.regA)
    val remove = (gate + 2 until code.size).single { index ->
        code[index].methodRef?.let { it.name == "removeIf" &&
            it.parameterTypes == listOf("Ljava/util/Collection;", "Ljava/util/function/Predicate;") } == true &&
            code[index - 1].methodRef?.definingClass == abi.selector.predicate
    }
    val stockEnabled = checkNotNull(result.regA)
    val list = checkNotNull(code[remove].invokeRegisters).first()
    if (filter.parameterTypes != listOf(LIST, "Z", "I")) {
        return { filter.insertDrcCall(gate + 2, MusicDrcSelection.useStockFilter, list, stockEnabled) }
    }

    // In 9.45+ each branch arrives at the same continuation with its final eligible list, sorted in place just
    // before. The branches may hold that list in different registers (9.50).
    val caller = selector.methods.single { m -> m.instructions.any { it.methodRef?.descriptor == filter.descriptor } }
    val expanded = methodTarget("expanded audio selector") { caller }
    val calls = expanded.points { where { methodRef?.descriptor == filter.descriptor } }.all
    check(calls.size == 2 && list == filter.registersSize - 3)
    val lastFilter = calls.last()
    val join = lastFilter.next { where { true } }
    val jump = join.jumpSource()
    val finalSorts = expanded.points {
        where { methodRef?.descriptor == "Ljava/util/Collections;->sort(${LIST}Ljava/util/Comparator;)V" }
    }.all
    val firstFinalSort = finalSorts.single { it.index == jump.index - 1 }
    val lastFinalSort = finalSorts.singleOrNull { it.index == lastFilter.index - 1 }
    check(firstFinalSort.index > calls.first().index && jump.index < lastFilter.index &&
        jump.instruction.opcode in setOf(Opcode.GOTO, Opcode.GOTO_16, Opcode.GOTO_32) &&
        lastFinalSort != null && checkNotNull(lastFinalSort.instruction.invokeRegisters)[0] ==
        checkNotNull(lastFilter.instruction.invokeRegisters)[1]) {
        "expanded selector branches no longer join with the same audio list"
    }
    return {
        filter.insertDrcCall(gate + 2, MusicDrcSelection.useStockDrcGate, stockEnabled)
        val eligible = expanded.reserveLocal("eligibleAudioFormats", LIST)
        // The experimental pass in the first branch returns a new list after the native filter.
        firstFinalSort.captureArgumentAs("eligible", 0, LIST).before {
            local(eligible).assign(capture("eligible"))
        }
        lastFilter.captureArgumentAs("eligible", 1, LIST).before {
            local(eligible).assign(capture("eligible"))
        }
        join.before { MusicDrcSelection.selectEligibleFormats(local(eligible)) }
    }
}

private fun Method.insertDrcCall(index: Int, hook: ExtMethod, vararg registers: Int) {
    ensureOutsSize(registers.size)
    insertInstructions(index, buildInstructions {
        invoke(Opcode.INVOKE_STATIC, hook.ref, registers.toList())
        moveResult(registers.last(), "Z")
    })
}

private fun PatchRuntime.prepareRequest(): () -> Unit {
    val constructor = klass(REQUEST).classDef.methods.single {
        it.name == "<init>" && it.parameterTypes.take(2) == listOf("Z", STRING)
    }
    val store = methodTarget("native DRC preference storage") { constructor }.point {
        opcode(Opcode.IPUT_BOOLEAN)
        field { owner(REQUEST); name("isDrcEnabled"); type("Z") }
    }
    store.index
    return { store.before { param(0).assign(MusicDrcSelection.requestDrc(param(0))) } }
}

private fun PatchRuntime.prepareAbr(abi: Media): () -> Unit {
    val method = klass(abi.abrBuilder).classDef.methods.single { m ->
        m.instructions.any { it.methodRef?.descriptor == abi.abrPreference ||
            it.fieldRef?.signature == abi.abrPreference }
    }
    val read = methodTarget("ABR DRC preference") { method }.point {
        where { methodRef?.descriptor == abi.abrPreference || fieldRef?.signature == abi.abrPreference }
    }
    val result = if (read.instruction.opcode == Opcode.IGET_BOOLEAN) read else read.next { opcode(Opcode.MOVE_RESULT) }
    check(method.instructions[result.index + 1].opcode == Opcode.IF_EQZ)
    return {
        result.captureAs("drc", "Z").after { capture("drc").assign(MusicDrcSelection.requestDrc(capture("drc"))) }
    }
}

private fun PatchRuntime.prepareCapability(abi: MusicDrcAbi): () -> Unit {
    val method = klass(abi.media.capabilityBuilder).classDef.methods.single { m ->
        m.parameterTypes.isEmpty() && m.instructions.any { it.stringValue == "drc" }
    }
    val code = method.instructions
    val compatible = code.first().methodRef ?: error("Missing SABR compatible format")
    check(compatible.returnType == abi.model.type && compatible.parameterTypes.isEmpty())
    val receiver = checkNotNull(code.first().invokeRegisters).single()
    val tag = code.indices.single { code[it].stringValue == "drc" }
    val branch = code[tag - 2]
    check(branch.opcode == Opcode.IF_EQZ)
    val allocation = (tag - 3 downTo 0).first {
        code[it].opcode == Opcode.NEW_INSTANCE && code[it].typeRef == "Ljava/util/ArrayList;"
    }
    val flag = checkNotNull(branch.regA)
    val scratch = checkNotNull(code[allocation].regA)
    check(code[allocation - 1].regA == flag && scratch != flag && scratch != receiver)
    return {
        method.ensureOutsSize(2)
        method.insertInstructions(allocation, buildInstructions {
            invoke(Opcode.INVOKE_VIRTUAL, compatible, listOf(receiver))
            moveResult(scratch, abi.model.type)
            invoke(Opcode.INVOKE_STATIC, MusicDrcSelection.capabilityDrc.ref, listOf(flag, scratch))
            moveResult(flag, "Z")
        })
    }
}

private fun PatchRuntime.prepareReaderTrace(abi: MusicDrcAbi): () -> Unit {
    val chunk = klass(abi.chunk.type).classDef.methods.single {
        it.name == abi.chunk.name && it.returnType == "V" && it.parameterTypes.size == 4 &&
            it.parameterTypes[1] == "J" && it.parameterTypes[2] == LIST
    }
    val call = methodTarget("native Audio chunk URI") { chunk }.points {
        invokeVirtual { owner(abi.model.type); name(abi.chunk.uriBuilder); params() }
    }.all.single()
    return {
        call.captureArgumentAs("format", 0).before { MusicDrcSelection.traceReaderFormat(capture("format")) }
    }
}
