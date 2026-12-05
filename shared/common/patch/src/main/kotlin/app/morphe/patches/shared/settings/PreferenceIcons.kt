// Modified by lavinhoque33, 2026-12-05.
@file:Suppress("INVISIBLE_REFERENCE")

package app.morphe.patches.shared.settings

import app.reseam.patch.PatchRuntime
import app.reseam.patch.RunList
import app.reseam.patch.settings.PathNormalizer
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser

private data class PreferenceIcons(val paths: Map<String, String>, val emptyKeys: Set<String>)

private val icons = RunList<PreferenceIcons>()

// Reseam names this asset after the bundle in manifest.toml.
internal const val SETTINGS_SCHEMA = "assets/reseam/rvx-lavin/settings.json"

fun registerPreferenceIcons(paths: Map<String, String>, emptyKeys: Set<String>) {
    icons.add(PreferenceIcons(paths, emptyKeys))
}

/**
 * Runs after the settings host has written its final layout. Aliases can depend on whether an
 * intermediate preference is actually shown, which is only known after all selected patches run.
 */
fun PatchRuntime.applyPreferenceIcons() {
    val (paths, emptyKeys) = icons.values.lastOrNull() ?: return
    val schema = JsonParser.parseString(checkNotNull(files.read(SETTINGS_SCHEMA)).decodeToString()).asJsonObject
    val rows = buildList {
        schema.getAsJsonArray("pages").forEach { add(it.asJsonObject.get("id").asString to it.asJsonObject) }
        schema.getAsJsonArray("sections").forEach { section ->
            section.asJsonObject.getAsJsonArray("settings").forEach {
                add(it.asJsonObject.get("key").asString to it.asJsonObject)
            }
        }
    }
    val shown = rows.mapTo(mutableSetOf()) { it.first }

    rows.forEach { (key, row) ->
        val path = paths[key]
        when {
            path == null && key in emptyKeys -> row.add("icon", emptyIcon)
            path != null && !path.isPreferenceIconPath() -> {
                val resolved = paths.resolvePreferenceIconKey(key, shown)?.let(paths::getValue)
                if (resolved == null) row.add("icon", emptyIcon)
                else if (row.get("icon")?.isJsonObject != true) row.add("icon", vector(resolved))
            }
        }
    }
    files.write(SETTINGS_SCHEMA, schema.toString().encodeToByteArray())
}

private val emptyIcon = vector()

// Reseam reserves the leading icon space for a vector even when it has no paths.
private fun vector(path: String? = null) = JsonObject().apply {
    addProperty("width", 960)
    addProperty("height", 960)
    add("paths", JsonArray().apply {
        if (path != null) add(JsonObject().apply {
            addProperty("data", normalizePath(path))
            add("fill", JsonObject().apply { addProperty("evenOdd", false) })
        })
    })
}

private fun normalizePath(path: String): String = PathNormalizer(0f, 0f).normalize(path)
