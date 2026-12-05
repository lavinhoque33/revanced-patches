/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3471
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.misc.audio

import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.playservice.is_7_25_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.shared.containing
import app.morphe.patches.shared.exactFlags
import app.reseam.patch.after
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.replace

private val exclusiveAudio = methods("allowExclusiveAudioPlayback") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("Z")
    params()
    opcodeSequence(Opcode.INVOKE_VIRTUAL, Opcode.MOVE_RESULT_OBJECT, Opcode.CHECK_CAST,
        Opcode.IF_NEZ, Opcode.IGET_OBJECT, Opcode.CHECK_CAST, Opcode.INVOKE_VIRTUAL, Opcode.MOVE_RESULT)
}
private val legacyExclusiveAudio = methods("allowExclusiveAudioPlaybackLegacy") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("Z")
    params()
    opcodeSequence(Opcode.INVOKE_INTERFACE, Opcode.MOVE_RESULT_OBJECT, Opcode.IGET_OBJECT,
        Opcode.INVOKE_VIRTUAL, Opcode.MOVE_RESULT_OBJECT, Opcode.CHECK_CAST, Opcode.IF_NEZ, Opcode.IGET_OBJECT,
        Opcode.INVOKE_VIRTUAL, Opcode.MOVE_RESULT)
}
private fun externalRestriction(newShape: Boolean) = methods("externalAudioRestriction ($newShape)") {
    returns("V")
    params("Ljava/lang/Object;")
    calls { owner("Lj$/util/stream/Stream;"); name("anyMatch") }
    if (newShape) calls { owner("Lj$/util/Objects;"); name("equals") }
}.containing {
    invokeStatic { paramCount(1); returns("Z") }
    then { opcode(Opcode.MOVE_RESULT) }
    then { opcode(Opcode.IF_EQZ) }
    then(within = 7) { invokeVirtual { owner("Lj$/util/concurrent/ConcurrentHashMap;"); name("keySet") } }
    then(within = 2) { invokeStatic { owner($$"Lj$/util/Collection$-EL;"); name("stream") } }
    then(within = 4) { invokeInterface { owner("Lj$/util/stream/Stream;"); name("anyMatch") } }
}

val enableExclusiveAudioPlaybackPatch = patch(MusicPatchStrings.enableExclusiveAudioPlayback) {
    description(MusicPatchStrings.enableExclusiveAudioPlaybackDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(versionCheckPatch)

    execute {
        val allow = exclusiveAudio.all.firstOrNull() ?: legacyExclusiveAudio.all.firstOrNull()
        if (allow == null) {
            log.warn("Enable exclusive audio playback: this Music version has no matching audio gate. Skipping.")
            return@execute
        }
        allow.replace { returnTrue() }

        if (!is_7_25_or_greater) {
            log.warn("External audio restriction bypass requires YouTube Music 7.25 or newer; skipping that hook.")
            return@execute
        }
        val restriction = (externalRestriction(true).ifEmpty { externalRestriction(false) }).singleOrNull()
        if (restriction == null) {
            log.warn("External audio restriction bypass: no podcast restriction gate on this Music version.")
            return@execute
        }
        restriction.point {
            invokeStatic { paramCount(1); returns("Z") }
            then { opcode(Opcode.MOVE_RESULT) }
            then { opcode(Opcode.IF_EQZ) }
            then(within = 7) { invokeVirtual { owner("Lj$/util/concurrent/ConcurrentHashMap;"); name("keySet") } }
        }.previous { opcode(Opcode.IF_EQZ) }.previous { opcode(Opcode.MOVE_RESULT) }
            .captureAs("restricted", "Z").after { capture("restricted").assign(bool(false)) }
    }
}
