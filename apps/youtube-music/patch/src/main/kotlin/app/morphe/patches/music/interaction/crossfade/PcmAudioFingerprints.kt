/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-11-12.
 * Modified by lavinhoque33, 2026-11-14.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.music.interaction.crossfade

import app.morphe.patches.music.utils.playservice.is_9_00_or_greater
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.jumps
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.typeRef
import app.reseam.patch.dex.writers
import app.reseam.patch.method
import app.reseam.patch.methodTarget
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

internal const val PCM_TRACK = "Landroid/media/AudioTrack;"
internal const val PCM_BUFFER = "Ljava/nio/ByteBuffer;"
private const val PLAYER = "Landroidx/media3/exoplayer/ExoPlayer;"
private const val HANDLER = "Landroid/os/Handler;"
private const val OBJECT = "Ljava/lang/Object;"
private const val STRING = "Ljava/lang/String;"
private const val RENDERER_BRANCHES = 4

internal data class PcmNativeAbi(
    val processorType: String,
    val formatType: String,
    val sampleRate: FieldRef,
    val channelCount: FieldRef,
    val encoding: FieldRef,
    val notSet: FieldRef,
) {
    val arrayType = "[$processorType"
}

internal data class PcmDiscovery(
    val abi: PcmNativeAbi,
    val chainSize: PointTarget,
    val chainArrayAtReturn: PointTarget,
    val factory: Method,
    val rendererBranchCount: Int,
    val sinkConfigure: Method,
    val sourceFormat: PointTarget,
    val sampleMime: FieldRef,
    val sinkChain: FieldRef,
    val chainArray: FieldRef,
    val sinkPosition: Method,
    val sinkFlush: Method,
    val outputHolder: FieldRef,
    val outputTrackType: String,
    val nativeTrack: FieldRef,
)

internal fun Method.pcmTarget() = methodTarget(descriptor) { this@pcmTarget }
internal fun Method.pcmRef() = MethodRef(owner, name, proto)

private fun PatchRuntime.pcmDeclaration(reference: FieldRef): FieldRef {
    val cls = checkNotNull(bytecode.findClass(reference.definingClass)) {
        "PCM field owner missing: ${reference.definingClass}"
    }
    return (sequenceOf(cls) + cls.superclassChain.asSequence()).firstNotNullOfOrNull { owner ->
        owner.fields.singleOrNull { it.name == reference.name && it.fieldType == reference.fieldType }?.ref
    } ?: error("PCM field ${reference.definingClass}->${reference.name}:${reference.fieldType} has no declaration")
}

private fun Method.hasPcmWriter(index: Int, register: Int, writer: Int): Boolean =
    writers(index, register)?.let { !it.fromEntry && it.indices.singleOrNull() == writer } == true

private fun DexClass.isPcmProcessor(): Boolean {
    if (!isInterface) return false
    val members = virtualMethods
    val configure = members.singleOrNull {
        it.name == "b" && it.parameterTypes == listOf(it.returnType) && it.returnType.startsWith('L')
    } ?: return false
    val signatures = mapOf(
        "a" to "(J)J", "b" to configure.proto, "c" to "()$PCM_BUFFER", "d" to "()V", "e" to "()V",
        "f" to "($PCM_BUFFER)V", "g" to "()V", "h" to "()Z", "i" to "()Z", "j" to "()V",
    )
    return members.size == signatures.size && members.all { signatures[it.name] == it.proto }
}

