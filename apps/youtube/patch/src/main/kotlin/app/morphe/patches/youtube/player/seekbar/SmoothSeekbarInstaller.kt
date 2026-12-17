/*
 * Portions of this file are ported from Morphe:
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5532
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.patches.youtube.player.seekbar

import app.morphe.patches.shared.exactFlags
import app.morphe.extension.youtube.patches.player.bindings.SmoothSeekbarPatch
import app.morphe.patches.youtube.utils.playservice.is_21_04_or_greater
import app.morphe.patches.youtube.utils.seekbar.hookShortsSeekCommit
import app.morphe.patches.youtube.utils.seekbar.shortsSeekbarHooked
import app.morphe.patches.youtube.utils.videoEndFingerprint
import app.morphe.patches.youtube.video.information.SeekFingerprint
import app.morphe.patches.youtube.video.information.onCreateHookWithPlayer
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val RECT = "Landroid/graphics/Rect;"
private const val VIEW = "Landroid/view/View;"
private const val ENUM = "Ljava/lang/Enum;"
private const val CANVAS_SAVE = "Landroid/graphics/Canvas;"
private const val MATH = "Ljava/lang/Math;"

/** A step that may follow its predecessor after any number of instructions. */
private const val ANYWHERE = Int.MAX_VALUE

/** The seek sources the extension starts a transition for. Their names are kept in the seek source enum. */
private val SEEK_SOURCE_NAMES = listOf(
    "SEEK_SOURCE_DOUBLE_TAP_TO_SEEK",
    "SEEK_SOURCE_DOUBLE_TAP_TO_SKIP_CHAPTER",
    "SEEK_SOURCE_MACRO_MARKER_LIST_ITEM",
)

/**
 * The seekbar and the player controller are obfuscated differently in every app version. Each one of these was
 * traced to the shapes the matchers below look for, so the setting is offered on these versions only.
 */
private val SMOOTH_SEEKBAR_VERSIONS = setOf("20.05.46", "21.13.164", "21.39.525", "21.45.90", "21.49.128")

internal fun isSmoothSeekbarVersionSupported(versionName: String?) =
    versionName != null && versionName in SMOOTH_SEEKBAR_VERSIONS

/**
 * One step of a run of instructions: [test] is the instruction, and [gap] is the number of instructions that
 * may lie between it and the step before it.
 */
private class Step(val gap: Int = 0, val test: (Instruction) -> Boolean)

/**
 * The first run of instructions that fits [steps] in order, as the index of each step. A step that has
 * several candidates is tried at each of them until the steps after it fit, so a too early candidate does
 * not hide the run.
 */
private fun List<Instruction>.findRun(
    steps: List<Step>,
    step: Int = 0,
    after: Int = -1,
    run: List<Int> = emptyList(),
): List<Int>? {
    if (step == steps.size) return run

    val current = steps[step]
    val last = if (step == 0 || current.gap == ANYWHERE) lastIndex else minOf(lastIndex, after + 1 + current.gap)
    for (index in after + 1..last) {
        if (!current.test(this[index])) continue

        findRun(steps, step + 1, index, run + index)?.let { return it }
    }
    return null
}

private fun Instruction.isOpcode(vararg opcodes: Opcode) = opcode in opcodes

private fun Instruction.isVirtualCall(proto: String) =
    isOpcode(Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE) && methodRef?.proto == proto

private fun Instruction.isCall(proto: String) =
    isOpcode(Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE, Opcode.INVOKE_DIRECT, Opcode.INVOKE_STATIC) &&
        methodRef?.proto == proto

private fun Instruction.isStaticCall(owner: String, name: String, proto: String) =
    isOpcode(Opcode.INVOKE_STATIC) &&
        methodRef.let { it?.definingClass == owner && it.name == name && it.proto == proto }

private fun Instruction.isCall(owner: String, name: String, proto: String) =
    isOpcode(Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_DIRECT) &&
        methodRef.let { it?.definingClass == owner && it.name == name && it.proto == proto }

private fun Instruction.isFieldRead(opcode: Opcode, owner: String, type: String? = null) =
    isOpcode(opcode) && fieldRef.let { it?.definingClass == owner && (type == null || it.fieldType == type) }

private fun Instruction.isFieldWrite(opcode: Opcode, type: String) =
    isOpcode(opcode) && fieldRef?.fieldType == type

