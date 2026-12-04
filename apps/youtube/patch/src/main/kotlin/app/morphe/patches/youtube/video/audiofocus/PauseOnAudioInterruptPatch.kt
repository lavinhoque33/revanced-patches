/*
 * Copyright 2026 Morphe.
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.video.audiofocus

import app.morphe.extension.youtube.patches.playback.bindings.PauseOnAudioInterruptPatch
import app.morphe.extension.youtube.settings.VideoNativePlaybackSettings
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.after
import app.reseam.patch.dex.writers
import app.reseam.patch.dex.jumps
import app.reseam.patch.dex.opcode
import app.reseam.patch.RunList
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.settings.SettingsSection
import app.reseam.patch.settings.section
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.NewField

private const val LISTENER = "Landroid/media/AudioManager\$OnAudioFocusChangeListener;"
private const val DUCK = "AudioFocus DUCK"
private const val PAUSE = "AUDIO_FOCUS_LOSS_TRANSIENT_CAN_DUCK; pausing instead."
private const val VOLUME = "AudioFocus loss; Will lower volume"
private val focusListener = method("YouTube audio focus listener") {
    name("onAudioFocusChange")
    returns("V")
    params("I")
    strings(DUCK, PAUSE, VOLUME)
    custom { LISTENER in classDef.interfaces }
}
private val focusCompatBuilder = method("Build AudioFocusRequestCompat") {
    params()
    strings("Can't build an AudioFocusRequestCompat instance without a listener")
    custom { returnType.startsWith("L") }
    opcode(Opcode.IGET_BOOLEAN)
    calls { name("<init>"); params(LISTENER, "Landroid/os/Handler;", "Landroidx/media/AudioAttributesCompat;", "Z") }
}
private val focusRequest = method("Request YouTube audio focus") {
    name("run")
    params()
    returns("V")
    strings("AudioFocus Requested")
    calls { params(LISTENER); returns("V") }
}
private val focusRelease = method("Abandon YouTube audio focus") {
    params()
    returns("V")
    strings("AudioFocus Abandoned")
    calls { owner("Landroid/media/AudioManager;"); name("abandonAudioFocus"); params(LISTENER) }
}
private val rows = RunList<SettingsSection>()

@Suppress("unused")
val pauseOnAudioInterruptPatch = patch(YouTubePatchStrings.pauseOnAudioInterrupt) {
    description(YouTubePatchStrings.pauseOnAudioInterruptDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch)
    settings(youtubeSettings) { rows.values }

    execute {
        if (installFocusHooks()) {
            rows.add(section(YouTubeSettingsPages.video, YouTubeSettingsStrings.sectionRevancedPreferenceScreenVideoTitle,
                VideoNativePlaybackSettings.pauseOnAudioInterrupt))
        } else {
            log.warn("Pause on audio interruptions: native audio-focus hooks were not found; skipping.")
        }
    }
}

private fun installFocusHooks(): Boolean {
    val listener = runCatching { focusListener.method }.getOrNull() ?: return false
    val builder = runCatching { focusCompatBuilder.method }.getOrNull() ?: return false
    val release = runCatching { focusRelease.method }.getOrNull() ?: return false
    val request = runCatching { focusRequest.method }.getOrNull() ?: return false
    val body = listener.instructions
    val duck = listener.indexOfFirstString(DUCK) ?: return false
    val pause = listener.indexOfFirstString(PAUSE) ?: return false
    val volume = listener.indexOfFirstString(VOLUME) ?: return false
    val branch = (duck until pause).singleOrNull { index ->
        body[index].opcode == Opcode.IF_NE && (listener.jumps(index)?.branch ?: -1) in (pause + 1)..volume
    } ?: return false
    val modeRead = body[branch - 1]
    val mode = modeRead.fieldRef ?: return false
    if (modeRead.opcode != Opcode.IGET || mode.fieldType != "I" || modeRead.regA != body[branch].regA) return false
    val pauseModeRegister = body[branch].regB ?: return false
    val pauseWriter = listener.writers(branch, pauseModeRegister)?.indices?.singleOrNull() ?: return false
    val pauseMode = body[pauseWriter].literal?.toInt() ?: return false
    val pauseCall = body[branch + 1].methodRef ?: return false
    if (pauseCall.definingClass != listener.owner || pauseCall.proto != "(Z)V") return false
    val readMode = focusListener.points { where { fieldRef == mode && opcode == Opcode.IGET } }
        .all.singleOrNull { it.index == branch - 1 } ?: return false
    val nativePause = readMode.next { where { methodRef == pauseCall } }
    if (nativePause.index != branch + 1) return false

    val abandon = focusRelease.point { invoke { owner("Landroid/media/AudioManager;"); name("abandonAudioFocus") } }
    val reader = release.instructions.getOrNull(abandon.index - 1) ?: return false
    val listenerField = reader.fieldRef ?: return false
    if (release.owner != mode.definingClass || reader.opcode != Opcode.IGET_OBJECT ||
        listenerField.fieldType != listener.owner || reader.regA != abandon.instruction.invokeRegisters?.getOrNull(1)) {
        return false
    }

    val ctor = focusCompatBuilder.point {
        invokeDirect { name("<init>"); params(LISTENER, "Landroid/os/Handler;", "Landroidx/media/AudioAttributesCompat;", "Z") }
    }
    val readFlag = builder.instructions.getOrNull(ctor.index - 1) ?: return false
    val flag = readFlag.fieldRef ?: return false
    if (readFlag.opcode != Opcode.IGET_BOOLEAN || flag.definingClass != builder.owner ||
        readFlag.regA != ctor.instruction.invokeRegisters?.lastOrNull()) return false

    val build = focusRequest.points {
        where { methodRef?.let { it.definingClass == builder.owner && it.name == builder.name && it.proto == builder.proto } == true }
    }.all.singleOrNull() ?: return false
    val writeFlag = request.instructions.getOrNull(build.index - 1) ?: return false
    if (writeFlag.opcode != Opcode.IPUT_BOOLEAN || writeFlag.fieldRef != flag ||
        writeFlag.regB != build.instruction.invokeRegisters?.firstOrNull()) return false

    val state = FieldRef(listener.owner, "patch_pausedForDuck", "Z")
    val stateFlags = AccessFlags.PUBLIC or AccessFlags.VOLATILE or AccessFlags.SYNTHETIC
    listener.classDef.addField(NewField(state.name, "Z", stateFlags.toUInt(), null))
    focusListener.before {
        whenTrue(PauseOnAudioInterruptPatch.endsInterruption(param(0))) { thisObject.set(state, bool(false)) }
    }
    readMode.captureAs("mode").after {
        whenNotEqual(capture("mode"), int(pauseMode)) {
            whenTrue(PauseOnAudioInterruptPatch.shouldPauseOnDuck(thisObject.field(state))) {
                thisObject.set(state, bool(true))
                capture("mode").assign(int(pauseMode))
                jumpTo(nativePause)
            }
        }
    }
    focusRelease.before { thisObject.field(listenerField).set(state, bool(false)) }
    build.captureArgumentAs("builder", 0).before {
        val focus = capture("builder")
        focus.set(flag, PauseOnAudioInterruptPatch.willPauseWhenDucked(focus.field(flag)))
    }
    return true
}
