/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-11-14.
 * Written by lavinhoque33, 2026-11-13.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.interaction.crossfade

import app.reseam.patch.PatchRuntime
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.points
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

internal const val EXO_PLAYER_TYPE = "Landroidx/media3/exoplayer/ExoPlayer;"

private fun Method.references() = instructions.mapNotNull { it.methodRef }
private fun Method.fields() = instructions.mapNotNull { it.fieldRef }
private fun Method.signature(parameters: List<String>, result: String) =
    !isStatic && parameterTypes == parameters && returnType == result

/** The coordinator caches the value passed to ExoPlayer, not the separate user-volume input. */
internal fun discoverNormalizationField(
    owner: String,
    code: List<Instruction>,
    volumeName: String,
    sameValue: (call: Int, store: Int, register: Int) -> Boolean,
): FieldRef {
    val call = code.indices.single { index ->
        code[index].methodRef?.let {
            it.definingClass == EXO_PLAYER_TYPE && it.name == volumeName && it.signature(listOf("F"), "V")
        } == true
    }
    val value = requireNotNull(code[call].invokeRegisters).singleParameter()
    return (call + 1 until code.size).asSequence().mapNotNull { index ->
        val store = code[index]
        store.fieldRef?.takeIf {
            store.opcode == Opcode.IPUT && store.regA == value && it.definingClass == owner && it.fieldType == "F" &&
                sameValue(call, index, value)
        }
    }.single()
}

private fun List<Int>.singleParameter(): Int {
    check(size == 2) { "Expected receiver and one narrow parameter" }
    return this[1]
}

private fun Method.initializesSelectorGuard(field: FieldRef): Boolean {
    val code = instructions
    val read = code.indexOfFirst { it.opcode == Opcode.IGET_OBJECT && it.fieldRef == field }
    return read >= 0 && (read + 1 until code.size).any {
        code[it].opcode == Opcode.IPUT_OBJECT && code[it].fieldRef == field
    }
}

/**
 * One read-only graph rooted in the independently discovered PCM renderer/factory, not obfuscated names,
 * field order, or the inherited crossfade fingerprints. Every ambiguous relationship fails before injection.
 * 9.15 uses an AnalyticsCollector interface; 9.40 uses the concrete collector and a merged ListenerSet.
 */
internal class NativeCrossfadeBoundary(private val context: PatchRuntime, pcm: PcmDiscovery) {
    private inline fun <T> boundary(name: String, discover: () -> T): T = try {
        discover()
    } catch (error: Exception) {
        throw IllegalStateException("Native boundary $name: ${error.message}", error)
    }

    private fun cls(type: String) = requireNotNull(context.bytecode.findClass(type)) { "Missing app class $type" }
    private val classes = context.bytecode.classes

    private fun hierarchy(type: String): List<DexClass> = buildList {
        var current: String? = type
        while (current != null && current != "Ljava/lang/Object;") {
            val definition = cls(current)
            add(definition)
            current = definition.superclass
        }
    }

    private fun methods(type: String) = hierarchy(type).flatMap { it.methods }
    private fun fields(type: String) = hierarchy(type).flatMap { owner -> owner.instanceFields.map { it.ref } }

    private fun concrete(type: String): DexClass {
        val definition = cls(type)
        if (!definition.isInterface && !AccessFlags.ABSTRACT.isSet(definition.info.accessFlags)) return definition
        return classes.single {
            !it.isInterface && !AccessFlags.ABSTRACT.isSet(it.info.accessFlags) &&
                (type in it.interfaces || it.superclass == type)
        }
    }

    private fun executable(method: Method): Method = method.also {
        check(it.instructionCount > 0 && !it.isStatic) { "Native boundary has no instance body: ${it.descriptor}" }
    }