/**
 * Where a progress update of the seekbar copies the played part for drawing, and what it reads to draw it.
 *
 * @property copyStore The store of the copy of the played part, which is what the seekbar draws.
 * @property boundsField The bounds of the whole seekbar, which the played part is a part of.
 * @property playedTimeGetter The getter of the time of the played part.
 * @property draggedGetter The getter of whether the thumb is dragged.
 * @property durationHolder The holder of the duration the seekbar stands for.
 * @property duration The duration in the holder.
 */
internal class ProgressSeam(
    val copyStore: Int,
    val boundsField: FieldRef,
    val playedTimeGetter: MethodRef,
    val draggedGetter: MethodRef,
    val durationHolder: FieldRef,
    val duration: FieldRef,
)

/**
 * The run that copies the played part. Older versions read the played part between the two stores of the drawing
 * state, so the copy may follow its stores after one instruction.
 */
private fun copySteps(owner: String) = listOf(
    Step { it.isFieldRead(Opcode.IGET_OBJECT, owner) },
    Step(gap = 1) { it.isFieldWrite(Opcode.IPUT_OBJECT, RECT) },
    Step(gap = 1) { it.isOpcode(Opcode.NEW_INSTANCE) && it.typeRef == RECT },
    Step { it.isCall(RECT, "<init>", "(Landroid/graphics/Rect;)V") },
    Step { it.isFieldWrite(Opcode.IPUT_OBJECT, RECT) },
)

/**
 * The run that scales the progress: the bounds, the time of the played part followed by the time of the
 * thumb, whether the thumb is dragged (then the thumb is at the time of the thumb, else at the time of the played
 * part), and the holder of the duration, which is set on change. The video information hooks insert their length
 * and dispatch calls before the branch, so up to three instructions may lie before it.
 */
private fun scaleSteps(owner: String) = listOf(
    Step { it.isFieldRead(Opcode.IGET_OBJECT, owner, RECT) },
    Step { it.isFieldRead(Opcode.IGET_OBJECT, owner, RECT) },
    Step { it.isCall(RECT, "set", "(Landroid/graphics/Rect;)V") },
    Step(ANYWHERE) { it.isVirtualCall("()J") },
    Step { it.isOpcode(Opcode.MOVE_RESULT_WIDE) },
    Step { it.isCall("()J") },
    Step { it.isOpcode(Opcode.MOVE_RESULT_WIDE) },
    Step(ANYWHERE) { it.isVirtualCall("()Z") },
    Step { it.isOpcode(Opcode.MOVE_RESULT) },
    Step(gap = 3) { it.isOpcode(Opcode.IF_EQ) },
    Step(ANYWHERE) { it.isFieldRead(Opcode.IGET_OBJECT, owner) },
    Step { it.isOpcode(Opcode.IGET_WIDE) && it.fieldRef?.fieldType == "J" },
    Step { it.isOpcode(Opcode.CMP_LONG) },
    Step { it.isOpcode(Opcode.IF_EQZ) },
    Step { it.isFieldWrite(Opcode.IPUT_WIDE, "J") },
)

/**
 * Finds the seam of the progress update of the seekbar, or null if the method is not that update.
 */
internal fun findProgressSeam(code: List<Instruction>, owner: String): ProgressSeam? {
    val copy = code.findRun(copySteps(owner)) ?: return null
    val scale = code.findRun(scaleSteps(owner)) ?: return null

    return ProgressSeam(
        copyStore = copy.last(),
        boundsField = code[scale[1]].fieldRef ?: return null,
        playedTimeGetter = code[scale[3]].methodRef ?: return null,
        draggedGetter = code[scale[7]].methodRef ?: return null,
        durationHolder = code[scale[10]].fieldRef ?: return null,
        duration = code[scale[11]].fieldRef ?: return null,
    )
}

/**
 * The drawing of the seekbar.
 *
 * @property draw The start of the drawing, after the checks that skip it.
 * @property thumbLoad The load of the x of the thumb, which is kept between the ends of the seekbar.
 */
internal class ThumbSeam(val draw: Int, val thumbLoad: Int)

/** Finds where the drawing starts and where it reads the x of the thumb, or null if it is not that drawing. */
internal fun findThumbSeam(code: List<Instruction>, owner: String): ThumbSeam? {
    val run = code.findRun(
        listOf(
            Step { it.isCall(CANVAS_SAVE, "save", "()I") },
            Step(ANYWHERE) { it.isFieldRead(Opcode.IGET, owner, "I") },
            Step { it.isStaticCall(MATH, "max", "(II)I") },
            Step { it.isOpcode(Opcode.MOVE_RESULT) },
            Step { it.isStaticCall(MATH, "min", "(II)I") },
        )
    ) ?: return null

    return ThumbSeam(draw = run[0], thumbLoad = run[1])
}

