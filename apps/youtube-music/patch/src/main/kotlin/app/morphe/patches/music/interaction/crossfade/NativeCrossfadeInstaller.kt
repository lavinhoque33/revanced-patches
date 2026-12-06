/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.interaction.crossfade

import app.morphe.extension.music.patches.bindings.CrossfadeManager
import app.morphe.extension.music.patches.crossfade.bindings.PcmFadeBridge
import app.morphe.patches.shared.addInMorpheOrder
import app.morphe.patches.shared.mainactivity.getMainActivityMethod
import app.morphe.patches.shared.mainactivity.onStartMethod
import app.morphe.patches.shared.mainactivity.onStopMethod
import app.morphe.patches.shared.makePublic
import app.reseam.patch.ClassTarget
import app.reseam.patch.ExtMethod
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.fieldTarget
import app.reseam.patch.methodTarget
import app.reseam.patch.points
import app.reseam.patch.redirectTo
import app.reseam.patch.replace
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef

private const val OBJECT = "Ljava/lang/Object;"
private const val SURFACE = "Landroid/view/Surface;"
private const val RUNNABLE = "Ljava/lang/Runnable;"
private const val MANAGER = "Lapp/morphe/extension/music/patches/CrossfadeManager"

internal fun Method.crossfadeTarget(): MethodTarget = methodTarget(descriptor) { this@crossfadeTarget }

private fun DexClass.crossfadeTarget(): ClassTarget = classTarget(descriptor) { this@crossfadeTarget }

private fun ClassTarget.addAccess(name: String) = classDef.addInterface(MANAGER + '$' + name + ";")

private fun ClassTarget.getter(name: String, field: FieldRef, type: String = OBJECT) =
    addMethod(name, "()$type") { returnValue(thisObject.field(field)) }

private fun ClassTarget.setter(name: String, field: FieldRef) = addMethod(name, "($OBJECT)V") {
    thisObject.set(field, param(0).cast(field.fieldType))
    returnVoid()
}

private fun MethodTarget.calls(ref: MethodRef) = points { where { methodRef == ref } }.all

internal fun MethodTarget.installModeSwitchHooks() {
    before { CrossfadeManager.onVideoToggle(thisObject) }
    installVoidExitHook(CrossfadeManager.onVideoToggleFinished)
}

internal fun MethodTarget.installMiniplayerDismissalHook() {
    // Player Components can add an alternate dismissal return; instrument the completed body.
    val hook = CrossfadeManager.onQueueDismissed
    addInMorpheOrder(this, hook) { installVoidExitHook(hook) }
}

private fun MethodTarget.installVoidExitHook(hook: ExtMethod) {
    val target = hook.target
    val call = buildInstructions { invokeStatic(target.owner, target.name, target.proto) }.single()
    val ret = buildInstructions { returnVoid() }
    val body = method
    // Replace the branch target rather than inserting in front of it.
    for (index in body.findAllIndices(Opcode.RETURN_VOID).asReversed()) {
        body.replaceInstruction(index, call)
        body.insertInstructions(index + 1, ret)
    }
}