    val coordinatorType = boundary("coordinatorType") {
        pcm.factory.parameterTypes[0]
    }
    val coordinatorClass = boundary("coordinatorClass") {
        cls(coordinatorType)
    }
    val factoryMethod = boundary("factoryMethod") {
        executable(pcm.factory)
    }
    val factoryClass = boundary("factoryClass") {
        cls(factoryMethod.owner)
    }
    val exoPlayerField = boundary("exoPlayerField") {
        coordinatorClass.instanceFields.map { it.ref }.single { it.fieldType == EXO_PLAYER_TYPE }
    }
    val factoryInputs = boundary("factoryInputs") {
        factoryMethod.fields().filter { it.definingClass == coordinatorType }
            .distinct()
    }
    val sessionFieldRef = boundary("sessionFieldRef") {
        factoryInputs.single { field ->
            context.bytecode.findClass(field.fieldType)?.instanceFields
                ?.any { it.fieldType == factoryClass.descriptor } == true
        }
    }
    val sessionClass = boundary("sessionClass") {
        cls(sessionFieldRef.fieldType)
    }
    val factoryFieldRef = boundary("factoryFieldRef") {
        sessionClass.instanceFields.map { it.ref }.single { it.fieldType == factoryClass.descriptor }
    }
    val loadControlType = boundary("loadControlType") {
        factoryMethod.parameterTypes[1]
    }
    val loadControlField = boundary("loadControlField") {
        coordinatorClass.instanceFields.map { it.ref }.single {
            it.fieldType == loadControlType || context.bytecode.findClass(it.fieldType)?.interfaces
                ?.contains(loadControlType) == true
        }
    }
    val sharedStateFieldRef = boundary("sharedStateFieldRef") {
        factoryInputs.single { input ->
            input != sessionFieldRef && runCatching {
                fields(concrete(input.fieldType).descriptor).any { it.fieldType == sessionClass.descriptor }
            }.getOrDefault(false)
        }
    }
    val sharedStateClass = boundary("sharedStateClass") {
        concrete(sharedStateFieldRef.fieldType)
    }
    val sharedCallbackFieldRef = boundary("sharedCallbackFieldRef") {
        factoryInputs.single {
            it != sessionFieldRef && it != sharedStateFieldRef
        }
    }
    val sharedCallbackClass = boundary("sharedCallbackClass") {
        concrete(sharedCallbackFieldRef.fieldType)
    }
    val timelineField = boundary("timelineField") {
        fields(sharedStateClass.descriptor).single { it.fieldType == sessionClass.descriptor }
    }
    private val guardBindings = boundary("guardBindings") {
        hierarchy(sharedStateClass.descriptor).drop(1).flatMap { owner ->
            if (!AccessFlags.ABSTRACT.isSet(owner.info.accessFlags)) return@flatMap emptyList()
            owner.instanceFields.map { it.ref }.filter { field ->
                owner.methods.any { method ->
                    method.returnType == "V" && method.parameterTypes.size == 2 &&
                        method.initializesSelectorGuard(field)
                } || classes.any { implementation ->
                    // 9.15 inlines initialization into the internal player's constructor.
                    field.fieldType in implementation.interfaces && implementation.methods.any { method ->
                        method.name == "<init>" && owner.descriptor in method.parameterTypes &&
                            method.initializesSelectorGuard(field)
                    }
                }
            }.map { owner to it }
        }
    }
    val guardOwner = boundary("guardOwner") {
        guardBindings.single().first
    }
    val guardAbstractType = boundary("guardAbstractType") {
        guardOwner.descriptor
    }
    val guardField = boundary("guardField") {
        guardBindings.single().second
    }

