/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * Written by lavinhoque33, 2026-10-24
 * Modified by lavinhoque33, 2026-12-04
 */
package app.morphe.patches.music.interaction.fade

import app.morphe.extension.music.patches.bindings.FadeManager
import app.morphe.extension.music.settings.PlayerSettings
import app.morphe.extension.music.settings.bindings.RowAvailability
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.settings.MusicSettingsPages
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.exactFlags
import app.reseam.patch.ClassTarget
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.RunList
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methodTarget
import app.reseam.patch.patch
import app.reseam.patch.settings.SettingsContribution
import app.reseam.patch.settings.enabledWhile
import app.reseam.patch.settings.onEnabled
import app.reseam.patch.settings.section
import app.reseam.patch.types.MethodRef

private const val EXO = "Landroidx/media3/exoplayer/ExoPlayer;"
private const val FADE_PLAYER = "Lapp/morphe/extension/music/patches/FadePlayer;"
private const val TIME_UNSET = -9223372036854775807L
private val volumeBox = MethodRef("Ljava/lang/Float;", "valueOf", "(F)Ljava/lang/Float;")
private val rows = RunList<SettingsContribution>()

private val playbackParameters = method("Track fades: playback parameters") {
    name("toString")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    params()
    returns("Ljava/lang/String;")
    strings("PlaybackParameters(speed=%.2f, pitch=%.2f)")
    custom {
        instructions.count { it.opcode == Opcode.IGET && it.fieldRef?.fieldType == "F" } >= 2
    }
}

@Suppress("unused")
val fadePatch = patch(MusicPatchStrings.trackFades) {
    description(MusicPatchStrings.trackFadesDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(sharedExtensionPatch, settingsPatch)
    settings(musicSettings) { rows.values }

    execute {
        val native = try {
            resolveNativeFade()
        } catch (error: Exception) {
            log.warn("Fade in and fade out: native ExoPlayer ABI unavailable (${error.message}). Skipping.")
            return@execute
        }
        native.install(this)

        val fadeIn = PlayerSettings.fadeInEnabled
        val fadeOut = PlayerSettings.fadeOutEnabled
        val fadeInDuration = PlayerSettings.fadeInDuration
        val fadeOutDuration = PlayerSettings.fadeOutDuration
        enabledWhile(fadeInDuration, fadeIn)
        enabledWhile(fadeOutDuration, fadeOut)
        for (setting in listOf(fadeIn, fadeInDuration, fadeOut, fadeOutDuration)) {
            onEnabled(setting) { returnValue(RowAvailability.isEnabled(string(setting.key))) }
        }
        rows.add(section(MusicSettingsPages.fade, fadeIn, fadeInDuration, fadeOut, fadeOutDuration))
    }
}

private class NativeFade(
    val player: ClassTarget,
    val volume: MethodTarget,
    val duration: MethodTarget,
    val position: MethodTarget,
    val constructors: List<MethodTarget>,
) {
    fun install(runtime: PatchRuntime) = with(runtime) {
        player.classDef.addInterface(FADE_PLAYER)
        player.addMethod("patch_setFadeVolume", "(F)V") {
            thisObject.call(volume, param(0))
            returnVoid()
        }
        player.addMethod("patch_getDurationMs", "()J") { returnValue(thisObject.call(duration)) }
        player.addMethod("patch_getPositionMs", "()J") { returnValue(thisObject.call(position)) }
        volume.before {
            val requested = param(0)
            requested.assign(FadeManager.onSetVolume(thisObject.cast(FADE_PLAYER), requested))
        }
        constructors.forEach { constructor ->
            constructor.after { FadeManager.initializeExoPlayer(thisObject.cast(FADE_PLAYER)) }
        }
    }
}

/** Resolve every native endpoint before touching the player or exposing the settings. */
private fun PatchRuntime.resolveNativeFade(): NativeFade {
    val parametersType = playbackParameters.owner
    val setter = method("Track fades: ExoPlayer playback parameter setter") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        params(parametersType)
        returns("V")
        custom { instructionCount != 0 && EXO in classDef.interfaces }
    }
    val player = klass(setter.owner)
    val implementation = player.classDef
    val hierarchy = listOf(implementation) + implementation.superclassChain
    val volume = method("Track fades: native volume setter") {
        inClass(player)
        flags(AccessFlags.PUBLIC)
        params("F")
        returns("V")
        calls(volumeBox)
        custom { !isStatic }
    }.also { it.method }

    val clocks = hierarchy.asSequence().flatMap { it.virtualMethods.asSequence() }
        .filter { it.proto == "()J" && it.instructionCount != 0 && AccessFlags.PUBLIC.isSet(it.info.accessFlags) }
        .toList()
    val duration = checkNotNull(clocks.firstOrNull { it.containsLiteral(TIME_UNSET) }) { "no track duration clock" }
    val playbackInfoTypes = hierarchy.asSequence().flatMap { it.instanceFields.asSequence() }
        .map { it.fieldType }.filter { it.startsWith('L') }.distinct().mapNotNull { bytecode.findClass(it) }
        .filter { cls ->
            cls.interfaces.isEmpty() && cls.instanceFields.count { it.fieldType == "I" } >= 3 &&
                cls.instanceFields.any { it.fieldType == "J" }
        }.map { it.descriptor }.toSet()
    val position = checkNotNull(clocks.firstOrNull { clock ->
        clock.name != duration.name && clock.instructions.any { instruction ->
            instruction.methodRef?.let { call ->
                call.returnType == "J" && call.parameterTypes.singleOrNull()?.let { it in playbackInfoTypes } == true
            } == true
        }
    }) { "no track position clock" }
    val constructors = implementation.directMethods.filter { it.name == "<init>" && it.instructionCount > 0 }
    check(constructors.isNotEmpty()) { "no ExoPlayer constructors" }
    check(hierarchy.none { cls ->
        cls.method("patch_setFadeVolume", "(F)V") != null || cls.method("patch_getDurationMs", "()J") != null ||
            cls.method("patch_getPositionMs", "()J") != null
    }) { "native player already defines a fade bridge" }
    return NativeFade(player, volume, duration.target(), position.target(), constructors.map { it.target() })
}

private fun Method.target() = methodTarget(descriptor) { this@target }
