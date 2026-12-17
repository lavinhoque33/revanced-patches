/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-07.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.StreamSwap
import app.morphe.extension.shared.spoof.bindings.SpoofVideoStreamsPatch
import app.morphe.patches.shared.misc.fix.proto.ProtobufClassParseByteArrayWithRegistryFingerprint
import app.morphe.patches.shared.overrideResult
import app.reseam.patch.CodeScope
import app.reseam.patch.PatchRuntime
import app.reseam.patch.ValueRef
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methodTarget
import app.reseam.patch.points
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.NewField

internal const val DOWNLOADS_PACKAGE = "Lapp/morphe/extension/music/patches/downloads/"
internal const val DOWNLOAD_OBJECT = "Ljava/lang/Object;"
internal const val DOWNLOAD_STRING = "Ljava/lang/String;"
internal const val DOWNLOAD_MAP = "Ljava/util/Map;"
internal const val DOWNLOAD_LIST = "Ljava/util/List;"
internal const val DOWNLOAD_FUTURE = "Lcom/google/common/util/concurrent/ListenableFuture;"
internal const val DOWNLOAD_REGISTRY = "Lcom/google/protobuf/ExtensionRegistryLite;"
private const val STREAMING_PROTO = "Lcom/google/protos/youtube/api/innertube/StreamingDataOuterClass\$StreamingData;"
private const val INSTANT = "Lj\$/time/Instant;"
private const val SAVED_FACTORY = "rvxSavedPlayerResponse"

internal val STREAM_DOWNLOAD_VERSIONS =
    setOf("8.12.54", "8.28.54", "8.30.54", "9.15.51", "9.40.51", "9.45.51", "9.50.51")

internal fun Method.downloadTarget() = methodTarget(descriptor) { this@downloadTarget }

internal fun CodeScope.parseDownloadProto(default: FieldRef, bytes: ValueRef): ValueRef {
    val parse = ProtobufClassParseByteArrayWithRegistryFingerprint
    return call(
        parse, staticField(default).cast(parse.parameterTypes[0]), bytes,
        callStatic(DOWNLOAD_REGISTRY, "getGeneratedRegistry", "()$DOWNLOAD_REGISTRY"),
    ).cast(default.fieldType)
}

internal fun PatchRuntime.downloadProtoDefault(type: String): FieldRef =
    klass(type).classDef.staticFields.single { it.fieldType == type }.ref

private fun Method.argumentField(parameter: Int): FieldRef {
    val type = parameterTypes[parameter]
    fun String.width() = if (this == "J" || this == "D") 2 else 1
    val receiver = registersSize - parameterTypes.sumOf { it.width() } - 1
    val argument = receiver + 1 + parameterTypes.take(parameter).sumOf { it.width() }
    val write = when (type) {
        "J", "D" -> Opcode.IPUT_WIDE
        "Z" -> Opcode.IPUT_BOOLEAN
        else -> Opcode.IPUT_OBJECT
    }
    return instructions.mapNotNull {
        it.fieldRef?.takeIf { field ->
            it.opcode == write && it.regA == argument && it.regB == receiver &&
                field.definingClass == owner && field.fieldType == type
        }
    }.distinct().single()
}

/** A saved-only factory: its response proto cannot share the local marker with a stock network response. */
internal data class SavedPlayerFactory(val owner: String, val response: String) {
    fun create(scope: CodeScope, bytes: ValueRef): ValueRef = with(scope) {
        callStatic(owner, SAVED_FACTORY, "([B)$response", bytes)
    }
}

internal class PreparedStreamSwap(val factory: SavedPlayerFactory, val install: () -> Unit)

