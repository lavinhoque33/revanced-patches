/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.shared.settings

import app.reseam.patch.PatchRuntime
import app.reseam.patch.RunList
import app.reseam.patch.settings.StringRef
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser

const val SETTINGS_SCREEN_PREFIX = "revanced_preference_screen_"
const val SETTINGS_PRIVACY = "revanced_settings_screen_privacy_links"
const val SETTINGS_DOWNLOADS = "revanced_settings_screen_downloads"
const val SETTINGS_BACKUP = "revanced_settings_screen_backup"
const val SETTINGS_CAPTIONS = "revanced_settings_screen_captions"

private val layouts = RunList<SettingsSections.() -> Unit>()

/** Invoke from the optional patch, not the host. The legacy layout remains unchanged when excluded. */
fun registerSettingsSections(layout: SettingsSections.() -> Unit) {
    layouts.add(layout)
}

/** Run after SDK layout, so unselected and version-gated preferences are never added here. */
fun PatchRuntime.applySettingsSections(): Boolean {
    val registered = layouts.values
    if (registered.isEmpty()) return false
    val layout = registered.single()
    val schema = JsonParser.parseString(checkNotNull(files.read(SETTINGS_SCHEMA)).decodeToString()).asJsonObject
    SettingsSections(schema).apply(layout).finish()
    files.write(SETTINGS_SCHEMA, schema.toString().encodeToByteArray())
    installSettingsSectionsUi()
    return true
}

/** Places the SDK's existing page and row objects, preserving every callback, key, icon and dependency. */
class SettingsSections(private val schema: JsonObject) {
    private val pages = schema.objects("pages").associateByTo(linkedMapOf()) { it.text("id") }
    private val sections = schema.objects("sections").toMutableList()
    private val groups = mutableListOf<Pair<StringRef, Array<out String>>>()
    private var flagsTitle: JsonObject? = null

    fun screen(id: String, title: StringRef, iconFrom: String, parent: String? = null) {
        val page = pages.getOrPut(id) {
            JsonObject().apply { addProperty("id", id) }
        }
        page.add("title", title.json())
        if (!page.has("icon")) {
            val iconSource = pages[iconFrom] ?: sections.asSequence()
                .flatMap { it.getAsJsonArray("settings").asSequence() }
                .map { it.asJsonObject }
                .firstOrNull { it.text("key") == iconFrom }
            iconSource?.get("icon")?.let { page.add("icon", it) }
        }
        place(page, parent)
    }

    fun promote(id: String, parent: String? = null) {
        pages[id]?.let { place(it, parent) }
    }

    private fun place(page: JsonObject, parent: String?) {
        if (page.text("parent") == parent.orEmpty()) return
        page.addProperty("parent", parent)
        page.remove("after")
        page.remove("heading")
    }

    /**
     * Declares the title that sets the experimental flags of a page apart. A flag moved to another page keeps the
     * title there, and the other moved rows go above the flags of that page, not under their title.
     */
    fun experimentalFlags(title: StringRef) {
        flagsTitle = title.json()
    }

    fun move(from: String, to: String, vararg keys: String, heading: StringRef? = null, prepend: Boolean = false) {
        val wanted = keys.toSet()
        // An explicit heading puts every moved row under it, flags included.
        val flagsTitle = flagsTitle.takeIf { heading == null }
        val plain = JsonArray()
        val flags = JsonArray()
        for (section in sections) {
            if (section.text("page") != from) continue
            val isFlagsSection = flagsTitle != null && section.get("title") == flagsTitle
            takeRows(section, wanted, if (isFlagsSection) flags else plain)
        }
        appendFlags(to, flags, flagsTitle)
        if (plain.isEmpty) return

        val section = JsonObject().apply {
            addProperty("page", to)
            heading?.let { add("title", it.json()) }
            add("settings", plain)
        }
        // Rows without a heading go above the flags of the page: a section without a title joins the one before it.
        val index = if (prepend) 0 else flagsTitle?.let { flagsSectionIndex(to, it) } ?: sections.size
        sections.add(index, section)
    }

    private fun takeRows(section: JsonObject, keys: Set<String>, into: JsonArray) {
        val iterator = section.getAsJsonArray("settings").iterator()
        while (iterator.hasNext()) {
            val row = iterator.next().asJsonObject
            if (row.text("key") in keys) {
                iterator.remove()
                into.add(row)
            }
        }
    }

    private fun flagsSectionIndex(page: String, title: JsonObject): Int? =
        sections.indexOfFirst { it.text("page") == page && it.get("title") == title }.takeIf { it >= 0 }

    /** Adds the flags to the flags of the page, or under a new copy of their title when the page has none. */
    private fun appendFlags(page: String, flags: JsonArray, title: JsonObject?) {
        if (flags.isEmpty || title == null) return

        val existing = flagsSectionIndex(page, title)?.let(sections::get)
        if (existing != null) {
            existing.getAsJsonArray("settings").addAll(flags)
            return
        }
        sections += JsonObject().apply {
            addProperty("page", page)
            add("title", title.deepCopy())
            add("settings", flags)
        }
    }

    fun moveChapter(from: String, to: String, title: StringRef) {
        val heading = title.json()
        sections.filter { it.text("page") == from && it.get("title") == heading }
            .forEach { it.addProperty("page", to) }
    }

    fun group(title: StringRef, vararg ids: String) {
        groups += title to ids
    }

    fun finish() {
        val populated = mutableSetOf<String>()
        fun markPage(id: String) {
            if (id.isNotEmpty() && populated.add(id)) pages[id]?.let { markPage(it.text("parent")) }
        }
        sections.removeAll { it.getAsJsonArray("settings").isEmpty }
        sections.forEach { markPage(it.text("page")) }
        pages.keys.retainAll(populated)

        val ordered = JsonArray()
        for ((heading, ids) in groups) {
            val present = ids.mapNotNull(pages::remove)
            val label = heading.json()
            present.forEach {
                it.add("heading", label)
                // The rows of the root page are plain titles, whatever summary the page has as a nested row.
                it.remove("summary")
            }
            present.forEach(ordered::add)
        }
        pages.values.forEach(ordered::add)
        schema.add("pages", ordered)
        schema.add("sections", JsonArray().apply { sections.forEach(::add) })
    }

    private fun JsonObject.objects(key: String) = getAsJsonArray(key).map { it.asJsonObject }
    private fun JsonObject.text(key: String) = get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty()
    private fun StringRef.json() = JsonObject().apply {
        addProperty("table", table.id)
        addProperty("name", name)
    }
}
