/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-11-12.
 * Modified by lavinhoque33, 2026-11-14.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.interaction.crossfade

import app.morphe.extension.music.patches.crossfade.bindings.PcmAudioProcessorAdapter
import app.morphe.extension.music.patches.crossfade.bindings.PcmFadeBridge
import app.reseam.patch.CodeScope
import app.reseam.patch.ExtMethod
import app.reseam.patch.PatchRuntime
import app.reseam.patch.ValueRef
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef

internal fun requirePcmExports(vararg exports: ExtMethod) {
    exports.forEach { hook ->
        val target = hook.target.method
        check(target.isStatic && AccessFlags.PUBLIC.isSet(target.info.accessFlags)) {
            "PCM hook ${target.descriptor} is not a public static export"
        }
    }
}

private fun PatchRuntime.requireTypeAccess(from: String, type: String) {
    val cls = bytecode.findClass(type.trimStart('[')) ?: error("PCM ABI class missing: $type")
    check(from.substringBeforeLast('/', "") == cls.descriptor.substringBeforeLast('/', "") ||
        AccessFlags.PUBLIC.isSet(cls.info.accessFlags)
    ) { "PCM ABI class ${cls.descriptor} is inaccessible from $from" }
}

private fun PatchRuntime.requireFieldAccess(from: String, field: FieldRef, static: Boolean = false) {
    val owner = field.definingClass
    requireTypeAccess(from, owner)
    val cls = checkNotNull(bytecode.findClass(owner))
    val declared = cls.fields.singleOrNull { it.name == field.name && it.fieldType == field.fieldType }
        ?: error("PCM ABI field missing: $owner->${field.name}:${field.fieldType}")
    val flags = declared.accessFlags
    val samePackage = from.substringBeforeLast('/', "") == owner.substringBeforeLast('/', "")
    val accessible = from == owner || !AccessFlags.PRIVATE.isSet(flags) &&
        (AccessFlags.PUBLIC.isSet(flags) || samePackage || AccessFlags.PROTECTED.isSet(flags) &&
            bytecode.findClass(from)?.superclassChain?.any { it.descriptor == owner } == true)
    check(AccessFlags.STATIC.isSet(flags) == static && accessible) {
        "PCM ABI field $owner->${field.name} is inaccessible from $from"
    }
}

private val voidProcessorHooks = listOf(
    "d" to PcmFadeBridge.flush,
    "e" to PcmFadeBridge.queueEndOfStream,
    "g" to PcmFadeBridge.reset,
    "j" to PcmFadeBridge.flush,
)
private val booleanProcessorHooks = listOf("h" to PcmFadeBridge.isActive, "i" to PcmFadeBridge.isEnded)

/** These methods implement the installed APK's AudioProcessor ABI directly, without reflection. */
private fun installAdapter(abi: PcmNativeAbi, state: FieldRef) {
    val adapter = PcmAudioProcessorAdapter.target
    adapter.classDef.addInterface(abi.processorType)
    adapter.addMethod("a", "(J)J") { returnValue(param(0)) }
    adapter.addMethod("b", "(${abi.formatType})${abi.formatType}") {
        val format = param(0)
        val supported = PcmFadeBridge.configure(
            thisObject.field(state), format.field(abi.sampleRate), format.field(abi.channelCount),
            format.field(abi.encoding),
        )
        whenTrue(supported) { returnValue(format) }
        returnValue(staticField(abi.notSet))
    }
    adapter.addMethod("c", "()$PCM_BUFFER") { returnValue(PcmFadeBridge.getOutput(thisObject.field(state))) }
    adapter.addMethod("f", "($PCM_BUFFER)V") {
        PcmFadeBridge.queueInput(thisObject.field(state), param(0))
        returnVoid()
    }
    // d and j are the old and current flush entry points; g resets the processor.
    voidProcessorHooks.forEach { (name, hook) ->
        adapter.addMethod(name, "()V") {
            call(hook, thisObject.field(state))
            returnVoid()
        }
    }
    booleanProcessorHooks.forEach { (name, hook) ->
        adapter.addMethod(name, "()Z") { returnValue(call(hook, thisObject.field(state))) }
    }
}

private fun CodeScope.processorState(receiver: ValueRef, pcm: PcmDiscovery, state: FieldRef): ValueRef {
    val field = receiver.field(pcm.sinkChain).field(pcm.chainArray)
    val processors = if (pcm.chainArray.fieldType == pcm.abi.arrayType) field else field.cast(pcm.abi.arrayType)
    return processors.get(processors.size().minus(int(1))).cast(PcmAudioProcessorAdapter.descriptor).field(state)
}

