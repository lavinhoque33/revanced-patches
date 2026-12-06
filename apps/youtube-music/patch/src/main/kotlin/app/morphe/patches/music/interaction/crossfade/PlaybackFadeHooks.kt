/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-02.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.interaction.crossfade

import app.morphe.extension.music.patches.crossfade.bindings.PlaybackFades
import app.morphe.patches.music.video.information.ModernVideoEndFingerprint
import app.reseam.patch.ExtMethod
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.redirectTo
import app.reseam.patch.types.MethodRef

private const val IDLE_WAKE_UP_MS = 1_000L
private val trackPause = MethodRef(PCM_TRACK, "pause", "()V")
private val trackPlay = MethodRef(PCM_TRACK, "play", "()V")
private val trackFlush = MethodRef(PCM_TRACK, "flush", "()V")
private val trackRelease = MethodRef(PCM_TRACK, "release", "()V")

private fun Method.trackCalls(ref: MethodRef): List<PointTarget> = pcmTarget().points("${descriptor}:${ref.name}") {
    opcode(Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE)
    where { methodRef == ref && invokeRegisters?.size == 1 }
}.all

private fun Collection<PointTarget>.requireOneCall(label: String): PointTarget = singleOrNull()
    ?: error("Playback fades matched $size $label calls; expected exactly one")

private fun prepareTrackCalls(pcm: PcmDiscovery): List<Pair<PointTarget, ExtMethod>> {
    val flush = pcm.sinkFlush
    val flushPause = flush.trackCalls(trackPause).requireOneCall("sink-flush pause")
    check(flush.trackCalls(trackPlay).isEmpty()) { "PCM sink flush also starts the track" }
    val otherMethods = pcm.sinkConfigure.classDef.methods.filter { it != flush }
    val pause = otherMethods.flatMap { it.trackCalls(trackPause) }.requireOneCall("sink playback pause")
    val play = otherMethods.flatMap { it.trackCalls(trackPlay) }.requireOneCall("sink playback start")
    val release = methods("PCM discarded AudioTrack release runnable") {
        calls(trackFlush)
        calls(trackRelease)
    }.all.singleOrNull()?.method ?: error("No unique playback runnable flushes and releases the discarded track")
    return listOf(
        flushPause to PlaybackFades.pauseForFlush,
        pause to PlaybackFades.pauseTrack,
        play to PlaybackFades.playTrack,
        release.trackCalls(trackFlush).requireOneCall("discarded track flush") to PlaybackFades.flushTrack,
        release.trackCalls(trackRelease).requireOneCall("discarded track release") to PlaybackFades.releaseTrack,
    )
}

/** The idle work loop schedules a message at now + interval. Intercept the actual interval operand. */
private fun Method.wakeUpAdd(): Int? {
    val code = instructions
    if (code.size > 400 || code.lastOrNull()?.opcode != Opcode.RETURN_VOID) return null
    val index = code.indices.singleOrNull { code[it].opcode == Opcode.ADD_LONG_2ADDR } ?: return null
    val addition = code[index]
    val post = code.getOrNull(index + 1) ?: return null
    val time = registersSize - 2
    val registers = post.invokeRegisters ?: return null
    if (addition.regA != time || addition.regB == time || post.methodRef?.proto != "(IJ)V" ||
        post.opcode !in setOf(Opcode.INVOKE_INTERFACE, Opcode.INVOKE_INTERFACE_RANGE) ||
        registers.size != 4 || registers[2] != time || registers[3] != time + 1
    ) return null
    return index
}

private fun prepareWakeUp(): PointTarget {
    val wake = methods("PCM playback idle work loop scheduling") {
        flags(AccessFlags.PRIVATE)
        params("J")
        returns("V")
        literals(IDLE_WAKE_UP_MS)
        opcode(Opcode.ADD_LONG_2ADDR)
        custom { !isStatic && wakeUpAdd() != null }
    }.all.singleOrNull() ?: error("No unique playback work loop computes the next idle wake-up")
    val point = wake.points { opcode(Opcode.ADD_LONG_2ADDR) }.single().captureArgumentAs("interval", 1, "J")
    check(point.index == wake.method.wakeUpAdd()) { "PCM idle work-loop addition moved during discovery" }
    return point
}

/** Resolve all fade hooks, separately from track crossfade, before either plan is installed. */
internal fun PatchRuntime.preparePlaybackFades(discovery: PcmDiscovery): () -> Unit {
    val tracks = prepareTrackCalls(discovery)
    val seek = ModernVideoEndFingerprint
    check(!seek.method.isStatic && seek.parameterTypes.firstOrNull() == "J") {
        "PCM seek target ${seek.descriptor} no longer takes the desired playback position first"
    }
    val wake = prepareWakeUp()
    requirePcmExports(PlaybackFades.onSeek, PlaybackFades.wakeIntervalMs, *tracks.map { it.second }.toTypedArray())
    return {
        // Typed redirects replace the actual invoke so branches to it are also redirected.
        tracks.forEach { (call, hook) -> call.redirectTo(hook) }
        seek.before { PlaybackFades.onSeek(param(0)) }
        wake.before {
            val interval = capture("interval")
            interval.assign(PlaybackFades.wakeIntervalMs(interval))
        }
        log.info("Hooked playback fades on the owned PCM sink, discarded AudioTrack release, seek and idle loop.")
    }
}
