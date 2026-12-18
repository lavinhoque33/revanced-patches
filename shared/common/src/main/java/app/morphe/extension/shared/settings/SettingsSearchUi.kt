/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER", "EXPOSED_PARAMETER_TYPE")

package app.morphe.extension.shared.settings

import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.morphe.extension.shared.settings.SettingsSearchIndex.Placement
import app.morphe.extension.shared.ui.BulletPoints
import app.reseam.runtime.Export
import app.reseam.runtime.OpenPage
import app.reseam.runtime.ReseamBundle
import app.reseam.runtime.RuntimeStrings
import app.reseam.runtime.SchemaSetting
import app.reseam.runtime.SettingRows
import app.reseam.runtime.settingsMessage
import app.reseam.runtime.ui.Icons
import app.reseam.runtime.ui.activity
import app.reseam.runtime.ui.ItemGroup
import app.reseam.runtime.ui.ListItem
import app.reseam.runtime.ui.Tokens
import app.reseam.runtime.ui.TopBar
import app.reseam.runtime.ui.Ui
import app.reseam.runtime.ui.VectorIcon
import java.util.WeakHashMap
import java.util.concurrent.Future
import java.util.function.BooleanSupplier

/**
 * RVX settings search on every page: results from the typed settings schema, ranked around the current page, each
 * opening its exact row. Typing only filters; history is written on Enter, on a history tap or when a result opens,
 * and never for a query that has to stay on the device.
 */
@Suppress("unused", "FunctionName")
object SettingsSearchUi {
    @Export
    interface Navigator {
        fun patch_openPage(page: String)
    }

    /** A remote matcher for queries without a local hit. Only YouTube installs one (Gemini). */
    interface Fallback {
        /** The cloud search is patched in, turned on and configured for this bundle. */
        fun isConfigured(bundle: ReseamBundle): Boolean

        fun searchingLabel(): CharSequence

        fun resultsLabel(): CharSequence

        /**
         * Sends [query] with the numbered [catalog]; [maySend] is checked again right before the request is written.
         * [reply] gets catalog positions, or null on failure, on any thread.
         */
        fun start(
            query: String, catalog: List<String>, maySend: BooleanSupplier, reply: (List<Int>?) -> Unit,
        ): Future<*>?
    }

    private const val MAX_HISTORY_SIZE = 50
    private const val FALLBACK_DELAY_MS = 700L

    @Volatile
    @JvmStatic
    var fallback: Fallback? = null

    private class Results(val view: LinearLayout, val content: View, val rows: SettingRows, val empty: TextView)

    /** Labelled groups of live rows above the ordinary results, for the query they answer. */
    private class Suggestions(val query: String, val groups: List<Pair<CharSequence, List<Placement>>>) {
        constructor(query: String, label: CharSequence, placements: List<Placement>) :
            this(query, listOf(label to placements))
    }

    private class Search(
        val bar: View,
        val field: EditText,
        val ui: Ui,
        val bundle: ReseamBundle,
        val page: String,
        val privacy: SearchQueryPrivacy,
    ) {
        val index get() = SettingsSearchIndex.of(bundle)
        var active = false
        var history: View? = null
        var content: View? = null
        var toolbar: RvxSettingsSearchToolbar? = null
        var results: Results? = null
        var query = ""
        val rows = HashMap<Placement, ListItem>()
        val controllers = HashMap<Placement, ListItem>()
        var suggestions: Suggestions? = null
        /** What the on-device assistant says while it works, for [assistantQuery]. */
        var assistantStatus: CharSequence? = null
        val assistant = AssistantQuerySession()
        var fallbackGeneration = 0L
        var fallbackWaiting = false
        var pendingFallback: Runnable? = null
        var fallbackTask: Future<*>? = null
    }

    private var pendingResults: LinearLayout? = null
    private val owners = WeakHashMap<View, Search>()
    private val privacyByPage = WeakHashMap<OpenPage, SearchQueryPrivacy>()

    /** RVX pages all get a search bar; other bundles keep Reseam's root-only search. */
    @JvmStatic
    @Export
    fun showsSearch(bundle: ReseamBundle, page: String): Boolean = page.isEmpty() || RvxSettingsUi.owns(bundle.name)