/** Resolve the complete native/extension surface before the caller installs anything. */
internal fun PatchRuntime.preparePcmCrossfade(pcm: PcmDiscovery): () -> Unit {
    val abi = pcm.abi
    val adapter = PcmAudioProcessorAdapter.target.classDef
    val state = PcmAudioProcessorAdapter.state.ref
    val constructor = adapter.methods.singleOrNull { it.name == "<init>" && it.proto == "()V" }
    check(adapter.interfaces.isEmpty() && adapter.methods.size == 1 &&
        constructor != null && AccessFlags.PUBLIC.isSet(constructor.info.accessFlags)
    ) { "PCM adapter must be the unmodified concrete extension class" }
    requireFieldAccess(adapter.descriptor, state)
    requireTypeAccess(adapter.descriptor, abi.processorType)
    requireTypeAccess(adapter.descriptor, abi.formatType)
    listOf(abi.sampleRate, abi.channelCount, abi.encoding).forEach { requireFieldAccess(adapter.descriptor, it) }
    requireFieldAccess(adapter.descriptor, abi.notSet, static = true)
    requirePcmExports(
        PcmFadeBridge.create, PcmFadeBridge.configure, PcmFadeBridge.getOutput, PcmFadeBridge.queueInput,
        PcmFadeBridge.beginPlayer, PcmFadeBridge.endPlayer, PcmFadeBridge.cancelPlayer, PcmFadeBridge.sinkConfigured,
        PcmFadeBridge.sinkFlushed, PcmFadeBridge.beginPlayed, PcmFadeBridge.played, PcmFadeBridge.sessionId,
        PcmFadeBridge.normalization,
        *voidProcessorHooks.map { it.second }.toTypedArray(), *booleanProcessorHooks.map { it.second }.toTypedArray(),
    )

    val sink = pcm.sinkConfigure.pcmTarget()
    val receiver = pcm.sinkConfigure.owner
    listOf(pcm.sinkChain, pcm.chainArray, pcm.sampleMime, pcm.outputHolder, pcm.nativeTrack, state).forEach {
        requireFieldAccess(receiver, it)
    }
    requireTypeAccess(receiver, abi.processorType)
    requireTypeAccess(receiver, pcm.outputTrackType)
    val sourceFormatType = checkNotNull(pcm.sourceFormat.instruction.fieldRef).fieldType
    val factory = pcm.factory.pcmTarget()
    val throws = factory.points("PCM factory exceptional exits") { opcode(Opcode.THROW) }.all
    val position = pcm.sinkPosition.pcmTarget()
    val flush = pcm.sinkFlush.pcmTarget()
    val chainSize = pcm.chainSize
    val chain = chainSize.method.method
    requireTypeAccess(chain.owner, adapter.descriptor)
    val size = buildInstructions {
        literal(
            Opcode.ADD_INT_LIT8, checkNotNull(chainSize.instruction.regA), 3,
            checkNotNull(chainSize.instruction.regB),
        )
    }.single()

    return {
        installAdapter(abi, state)
        // One replacement at the original 22b instruction, so all branches see the expanded size.
        chain.replaceInstruction(chainSize.index, size)
        pcm.chainArrayAtReturn.before {
            val processors = capture("processors")
            processors.set(processors.size().minus(int(1)), newInstance(adapter.descriptor).cast(abi.processorType))
        }
        factory.before { PcmFadeBridge.beginPlayer() }
        factory.after { PcmFadeBridge.endPlayer(result) }
        throws.forEach { it.before { PcmFadeBridge.cancelPlayer() } }

        // Native code reuses the configuration parameter and sometimes the receiver slot. Keep the original
        // sink receiver and capture the native format after its proven object write, not from a reused slot.
        val source = sink.reserveLocal("pcmSourceFormat", sourceFormatType)
        pcm.sourceFormat.after { local(source).assign(capture("format")) }
        sink.after {
            PcmFadeBridge.sinkConfigured(processorState(thisObject, pcm, state), thisObject,
                local(source).field(pcm.sampleMime))
        }
        position.before {
            val holder = thisObject.field(pcm.outputHolder)
            whenInstanceOf(holder, pcm.outputTrackType) {
                val track = holder.cast(pcm.outputTrackType).field(pcm.nativeTrack)
                whenNotNull(track) {
                    val token = processorState(thisObject, pcm, state)
                    val generation = PcmFadeBridge.beginPlayed(token, thisObject, track)
                    val head = track.callVirtual(PCM_TRACK, "getPlaybackHeadPosition", "()I")
                    PcmFadeBridge.played(token, track, head, generation)
                }
            }
        }
        flush.before { PcmFadeBridge.sinkFlushed(processorState(thisObject, pcm, state)) }
        log.info("Installed owned ${abi.processorType} PCM gain after silence/speed for ${pcm.rendererBranchCount} " +
            "native renderer branches; ExoPlayer factory ${pcm.factory.descriptor}, sink $receiver.")
    }
}
