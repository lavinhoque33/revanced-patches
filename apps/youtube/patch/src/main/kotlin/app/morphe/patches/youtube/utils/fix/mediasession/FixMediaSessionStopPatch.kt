/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.fix.mediasession

import app.morphe.extension.youtube.patches.bindings.FixMediaSessionStopPatch
import app.morphe.patches.shared.insertLiteralOverride
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.navigation.YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE
import app.morphe.patches.youtube.utils.playservice.is_21_42_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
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
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.methodTarget
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

/**
 * Fixes https://github.com/MorpheApp/morphe-patches/issues/4762.
 *
 * All players share one media session and one background playback. A player that did not start
 * the session can stop them, for example the player of the comment replies panel when the panel is closed.
 * The media notification goes away, and the background player service is stopped. When the app goes
 * to the background, the service is started again from the background, and Android mutes the audio
 * of a service started from the background (seen on Android 17), while the video keeps playing.
 *
 * The player that starts the session is its owner, and a session stop or a background playback stop
 * from another player is ignored. 21.42+ has an A/B flag that does the same for the session stop only.
 */
val fixMediaSessionStopPatch = patch {
    dependsOn(
        sharedExtensionPatch,
        versionCheckPatch,
    )

    execute {
        val sessionClass = MediaSessionStartFingerprint.owner
        val startMethodName = MediaSessionStartFingerprint.name
        val playerClass = playerMediaSessionStartFingerprint(sessionClass, startMethodName).owner

        /**
         * Calls [hook] with the player that calls the method, right before the player reads the object
         * of the method from its field (the register of the player can be reused for the object).
         * Calls that are not made by a player are not changed.
         */
        fun hookPlayerCalls(
            definingClass: String,
            methodName: String,
            parameters: List<String>,
            hook: ExtMethod
        ) {
            methodCallFingerprint(definingClass, methodName, parameters).forEach {
                val code = method
                code.instructions.indices.filter { index ->
                    code.instructions[index].methodRef?.let { call ->
                        call.definingClass == definingClass && call.name == methodName &&
                                call.parameterTypes == parameters && call.returnType == "V"
                    } == true
                }.mapNotNull { callIndex ->
                    // Several calls can use the object read once.
                    code.indexOfFirstInstructionReversed(callIndex) {
                        opcode == Opcode.IGET_OBJECT && fieldRef?.let { field ->
                            field.definingClass == playerClass && field.fieldType == definingClass
                        } == true
                    }
                }.distinct().sortedDescending().forEach { fieldIndex ->
                    // The field read can be a jump target, so the call takes its place and the read follows.
                    val fieldRead = code.instructions[fieldIndex]
                    code.replaceInstruction(
                        fieldIndex,
                        buildInstructions {
                            invokeRange(Opcode.INVOKE_STATIC_RANGE, hook.ref, requireNotNull(fieldRead.regB), 1)
                        }.single()
                    )
                    code.insertInstructions(fieldIndex + 1, listOf(fieldRead))
                }
            }
        }

        hookPlayerCalls(sessionClass, startMethodName, listOf(), FixMediaSessionStopPatch.setMediaSessionOwner)

        if (!installAndroid17Handoff()) {
            log.warn("Android 17 background playback handoff unavailable on this YouTube version.")
        }

        hookPlayerCalls(
            BackgroundPlaybackStopFingerprint.owner,
            BackgroundPlaybackStopFingerprint.name,
            listOf(),
            FixMediaSessionStopPatch.setBackgroundPlaybackStoppingPlayer
        )
        BackgroundPlaybackStopFingerprint.before {
            whenFalse(FixMediaSessionStopPatch.isBackgroundPlaybackStopAllowed()) { returnVoid() }
        }

        if (is_21_42_or_greater) {
            MediaSessionOwnerFeatureFlagFingerprint.point { literal(MEDIA_SESSION_OWNER_FEATURE_FLAG) }
                .insertLiteralOverride(true)
            return@execute
        }

        hookPlayerCalls(
            sessionClass,
            MediaSessionStopFingerprint.name,
            listOf("Z"),
            FixMediaSessionStopPatch.setMediaSessionStoppingPlayer
        )
        MediaSessionStopFingerprint.before {
            whenFalse(FixMediaSessionStopPatch.isMediaSessionStopAllowed(param(0))) { returnVoid() }
        }
    }
}

private const val STOP_WARNING = "About to stop background service while in a pending state."
private val BIND_SERVICE_PARAMETERS =
    listOf("Landroid/content/Intent;", "Landroid/content/ServiceConnection;", "I")

/** The native method that moves the background service to the foreground, and the checks it makes first. */
private class ForegroundPromotion(
    val method: Method,
    val eligibility: MethodRef,
    val playing: FieldRef,
    val visibilityIndex: Int,
    val visibilityRegister: Int,
)

private fun Method.handoffTarget(): MethodTarget = methodTarget(descriptor) { this@handoffTarget }

private fun DexClass.methodOf(ref: MethodRef) = methods.singleOrNull { it.name == ref.name && it.proto == ref.proto }

/**
 * Promotes the background service on pause, while Android still considers the activity visible.
 * Resolves every hook before editing, so an unsupported APK keeps the media session ownership fix.
 */
