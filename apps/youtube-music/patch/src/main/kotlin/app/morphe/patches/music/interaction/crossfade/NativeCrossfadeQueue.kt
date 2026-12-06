/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.interaction.crossfade

import app.morphe.extension.music.patches.bindings.CrossfadeManager
import app.morphe.extension.music.patches.crossfade.bindings.QueueAdvanceBridge
import app.morphe.extension.music.patches.misc.bindings.MediaNotificationControlsPatch
import app.morphe.patches.shared.misc.media.MediaSessionSetPlaybackStateFingerprint
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.registerWordCount
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.writers
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val ENUM = "Ljava/lang/Enum;"
private const val MAP = "Ljava/util/Map;"
private const val SESSION_CAPTURE = "crossfadeSession"
private const val STATE_CAPTURE = "crossfadeNativeState"

/** The command builder's result must be the object passed to the native NEXT dispatcher. */
internal fun nativeQueueCommandReferences(code: List<Instruction>, nextTypes: Set<String>): Set<MethodRef> = buildSet {
    for (index in 0 until code.size - 2) {
        val call = code[index]
        if (call.opcode != Opcode.INVOKE_VIRTUAL && call.opcode != Opcode.INVOKE_VIRTUAL_RANGE) continue
        val builder = call.methodRef ?: continue
        val parameters = builder.parameterTypes
        if (parameters.size != 3 || parameters[2] != MAP || parameters[0] !in nextTypes) continue
        val result = code[index + 1]
        if (result.opcode != Opcode.MOVE_RESULT_OBJECT) continue
        val invoke = code[index + 2]
        if (invoke.opcode != Opcode.INVOKE_INTERFACE && invoke.opcode != Opcode.INVOKE_INTERFACE_RANGE) continue
        val command = invoke.methodRef ?: continue
        if (command.returnType == "V" && command.parameterTypes.singleOrNull() == builder.returnType &&
            invoke.invokeRegisters?.getOrNull(1) == result.regA
        ) add(command)
    }
}

/** A comparable snapshot of Reseam's reaching definitions for one live register. */
internal data class NativeRegisterOrigin(val writers: List<Int>, val fromEntry: Boolean)

internal fun Method.nativeRegisterOrigin(index: Int, register: Int): NativeRegisterOrigin? =
    writers(index, register)?.let { NativeRegisterOrigin(it.indices, it.fromEntry) }

/** Capture the actual session and state operands, before presentation-only filtering if installed. */
internal data class NativePublication(val session: Int, val state: Int, val filterIndex: Int?)

internal fun nativePublicationAt(
    code: List<Instruction>,
    publicationIndex: Int,
    filter: MethodRef,
    origin: (Int, Int) -> NativeRegisterOrigin?,
): NativePublication {
    val publication = code[publicationIndex]
    check(publication.methodRef == PUBLISH_PLAYBACK_STATE)
    val args = checkNotNull(publication.invokeRegisters)
    check(args.size == 2) { "Invalid MediaSession publication arguments" }
    val (session, state) = args
    if ((0 until publicationIndex).none { code[it].methodRef == filter }) {
        return NativePublication(session, state, null)
    }
    // The typed notification hook can put the filter result in a temporary and assign it to the
    // native publication register with move-object. Follow those copies through every predecessor.
    val visited = mutableSetOf<Pair<Int, Int>>()
    val filterSources = mutableSetOf<Int?>()
    fun findFilter(index: Int, register: Int) {
        if (!visited.add(index to register)) return
        val reaching = checkNotNull(origin(index, register)) { "No MediaSession state data flow" }
        if (reaching.fromEntry) filterSources.add(null)
        reaching.writers.forEach { writer ->
            when (code[writer].opcode) {
                Opcode.MOVE_OBJECT, Opcode.MOVE_OBJECT_FROM16, Opcode.MOVE_OBJECT_16 ->
                    findFilter(writer, checkNotNull(code[writer].regB))
                Opcode.MOVE_RESULT_OBJECT ->
                    filterSources.add((writer - 1).takeIf { code.getOrNull(it)?.methodRef == filter })
                else -> filterSources.add(null)
            }
        }
    }
    findFilter(publicationIndex, state)
    if (filterSources.all { it == null }) return NativePublication(session, state, null)
    val candidate = checkNotNull(filterSources.singleOrNull()) {
        "Different notification filter states converge at MediaSession publication"
    }
    val sessionOrigin = origin(candidate, session)
    check(sessionOrigin != null && sessionOrigin == origin(publicationIndex, session)) {
        "Notification filtering no longer preserves the native publication owner"
    }
    val nativeState = checkNotNull(code[candidate].invokeRegisters).single()
    return NativePublication(session, nativeState, candidate)
}

