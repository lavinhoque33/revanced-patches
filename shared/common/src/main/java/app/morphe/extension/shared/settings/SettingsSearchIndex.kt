/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package app.morphe.extension.shared.settings

import app.reseam.runtime.Appearance
import app.reseam.runtime.Reseam
import app.reseam.runtime.ReseamBundle
import app.reseam.runtime.SchemaSetting
import java.text.Normalizer
import java.util.Locale

/**
 * The searchable text of the installed settings schema: every placement of a setting on a page, and every page.
 *
 * It holds visible text only (titles, summaries, choice labels and page paths), never stored values. A key placed
 * in several sections has one placement per section, so each can be revealed on its own page.
 */
class SettingsSearchIndex(pages: List<Page>, val placements: List<Placement>) {
    class Page(val id: String, parent: String?, val title: String, summary: String, sectionTitles: List<String>) {
        val parent = parent.orEmpty()
        internal val text = fold(listOf(title, summary).joinToString("\n"))
        internal val sectionText = sectionTitles.map(::fold)
    }

    /**
     * One row of a page. [ordinal] counts earlier placements of the same key on the same page; [controller] is the
     * toggle that shows or enables the row.
     */
    class Placement(
        val key: String,
        val page: String,
        val section: Int,
        val sectionTitle: String,
        val title: String,
        texts: List<String>,
        val controller: String? = null,
        val summary: String = "",
        val options: List<String> = emptyList(),
    ) {
        var ordinal = 0
            internal set

        /** Every visible text of the row as shown, for matchers that read sentences rather than folded words. */
        val visibleText = texts.joinToString("\n")
        internal val text = fold(visibleText)
    }

    private val pagesById = pages.associateBy(Page::id)
    val pages: Collection<Page> get() = pagesById.values

    init {
        val seen = HashMap<Pair<String, String>, Int>()
        for (placement in placements) {
            val id = placement.page to placement.key
            placement.ordinal = seen[id] ?: 0
            seen[id] = placement.ordinal + 1
        }
    }

    fun page(id: String): Page? = pagesById[id]

    /** The pages from the root's first child down to [page] itself; empty for the root. */
    fun ancestors(page: String): List<String> {
        val chain = ArrayList<String>()
        var current = pagesById[page]
        while (current != null && current.id !in chain && chain.size < MAX_DEPTH) {
            chain.add(0, current.id)
            current = pagesById[current.parent]
        }
        return chain
    }

    /** The page stack that shows [page]: the root, its ancestors and the page. */
    fun stackFor(page: String): List<String> = listOf(ROOT) + ancestors(page)

    fun path(page: String): String = ancestors(page).mapNotNull { pagesById[it]?.title }.joinToString(PATH_SEPARATOR)

    /** Morphe's order: in a sub-page, its own rows first, then its subtree, then the rest. The root keeps order. */
    fun priority(page: String, current: String): Int = when {
        current == ROOT || page == current -> 0
        current in ancestors(page) -> 1
        else -> 2
    }

    fun search(query: String, current: String, limit: Int = MAX_RESULTS): List<Placement> {
        val words = words(query)
        if (words.isEmpty()) return emptyList()
        return placements.filter { placement -> words.all(placement.text::contains) }
            .sortedBy { priority(it.page, current) }
            .take(limit)
    }

    fun searchPages(query: String): List<Page> {
        val words = words(query)
        if (words.isEmpty()) return emptyList()
        return pagesById.values.filter { page ->
            words.all(page.text::contains) || page.sectionText.any { title -> words.all(title::contains) }
        }
    }

    /** Placements still present for [key] on [page], used to resolve a stored reference against this index. */
    fun placement(page: String, key: String, ordinal: Int = 0): Placement? =
        placements.filter { it.page == page && it.key == key }.let { it.getOrNull(ordinal) ?: it.lastOrNull() }

    /** The text a cloud or on-device matcher may read for each distinct key: visible texts and the page path. */
    fun catalog(): List<Placement> = placements.filter { it.text.isNotBlank() }.distinctBy(Placement::key)

    fun describe(placement: Placement): String = listOf(placement.text, fold(path(placement.page)))
        .filter(String::isNotEmpty).joinToString(" ")

    companion object {
        const val ROOT = ""
        const val MAX_RESULTS = 50
        private const val MAX_DEPTH = 16
        private const val PATH_SEPARATOR = " › "
        private val whitespace = Regex("\\s+")
        private val marks = Regex("\\p{Mn}+")

        private class Cached(val schema: Any, val locales: String, val index: SettingsSearchIndex)

        @Volatile
        private var cached: Cached? = null

        /** Case and accent folding, so translated titles match queries typed without accents. */
        @JvmStatic
        fun fold(text: CharSequence): String =
            marks.replace(Normalizer.normalize(text, Normalizer.Form.NFKD), "").lowercase(Locale.ROOT)

        @JvmStatic
        fun words(query: CharSequence): List<String> = fold(query).trim().split(whitespace).filter(String::isNotEmpty)

        /**
         * The language the shown texts are in: the one picked in the settings, else the device's. Reseam keeps the
         * picked language apart from the system locales, so both belong in the cache key.
         */
        private fun shownLanguage() = Reseam.locales.toLanguageTags() + "|" + Appearance.language.orEmpty()

        /** The index of the installed schema, in the settings language; rebuilt when the language changes. */
        @JvmStatic
        fun of(bundle: ReseamBundle): SettingsSearchIndex {
            val locales = shownLanguage()
            cached?.takeIf { it.schema === bundle.schema && it.locales == locales }?.let { return it.index }
            return fromSchema(bundle).also { cached = Cached(bundle.schema, locales, it) }
        }

        private fun fromSchema(bundle: ReseamBundle): SettingsSearchIndex {
            val name = bundle.name
            val schema = bundle.schema
            val sectionTitles = schema.sections.groupBy({ it.page.orEmpty() }) { it.title?.resolve(name)?.toString() }
            val pages = schema.pages.map { page ->
                Page(
                    page.id,
                    page.parent,
                    page.title.resolve(name).toString(),
                    page.summary?.resolve(name)?.toString().orEmpty(),
                    sectionTitles[page.id].orEmpty().filterNotNull(),
                )
            }
            val placements = ArrayList<Placement>()
            schema.sections.forEachIndexed { index, section ->
                val sectionTitle = section.title?.resolve(name)?.toString().orEmpty()
                for (setting in section.settings) {
                    placements += Placement(
                        setting.key,
                        section.page.orEmpty(),
                        index,
                        sectionTitle,
                        setting.title?.resolve(name)?.toString().orEmpty(),
                        visibleTexts(setting, name),
                        setting.shownBy ?: setting.enabledBy,
                        setting.summary?.resolve(name)?.toString().orEmpty(),
                        (setting as? SchemaSetting.Choice)?.options
                            ?.mapNotNull { it.title?.resolve(name)?.toString() }.orEmpty(),
                    )
                }
            }
            return SettingsSearchIndex(pages, placements)
        }

        private fun visibleTexts(setting: SchemaSetting, bundle: String): List<String> {
            val texts = mutableListOf(setting.title, setting.summary)
            if (setting is SchemaSetting.Toggle) texts += listOf(setting.summaryOn, setting.summaryOff)
            if (setting is SchemaSetting.Choice) texts += setting.options.map { it.title }
            return texts.mapNotNull { it?.resolve(bundle)?.toString() }
        }
    }
}
