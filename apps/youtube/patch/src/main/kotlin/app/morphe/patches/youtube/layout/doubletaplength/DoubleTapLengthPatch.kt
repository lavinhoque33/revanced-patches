package app.morphe.patches.youtube.layout.doubletaplength

import app.morphe.extension.youtube.patches.player.bindings.DoubleTapSeekPatch
import app.morphe.extension.youtube.settings.PlayerSettings
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.player.components.doubleTapInfoConstructorFingerprint
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.before
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.points
import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.Verbatim
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.patch.PatchList.CUSTOM_DOUBLE_TAP_LENGTH
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.reseam.patch.patch

private val rows = SettingsRows()
private const val DURATION = "Lj$/time/Duration;"
private const val MAX_SEEK_SECONDS = Int.MAX_VALUE / 1000

@Suppress("unused")
val doubleTapLengthPatch = patch(CUSTOM_DOUBLE_TAP_LENGTH.title) {
    description(CUSTOM_DOUBLE_TAP_LENGTH.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(settingsPatch, sharedExtensionPatch)

    settings(youtubeSettings) { rows.sections() }

    val doubleTapLengthArraysOption = stringOption(
        key = "doubleTapLengthArrays",
        title = YouTubePatchStrings.customDoubleTapLengthArrays,
        description = YouTubePatchStrings.customDoubleTapLengthArraysDescription,
        default = PlayerSettings.DEFAULT_DOUBLE_TAP_LENGTHS,
        required = true,
    )

    execute {
        val lengths = options[doubleTapLengthArraysOption].split(',').map { input ->
            val length = input.trim().toIntOrNull()
            require(length != null && length in 1..MAX_SEEK_SECONDS) { "Invalid double-tap seek length: '$input'" }
            length
        }.distinct()
        val lengthsAsStrings = lengths.map(Int::toString)
        resources.setStringArray("double_tap_length_entries", lengthsAsStrings)
        resources.setStringArray("double_tap_length_values", lengthsAsStrings)

        val constructor = doubleTapInfoConstructorFingerprint
        val durationIndex = runCatching { constructor.method.durationStoreIndex() }.getOrNull()
        if (durationIndex != null) {
            constructor.points { opcode(Opcode.IPUT_OBJECT); field { type(DURATION) } }.all
                .single { it.index == durationIndex }
                .captureArgumentAs("duration", 1, DURATION).before {
                    val seconds = DoubleTapSeekPatch.getOverrideSeconds(param(1))
                    whenNotEqual(seconds, long(0L)) {
                        val duration = callStatic(DURATION, "ofSeconds", "(J)$DURATION", seconds)
                        capture("duration").assign(duration)
                    }
                }
            val choices = listOf(Choice("0", YouTubeSettingsStrings.revancedDoubleTapSeekLengthEntryYoutube)) +
                lengthsAsStrings.map { Choice(it, Verbatim("$it s")) }
            rows.show(PlayerSettings.doubleTapSeekBackward.copy(choices = choices))
            rows.show(PlayerSettings.doubleTapSeekForward.copy(choices = choices))
            rows.addPreference(arrayOf("SETTINGS: DIRECTIONAL_DOUBLE_TAP_SEEK"))
        } else {
            log.warn("Directional double-tap seek: native gesture duration store not found.")
        }

        CUSTOM_DOUBLE_TAP_LENGTH.markIncluded()

    }
}

private fun Method.durationStoreIndex(): Int? {
    val body = instructions
    val stores = listOf(
        Opcode.IPUT_OBJECT to "Landroid/view/MotionEvent;", Opcode.IPUT to "I",
        Opcode.IPUT_BOOLEAN to "Z", Opcode.IPUT_OBJECT to DURATION,
    )
    val first = body.size - stores.size - 1
    if (first < 0 || body.last().opcode != Opcode.RETURN_VOID) return null
    val receiver = registersSize - insSize
    for ((offset, shape) in stores.withIndex()) {
        val store = body[first + offset]
        val field = store.fieldRef ?: return null
        if (store.opcode != shape.first || field.fieldType != shape.second || field.definingClass != owner ||
            store.regA != receiver + offset + 1 || store.regB != receiver
        ) return null
    }
    return first + stores.lastIndex
}
