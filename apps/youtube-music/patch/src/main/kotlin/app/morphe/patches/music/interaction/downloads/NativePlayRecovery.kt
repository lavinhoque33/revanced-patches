/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.PlayerFallback
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.klass
import app.reseam.patch.types.MethodRef

private const val INTENT = "Landroid/content/Intent;"
private const val PLAY_SOURCE = "${DOWNLOADS_PACKAGE}PlayerFallback\$PlaySource;"
private data class PlaySlots(val controller: String, val callback: String, val base: String, val play: String, val raw: String)

internal fun PatchRuntime.prepareNativePlayRecovery(playback: String, get: MethodRef): () -> Unit {
    val slots = when (manifest.versionName) {
        "9.50.51" -> PlaySlots("Lacni;", "Lacnh;", "Ley;", "B", "u")
        "9.45.51" -> PlaySlots("Lacfv;", "Lacfu;", "Ley;", "B", "u")
        "9.40.51" -> PlaySlots("Labzl;", "Labzk;", "Lez;", "z", "u")
        "9.15.51" -> PlaySlots("Lbaxf;", "Lbaxe;", "Lie;", "I", "v")
        "8.30.54" -> PlaySlots("Laxqr;", "Laxqq;", "Lib;", "I", "v")
        "8.28.54" -> PlaySlots("Laxgk;", "Laxgj;", "Lih;", "I", "v")
        "8.12.54" -> PlaySlots("Lavde;", "Lavdd;", "Lie;", "I", "v")
        else -> error("Unknown Music native Play ABI")
    }
    val controller = klass(slots.controller)
    val callback = klass(slots.callback)
    val (providerName, suppressedName) = when (manifest.versionName) {
        "8.12.54" -> "f" to "d"
        "9.50.51" -> "l" to "k"
        else -> "i" to "g"
    }
    val provider = controller.watchField(providerName, get.definingClass)
    val suppressed = controller.watchField(suppressedName, "Z")
    val source = callback.watchField("e", slots.controller)
    val play = controller.watchMethod("d", "()V")
    val playbackPlay = klass(playback).watchMethod(slots.play, "()V")
    val raw = klass(slots.base).watchMethod(slots.raw, "($INTENT)Z")
    check(play.method.instructions.first().fieldRef == suppressed &&
        play.method.instructions.count { it.methodRef?.let { call -> call.name == slots.play && call.proto == "()V" } == true } == 1)
    check(callback.classDef.superclass == slots.base)
    return {
        controller.classDef.addInterface(PLAY_SOURCE)
        val navigator = controller.addMethod("rvxPlayNavigator", "()$DOWNLOAD_OBJECT") {
            returnValue(thisObject.field(provider).callInterface(get.definingClass, get.name, get.proto))
        }
        callback.classDef.addInterface(PLAY_SOURCE)
        callback.addMethod("rvxPlayNavigator", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(source).call(navigator)) }
        listOf(play, playbackPlay).forEach { it.before {
            whenTrue(PlayerFallback.recoverPlay(thisObject)) { returnVoid() }
        } }
        raw.before {
            whenInstanceOf(thisObject, slots.callback) {
                whenTrue(PlayerFallback.recoverMediaPlay(thisObject, param(0))) { returnTrue() }
            }
        }
    }
}