private fun preparePublication(publication: PointTarget): () -> Unit {
    val method = publication.method.method
    val filter = MediaNotificationControlsPatch.changePlaybackState.ref
    val plan = nativePublicationAt(method.instructions, publication.index, filter, method::nativeRegisterOrigin)
    val filteredAt = plan.filterIndex
    if (filteredAt == null) {
        val point = publication.captureArgumentAs(SESSION_CAPTURE, 0).captureArgumentAs(STATE_CAPTURE, 1)
        return { point.before { QueueAdvanceBridge.capture(capture(SESSION_CAPTURE), capture(STATE_CAPTURE)) } }
    }

    // When this patch runs after notification presentation has already been installed, capture at the
    // filter instead. Do not move/delay unrelated lyrics, scrobbling or Discord observers.
    val anchor = publication.method.points { where { methodRef == filter } }.all.single { it.index == filteredAt }
    val point = anchor.captureArgumentAs(STATE_CAPTURE, 0)
    val sessionWriter = checkNotNull(method.writers(filteredAt, plan.session))
    if (sessionWriter.fromEntry) {
        check(sessionWriter.indices.isEmpty()) { "MediaSession receiver is not one incoming parameter" }
        val parameter = method.parameterAt(plan.session)
        check(parameter != null && method.parameterTypes[parameter] == MEDIA_SESSION) {
            "MediaSession receiver is not a typed session parameter"
        }
        return { point.before { QueueAdvanceBridge.capture(param(parameter), capture(STATE_CAPTURE)) } }
    }
    val owner = publication.writer(0).captureAs(SESSION_CAPTURE, MEDIA_SESSION)
    check(owner.index < filteredAt) { "MediaSession receiver is defined after the native state is filtered" }
    return { point.before { QueueAdvanceBridge.capture(capture(SESSION_CAPTURE), capture(STATE_CAPTURE)) } }
}

private fun Method.parameterAt(register: Int): Int? {
    var start = registersSize - insSize + if (isStatic) 0 else 1
    for ((index, type) in parameterTypes.withIndex()) {
        if (register == start) return index
        start += registerWordCount(type)
    }
    return null
}

internal fun PatchRuntime.prepareCrossfadeQueueHooks(): () -> Unit {
    // Reuse the app's canonical MediaSession publisher, including any additional successful native call sites.
    val publicationMethod = MediaSessionSetPlaybackStateFingerprint
    val publications = publicationMethod.points { where { methodRef == PUBLISH_PLAYBACK_STATE } }.all
    check(publications.isNotEmpty()) { "Native MediaSession playback-state publication was not found" }
    val installCaptures = publications.map(::preparePublication)
    val sessionReleases = MediaSessionReleaseMethods.points { where { methodRef == RELEASE_MEDIA_SESSION } }.all
        .map { it.captureArgumentAs("releasedSession", 0) }
    check(sessionReleases.isNotEmpty()) { "Native MediaSession release was not found" }

    val nextTypes = bytecode.classes.asSequence().filter { it.superclass == ENUM }.filter { definition ->
        definition.method("<clinit>", "()V")?.instructions?.any { it.stringValue == "NEXT" } == true
    }.map { it.descriptor }.toSet()
    check(nextTypes.isNotEmpty()) { "Native NEXT enum missing" }
    val builders = nextTypes.flatMap { type ->
        methods("Crossfade native command builders for $type") {
            paramCount(3)
            param(0, type)
            param(2, MAP)
        }.all.map { it.method.pcmRef() }
    }.distinct()
    val navigation = builders.flatMap { builder ->
        methods("Crossfade NEXT command construction via $builder") { calls(builder) }.all
    }.distinctBy { it.method.descriptor }
        .flatMap { nativeQueueCommandReferences(it.method.instructions, nextTypes) }.distinct().singleOrNull()
        ?: error("Native NEXT navigation dispatcher was not uniquely resolved")
    val navigationEntries = bytecode.classesImplementing(navigation.definingClass).mapNotNull { owner ->
        owner.method(navigation.name, navigation.proto)?.takeIf { it.instructionCount > 0 && !it.isStatic }
            ?.crossfadeTarget()
    }
    check(navigationEntries.isNotEmpty()) { "Native NEXT navigation has no executable dispatcher" }
    requirePcmExports(QueueAdvanceBridge.capture, QueueAdvanceBridge.release)

    return {
        installCaptures.forEach { it() }
        sessionReleases.forEach { point -> point.after { QueueAdvanceBridge.release(capture("releasedSession")) } }
        navigationEntries.forEach { it.before { CrossfadeManager.onQueueCommand() } }
    }
}