/**
 * Finds the getter of the playback time in a method of the player controller that restarts the playback at its
 * current time, which it reads from that getter.
 */
internal fun findPlaybackTimeGetter(code: List<Instruction>, owner: String): MethodRef? {
    val run = code.findRun(
        listOf(
            Step { it.isVirtualCall("()J") && it.methodRef?.definingClass == owner },
            Step(gap = 5) { it.literal == 69L },
        )
    ) ?: return null

    return code[run[0]].methodRef
}

private fun MethodTarget.pointAt(index: Int): PointTarget {
    val instruction = method.instructions[index]
    return points { where { this == instruction } }.all.single { it.index == index }
}

/**
 * The callback of the media player that logs [logName], or null if no method or several do. These stop and
 * resume the clock of the Shorts seekbar after its native progress updates confirm playback. The names are
 * logged by YouTube 21.13 and newer, each in one method. 20.05 does not log them, so Shorts keep native drawing.
 */
private fun mediaPlayerEvent(logName: String): MethodTarget? =
    methods("media player $logName") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("V")
        strings(logName)
    }.all.singleOrNull()

/** The callbacks that tell the Short that plays is paused or plays. */
private class MediaPlayerPlaybackCallbacks(val pausing: List<MethodTarget>, val playing: MethodTarget)

/** @return The callbacks, or null if the pause or the play is not found. The stop is optional. */
private fun findMediaPlayerPlaybackCallbacks(): MediaPlayerPlaybackCallbacks? {
    val paused = mediaPlayerEvent("onPaused()") ?: return null
    // The role of the player is logged in 21.45 and newer.
    val playing = mediaPlayerEvent("onPlaying()") ?: mediaPlayerEvent("onPlaying(role=%s)") ?: return null
    val stopped = mediaPlayerEvent("onStopped()")

    return MediaPlayerPlaybackCallbacks(listOfNotNull(paused, stopped), playing)
}

/**
 * Lets the Shorts seekbar keep its own clock: the scrub commit is observed before the app dispatches it, and the
 * pause and play of the media player stop and resume the clock. Without both, Shorts keep native drawing.
 */
private fun PatchRuntime.installShortsSmoothSeekbar(callbacks: MediaPlayerPlaybackCallbacks?) {
    if (callbacks == null || !shortsSeekbarHooked) {
        val missingHook = if (callbacks == null) "media-player pause or play callback" else "scrub completion"
        log.warn("\"Smooth seekbar\" keeps native Shorts drawing: $missingHook could not be resolved.")
        return
    }

    hookShortsSeekCommit(SmoothSeekbarPatch.onShortsSeekCommitted)
    callbacks.pausing.forEach { it.before { SmoothSeekbarPatch.onShortsPlayerPaused(thisObject) } }
    callbacks.playing.before { SmoothSeekbarPatch.onShortsPlayerPlaying(thisObject) }
    SmoothSeekbarPatch.isShortsPauseHookInstalled.target.alwaysReturn(true)
}

private class SmoothSeekbarSeams(
    val progress: MethodTarget,
    val progressSeam: ProgressSeam,
    val onDraw: MethodTarget,
    val thumbSeam: ThumbSeam,
    val seek: MethodTarget,
    val playbackTimeGetter: MethodRef,
)

/**
 * Makes the played part of the player seekbar and its thumb move continuously instead of once per progress update.
 *
 * @return If the hooks were installed, so the setting is offered. If a spot is not found nothing is changed,
 * and a warning tells why the setting is not offered.
 */
internal fun PatchRuntime.installSmoothSeekbar(): Boolean {
    val versionName = manifest.versionName
    if (!isSmoothSeekbarVersionSupported(versionName)) {
        log.warn("\"Smooth seekbar\" is not supported on $versionName: the seekbar was not traced on this version.")
        return false
    }

    val seams = findSmoothSeekbarSeams() ?: return false
    val playbackCallbacks = findMediaPlayerPlaybackCallbacks()

    installSmoothSeekbarHooks(seams)
    installShortsSmoothSeekbar(playbackCallbacks)
    return true
}