/** Resolves everything required for the native install, even when the sink was discovered successfully. */
internal fun PatchRuntime.prepareNativeCrossfade(native: NativeCrossfadeBoundary): () -> Unit = with(native) {
    val installQueue = prepareCrossfadeQueueHooks()
    val stopActivity = onStopMethod.also { requireVoidBody(it.method) }
    val startActivity = onStartMethod.also { requireVoidBody(it.method) }
    val destroyActivity = getMainActivityMethod("onDestroy").also { requireVoidBody(it.method) }
    requireVoidBody(modeSwitch)
    requireVoidBody(watchWhileDismissed)

    val closeEffect = CloseAudioEffectSessionFingerprint.calls(SEND_BROADCAST).single()
    val openEffect = openSession.crossfadeTarget().calls(SEND_BROADCAST).single()
    val directRelease = collectorRelease?.crossfadeTarget()
    val postedRelease = releasePost?.captureArgumentAs("collectorRelease", 1, RUNNABLE)
    check((directRelease == null) != (postedRelease == null)) { "Expected one collector release ABI" }

    val load = loadVideoMethod.crossfadeTarget()
    val loadLog = load.method.instructions.indexOfFirst {
        it.stringValue?.startsWith("MedialibPlayer.loadVideo(") == true
    }
    val loadTrace = if (loadLog >= 0) load.points {
        where {
            methodRef?.let { ref ->
                ref.returnType == "V" && ref.parameterTypes.takeLast(2) ==
                    listOf("Ljava/lang/String;", "[Ljava/lang/Object;")
            } == true
        }
    }.all.firstOrNull { it.index > loadLog }?.let { point ->
        val ref = checkNotNull(point.instruction.methodRef)
        val receiver = if (point.instruction.opcode in setOf(Opcode.INVOKE_STATIC, Opcode.INVOKE_STATIC_RANGE)) 0 else 1
        point.captureArgumentAs("loadArguments", ref.parameterTypes.lastIndex + receiver)
    } else null

    fun exoTarget(name: String, proto: String) = exoImplMethods.single {
        it.name == name && it.proto == proto && it.instructionCount > 0 && !it.isStatic
    }.crossfadeTarget()

    val ready = exoTarget(setPlayWhenReadyName, "(Z)V")
    val playerMethods = listOf(
        "patch_getPlaybackState" to exoTarget(getPlaybackStateName, "()I"),
        "patch_getPlayWhenReady" to exoTarget(getPlayWhenReadyName, "()Z"),
        "patch_getCurrentPosition" to exoTarget(getCurrentPositionName, "()J"),
        "patch_getDuration" to exoTarget(getDurationName, "()J"),
        "patch_setPlayWhenReady" to ready,
        "patch_release" to releaseMethod.crossfadeTarget(),
        "patch_setVideoSurface" to exoTarget(setVideoSurfaceName, "($SURFACE)V"),
    )
    check(AccessFlags.PUBLIC.isSet(exoVolumeSetter.info.accessFlags) &&
        exoVolumeSetter.classDef.method("patch_setVolume", "(F)V") == null
    ) { "Native raw volume body cannot supply the owned ExoPlayerAccess bridge" }

    val bridgeFields = listOf(
        guardField, sharedStateFieldRef, exoPlayerCwhField9x, cqbField, dltCallbackTypeOnShared,
        playbackInfoField, errorField, descriptorId, timelineField, rawVolumeField, dltFieldOnExo,
        directListenerSetField, listenerWrapperField,
    ).distinct().map { ref ->
        val owner = checkNotNull(bytecode.findClass(ref.definingClass))
        check(owner.fields.count { it.name == ref.name && it.fieldType == ref.fieldType } == 1)
        fieldTarget("${ref.definingClass}->${ref.name}") { ref }
    }
    requirePcmExports(
        CrossfadeManager.isCrossfadeAvailable, CrossfadeManager.isPlaybackFadesAvailable,
        CrossfadeManager.onBeforeStopVideo, CrossfadeManager.onBeforePlayNext, CrossfadeManager.onBeforeLoadVideo,
        CrossfadeManager.onQueueDismissed, CrossfadeManager.onQueueCommand, CrossfadeManager.onPauseVideo,
        CrossfadeManager.onPlayVideo, CrossfadeManager.onLoopStateChanged, CrossfadeManager.onSleepTimerStateChanged,
        CrossfadeManager.onVideoToggle, CrossfadeManager.onVideoToggleFinished, CrossfadeManager.closeAudioEffectSession,
        CrossfadeManager.traceSessionBroadcast, CrossfadeManager.onActivityStop, CrossfadeManager.onActivityStart,
        CrossfadeManager.onActivityDestroy, CrossfadeManager.traceAppVolumeBefore, CrossfadeManager.traceAppVolumeAfter,
        CrossfadeManager.traceRawVolumeBefore, CrossfadeManager.traceRawVolumeAfter, CrossfadeManager.tracePlayWhenReady,
        CrossfadeManager.filterVolume, PcmFadeBridge.sessionId,
    )
    if (loadTrace != null) requirePcmExports(CrossfadeManager.traceNativeLoad)
    requirePcmExports(
        if (directRelease != null) CrossfadeManager.shouldSuppressCollectorRelease
        else CrossfadeManager.filterAnalyticsRelease,
    )
    val install: () -> Unit = {
        makePublic(*bridgeFields.toTypedArray())
        installQueue()

        stopVideo.crossfadeTarget().before {
            whenTrue(CrossfadeManager.onBeforeStopVideo(thisObject, param(0))) { returnVoid() }
        }
        dismiss.crossfadeTarget().before { CrossfadeManager.onQueueDismissed() }
        watchWhileDismissed.crossfadeTarget().installMiniplayerDismissalHook()
        playNext.crossfadeTarget().before {
            whenTrue(CrossfadeManager.onBeforePlayNext(thisObject)) { returnVoid() }
        }
        playNextInQueueMethod.crossfadeTarget().before { CrossfadeManager.onQueueCommand() }
        modeSwitch.crossfadeTarget().installModeSwitchHooks()
        pauseVideo.crossfadeTarget().before { CrossfadeManager.onPauseVideo() }
        playVideo.crossfadeTarget().before { CrossfadeManager.onPlayVideo(thisObject) }
        load.before { CrossfadeManager.onBeforeLoadVideo(thisObject, param(0)) }
        loadTrace?.before { CrossfadeManager.traceNativeLoad(capture("loadArguments")) }
        loopState.crossfadeTarget().before { CrossfadeManager.onLoopStateChanged(param(0)) }
        sleepState.crossfadeTarget().before { CrossfadeManager.onSleepTimerStateChanged(param(0)) }
        closeEffect.redirectTo(CrossfadeManager.closeAudioEffectSession)
        openEffect.redirectTo(CrossfadeManager.traceSessionBroadcast)
        stopActivity.before { CrossfadeManager.onActivityStop() }
        startActivity.before { CrossfadeManager.onActivityStart() }
        destroyActivity.before { CrossfadeManager.onActivityDestroy() }

        directRelease?.before {
            whenTrue(CrossfadeManager.shouldSuppressCollectorRelease()) { returnVoid() }
        }
        postedRelease?.before {
            val runnable = capture("collectorRelease")
            runnable.assign(CrossfadeManager.filterAnalyticsRelease(runnable))
        }

        coordinatorClass.crossfadeTarget().apply {
            addAccess("PlayerCoordinatorAccess")
            getter("patch_getExoPlayer", exoPlayerField)
            getter("patch_getSession", sessionFieldRef)
            getter("patch_getLoadControl", loadControlField)
            getter("patch_getSharedState", sharedStateFieldRef)
            getter("patch_getSharedCallback", sharedCallbackFieldRef)
            getter("patch_getVideoSurface", videoSurfaceField)
            getter("patch_getCoordinatorListener", coordinatorListenerField)
            getter("patch_getVolume", playerVolumeField, "F")
            addMethod("patch_setPlayerWithBindings", "($OBJECT)V") {
                val incoming = param(0).cast(exoPlayerImplClass.descriptor)
                val collector = incoming.field(exoPlayerCwhField9x)
                collector.call(collectorAddListener.crossfadeTarget(), thisObject.field(coordinatorCwhListenerField9x))
                thisObject.set(exoPlayerField, incoming)
                returnVoid()
            }
        }

        playerVolumeMethod.crossfadeTarget().apply {
            before { CrossfadeManager.traceAppVolumeBefore(thisObject, param(0)) }
            after { CrossfadeManager.traceAppVolumeAfter(thisObject, param(0)) }
        }
        ready.before { CrossfadeManager.tracePlayWhenReady(thisObject, param(0)) }
        // App normalization goes into the raw stock body; PCM gain is applied only to samples.
        val rawSetter = exoVolumeSetter.clone("patch_setVolume").crossfadeTarget()
        rawSetter.before { CrossfadeManager.traceRawVolumeBefore(thisObject, param(0)) }
        rawSetter.after { CrossfadeManager.traceRawVolumeAfter(thisObject, param(0)) }
        exoVolumeSetter.crossfadeTarget().replace {
            thisObject.call(rawSetter, CrossfadeManager.filterVolume(thisObject, param(0)))
            returnVoid()
        }

        exoPlayerImplClass.crossfadeTarget().apply {
            addAccess("ExoPlayerAccess")
            for ((name, target) in playerMethods) {
                addMethod(name, target.proto) {
                    val args = target.parameterTypes.indices.map { param(it) }.toTypedArray()
                    val value = thisObject.call(target, *args)
                    if (target.returnType == "V") returnVoid() else returnValue(value)
                }
            }
            addMethod("patch_getAudioSessionId", "()I") { returnValue(PcmFadeBridge.sessionId(thisObject)) }
            addMethod("patch_hasPlaybackError", "()Z") {
                whenNull(thisObject.field(playbackInfoField).field(errorField)) { returnFalse() }
                returnTrue()
            }
            getter("patch_getRawVolume", rawVolumeField, "F")
            setter("patch_setDltCallback", dltFieldOnExo)
            val directListenerBridges = listOf(
                "patch_addDirectListener" to "add", "patch_removeDirectListener" to "remove",
            )
            for ((name, operation) in directListenerBridges) {
                addMethod(name, "($OBJECT)V") {
                    thisObject.field(directListenerSetField)
                        .callVirtual(copyOnWriteSetType, operation, "($OBJECT)Z", param(0))
                    returnVoid()
                }
            }
            for ((name, operation) in listOf("patch_attachCwhToEventDispatch" to cauAddMethod,
                "patch_detachCwhFromEventDispatch" to cauRemoveMethod)) {
                addMethod(name, "()V") {
                    thisObject.field(listenerWrapperField)
                        .call(operation.crossfadeTarget(), thisObject.field(exoPlayerCwhField9x))
                    returnVoid()
                }
            }
        }

        sessionClass.crossfadeTarget().apply {
            addAccess("SessionAccess")
            getter("patch_getFactory", factoryFieldRef)
        }
        factoryClass.crossfadeTarget().apply {
            addAccess("PlayerFactoryAccess")
            addMethod("patch_createPlayer", "($OBJECT${OBJECT}I)$OBJECT") {
                val coordinator = param(0).cast(coordinatorType)
                coordinator.field(sharedStateFieldRef).cast(guardAbstractType).set(guardField, nullObject)
                val control = param(1).cast(loadControlType)
                returnValue(thisObject.call(factoryMethod.crossfadeTarget(), coordinator, control, param(2)))
            }
        }
        sharedStateClass.crossfadeTarget().apply {
            addAccess("SharedStateAccess")
            getter("patch_getTimeline", timelineField)
            setter("patch_setTimeline", timelineField)
        }
        sharedCallbackClass.crossfadeTarget().apply {
            addAccess("SharedCallbackAccess")
            getter("patch_getCqb", cqbField)
            setter("patch_setCqb", cqbField)
            getter("patch_getDlt", dltCallbackTypeOnShared)
            setter("patch_setDlt", dltCallbackTypeOnShared)
        }
        videoSurfaceClass.crossfadeTarget().apply {
            addAccess("VideoSurfaceAccess")
            setter("patch_setPlayerReference", videoSurfaceExoField)
        }
        medialibPlayerClass.crossfadeTarget().apply {
            addAccess("MedialibPlayerAccess")
            getter("patch_getPlayerChain", playerChainField)
            addMethod("patch_playNextInQueue", "()V") {
                thisObject.call(playNextInQueueMethod.crossfadeTarget())
                returnVoid()
            }
            addMethod("patch_getDescriptorVideoId", "($OBJECT)Ljava/lang/String;") {
                val record = param(0).cast(descriptorClass.descriptor).call(mediaGetter.crossfadeTarget())
                returnValue(record.field(descriptorId))
            }
            addMethod("patch_loadVideoWith", "($OBJECT)V") {
                thisObject.call(load, param(0).cast(load.parameterTypes.single()))
                returnVoid()
            }
        }
        delegateClasses.forEach { (owner, field) ->
            owner.crossfadeTarget().apply {
                addAccess("DelegateAccess")
                getter("patch_getDelegate", field)
            }
        }
    }
    install
}

private fun requireVoidBody(method: Method) {
    check(method.returnType == "V" && method.instructions.any { it.opcode == Opcode.RETURN_VOID }) {
        "Native boundary has no normal completion: ${method.descriptor}"
    }
}