    val exoPlayerImplClass = boundary("exoPlayerImplClass") {
        cls(classes.single { definition ->
            EXO_PLAYER_TYPE in definition.interfaces && definition.methods.any { method ->
                method.name == "<init>" && method.references().any { reference ->
                    reference.parameterTypes.firstOrNull() == "Landroid/os/Handler;" &&
                        reference.returnType.startsWith("[") &&
                        coordinatorClass.interfaces.contains(reference.definingClass)
                }
            }
        }.descriptor)
    }
    val exoImplMethods = boundary("exoImplMethods") {
        methods(exoPlayerImplClass.descriptor)
    }
    val exoImplFields = boundary("exoImplFields") {
        fields(exoPlayerImplClass.descriptor)
    }
    val playerInterfaceType = boundary("playerInterfaceType") {
        cls(EXO_PLAYER_TYPE).interfaces.single { type ->
            cls(type).methods.any { it.signature(listOf("Landroid/view/Surface;"), "V") }
        }
    }
    private fun playerMethod(parameters: List<String>, result: String): Method =
        cls(playerInterfaceType).methods.single { it.signature(parameters, result) }
    private fun nativePlayerMethod(method: Method) = exoImplMethods.single {
        it.name == method.name && it.parameterTypes == method.parameterTypes && it.returnType == method.returnType &&
            it.instructionCount > 0
    }
    val exoVolumeSetter = boundary("exoVolumeSetter") {
        executable(nativePlayerMethod(playerMethod(listOf("F"), "V")))
    }
    val rawVolumeField = boundary("rawVolumeField") {
        exoVolumeSetter.fields().filter {
            it.fieldType == "F" && it.definingClass == exoVolumeSetter.owner
        }.distinct().single()
    }
    val playerVolumeMethod = boundary("playerVolumeMethod") {
        executable(coordinatorClass.methods.single { method ->
            method.signature(listOf("F"), "V") && method.references().any {
                it.name == exoVolumeSetter.name && it.definingClass == EXO_PLAYER_TYPE
            }
        })
    }
    val playerVolumeField = boundary("playerVolumeField") {
        val method = playerVolumeMethod
        discoverNormalizationField(coordinatorType, method.instructions, exoVolumeSetter.name) { call, store, reg ->
            val atCall = method.nativeRegisterOrigin(call, reg)
            atCall != null && atCall == method.nativeRegisterOrigin(store, reg)
        }
    }
    val setPlayWhenReadyName = boundary("setPlayWhenReadyName") {
        playerMethod(listOf("Z"), "V").name
    }
    val setVideoSurfaceName = boundary("setVideoSurfaceName") {
        playerMethod(listOf("Landroid/view/Surface;"), "V").name
    }
    val releaseName = boundary("releaseName") {
        cls(EXO_PLAYER_TYPE).methods.single {
            it.signature(emptyList(), "V") && it.name != "<clinit>"
        }.name
    }

    private val isPlaying = boundary("isPlaying") {
        exoImplMethods.single { method ->
            method.signature(emptyList(), "Z") && method.instructions.any { it.literal == 3L } &&
                method.references().count { it.signature(emptyList(), "Z") } == 1
        }
    }
    val getPlayWhenReadyName = boundary("getPlayWhenReadyName") {
        isPlaying.references().single { it.signature(emptyList(), "Z") }.name
    }
    val getPlaybackStateName = boundary("getPlaybackStateName") {
        isPlaying.references().first { it.signature(emptyList(), "I") }.name
    }
    private val stateGetter = boundary("stateGetter") {
        nativePlayerMethod(playerMethodByName(getPlaybackStateName, "I"))
    }
    private fun playerMethodByName(name: String, result: String) =
        methods(exoPlayerImplClass.descriptor).first { it.name == name && it.signature(emptyList(), result) }
    val playbackInfoClass = boundary("playbackInfoClass") {
        cls(stateGetter.fields().single { it.fieldType.startsWith("L") }.fieldType)
    }
    val playbackInfoField = boundary("playbackInfoField") {
        exoImplFields.single { it.fieldType == playbackInfoClass.descriptor }
    }
    val errorField = boundary("errorField") {
        playbackInfoClass.instanceFields.map { it.ref }.single { field ->
            var type = field.fieldType
            while (type.startsWith("L") && type != "Ljava/lang/Object;") {
                if (type == "Ljava/lang/Exception;") return@single true
                type = runCatching { cls(type).superclass }.getOrNull() ?: return@single false
            }
            false
        }
    }
    val getDurationName = boundary("getDurationName") {
        exoImplMethods.single { method ->
            method.signature(emptyList(), "J") && method.instructions.any {
                it.literal == -9223372036854775807L
            }
        }.name
    }
    val getCurrentPositionName = boundary("getCurrentPositionName") {
        exoImplMethods.single { method ->
            method.signature(emptyList(), "J") && method.name != getDurationName && method.references().any {
                it.signature(listOf(playbackInfoClass.descriptor), "J")
            }
        }.name
    }