private fun PatchRuntime.findSmoothSeekbarSeams(): SmoothSeekbarSeams? {
    fun missing(seam: String): SmoothSeekbarSeams? {
        log.warn("\"Smooth seekbar\" is not supported: $seam could not be resolved.")
        return null
    }

    val seekbarType = methods("smooth seekbar view") {
        returns("V")
        strings("timed_markers_width")
    }.all.singleOrNull()?.owner ?: return missing("native seekbar view")
    val seekbarClass = klass(seekbarType)

    val progress = seekbarClass.methods("smooth seekbar progress update") { returns("V"); params() }.all
        .filter { findProgressSeam(it.method.instructions, seekbarType) != null }
        .singleOrNull() ?: return missing("progress update in $seekbarType")
    val progressSeam = findProgressSeam(progress.method.instructions, seekbarType)
        ?: return missing("progress update in $seekbarType")

    val onDraw = seekbarClass.methods("smooth seekbar draw") { name("onDraw") }.all.singleOrNull()
        ?: return missing("thumb draw in $seekbarType")
    val thumbSeam = findThumbSeam(onDraw.method.instructions, seekbarType)
        ?: return missing("thumb draw in $seekbarType")

    val seek = if (is_21_04_or_greater) SeekFingerprint else videoEndFingerprint
    if (!isSeekMethod(seek)) return missing("seek sources")

    val playbackTime = klass(seek.owner).methods("smooth seekbar playback clock") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("V")
        params()
    }.all.mapNotNull { findPlaybackTimeGetter(it.method.instructions, seek.owner) }.distinct().singleOrNull()
        ?: return missing("playback clock in ${seek.owner}")

    return SmoothSeekbarSeams(progress, progressSeam, onDraw, thumbSeam, seek, playbackTime)
}

/**
 * The seek method is `seek(long time, SeekSource source): boolean`, and calls with a transition are told apart
 * by the name of the source, so the source must be the enum that names them.
 */
private fun isSeekMethod(seek: MethodTarget): Boolean {
    val method = seek.method
    val parameters = method.parameterTypes
    if (method.isStatic || method.returnType != "Z" || parameters.size != 2 || parameters[0] != "J") return false

    val source = klass(parameters[1]).classDef
    return source.superclass == ENUM &&
        SEEK_SOURCE_NAMES.all { name -> source.methods.any { m -> m.instructions.any { it.stringValue == name } } }
}

private fun PatchRuntime.installSmoothSeekbarHooks(seams: SmoothSeekbarSeams) {
    val seam = seams.progressSeam
    val seekbarClass = klass(seams.progress.owner)
    val playerClass = klass(seams.seek.owner)

    seekbarClass.classDef.addInterface(SmoothSeekbarPatch.ProgressBar.descriptor)
    seekbarClass.addMethod("patch_getProgressBarBounds", "()$RECT") {
        returnValue(thisObject.field(seam.boundsField))
    }
    seekbarClass.addMethod("patch_getProgressDuration", "()J") {
        returnValue(thisObject.field(seam.durationHolder).field(seam.duration))
    }
    seekbarClass.addMethod("patch_getProgressTime", "()J") {
        returnValue(thisObject.callVirtual(seam.playedTimeGetter.definingClass, seam.playedTimeGetter.name, "()J"))
    }
    seekbarClass.addMethod("patch_isThumbDragged", "()Z") {
        returnValue(thisObject.callVirtual(seam.draggedGetter.definingClass, seam.draggedGetter.name, "()Z"))
    }
    val thumbField = seams.onDraw.method.instructions[seams.thumbSeam.thumbLoad].fieldRef!!
    seekbarClass.addMethod("patch_getThumbX", "()I") {
        returnValue(thisObject.field(thumbField))
    }

    // The player controller tells the time the video really is at, not the time of the last progress update.
    val clock = seams.playbackTimeGetter
    playerClass.classDef.addInterface(SmoothSeekbarPatch.PlaybackClock.descriptor)
    playerClass.addMethod("patch_getVideoTime", "()J") {
        returnValue(thisObject.callVirtual(clock.definingClass, clock.name, "()J"))
    }
    onCreateHookWithPlayer(SmoothSeekbarPatch.setPlayer)

    seams.seek.before { SmoothSeekbarPatch.onSeek(param(1)) }

    // The progress update is hooked after the copy is stored, which no branch targets.
    seams.progress.pointAt(seam.copyStore).captureArgumentAs("played", 1, RECT).after {
        SmoothSeekbarPatch.setPlayedRect(thisObject, capture("played"))
    }

    seams.onDraw.pointAt(seams.thumbSeam.thumbLoad).captureAs("thumbX", "I").after {
        capture("thumbX").assign(SmoothSeekbarPatch.getThumbX(thisObject, capture("thumbX")))
    }

    // The drawing starts after the checks that skip it, and branches arrive at its first instruction.
    seams.onDraw.pointAt(seams.thumbSeam.draw).before { SmoothSeekbarPatch.onSeekbarDraw(thisObject) }
}