/** Traces the online transform and holder, then the two response constructors (with/without Instant). */
internal fun PatchRuntime.prepareStreamSwap(): PreparedStreamSwap {
    val diagnostics = listOf("PLAYER_REQUEST_WAS_AUTOPLAY", "PLAYER_REQUEST_CLICK_TRACKING", "ps_r")
    fun Method.transformCalls() = instructions.mapNotNull { instruction ->
        instruction.methodRef?.takeIf {
            instruction.opcode == Opcode.INVOKE_VIRTUAL && it.definingClass == owner &&
                it.returnType == returnType && it.parameterTypes == listOf(DOWNLOAD_STRING, returnType)
        }
    }
    val requestBase = bytecode.classes.asSequence().filter { owner ->
        diagnostics.all { text -> owner.methods.any { it.indexOfFirstString(text) != null } }
    }.flatMap { it.methods.asSequence() }.single {
        !it.isStatic && it.parameterTypes.size in 3..4 && it.returnType.startsWith('L') &&
            it.returnType in it.parameterTypes && it.transformCalls().size == 1
    }
    val transform = requestBase.transformCalls().single()
    val response = requestBase.returnType
    val transformIndex = requestBase.instructions.indexOfFirst { it.methodRef == transform }
    val videoId = checkNotNull(requestBase.instructions.getOrNull(transformIndex - 2)?.methodRef)
    check(videoId.definingClass == response && videoId.parameterTypes.isEmpty() && videoId.returnType == DOWNLOAD_STRING)
    val consumer = method("Music stream response holder") {
        returns("V")
        params(response)
        custom {
            instructions.map { it.opcode } == listOf(
                Opcode.IPUT_OBJECT, Opcode.IF_EQZ, Opcode.INVOKE_INTERFACE,
                Opcode.MOVE_RESULT_WIDE, Opcode.IPUT_WIDE, Opcode.RETURN_VOID,
            ) && instructions[0].fieldRef?.fieldType == response &&
                instructions[2].methodRef?.definingClass == response && instructions[2].methodRef?.returnType == "J"
        }
    }.also { it.method }

    val constructor = bytecode.classesImplementing(response).flatMap { it.methods }.single { m ->
        m.name == "<init>" && m.parameterTypes.map { if (it.startsWith('L') && it != INSTANT) "L" else it } in
            listOf(listOf("L", INSTANT, "J", "L", "L", "Z"), listOf("L", "J", "L", "L", "Z"))
    }
    val producers = bytecode.classes.flatMap { owner ->
        owner.methods.flatMap { method ->
            val code = method.instructions
            val transforms = code.indices.filter { code[it].methodRef == transform }
            if (transforms.isEmpty()) return@flatMap emptyList()
            val target = method.downloadTarget()
            val calls = target.points { where { methodRef == transform } }.all
            transforms.zip(calls).map { (index, call) ->
                val argument = code[index].invokeRegisters?.lastOrNull()
                val build = (index - 2 downTo 0).firstNotNullOfOrNull { at ->
                    code[at].methodRef?.takeIf {
                        it.returnType == constructor.owner && code[at + 1].opcode == Opcode.MOVE_RESULT_OBJECT &&
                            code[at + 1].regA == argument
                    }
                }
                // Legacy producers fan out the built wrapper to player listeners before the transform.
                val producer = build?.let { ref -> target.points { where { methodRef == ref } }.all.singleOrNull() }
                (producer ?: call).next { opcode(Opcode.MOVE_RESULT_OBJECT) } to
                    if (producer == null) response else constructor.owner
            }
        }
    }
    check(producers.isNotEmpty())
    val wrapper = klass(constructor.owner)
    val types = constructor.parameterTypes
    val proto = types.first()
    val streamIndex = if (types.size == 6) 3 else 2
    val responseProto = constructor.argumentField(0)
    val timestamp = constructor.argumentField(streamIndex - 1)
    val streamField = constructor.argumentField(streamIndex)
    val streamType = streamField.fieldType
    val retained = types.indices.map { constructor.argumentField(it) }
    val serial = wrapper.classDef.methods.single { m ->
        m.parameterTypes.isEmpty() && m.returnType == "[B" &&
            m.instructions.any { it.fieldRef == responseProto } && m.instructions.any { it.methodRef?.name == "toByteArray" }
    }.downloadTarget()
    val defaultProto = downloadProtoDefault(proto)
    val rawStreams = klass(proto).classDef.instanceFields.single { it.fieldType == STREAMING_PROTO }.ref
    val nativeFactory = wrapper.classDef.methods.single {
        it.isStatic && it.returnType == streamType && it.parameterTypes.size == 3 &&
            it.parameterTypes.drop(1) == listOf(proto, "J")
    }
    val builderInit = nativeFactory.instructions.mapNotNull { it.methodRef }.single {
        it.name == "<init>" && it.parameterTypes == listOf(proto)
    }
    val builder = klass(builderInit.definingClass).classDef
    val offlineFlag = nativeFactory.instructions.zipWithNext().mapNotNull { (read, write) ->
        write.fieldRef?.takeIf {
            write.opcode == Opcode.IPUT_BOOLEAN && read.opcode == Opcode.IGET_BOOLEAN && write.regA == read.regA &&
                it.definingClass == builder.descriptor && read.fieldRef?.definingClass == nativeFactory.parameterTypes[0]
        }
    }.single()
    val setTime = builder.methods.single {
        it.parameterTypes == listOf("J") && it.returnType == "V" &&
            it.instructions.any { insn -> insn.methodRef?.descriptor == "Ljava/lang/Long;->valueOf(J)Ljava/lang/Long;" }
    }.downloadTarget()
    val build = builder.methods.single { it.parameterTypes.isEmpty() && it.returnType == streamType }.downloadTarget()
    val streaming = klass(streamType).classDef
    val (setNetwork, network, networkValue) = builder.methods.mapNotNull { m ->
        if (m.name == "<init>" || m.isStatic || m.returnType != "V" ||
            m.parameterTypes.singleOrNull()?.startsWith('L') != true) return@mapNotNull null
        val holders = m.instructions.mapNotNull { it.methodRef }.filter { ref ->
            // The holder is built from the network value alone, or (9.50) from it and a null byte array.
            val networkHolder = ref.parameterTypes.size == 1 ||
                ref.parameterTypes.size == 2 && ref.parameterTypes[1] == "[B"
            ref.name == "<init>" && networkHolder && builder.fields.any { it.fieldType == ref.definingClass }
        }.mapNotNull { ref ->
            val holder = klass(ref.definingClass).classDef.instanceFields.singleOrNull()?.ref ?: return@mapNotNull null
            streaming.fields.singleOrNull { it.fieldType == holder.definingClass }?.let { it.ref to holder }
        }
        holders.singleOrNull()?.let { (field, value) -> Triple(m.downloadTarget(), field, value) }
    }.single()
    val stockSavedFactory = wrapper.classDef.methods.filter {
        it.isStatic && it.returnType.startsWith('L') && it.parameterTypes == listOf("[B", "J")
    }.minBy { it.instructions.size }
    val savedCtor = stockSavedFactory.instructions.mapNotNull { it.methodRef }.single {
        it.definingClass == wrapper.descriptor && it.name == "<init>" && it.parameterTypes.size == 3 &&
            it.parameterTypes.take(2) == listOf(proto, "J")
    }
    val savedOpts = stockSavedFactory.instructions.mapNotNull { it.fieldRef }.single {
        it.fieldType == savedCtor.parameterTypes[2]
    }
    val spoof = SpoofVideoStreamsPatch.setStreamingData.target
    val marker = FieldRef(proto, "rvxLocalStreamBuild", "Z")
    val installFileSource = prepareStreamFileSource()
    val ownerTag = FieldRef(wrapper.descriptor, "rvxStoredPlayerOwner", DOWNLOAD_OBJECT)
    val installClip = prepareDownloadedClip(streamType)

    return PreparedStreamSwap(SavedPlayerFactory(wrapper.descriptor, stockSavedFactory.returnType)) {
        klass(proto).classDef.addField(NewField(marker.name, "Z", (AccessFlags.PUBLIC or AccessFlags.TRANSIENT).toUInt()))
        spoof.before {
            whenInstanceOf(param(2), proto) {
                whenTrue(param(2).cast(proto).field(marker)) { returnVoid() }
            }
        }
        wrapper.classDef.addInterface("${DOWNLOADS_PACKAGE}StreamSwap\$Response;")
        wrapper.classDef.addInterface("${DOWNLOADS_PACKAGE}PlayerFallback\$StoredPlayerResponse;")
        wrapper.classDef.addField(NewField(ownerTag.name, ownerTag.fieldType, AccessFlags.PRIVATE.toUInt()))
        wrapper.addMethod(ownerTag.name, "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(ownerTag)) }
        wrapper.addMethod(ownerTag.name, "($DOWNLOAD_OBJECT)V") {
            thisObject.set(ownerTag, param(0))
            returnVoid()
        }
        wrapper.addMethod("rvxVideoId", "()$DOWNLOAD_STRING") {
            returnValue(thisObject.callInterface(response, videoId.name, videoId.proto))
        }
        wrapper.addMethod("rvxBytes", "()[B") { returnValue(thisObject.call(serial)) }
        wrapper.addMethod("rvxStreams", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(streamField)) }
        wrapper.addMethod("rvxWithBytes", "([BZ)$DOWNLOAD_OBJECT") {
            val parsed = parseDownloadProto(defaultProto, param(0))
            whenNull(parsed.field(rawStreams)) { returnValue(thisObject) }
            parsed.set(marker, param(1))
            val rebuild = newInstance(builder.descriptor, builderInit.proto, parsed)
            parsed.set(marker, bool(false))
            rebuild.set(offlineFlag, param(1))
            rebuild.call(setTime, thisObject.field(timestamp))
            val stockStreams = thisObject.field(streamField)
            whenNotNull(stockStreams) {
                val holder = stockStreams.field(network)
                whenNotNull(holder) { rebuild.call(setNetwork, holder.field(networkValue).cast(setNetwork.parameterTypes[0])) }
            }
            val rebuilt = rebuild.call(build)
            val arguments = retained.mapIndexed { index, field ->
                when (index) {
                    0 -> parsed
                    streamIndex -> rebuilt
                    else -> thisObject.field(field)
                }
            }
            returnValue(newInstance(wrapper.descriptor, constructor.proto, *arguments.toTypedArray()))
        }
        wrapper.addMethod(SAVED_FACTORY, "([B)${stockSavedFactory.returnType}", AccessFlags.PUBLIC or AccessFlags.STATIC) {
            val parsed = parseDownloadProto(defaultProto, param(0))
            whenNull(parsed) { returnNull() }
            parsed.set(marker, bool(true))
            val time = callStatic("Landroid/os/SystemClock;", "elapsedRealtime", "()J")
            val saved = newInstance(wrapper.descriptor, savedCtor.proto, parsed, time, staticField(savedOpts))
            parsed.set(marker, bool(false))
            returnValue(saved)
        }
        producers.distinctBy { (site, _) -> site }.forEach { (site, type) ->
            site.overrideResult { value -> StreamSwap.swap(value).cast(type) }
        }
        consumer.before { param(0).assign(StreamSwap.swap(param(0)).cast(response)) }
        installFileSource()
        installClip()
    }
}