private fun PatchRuntime.discoverPcmAbi(): PcmNativeAbi {
    val processors = bytecode.classes.filter(DexClass::isPcmProcessor)
    val processor = processors.singleOrNull() ?: error("PCM AudioProcessor ABI matched ${processors.size} interfaces")
    val formatType = checkNotNull(processor.method("b")).returnType
    val format = checkNotNull(bytecode.findClass(formatType)) { "PCM AudioFormat class $formatType is missing" }
    val constructor = checkNotNull(format.method("<init>", "(III)V")) { "PCM AudioFormat has no (III) constructor" }
    val firstArg = constructor.registersSize - constructor.insSize + 1
    val fields = List(3) { parameter ->
        val argument = firstArg + parameter
        val stores = constructor.instructions.withIndex().mapNotNull { (index, insn) ->
            val field = insn.fieldRef ?: return@mapNotNull null
            if (insn.opcode != Opcode.IPUT || insn.regA != argument || insn.regB != firstArg - 1 ||
                field.definingClass != formatType || field.fieldType != "I"
            ) return@mapNotNull null
            // The constructor reuses the sample-rate register for its derived bytes-per-frame field.
            if (constructor.writers(index, argument)?.let { it.fromEntry && it.indices.isEmpty() } == true) field
            else null
        }
        stores.singleOrNull() ?: error("PCM AudioFormat argument ${parameter + 1} has ${stores.size} direct stores")
    }
    check(fields.distinct().size == 3) { "PCM AudioFormat fields overlap" }
    val notSet = format.staticFields.singleOrNull { it.fieldType == formatType }?.ref
        ?: error("PCM AudioFormat NOT_SET sentinel is ambiguous or absent")
    return PcmNativeAbi(processor.descriptor, formatType, fields[0], fields[1], fields[2], notSet)
}

private data class Chain(
    val constructor: Method,
    val size: PointTarget,
    val arrayAtReturn: PointTarget,
    val array: FieldRef,
)

private fun PatchRuntime.discoverPcmChain(abi: PcmNativeAbi): Chain {
    val constructors = methods("PCM processor chain constructor") {
        name("<init>")
        returns("V")
        paramCount(3)
        param(0, abi.arrayType)
    }.all.map { it.method }.filter { method ->
        method.parameterTypes.drop(1).all { type ->
            bytecode.findClass(type)?.let { cls ->
                (listOf(cls) + cls.superclassChain).any { abi.processorType in it.interfaces }
            } == true
        }
    }
    val chain = constructors.singleOrNull() ?: error("PCM processor chain matched ${constructors.size} constructors")
    val code = chain.instructions
    val target = chain.pcmTarget()
    val allocation = target.points("PCM unified processor array") {
        opcode(Opcode.NEW_ARRAY)
        type(abi.arrayType)
    }.single()
    val allocationIndex = allocation.index
    val arrayRegister = checkNotNull(allocation.instruction.regA)
    val sizeIndex = allocationIndex - 1
    val size = code[sizeIndex]
    check(size.opcode == Opcode.ADD_INT_LIT8 && size.literal == 2L && size.regA == allocation.instruction.regB) {
        "PCM array allocation no longer reserves exactly two native slots"
    }
    val firstArg = chain.registersSize - chain.insSize + 1
    val inputLength = code[sizeIndex - 1]
    check(inputLength.opcode == Opcode.ARRAY_LENGTH && inputLength.regA == size.regB && inputLength.regB == firstArg) {
        "PCM array size is not derived from the custom processor array"
    }
    check(chain.hasPcmWriter(sizeIndex, checkNotNull(size.regB), sizeIndex - 1) &&
        chain.hasPcmWriter(allocationIndex, checkNotNull(size.regA), sizeIndex)
    ) { "PCM allocation can bypass the custom-array length or expanded size instruction" }
    val stores = code.withIndex().filter { it.value.opcode == Opcode.APUT_OBJECT }
    check(stores.map { it.value.regA } == listOf(firstArg + 1, firstArg + 2) &&
        stores.all { it.value.regB == arrayRegister } && stores.last().index == code.lastIndex - 1 &&
        code.last().opcode == Opcode.RETURN_VOID && code.count { it.opcode == Opcode.RETURN_VOID } == 1
    ) { "PCM chain no longer appends silence then speed to the unified array" }
    val arrayStore = code[allocationIndex + 1]
    val arrayField = checkNotNull(arrayStore.fieldRef)
    check(arrayStore.opcode == Opcode.IPUT_OBJECT && arrayStore.regA == arrayRegister &&
        arrayStore.regB == firstArg - 1 && arrayField.definingClass == chain.owner &&
        arrayField.fieldType in listOf(abi.arrayType, OBJECT)
    ) { "PCM chain does not store its processor array on its own receiver" }
    check(chain.hasPcmWriter(code.lastIndex, arrayRegister, allocationIndex)) {
        "PCM processor array register is not stable at constructor return"
    }
    check(code.indices.none { index ->
        val jumps = chain.jumps(index)
        jumps?.branch == code.lastIndex || jumps?.cases?.containsValue(code.lastIndex) == true
    }) { "PCM constructor can skip the final processor store" }
    val sizePoint = allocation.previous {
        where { this == size }
    }
    check(sizePoint.index == sizeIndex) { "PCM processor array size instruction moved" }
    val exit = allocation.captureAs("processors", abi.arrayType).next { opcode(Opcode.RETURN_VOID) }
    check(exit.index == code.lastIndex)
    return Chain(chain, sizePoint, exit, arrayField)
}