private fun PatchRuntime.installAndroid17Handoff(): Boolean {
    val stop = BackgroundPlaybackStopFingerprint.method
    val controller = stop.classDef
    val transitionState = transitionStateField(stop) ?: return false
    val foreground = controller.methods.firstNotNullOfOrNull { foregroundPromotion(it) } ?: return false
    val eligibility = controller.methodOf(foreground.eligibility) ?: return false
    val prepare = controller.methods.singleOrNull { isPreparation(it, foreground) } ?: return false
    val (constructor, idle) = controller.methods.firstNotNullOfOrNull { idleState(it, transitionState) }
        ?: return false
    val mainActivity = bytecode.findClass(YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE) ?: return false
    val pause = mainActivity.methods.singleOrNull { it.name == "onPause" && it.proto == "()V" } ?: return false
    val onStop = mainActivity.methods.singleOrNull { it.name == "onStop" && it.proto == "()V" } ?: return false

    controller.addInterface(FixMediaSessionStopPatch.BackgroundPlayback.descriptor)
    classTarget(controller.descriptor) { controller }.apply {
        for ((name, target) in listOf("patch_stop" to stop, "patch_prepare" to prepare,
            "patch_moveToForeground" to foreground.method)) {
            val stock = target.handoffTarget()
            addMethod(name, "()V") {
                thisObject.call(stock)
                returnVoid()
            }
        }
        addMethod("patch_canPlayInBackground", "()Z") { returnValue(thisObject.call(eligibility.handoffTarget())) }
        addMethod("patch_isPlaying", "()Z") { returnValue(thisObject.field(foreground.playing)) }
        addMethod("patch_isIdle", "()Z") {
            whenEqual(thisObject.field(transitionState), int(idle)) { returnTrue() }
            returnFalse()
        }
    }

    constructor.handoffTarget().after { FixMediaSessionStopPatch.setBackgroundPlayback(thisObject) }

    val register = foreground.visibilityRegister
    foreground.method.insertInstructions(
        foreground.visibilityIndex + 1,
        buildInstructions {
            invokeRange(Opcode.INVOKE_STATIC_RANGE, FixMediaSessionStopPatch.isAppInBackground.ref, register, 1)
            moveResult(register, "Z")
        }
    )

    pause.handoffTarget().before { FixMediaSessionStopPatch.onMainActivityPaused(thisObject) }
    onStop.handoffTarget().after { FixMediaSessionStopPatch.onMainActivityStopped() }
    return true
}

/** The state field that the stop method compares before it warns about a pending transition. */
private fun transitionStateField(stop: Method): FieldRef? {
    val instructions = stop.instructions
    val warning = instructions.indexOfFirst { it.stringValue?.endsWith(STOP_WARNING) == true }
    for (index in 0 until warning) {
        val field = instructions[index].takeIf { it.opcode == Opcode.IGET }?.fieldRef ?: continue
        if (field.definingClass != stop.owner || field.fieldType != "I") continue
        val branch = (index + 1..minOf(index + 5, warning - 1)).any { instructions[it].opcode == Opcode.IF_NE }
        if (branch) return field
    }
    return null
}

private fun isBindService(instruction: Instruction) = instruction.methodRef?.let {
    it.definingClass == "Landroid/content/Context;" && it.name == "bindService" &&
        it.parameterTypes == BIND_SERVICE_PARAMETERS && it.returnType == "Z"
} == true

/**
 * After it binds the service, the method checks the native eligibility, the playing state and the visibility
 * of the app, in this order. 21.45+ can defer the promotion under a lock after the visibility branch.
 */
private fun foregroundPromotion(method: Method): ForegroundPromotion? {
    if (method.proto != "()V") return null
    val instructions = method.instructions
    val owner = method.owner
    val bind = instructions.indexOfFirst(::isBindService)
    if (bind < 0) return null

    fun at(index: Int, opcode: Opcode) = instructions[index].takeIf { it.opcode == opcode }
    for (check in bind + 1 until instructions.size - 7) {
        val eligibility = instructions[check].methodRef
            ?.takeIf { it.definingClass == owner && it.proto == "()Z" } ?: continue
        if (at(check + 1, Opcode.MOVE_RESULT) == null || at(check + 2, Opcode.IF_EQZ) == null) continue
        val playing = at(check + 3, Opcode.IGET_BOOLEAN)?.fieldRef
            ?.takeIf { it.definingClass == owner && it.fieldType == "Z" } ?: continue
        if (at(check + 4, Opcode.IF_EQZ) == null) continue
        if (at(check + 5, Opcode.IGET_OBJECT)?.fieldRef?.definingClass != owner) continue
        val visibility = at(check + 6, Opcode.IGET_BOOLEAN)?.takeIf { it.fieldRef?.fieldType == "Z" } ?: continue
        if (at(check + 7, Opcode.IF_EQZ) == null) continue
        return ForegroundPromotion(method, eligibility, playing, check + 6, visibility.regA ?: continue)
    }
    return null
}

/** The public preparation that checks the eligibility, then promotes the service (21.13+ checks twice). */
private fun isPreparation(method: Method, foreground: ForegroundPromotion): Boolean {
    if (method.info.accessFlags.toInt() != (AccessFlags.PUBLIC or AccessFlags.FINAL) || method.proto != "()V") {
        return false
    }
    val instructions = method.instructions
    val check = instructions.indexOfFirst { it.methodRef == foreground.eligibility }
    if (check < 0) return false
    return (check + 1..minOf(check + 11, instructions.lastIndex)).any {
        instructions[it].methodRef?.let { call ->
            call.definingClass == foreground.method.owner && call.name == foreground.method.name &&
                call.proto == foreground.method.proto
        } == true
    }
}

/** The constructor that sets the idle transition state, with the idle value. */
private fun idleState(method: Method, transitionState: FieldRef): Pair<Method, Int>? {
    if (method.name != "<init>") return null
    val instructions = method.instructions
    for (index in 0 until instructions.lastIndex) {
        if (instructions[index].opcode != Opcode.CONST_4) continue
        val store = instructions[index + 1]
        if (store.opcode != Opcode.IPUT || store.fieldRef != transitionState) continue
        return method to (instructions[index].literal ?: continue).toInt()
    }
    return null
}
