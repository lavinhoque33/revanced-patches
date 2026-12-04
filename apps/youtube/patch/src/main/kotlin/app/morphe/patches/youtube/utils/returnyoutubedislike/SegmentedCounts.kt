/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.returnyoutubedislike

import app.morphe.extension.youtube.patches.utils.bindings.ReturnYouTubeDislikePatch
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.paramsLike
import app.reseam.patch.PatchRuntime
import app.reseam.patch.after
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.typeRef
import app.reseam.patch.method
import app.reseam.patch.methodTarget
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.reserveLocal

private const val CHAR_SEQUENCE = "Ljava/lang/CharSequence;"
private const val TEXT_LAYOUT = "Landroid/text/Layout;"

private val lithoTextMount = method("segmented vote count text mount") {
    exactFlags(AccessFlags.PROTECTED or AccessFlags.FINAL)
    returns("V")
    paramsLike("L", "Ljava/lang/Object;", "L")
    accesses { type(TEXT_LAYOUT) }
    accesses { type(CHAR_SEQUENCE) }
    opcode(Opcode.IPUT_OBJECT)
}

internal fun PatchRuntime.hookSegmentedCountResolution() {
    val mount = lithoTextMount.method
    val contextType = mount.parameterTypes.first()
    val layoutDataType = mount.parameterTypes.last()
    val candidates = mount.classDef.methods.filter { method ->
        val parameters = method.parameterTypes
        method.returnType == "V" && parameters.size >= 3 && parameters.first() == contextType &&
            parameters.last() == layoutDataType && parameters[1] != "Ljava/lang/Object;"
    }
    val measure = candidates.singleOrNull { it.parameterTypes.size == 3 }
    val layout = candidates.singleOrNull {
        it.parameterTypes.size == 6 && it.parameterTypes[1] == measure?.parameterTypes?.get(1) &&
            it.parameterTypes.subList(2, 4) == listOf("I", "I")
    }
    if (measure == null || layout == null) {
        log.warn("Return YouTube Dislike: native segmented count layout is unavailable")
        return
    }

    val reads = listOf(measure, layout).map { method ->
        methodTarget("read segmented count text") { method }.points {
            opcode(Opcode.IGET_OBJECT)
            field { owner(mount.owner); type(CHAR_SEQUENCE) }
        }.all.firstOrNull()
    }
    val textField = reads.first()?.instruction?.fieldRef
    if (textField == null || reads.last()?.instruction?.fieldRef != textField) {
        log.warn("Return YouTube Dislike: native segmented count text field is unavailable")
        return
    }

    val textRead = checkNotNull(reads.first())
    val instructions = measure.instructions
    val layoutDataRegister = measure.registersSize - 1
    val dataCastIndex = (textRead.index + 1 until instructions.size).singleOrNull { index ->
        val cast = instructions[index]
        val input = instructions[index - 1]
        cast.opcode == Opcode.CHECK_CAST && input.opcode == Opcode.MOVE_OBJECT_FROM16 &&
            input.regB == layoutDataRegister && input.regA == cast.regA
    }
    val dataCast = dataCastIndex?.let(instructions::get)
    val caches = if (dataCast == null) emptyList() else {
        methodTarget("reuse segmented count layout") { measure }.points {
            opcode(Opcode.IGET_OBJECT)
            field { owner(checkNotNull(dataCast.typeRef)); type(TEXT_LAYOUT) }
            where { regB == dataCast.regA }
        }.all.filter { it.index > checkNotNull(dataCastIndex) }
    }
    if (caches.size != 2) {
        log.warn("Return YouTube Dislike: native segmented count layout cache is unavailable")
        return
    }

    val saved = methodTarget("segmented count measurement") { measure }.reserveLocal("rydCountText", CHAR_SEQUENCE)
    textRead.captureAs("count", CHAR_SEQUENCE).after {
        val styled = ReturnYouTubeDislikePatch.resolveSegmentedCount(capture("count"))
        capture("count").assign(styled)
        local(saved).assign(styled)
    }
    checkNotNull(reads.last()).captureAs("count", CHAR_SEQUENCE).after {
        capture("count").assign(ReturnYouTubeDislikePatch.resolveSegmentedCount(capture("count")))
    }
    for (cache in caches) {
        cache.captureAs("layout", TEXT_LAYOUT).after {
            capture("layout").assign(ReturnYouTubeDislikePatch.reuseSegmentedCountLayout(capture("layout"), local(saved)))
        }
    }
}