private fun PatchRuntime.discoverRendererFactory(chain: Method): Pair<Method, Int> {
    val constructor = chain.pcmRef()
    // 9.45 routes three renderer branches through a static chain factory; 9.15 constructs it inline.
    // 9.50 builds the sink in a static helper instead, which creates either a chain subclass or the chain
    // itself on its two mutually exclusive paths, so each call of the helper is one branch.
    val subclassConstructors = bytecode.classes.filter { it.superclass == chain.owner }
        .flatMap { owner -> owner.methods.filter { it.name == "<init>" } }
        .filter { init -> init.instructions.any { it.methodRef == constructor } }
        .mapTo(mutableSetOf()) { it.pcmRef() }
    val wrappers = bytecode.classes.flatMap { it.methods }.filter { method ->
        if (!method.isStatic) return@filter false
        val returnsChain = method.returnType == chain.owner
        method.instructions.any {
            val ref = it.methodRef
            ref == constructor || (!returnsChain && ref in subclassConstructors)
        }
    }.mapTo(mutableSetOf()) { it.pcmRef() }
    val renderers = (wrappers + constructor).flatMap { factory ->
        methods("PCM renderer factory calling $factory") {
            param(0, HANDLER)
            calls(factory)
            custom { returnType.startsWith('[') }
        }.all.map { it.method }
    }.distinctBy { it.descriptor }
    val renderer = renderers.singleOrNull() ?: error("PCM renderer chain matched ${renderers.size} owners")
    val branches = renderer.instructions.count { it.methodRef == constructor || it.methodRef in wrappers }
    check(branches == RENDERER_BRANCHES) {
        "PCM renderer ${renderer.descriptor} covers $branches/$RENDERER_BRANCHES native construction branches"
    }
    val factory = method("PCM cold/warm ExoPlayer factory") {
        returns(PLAYER)
        paramCount(3)
        param(0, renderer.owner)
        param(2, "I")
        custom { !isStatic }
    }.method
    check(factory.instructions.any { it.opcode == Opcode.RETURN_OBJECT } && factory.instructions.none {
        it.opcode?.isReturn == true && it.opcode != Opcode.RETURN_OBJECT
    }) { "PCM factory ${factory.descriptor} has no stable player return" }
    return factory to branches
}

/** The only eligible source is the native read of the input format from the configuration parameter. */
internal fun pcmSourceFormatRead(
    code: List<Instruction>, before: Int, configurationRegister: Int, formatType: String,
): Int? = (0 until before).singleOrNull { index ->
    val insn = code[index]
    insn.opcode == Opcode.IGET_OBJECT && insn.regB == configurationRegister && insn.fieldRef?.fieldType == formatType
}

/** Reaching definitions include wide writes, switches and exception handlers. */
private fun Method.requireStableSourceFormat(source: Int) {
    val code = instructions
    val register = checkNotNull(code[source].regA)
    val returns = code.indices.filter { code[it].opcode == Opcode.RETURN_VOID }
    check(returns.isNotEmpty() && returns.all { hasPcmWriter(it, register, source) }) {
        "PCM format read does not reach every successful exit of $descriptor in v$register"
    }
}

