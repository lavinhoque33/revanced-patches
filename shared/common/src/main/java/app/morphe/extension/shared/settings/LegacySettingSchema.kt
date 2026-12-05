// Modified by lavinhoque33, 2026-12-04

package app.morphe.extension.shared.settings

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Read the same final schema as the runtime, not every possible row defined by the bundle. */
internal fun readLegacyDestinationSchema(context: Context, bundle: String, music: Boolean): Map<String, LegacyDestination> {
    val schema = context.assets.open("reseam/$bundle/settings.json").bufferedReader().use { JSONObject(it.readText()) }
    return buildMap {
        fun collect(rows: JSONArray) {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val type = row.getString("type")
                if (type != "action" && type != "note") put(row.getString("key"), LegacyDestination(type, row, music))
            }
        }
        val sections = schema.getJSONArray("sections")
        for (i in 0 until sections.length()) collect(sections.getJSONObject(i).getJSONArray("settings"))
        collect(schema.getJSONArray("stored"))
    }
}

internal class LegacyDestination(private val type: String, private val row: JSONObject, private val music: Boolean) {
    fun hasStorageType(value: Any): Boolean = if (type == "toggle") value is Boolean else value is String

    fun isNoncanonicalChoice(value: Any): Boolean =
        type == "choice" && decode(value) != value

    fun decode(value: Any?): Any? = when (type) {
        "toggle" -> value.legacyBoolean()
        "choice" -> value.legacyText()?.let(::choice)
        "number" -> value.legacyText()?.takeIf { onSlider(it.trim().toDoubleOrNull()) }
        "range" -> (value as? String)?.takeIf(::onRange)
        "color" -> (value as? String)?.trim()?.takeIf(HEX_COLOR::matches)?.let {
            if (it.startsWith('#')) it else "#$it"
        }
        "text" -> value.legacyText()?.takeIf(::validText)
        "file", "folder" -> value as? String
        else -> null
    }

    private fun validText(value: String): Boolean = when (row.getString("key")) {
        "revanced_spoof_app_version_target", "revanced_spoof_app_version_for_lyrics_target" ->
            value >= row.getString("default")
        else -> true
    }

    private fun choice(encoded: String): String? {
        // A Reseam engine without MCC support hides Music Light but must not erase the user's choice.
        if (music && encoded == "light" && row.getString("key") == "morphe_dark_theme") return encoded
        val choices = row.getJSONArray("choices")
        var insensitive: String? = null
        for (i in 0 until choices.length()) {
            val candidate = choices.getJSONObject(i).getString("value")
            if (candidate == encoded) return candidate
            if (candidate.equals(encoded, ignoreCase = true)) insensitive = candidate
        }
        return insensitive
    }

    private fun onSlider(value: Double?): Boolean {
        if (value?.isFinite() != true) return false
        val slider = row.getJSONObject("slider")
        return value in slider.getDouble("min")..slider.getDouble("max")
    }

    private fun onRange(text: String): Boolean {
        val parts = text.split(',', limit = 3)
        if (parts.size != 2) return false
        val start = parts[0].trim().toDoubleOrNull() ?: return false
        val end = parts[1].trim().toDoubleOrNull() ?: return false
        return start <= end && onSlider(start) && onSlider(end)
    }
}

private val HEX_COLOR = Regex("#?(?:[0-9a-fA-F]{6}|[0-9a-fA-F]{8})")

internal fun Any?.legacyBoolean(): Boolean? = when (this) {
    is Boolean -> this
    is String -> lowercase().toBooleanStrictOrNull()
    else -> null
}

internal fun Any?.legacyText(): String? = when (this) {
    is String -> this
    is Number -> toString()
    else -> null
}

// These Morphe names collide with a revanced_ or unprefixed name in the full fork settings list,
// even when a particular Reseam build does not contain the other setting.
private val YOUTUBE_MORPHE_COLLISIONS = setOf(
    "override_youtube_music_button", "vot_auto_translate", "vot_enabled",
    "vot_original_audio_volume", "vot_translation_volume",
)

/** Morphe exports flat JSON, stripping revanced_ and unambiguous morphe_ prefixes. */
internal fun expandBackupKeys(file: JSONObject, music: Boolean): MutableMap<String, Any?> {
    val values = mutableMapOf<String, Any?>()
    for (key in file.keys()) values[key] = file.get(key)
    for (short in file.keys()) {
        if (short.startsWith("revanced_") || short.startsWith("morphe_")) continue
        val value = file.get(short)
        values["revanced_$short"] = value
        if (short != "sanitize_sharing_links" && (music || short !in YOUTUBE_MORPHE_COLLISIONS)) {
            values["morphe_$short"] = value
        }
    }
    return values
}