    val copyOnWriteSetType = boundary("copyOnWriteSetType") {
        "Ljava/util/concurrent/CopyOnWriteArraySet;"
    }
    fun Method.callsCopyOnWriteSet(name: String) = references().any {
        it.definingClass == copyOnWriteSetType && it.name == name
    }
    val listenerWrapperField = boundary("listenerWrapperField") {
        exoImplFields.single { field ->
            runCatching { cls(field.fieldType).methods.any { method ->
                method.name == "<init>" && method.parameterTypes.firstOrNull() == copyOnWriteSetType &&
                    "Landroid/os/Looper;" in method.parameterTypes && "Ljava/lang/Thread;" in method.parameterTypes
            } }.getOrDefault(false)
        }
    }
    val listenerWrapperClass = boundary("listenerWrapperClass") {
        cls(listenerWrapperField.fieldType)
    }
    val cauAddMethod = boundary("cauAddMethod") {
        listenerWrapperClass.methods.single {
            it.signature(listOf("Ljava/lang/Object;"), "V") && it.callsCopyOnWriteSet("add") &&
                it.instructions.any { instruction -> instruction.opcode == Opcode.NEW_INSTANCE }
        }
    }
    val cauRemoveMethod = boundary("cauRemoveMethod") {
        listenerWrapperClass.methods.single {
            it.signature(listOf("Ljava/lang/Object;"), "V") && it.callsCopyOnWriteSet("remove")
        }
    }
    val exoPlayerCwhField9x = boundary("exoPlayerCwhField9x") {
        exoImplFields.single { it.fieldType == sharedCallbackFieldRef.fieldType }
    }
    val cwhAddListenerMethod = boundary("cwhAddListenerMethod") {
        sharedCallbackClass.methods.single { method ->
            method.returnType == "V" && method.parameterTypes.size == 1 &&
                method.parameterTypes[0] != "Ljava/lang/Object;" && method.references().any {
                    it.descriptor == cauAddMethod.descriptor
                }
        }
    }
    val collectorClass = boundary("collectorClass") { cls(sharedCallbackFieldRef.fieldType) }
    val collectorAddListener = boundary("collectorAddListener") {
        requireNotNull(collectorClass.method(cwhAddListenerMethod.name, cwhAddListenerMethod.proto))
    }
    private val cwhListenerType = cwhAddListenerMethod.parameterTypes.single()
    val coordinatorCwhListenerField9x = boundary("coordinatorCwhListenerField9x") {
        coordinatorClass.instanceFields.map { it.ref }.single { field ->
            runCatching { cwhListenerType in cls(field.fieldType).interfaces }.getOrDefault(false)
        }
    }
    val cqbField = boundary("cqbField") {
        fields(sharedCallbackClass.descriptor).single { it.fieldType == playerInterfaceType }
    }
    val dltCallbackTypeOnShared = boundary("dltCallbackTypeOnShared") {
        fields(sharedCallbackClass.descriptor).single { field ->
            sharedCallbackClass.methods.any {
                it.name == "<init>" && it.parameterTypes == listOf(field.fieldType)
            }
        }
    }
    val dltFieldOnExo = boundary("dltFieldOnExo") {
        exoImplFields.single { it.fieldType == dltCallbackTypeOnShared.fieldType }
    }
    val directListenerSetField = boundary("directListenerSetField") {
        exoImplFields.single { it.fieldType == copyOnWriteSetType }
    }
    val directListenerType = boundary("directListenerType") {
        exoImplMethods.single {
            it.returnType == "V" && it.parameterTypes.size == 1 && it.callsCopyOnWriteSet("add") &&
                directListenerSetField in it.fields()
        }.parameterTypes.single()
    }
    val coordinatorListenerField = boundary("coordinatorListenerField") {
        coordinatorClass.instanceFields.map { it.ref }.single { it.fieldType == directListenerType }
    }