internal fun PatchRuntime.discoverPcmCrossfade(): PcmDiscovery {
    check(is_9_00_or_greater) { "Owned PCM requires YouTube Music 9.00 or newer" }
    val abi = discoverPcmAbi()
    val chain = discoverPcmChain(abi)
    val (factory, branches) = discoverRendererFactory(chain.constructor)
    val sinkTarget = method("PCM sink configuration") {
        returns("V")
        paramCount(1)
        strings("audio/raw")
        accesses { type(chain.constructor.owner) }
        custom { !isStatic && classDef.instanceFields.any { it.fieldType == chain.constructor.owner } }
    }
    val sink = sinkTarget.method
    val sinkCode = sink.instructions
    val raw = sinkTarget.points { string("audio/raw") }.single().index
    val mime = sinkCode.asSequence().drop(raw + 1).firstNotNullOfOrNull { insn ->
        insn.fieldRef?.takeIf { insn.opcode == Opcode.IGET_OBJECT && it.fieldType == STRING }
    } ?: error("PCM sink ${sink.descriptor} no longer reads the advertised MIME type")
    val configRegister = sink.registersSize - 1
    val source = pcmSourceFormatRead(sinkCode, raw, configRegister, mime.definingClass)
        ?: error("PCM sink has no unique source-format read before negotiating audio/raw")
    check(sink.writers(source, configRegister)?.let { it.fromEntry && it.indices.isEmpty() } == true) {
        "PCM source format is not read from the original configuration receiver"
    }
    sink.requireStableSourceFormat(source)
    val sourceRead = sinkCode[source]
    val format = sinkTarget.points("PCM source format") { where { this == sourceRead } }
        .single().captureAs("format", mime.definingClass)
    check(format.index == source)
    val cls = sink.classDef
    val sinkHierarchy = cls.superclassChain.mapTo(mutableSetOf(cls.descriptor)) { it.descriptor }
    val sinkChain = sinkCode.asSequence().mapNotNull { insn ->
        insn.fieldRef?.takeIf {
            insn.opcode == Opcode.IGET_OBJECT && it.fieldType == chain.constructor.owner &&
                it.definingClass in sinkHierarchy
        }
    }.distinct().singleOrNull() ?: error("PCM sink chain field is ambiguous or absent")
    val position = cls.methods.singleOrNull { !it.isStatic && it.proto == "(Z)J" }
        ?: error("PCM sink ${cls.descriptor} has no unique (Z)J hardware position query")
    val holderCandidates = position.instructions.mapNotNull { insn ->
        insn.fieldRef?.takeIf {
            insn.opcode == Opcode.IGET_OBJECT && it.fieldType.startsWith('L') && it.definingClass in sinkHierarchy
        }
    }.distinct()
    val tracks = cls.methods.asSequence().flatMap { it.instructions.asSequence() }
        .mapNotNull { it.fieldRef }.filter { it.fieldType == PCM_TRACK }.distinct().toList()
    val holderTracks = tracks.flatMap { track ->
        val owner = bytecode.findClass(track.definingClass) ?: error("PCM output owner missing: ${track.definingClass}")
        val types = (listOf(owner) + owner.superclassChain).flatMapTo(mutableSetOf()) { it.interfaces + it.descriptor }
        holderCandidates.filter { it.fieldType in types }.map { it to track }
    }
    val (outputHolder, nativeTrack) = holderTracks.singleOrNull()
        ?: error("PCM hardware position query matched ${holderTracks.size} output holders with an AudioTrack")
    val pauseTrack = MethodRef(PCM_TRACK, "pause", "()V")
    val flush = cls.methods.singleOrNull { method ->
        !method.isStatic && method.proto in listOf("()V", "(Z)V") && method.instructions.count {
            it.opcode == Opcode.IPUT_WIDE && it.fieldRef?.definingClass == cls.descriptor
        } >= 4 && method.instructions.any { it.methodRef == pauseTrack }
    } ?: error("PCM sink ${cls.descriptor} has no unique flush owning the AudioTrack pause and timestamp reset")
    return PcmDiscovery(
        abi, chain.size, chain.arrayAtReturn, factory, branches, sink, format,
        pcmDeclaration(mime), pcmDeclaration(sinkChain), pcmDeclaration(chain.array), position, flush,
        pcmDeclaration(outputHolder), nativeTrack.definingClass, pcmDeclaration(nativeTrack),
    )
}