    /** Reseam creates the results of a page just before its search bar listener; pair them in [install]. */
    @JvmStatic
    @Export
    fun prepareResults(view: LinearLayout) {
        pendingResults = view
    }

    @JvmStatic
    @Export
    fun install(search: LinearLayout, bundle: ReseamBundle, ui: Ui, page: OpenPage) {
        val results = pendingResults.also { pendingResults = null }
        if (!RvxSettingsUi.owns(bundle.name)) return
        val field = search.children().filterIsInstance<EditText>().firstOrNull() ?: return

        // Use the settings palette for the caret and let Android blink it while the editor has focus.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            field.textCursorDrawable = GradientDrawable().apply {
                setColor(ui.colors.onSurface)
                setSize(ui.px(2f), ui.px(24f))
            }
        }

        field.isCursorVisible = field.hasFocus()
        // A query restored after rotation may have been typed for an on-device model: keep it local.
        val privacy = privacyByPage.getOrPut(page) {
            SearchQueryPrivacy().apply { if (page.query.isNotEmpty()) protect() }
        }
        val state = Search(search, field, ui, bundle, page.id, privacy)
        SettingsAssistants.attach()
        search.tag = state
        results?.let { owners[it] = state }
        if (!BaseAppSettings.settingsSearchHistory.value) BaseAppSettings.settingsSearchEntries.value = ""

        // Reseam clears focus on touch-down outside the box, including taps on history.
        field.setOnFocusChangeListener { _, focused ->
            field.isCursorVisible = focused
            if (focused && !state.active) {
                state.active = true
                state.toolbar?.setSearching(true)
                showHistory(state)
                (search.parent?.parent as? ScrollView)?.scrollTo(0, 0)
            }
        }
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable) = showHistory(state)
        })
        search.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = Unit
            override fun onViewDetachedFromWindow(view: View) = stopPendingWork(state)
        })
    }

    private fun showHistory(state: Search) {
        val search = state.bar
        val field = state.field
        val ui = state.ui
        val parent = search.parent as? LinearLayout ?: return

        // Reseam appends the regular settings content after the search bar and results.
        val content = state.content ?: parent.getChildAt(parent.childCount - 1).also { state.content = it }
        val blank = field.text.isBlank()
        content.visibility = if (!state.active && blank) View.VISIBLE else View.GONE
        state.history?.let(parent::removeView)
        state.history = null
        if (!state.active || !blank) return
        // The assistant's guide stays under an empty search bar even when the history is not saved.
        val guide = SettingsAssistants.installed()?.guide(activity(ui.context))
        val showsHistory = BaseAppSettings.settingsSearchHistory.value
        if (!showsHistory && guide == null) return
        val entries = if (showsHistory) historyEntries() else emptyList()

        state.history = LinearLayout(ui.context).apply {
            orientation = LinearLayout.VERTICAL
            if (guide != null) {
                (guide.parent as? ViewGroup)?.removeView(guide)
                addView(guide)
            }
            if (!showsHistory) return@apply
            if (entries.isEmpty()) {
                addView(ui.itemGroup().apply {
                    add(ui.listItem(SharedSettingsStrings.settingsSearchHistoryEmptyTitle)
                        .icon(Icons.SEARCH)
                        .supporting(SharedSettingsStrings.settingsSearchHistoryEmptySummary))
                })
            } else {
                addView(ui.sectionLabel(SharedSettingsStrings.settingsSearchHistoryRecent))
                addView(ui.itemGroup().apply { entries.forEach { add(historyRow(state, it)) } })
                addView(ui.button(SharedSettingsStrings.settingsSearchHistoryClearAll) {
                    ui.dialog()
                        .title(SharedSettingsStrings.settingsSearchHistoryClearAll)
                        .message(SharedSettingsStrings.settingsSearchHistoryClearConfirm)
                        .dismissAction(SharedSettingsStrings.settingsSearchHistoryCancel)
                        .action(SharedSettingsStrings.settingsSearchHistoryClearAll) {
                            BaseAppSettings.settingsSearchEntries.value = ""
                            showHistory(state)
                        }
                        .show()
                })
            }
            // Like Morphe, the tips belong to the history: they follow it, and are gone with it.
            addView(searchTips(ui))
        }.also { parent.addView(it, parent.indexOfChild(search) + 1) }
    }

    /** The search tips under the history; the lines that start with a bullet hang their text like a list. */
    private fun searchTips(ui: Ui) = ui.itemGroup().apply {
        add(ui.listItem(SharedSettingsStrings.settingsSearchTipsTitle)
            .supporting(BulletPoints.format(SharedSettingsStrings.settingsSearchTipsSummary)))
    }

    private fun historyRow(state: Search, query: String): ListItem {
        val ui = state.ui
        val removeLabel = SharedSettingsStrings.settingsSearchHistoryRemove
        val remove = ui.iconButton(Icons.CLOSE, ui.colors.onSurfaceVariant, removeLabel) {
            BaseAppSettings.settingsSearchEntries.value = historyEntries().filterNot { it == query }.joinToString("\n")
            showHistory(state)
        }
        val row = ui.listItem(query).trailing(remove).apply {
            // Count the inset inside the touch target toward the row's end padding.
            val iconInset = ui.px((Tokens.TOUCH_TARGET - Tokens.ICON_MD) / 2f)
            setPaddingRelative(paddingStart, paddingTop, (paddingStart - iconInset).coerceAtLeast(0), paddingBottom)
        }
        return row.onClick {
            state.field.setText(query)
            state.field.setSelection(state.field.length())
            recordSearch(state, query)
            state.field.dismiss()
        }
    }

    /** The idle pill of the root page in the Sections layout. */
    internal fun installToolbar(bar: TopBar, scroll: ScrollView, ui: Ui, label: CharSequence) {
        val state = findSearch(scroll) ?: return
        attachToolbar(state, RvxSettingsSearchToolbar(
            bar, state.bar, ui, label, SharedSettingsStrings.rvxSettingsSearchNamed.format(label),
        ) { openSearch(state) })
    }

    /** A search button for a sub-page in the Sections layout; the page keeps its title. */
    internal fun installPageToolbar(bar: TopBar, scroll: ScrollView, ui: Ui) {
        val state = findSearch(scroll) ?: return
        attachToolbar(state, RvxSettingsSearchToolbar(
            bar, state.bar, ui, null, SharedSettingsStrings.rvxSettingsSearch,
        ) { openSearch(state) })
    }

    private fun attachToolbar(state: Search, toolbar: RvxSettingsSearchToolbar) {
        state.toolbar = toolbar
        // Reseam restores the page's query when it rebuilds the page, such as after rotation or Back.
        if (state.field.text.isNotEmpty()) {
            state.active = true
            toolbar.setSearching(true)
        }
    }

    private fun openSearch(state: Search) {
        state.toolbar?.setSearching(true)
        state.field.requestFocus()
        state.field.context.getSystemService(InputMethodManager::class.java)
            ?.showSoftInput(state.field, InputMethodManager.SHOW_IMPLICIT)
    }

    internal fun openPage(scroll: ScrollView, id: String) {
        val state = findSearch(scroll) ?: return
        (state.field.parent as Navigator).patch_openPage(id)
    }

    private fun findSearch(scroll: ScrollView): Search? {
        val body = scroll.getChildAt(0) as? LinearLayout ?: return null
        return body.children().firstNotNullOfOrNull { it.tag as? Search }
    }

    /** Chain the runtime's keyboard action instead of replacing its dismissal or its handled result. */
    @JvmStatic
    @Export
    fun chainEditorAction(previous: TextView.OnEditorActionListener): TextView.OnEditorActionListener =
        TextView.OnEditorActionListener { view, action, event ->
            val handled = previous.onEditorAction(view, action, event)
            val field = view as? EditText
            val search = (field?.parent as? View)?.tag as? Search
            if (search == null) return@OnEditorActionListener handled

            val enter = event?.keyCode == KeyEvent.KEYCODE_ENTER || event?.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
            if (action != EditorInfo.IME_ACTION_SEARCH && !enter) return@OnEditorActionListener handled
            if (event == null || event.action == KeyEvent.ACTION_UP) {
                val query = view.text.toString().lineSequence().joinToString(" ").trim()
                recordSearch(search, query)
                submitToAssistant(search, query)
                if (!handled) search.field.dismiss()
            }
            true
        }

    /** Back leaves search mode before the panel navigates away from the current page. */
    @JvmStatic
    @Export
    fun leaveSearch(scroll: ScrollView): Boolean {
        val state = findSearch(scroll) ?: return false
        if (!state.active) return false
        leaveSearch(state)
        scroll.scrollTo(0, 0)
        return true
    }

    private fun leaveSearch(state: Search) {
        state.active = false
        state.field.dismiss()
        state.field.setText("")
        state.toolbar?.setSearching(false)
    }

    @JvmStatic
    @Export
    fun tagRow(row: ListItem, key: String) {
        row.tag = key
    }

    /** Replaces Reseam's result list for RVX pages; returns false to let Reseam render other bundles. */
    @JvmStatic
    @Export
    fun showResults(
        view: LinearLayout, content: View, rows: SettingRows, empty: TextView, bundle: ReseamBundle, query: String,
    ): Boolean {
        if (!RvxSettingsUi.owns(bundle.name)) return false
        val state = owners[view] ?: return false
        state.results = Results(view, content, rows, empty)
        if (query != state.query) onQueryEdited(state, query)
        render(state)
        return true
    }

    private fun onQueryEdited(state: Search, query: String) {
        state.query = query
        val assistant = SettingsAssistants.installed()
        state.privacy.onQueryChanged(query.trim(), assistant?.isOnDeviceSearchSelected() == true)
        stopPendingWork(state)
        state.suggestions = null
        state.assistantStatus = null
        if (state.index.search(query, state.page).isEmpty() && state.index.searchPages(query).isEmpty()) {
            scheduleFallback(state, query.trim())
        }
    }

    private fun render(state: Search) {
        val results = state.results ?: return
        val view = results.view
        val searching = SettingsSearchIndex.words(state.query).isNotEmpty()
        results.content.visibility = if (searching) View.GONE else View.VISIBLE
        view.visibility = if (searching) View.VISIBLE else View.GONE
        view.removeAllViews()
        if (!searching) return

        val index = state.index
        state.assistantStatus?.let { view.addView(settingsMessage(state.ui, it.toString())) }
        state.suggestions?.takeIf { it.query == state.query }?.let { suggestions ->
            suggestions.groups.filter { it.second.isNotEmpty() }.forEach { (label, placements) ->
                view.addView(placementGroup(state, label, placements, null))
            }
        }
        val matches = index.search(state.query, state.page)
        var start = 0
        while (start < matches.size) {
            var end = start + 1
            while (end < matches.size && matches[end].section == matches[start].section) end++
            val section = matches.subList(start, end)
            val first = section.first()
            val label = listOf(index.path(first.page), first.sectionTitle).filter(String::isNotEmpty)
                .joinToString(" › ")
            view.addView(placementGroup(state, label, section, first))
            start = end
        }
        val pages = index.searchPages(state.query)
        if (pages.isNotEmpty()) view.addView(pageGroup(state, pages))

        if (view.children().none(::isShown)) {
            val message = if (state.fallbackWaiting) fallback?.searchingLabel() else null
            view.addView(message?.let { settingsMessage(state.ui, it.toString()) } ?: results.empty)
        }
    }

    /** A group hides itself when none of its rows is shown; a long-press holder stands in for its group. */
    private fun isShown(child: View) = ((child as? DisabledRowLongPress)?.group ?: child).visibility == View.VISIBLE

    /** A labelled group of live rows; [opens] is the row its Open button reveals, as in Reseam's own results. */
    private fun placementGroup(
        state: Search, title: CharSequence, placements: List<Placement>, opens: Placement?,
    ): View {
        // Android skips the long press of a greyed row, so the group maps every row back to its placement.
        val placed = HashMap<ListItem, Placement>()
        val group = state.ui.itemGroup().apply {
            if (opens != null) label(title, openButton(state.ui, title.toString()) { open(state, opens) })
            else label(title)
            for (placement in placements) {
                val row = resultRow(state, placement, state.rows) ?: continue
                // Like Morphe's enablers: a greyed or hidden match follows the row that turns it on.
                val controller = placement.controller?.takeUnless { key -> placements.any { it.key == key } }
                if (controller != null && (!row.isEnabled || row.visibility != View.VISIBLE)) {
                    controller(state, placement, controller)?.let { (origin, controllerRow) ->
                        placed[controllerRow] = origin
                        add(controllerRow)
                    }
                }
                placed[row] = placement
                add(row)
            }
        }
        return DisabledRowLongPress(state.ui.context, group) { row -> placed[row]?.let { open(state, it) } }
    }

    private fun controller(state: Search, placement: Placement, key: String): Pair<Placement, ListItem>? {
        val origin = state.index.placements.firstOrNull { it.key == key && it.page == placement.page }
            ?: state.index.placements.firstOrNull { it.key == key }
            ?: return null
        return resultRow(state, origin, state.controllers, cacheAs = placement)?.let { origin to it }
    }

    private fun resultRow(
        state: Search, placement: Placement, cache: HashMap<Placement, ListItem>, cacheAs: Placement = placement,
    ): ListItem? {
        val row = cache[cacheAs] ?: run {
            val results = state.results ?: return null
            val setting = state.bundle.schema.settingOrNull(placement.key) ?: return null
            results.rows.create(setting).also { row ->
                row.setOnLongClickListener {
                    open(state, placement)
                    true
                }
                // Revealing a result never runs an action, and a note has nothing to edit.
                if (setting is SchemaSetting.Action || setting is SchemaSetting.Note) {
                    row.setOnClickListener { open(state, placement) }
                }
                cache[cacheAs] = row
            }
        }
        (row.parent as? ViewGroup)?.removeView(row)
        return row
    }

    private fun pageGroup(state: Search, pages: List<SettingsSearchIndex.Page>) = state.ui.itemGroup().apply {
        for (page in pages) {
            val row = state.ui.listItem(page.title).chevron()
            state.index.path(page.parent).takeIf(String::isNotEmpty)?.let { row.supporting(it) }
            add(row.onClick { openPageResult(state, page.id) })
        }
    }

    private fun openButton(ui: Ui, label: String, onClick: View.OnClickListener) =
        ui.button(RuntimeStrings.open, onClick).apply {
            contentDescription = RuntimeStrings.openSection(label)
            val chevron: Drawable = VectorIcon(Icons.CHEVRON_RIGHT, ui.px(18f), ui.colors.primary)
            setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, chevron, null)
            compoundDrawablePadding = ui.px(4f)
            setPaddingRelative(ui.px(12f), 0, ui.px(8f), 0)
        }

    private fun open(state: Search, placement: Placement) {
        recordSearch(state, state.query.trim())
        val target = SettingsSearchNavigation.Destination(
            state.bundle.name, placement.page, placement.key, placement.ordinal, placement.controller,
            state.ui.colors.surfaceContainer, state.ui.colors.primary,
        )
        if (placement.page == state.page) {
            // Same page: leave search on this scroll view, with no new back-stack entry.
            val scroll = state.bar.parent?.parent as? ScrollView ?: return
            leaveSearch(state)
            SettingsSearchNavigation.reveal(scroll, target)
            return
        }
        state.field.dismiss()
        if (!SettingsSearchNavigation.open(state.bundle.name, state.index.stackFor(placement.page), target)) {
            (state.bar as? Navigator)?.patch_openPage(placement.page)
        }
    }

    private fun openPageResult(state: Search, page: String) {
        recordSearch(state, state.query.trim())
        if (page == state.page) {
            leaveSearch(state)
            return
        }
        state.field.dismiss()
        if (!SettingsSearchNavigation.open(state.bundle.name, state.index.stackFor(page), null)) {
            (state.bar as? Navigator)?.patch_openPage(page)
        }
    }

    private fun submitToAssistant(state: Search, query: String) {
        val assistant = SettingsAssistants.installed() ?: return
        if (query.isEmpty() || !assistant.isOnDeviceSearchSelected()) return
        state.privacy.protect()
        state.assistant.submit()
        val token = state.assistant.token()
        val index = state.index
        val catalog = index.catalog().map { placement ->
            SettingsAssistantBridge.Entry(
                SettingsAssistantBridge.Reference(placement.page, placement.key, placement.ordinal),
                placement.title, index.path(placement.page), placement.summary, placement.options,
                placement.visibleText, index.stackFor(placement.page), placement.sectionTitle,
                placement.controller,
            )
        }
        assistant.submit(query, catalog, object : SettingsAssistantBridge.Listener {
            override fun onStatus(status: CharSequence) {
                state.field.post {
                    if (!isCurrentAssistant(state, token, query)) return@post
                    state.assistantStatus = status
                    render(state)
                }
            }

            override fun onSuggestions(suggestions: SettingsAssistantBridge.Suggestions) {
                state.field.post {
                    if (!isCurrentAssistant(state, token, query)) return@post
                    val current = state.index
                    fun resolve(references: List<SettingsAssistantBridge.Reference>) =
                        references.mapNotNull { current.placement(it.page, it.key, it.ordinal) }.distinct()
                    val best = resolve(suggestions.references)
                    // A weaker match that is also a best match is shown once.
                    val more = resolve(suggestions.more).filterNot { it in best }
                    state.assistantStatus = null
                    state.suggestions = Suggestions(
                        state.query,
                        listOf(suggestions.label to best, suggestions.moreLabel to more),
                    )
                    render(state)
                }
            }
        })
    }

    private fun isCurrentAssistant(state: Search, token: Long, query: String) =
        state.assistant.accepts(token) && state.query.trim() == query

    private fun mayUseCloud(state: Search, fallback: Fallback) = state.privacy.mayShare() &&
        SettingsAssistants.installed()?.isOnDeviceSearchSelected() != true &&
        fallback.isConfigured(state.bundle)

    /** Morphe's Gemini fallback: only for a shareable query with no local match, after typing pauses. */
    private fun scheduleFallback(state: Search, query: String) {
        val fallback = fallback ?: return
        if (query.isEmpty() || !mayUseCloud(state, fallback)) return
        val generation = state.fallbackGeneration
        state.fallbackWaiting = true
        val pending = Runnable {
            state.pendingFallback = null
            if (!isCurrentFallback(state, fallback, generation, query)) return@Runnable
            val catalog = state.index.catalog()
            val maySend = BooleanSupplier {
                state.fallbackGeneration == generation && mayUseCloud(state, fallback)
            }
            state.fallbackTask = fallback.start(query, catalog.map(state.index::describe), maySend) { positions ->
                state.field.post {
                    if (!isCurrentFallback(state, fallback, generation, query)) return@post
                    state.fallbackTask = null
                    state.fallbackWaiting = false
                    val placements = positions.orEmpty().mapNotNull(catalog::getOrNull).distinct()
                    if (placements.isNotEmpty()) {
                        state.suggestions = Suggestions(state.query, fallback.resultsLabel(), placements)
                    }
                    render(state)
                }
            }
            if (state.fallbackTask == null) {
                state.fallbackWaiting = false
                render(state)
            }
        }
        state.pendingFallback = pending
        state.field.postDelayed(pending, FALLBACK_DELAY_MS)
    }

    private fun isCurrentFallback(state: Search, fallback: Fallback, generation: Long, query: String) =
        state.fallbackGeneration == generation && state.query.trim() == query && mayUseCloud(state, fallback)

    /** Edits, closing search and leaving the page drop late replies, so they never replace newer results. */
    private fun stopPendingWork(state: Search) {
        state.fallbackGeneration++
        state.fallbackWaiting = false
        state.pendingFallback?.let(state.field::removeCallbacks)
        state.pendingFallback = null
        state.fallbackTask?.cancel(true)
        state.fallbackTask = null
        state.assistantStatus = null
        state.assistant.invalidate()
        SettingsAssistants.installed()?.cancel()
    }

    private fun recordSearch(state: Search, query: String) {
        if (query.isBlank() || !BaseAppSettings.settingsSearchHistory.value || !state.privacy.mayShare()) return
        val entries = historyEntries().filterNot { it.equals(query, ignoreCase = true) }
        BaseAppSettings.settingsSearchEntries.value =
            (listOf(query) + entries).take(MAX_HISTORY_SIZE).joinToString("\n")
    }

    private fun historyEntries() = BaseAppSettings.settingsSearchEntries.value.lineSequence()
        .filter(String::isNotBlank).toList()

    private fun ViewGroup.children() = (0 until childCount).asSequence().map(::getChildAt)

    private fun EditText.dismiss() {
        clearFocus()
        context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(windowToken, 0)
    }
}