    val videoSurfaceClass = boundary("videoSurfaceClass") {
        cls(coordinatorClass.instanceFields.map { it.ref }.mapNotNull { field ->
            runCatching { cls(field.fieldType) }.getOrNull()
        }.single { definition ->
            definition.descriptor != sharedCallbackFieldRef.fieldType &&
                definition.descriptor != sharedStateFieldRef.fieldType && definition.descriptor != EXO_PLAYER_TYPE &&
                definition.instanceFields.any { it.fieldType == EXO_PLAYER_TYPE }
        }.descriptor)
    }
    val videoSurfaceField = boundary("videoSurfaceField") {
        coordinatorClass.instanceFields.map { it.ref }.single { it.fieldType == videoSurfaceClass.descriptor }
    }
    val releaseMethod = boundary("releaseMethod") {
        executable(exoImplMethods.single {
            it.name == releaseName && it.signature(emptyList(), "V")
        })
    }
    private val collectorReleaseCalls = boundary("collectorReleaseCalls") {
        releaseMethod.references().filter {
            it.definingClass == sharedCallbackFieldRef.fieldType && it.signature(emptyList(), "V")
        }
    }
    val collectorRelease = boundary("collectorRelease") {
        check(collectorReleaseCalls.size <= 1) { "Ambiguous direct collector release" }
        collectorReleaseCalls.singleOrNull()?.let { reference ->
            executable(sharedCallbackClass.methods.single {
                it.name == reference.name && it.signature(emptyList(), "V")
            })
        }
    }
    val releasePost = boundary("releasePost") {
        if (collectorRelease != null) null else {
            val code = releaseMethod.instructions
            val handler = code.withIndex().single { (_, instruction) ->
                instruction.opcode == Opcode.IGET_OBJECT &&
                    instruction.fieldRef?.definingClass == sharedCallbackClass.descriptor
            }
            val handlerRegister = checkNotNull(handler.value.regA)
            val post = code.withIndex().single { (index, instruction) ->
                index > handler.index && instruction.invokeRegisters?.firstOrNull() == handlerRegister &&
                    instruction.methodRef?.signature(listOf("Ljava/lang/Runnable;"), "V") == true &&
                    releaseMethod.nativeRegisterOrigin(index, handlerRegister) ==
                        NativeRegisterOrigin(listOf(handler.index), false)
            }
            val ref = checkNotNull(post.value.methodRef)
            releaseMethod.crossfadeTarget().points { where { methodRef == ref } }.all.single { it.index == post.index }
        }
    }
    val videoSurfaceExoField = boundary("videoSurfaceExoField") {
        videoSurfaceClass.instanceFields.map { it.ref }.single { it.fieldType == EXO_PLAYER_TYPE }
    }

    val stopVideo = boundary("stopVideo") { executable(StopVideoFingerprint.method) }
    val medialibPlayerClass = stopVideo.classDef
    val pauseVideo = boundary("pauseVideo") { executable(PauseVideoFingerprint.method) }
    val playVideo = boundary("playVideo") { executable(PlayVideoFingerprint.method) }
    val loadVideoMethod = boundary("loadVideoMethod") { executable(LoadVideoFingerprint.method) }
    val playNextInQueueMethod = boundary("playNextInQueueMethod") { executable(MedialibNextFingerprint.method) }
    val playNext = boundary("playNext") {
        executable(CoordinatorNextFingerprint(coordinatorType).method)
    }
    val playerChainField = boundary("playerChainField") {
        medialibPlayerClass.instanceFields.map { it.ref }.single { field ->
            field in playNextInQueueMethod.fields() && context.bytecode.findClass(field.fieldType)?.isInterface == true
        }
    }
    val delegateClasses = boundary("delegateClasses") {
        classes.filter { definition ->
            !definition.isInterface && playerChainField.fieldType in definition.interfaces &&
                definition.instanceFields.any { it.fieldType == playerChainField.fieldType }
        }.map { definition ->
            definition to definition.instanceFields.single { it.fieldType == playerChainField.fieldType }.ref
        }.also { check(it.isNotEmpty()) { "No native player-chain decorators" } }
    }
    val modeSwitch = boundary("modeSwitch") { executable(AudioVideoToggleFingerprint.method) }
    val dismiss = boundary("dismiss") { executable(HandleDismissWatchEventFingerprint.method) }
    val watchWhileDismissed = boundary("watchWhileDismissed") { executable(WatchWhileDismissedFingerprint.method) }
    val loopState = boundary("loopState") { executable(LoopStateAdapterFingerprint.method) }
    val sleepState = boundary("sleepState") { executable(SleepStateBinding(sleepStates.descriptor).method) }
    private val effectOwner = boundary("effectOwner") { AudioEffectSessionFingerprint.method.classDef }
    val openSession = boundary("openSession") { OpenAudioEffectSessionFingerprint(effectOwner.descriptor).method }

    val descriptorClass = boundary("descriptorClass") {
        cls(loadVideoMethod.parameterTypes.single())
    }
    private val mediaRecord = boundary("mediaRecord") {
        descriptorClass.methods.filter { it.parameterTypes.isEmpty() }.mapNotNull { getter ->
            runCatching { cls(getter.returnType) }.getOrNull()?.let { record -> getter to record }
        }.single { (_, record) -> record.methods.any { method ->
            method.name == "<init>" && method.parameterTypes.firstOrNull()
                ?.contains("StreamingDataOuterClass") == true
        } }
    }
    val mediaGetter = boundary("mediaGetter") {
        mediaRecord.first
    }
    val mediaIdClass = boundary("mediaIdClass") {
        mediaRecord.second
    }
    private val mediaConstructor = boundary("mediaConstructor") {
        mediaIdClass.methods.single { method ->
            method.name == "<init>" && method.parameterTypes.firstOrNull()
                ?.contains("StreamingDataOuterClass") == true
        }
    }
    val descriptorId: FieldRef = boundary("descriptorId") {
        val code = mediaConstructor.instructions
        val source = mediaConstructor.parameterTypes[1]
        code.withIndex().filter { (_, instruction) ->
            instruction.opcode == Opcode.IGET_OBJECT && instruction.fieldRef?.let {
                it.definingClass == source && it.fieldType == "Ljava/lang/String;"
            } == true
        }.mapNotNull { (readIndex, instruction) ->
            val register = checkNotNull(instruction.regA)
            (readIndex + 1 until code.size).firstNotNullOfOrNull { index ->
                val store = code[index]
                store.fieldRef?.takeIf {
                    store.opcode == Opcode.IPUT_OBJECT && store.regA == register &&
                        it.definingClass == mediaIdClass.descriptor && it.fieldType == "Ljava/lang/String;" &&
                        mediaConstructor.nativeRegisterOrigin(index, register) ==
                            NativeRegisterOrigin(listOf(readIndex), false)
                }
            }
        }.distinct().single()
    }

    fun summary(rendererBranchCount: Int) =
        "Owned native graph: coordinator=$coordinatorType factory=${factoryMethod.descriptor} " +
            "player=${exoPlayerImplClass.descriptor} state=$sharedStateFieldRef collector=$sharedCallbackFieldRef " +
            "listeners=$listenerWrapperField release=${if (collectorRelease == null) "inlined" else "called"} " +
            "decorators=${delegateClasses.size} PCM-branches=$rendererBranchCount"

    init {
        check(pcm.rendererBranchCount == 4) { "Expected four stock PCM construction branches" }
        check(loadVideoMethod.parameterTypes.size == 1) { "Native load descriptor ABI changed" }
        check(cauAddMethod.parameterTypes == cauRemoveMethod.parameterTypes) {
            "Event dispatcher add/remove listener types differ"
        }
    }
}

private fun MethodRef.signature(parameters: List<String>, result: String) =
    parameterTypes == parameters && returnType == result
