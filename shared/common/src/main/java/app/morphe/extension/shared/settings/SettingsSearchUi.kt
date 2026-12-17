// Modified by lavin33, 2026-12-04

package app.morphe.extension.shared.settings

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Rect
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
import app.reseam.runtime.Export
import app.reseam.runtime.ReseamBundle
import app.reseam.runtime.StringTable
import app.reseam.runtime.ui.Icons
import app.reseam.runtime.ui.ListItem
import app.reseam.runtime.ui.Tokens
import app.reseam.runtime.ui.TopBar
import app.reseam.runtime.ui.Ui
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

@Suppress("unused", "FunctionName")
object SettingsSearchUi {
    @Export
    interface Navigator {
        fun patch_openPage(page: String)
    }

    private const val MAX_HISTORY_SIZE = 50
    private val queryWhitespace = Regex("\\s+")

    private class Search(val field: EditText, val ui: Ui, bundle: String) {
        val index by lazy { SettingsIndex(field, bundle) }
        var active = false
        var history: View? = null
        var content: View? = null
        var toolbar: RvxSettingsSearchToolbar? = null
    }
    private data class Destination(val bundle: String, val page: String, val key: String, val color: Int)
    private var destination: Destination? = null

    @JvmStatic
    @Export
    fun install(search: LinearLayout, bundle: ReseamBundle, ui: Ui) {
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
        val state = Search(field, ui, bundle.name)
        search.tag = state
        if (!BaseAppSettings.settingsSearchHistory.value) BaseAppSettings.settingsSearchEntries.value = ""

        fun showHistory() {
            val parent = search.parent as? LinearLayout ?: return

            // Reseam appends the regular settings content after the search bar and results.
            val content = state.content ?: parent.getChildAt(parent.childCount - 1).also { state.content = it }
            val blank = field.text.isBlank()
            content.visibility = if (!state.active && blank) View.VISIBLE else View.GONE
            state.history?.let(parent::removeView)
            state.history = null
            if (!state.active || !blank || !BaseAppSettings.settingsSearchHistory.value) return
            val entries = historyEntries()

            state.history = LinearLayout(ui.context).apply {
                orientation = LinearLayout.VERTICAL
                if (entries.isEmpty()) {
                    addView(ui.itemGroup().apply {
                        add(ui.listItem(SharedSettingsStrings.settingsSearchHistoryEmptyTitle)
                            .icon(Icons.SEARCH)
                            .supporting(SharedSettingsStrings.settingsSearchHistoryEmptySummary))
                    })
                    return@apply
                }
                addView(ui.sectionLabel(SharedSettingsStrings.settingsSearchHistoryRecent))
                addView(ui.itemGroup().apply {
                    entries.forEach { query ->
                        val remove = ui.iconButton(
                            Icons.CLOSE,
                            ui.colors.onSurfaceVariant,
                            SharedSettingsStrings.settingsSearchHistoryRemove,
                        ) {
                            BaseAppSettings.settingsSearchEntries.value = historyEntries()
                                .filterNot { it == query }.joinToString("\n")
                            showHistory()
                        }
                        val row = ui.listItem(query).trailing(remove).apply {
                            // Count the inset inside the touch target toward the row's end padding.
                            val iconInset = ui.px((Tokens.TOUCH_TARGET - Tokens.ICON_MD) / 2f)
                            setPaddingRelative(
                                paddingStart, paddingTop, (paddingStart - iconInset).coerceAtLeast(0), paddingBottom,
                            )
                        }
                        add(row.onClick {
                            recordSearch(query)
                            field.setText(query)
                            field.setSelection(field.length())
                            field.dismiss()
                        })
                    }
                })
                addView(ui.button(SharedSettingsStrings.settingsSearchHistoryClearAll) {
                    ui.dialog()
                        .title(SharedSettingsStrings.settingsSearchHistoryClearAll)
                        .message(SharedSettingsStrings.settingsSearchHistoryClearConfirm)
                        .dismissAction(SharedSettingsStrings.settingsSearchHistoryCancel)
                        .action(SharedSettingsStrings.settingsSearchHistoryClearAll) {
                            BaseAppSettings.settingsSearchEntries.value = ""
                            showHistory()
                        }
                        .show()
                })
            }.also { parent.addView(it, parent.indexOfChild(search) + 1) }
        }

        // Reseam clears focus on touch-down outside the box, including taps on history.
        field.setOnFocusChangeListener { _, focused ->
            field.isCursorVisible = focused
            if (focused && !state.active) {
                state.active = true
                state.toolbar?.setSearching(true)
                showHistory()
                (search.parent?.parent as? ScrollView)?.scrollTo(0, 0)
            }
        }
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable) = showHistory()
        })
    }

    internal fun installToolbar(bar: TopBar, scroll: ScrollView, ui: Ui, label: CharSequence) {
        val state = findSearch(scroll) ?: return
        state.toolbar = RvxSettingsSearchToolbar(
            bar, state.field.parent as View, ui, label, SharedSettingsStrings.rvxSettingsSearchNamed.format(label),
        ) {
            state.toolbar?.setSearching(true)
            state.field.requestFocus()
            state.field.context.getSystemService(InputMethodManager::class.java)
                ?.showSoftInput(state.field, InputMethodManager.SHOW_IMPLICIT)
        }
        // Reseam restores the last query when it rebuilds the page, such as on the way back from a result.
        if (state.field.text.isNotEmpty()) {
            state.active = true
            state.toolbar?.setSearching(true)
        }
    }

    internal fun openPage(scroll: ScrollView, id: String) {
        val state = findSearch(scroll) ?: return
        (state.field.parent as Navigator).patch_openPage(id)
    }

    private fun findSearch(scroll: ScrollView): Search? {
        val body = scroll.getChildAt(0) as? LinearLayout ?: return null
        for (index in 0 until body.childCount) {
            (body.getChildAt(index).tag as? Search)?.let { return it }
        }
        return null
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
                recordSearch(view.text.toString().lineSequence().joinToString(" ").trim())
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
        state.active = false
        state.field.dismiss()
        state.field.setText("")
        state.toolbar?.setSearching(false)
        scroll.scrollTo(0, 0)
        return true
    }

    @JvmStatic
    @Export
    fun tagRow(row: ListItem, key: String) {
        row.tag = key
    }

    @JvmStatic
    @Export
    fun bindResults(results: LinearLayout, bundle: ReseamBundle) {
        if (!RvxSettingsUi.owns(bundle.name)) return
        val parent = results.parent as? LinearLayout ?: return
        val search = parent.children().firstOrNull { it.tag is Search } ?: return
        val state = search.tag as Search
        val navigator = search as? Navigator ?: return
        val query = state.field.text.toString().trim()
        val words = query.lowercase(Locale.ROOT)
        if (words.isEmpty()) return

        val directRows = results.rows().toList()
        directRows.forEach { row ->
            val key = row.tag as? String ?: return@forEach
            val page = state.index.pageByKey[key] ?: return@forEach
            row.setOnLongClickListener {
                openResult(state, navigator, bundle.name, page, key)
                true
            }
        }

        val terms = words.split(queryWhitespace)
        val nativeKeys = directRows.mapNotNull { it.tag as? String }.toSet()
        val settings = state.index.matchSettings(terms, nativeKeys)
        val pages = state.index.matchPages(terms)
        if (settings.isEmpty() && pages.isEmpty()) return
        // Native rows stay first; additional hits come from the final settings layout.
        if (directRows.isEmpty()) results.removeAllViews()
        val group = state.ui.itemGroup()
        for (setting in settings) {
            val row = state.ui.listItem(setting.title)
            row.supporting(setting.path)
            group.add(row.onClick {
                recordSearch(query)
                openResult(state, navigator, bundle.name, setting.page, setting.key)
            })
        }
        for (page in pages) {
            val row = state.ui.listItem(page.title)
            page.path.takeIf(String::isNotEmpty)?.let { row.supporting(it) }
            group.add(row.onClick {
                recordSearch(query)
                state.field.dismiss()
                navigator.patch_openPage(page.id)
            })
        }
        results.addView(group)
    }

    private fun openResult(state: Search, navigator: Navigator, bundle: String, page: String, key: String) {
        state.field.dismiss()
        // The native navigation callback constructs the destination synchronously.
        destination = Destination(bundle, page, key, state.ui.colors.primary)
        try {
            navigator.patch_openPage(page)
        } finally {
            destination = null
        }
    }

    /** Scroll once the destination has been added and measured by the settings panel. */
    @JvmStatic
    @Export
    fun reveal(scroll: ScrollView, bundle: ReseamBundle, page: String) {
        val target = destination?.takeIf { it.bundle == bundle.name && it.page == page } ?: return
        val row = scroll.rows().firstOrNull { it.tag == target.key } ?: return
        scroll.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(v: View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int) {
                scroll.removeOnLayoutChangeListener(this)
                val rect = Rect(0, 0, row.width, row.height)
                scroll.offsetDescendantRectToMyCoords(row, rect)
                scroll.scrollTo(0, (rect.centerY() - scroll.height / 2).coerceAtLeast(0))
                row.highlight(target.color)
            }
        })
    }

    private fun recordSearch(query: String) {
        if (query.isBlank() || !BaseAppSettings.settingsSearchHistory.value) return
        val entries = historyEntries().filterNot { it.equals(query, ignoreCase = true) }
        BaseAppSettings.settingsSearchEntries.value =
            (listOf(query) + entries).take(MAX_HISTORY_SIZE).joinToString("\n")
    }

    private fun historyEntries() = BaseAppSettings.settingsSearchEntries.value.lineSequence()
        .filter(String::isNotBlank).toList()

    private fun ViewGroup.children() = (0 until childCount).asSequence().map(::getChildAt)

    private fun ViewGroup.rows(): Sequence<ListItem> = children().flatMap {
        when (it) {
            is ListItem -> sequenceOf(it)
            is ViewGroup -> it.rows()
            else -> emptySequence()
        }
    }

    private fun EditText.dismiss() {
        clearFocus()
        context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(windowToken, 0)
    }

    private data class PageResult(val id: String, val title: String, val path: String)
    private data class SettingResult(val key: String, val page: String, val title: String, val path: String)

    private class SettingsIndex(view: View, private val bundle: String) {
        private val schema = view.context.assets.open("reseam/$bundle/settings.json")
            .bufferedReader().use { JSONObject(it.readText()) }
        private val pages = schema.getJSONArray("pages").objects().associateBy { it.getString("id") }
        private val sections = schema.getJSONArray("sections").objects().groupBy { it.pageId() }
        private val strings = mutableMapOf<String, StringTable>()

        val pageByKey by lazy {
            buildMap {
                for (section in schema.getJSONArray("sections").objects()) {
                    val page = section.pageId()
                    for (setting in section.getJSONArray("settings").objects()) {
                        // Native search puts duplicate results in their last matching section.
                        put(setting.getString("key"), page)
                    }
                }
            }
        }

        fun matchPages(words: List<String>): List<PageResult> = buildList {
            for ((id, page) in pages) {
                val title = resolve(page, "title")
                val summary = resolve(page, "summary")
                if (matches(words, title, summary) || sections[id].orEmpty().any {
                        matches(words, resolve(it, "title"))
                    }) {
                    add(PageResult(id, title, parentPath(page)))
                }
            }
        }

        fun matchSettings(words: List<String>, nativeKeys: Set<String>): List<SettingResult> = buildList {
            for ((id, page) in pages) {
                for (section in sections[id].orEmpty()) {
                    for (setting in section.getJSONArray("settings").objects()) {
                        val key = setting.getString("key")
                        if (key in nativeKeys || pageByKey[key] != id) continue
                        val title = resolve(setting, "title")
                        if (!matches(words, title)) continue
                        val pageTitle = resolve(page, "title")
                        val parent = parentPath(page)
                        val path = if (parent.isEmpty()) pageTitle else "$parent › $pageTitle"
                        add(SettingResult(key, id, title, path))
                    }
                }
            }
        }

        private fun parentPath(page: JSONObject): String {
            val parent = pages[page.optString("parent", "")] ?: return ""
            val title = resolve(parent, "title")
            val ancestorPath = parentPath(parent)
            return if (ancestorPath.isEmpty()) title else "$ancestorPath › $title"
        }

        private fun resolve(owner: JSONObject, key: String): String {
            val ref = owner.optJSONObject(key) ?: return ""
            if (ref.has("text")) return ref.getString("text")
            val table = ref.getString("table")
            return strings.getOrPut(table) { StringTable("reseam/$bundle/strings/$table") }
                .styled(ref.getString("name")).toString()
        }

        private fun matches(words: List<String>, title: String, summary: String = ""): Boolean {
            val normalizedTitle = title.lowercase(Locale.ROOT)
            val normalizedSummary = summary.lowercase(Locale.ROOT)
            return words.all { it in normalizedTitle || it in normalizedSummary }
        }

        private fun JSONObject.pageId() = if (isNull("page")) "" else getString("page")

        private fun JSONArray.objects() = (0 until length()).asSequence().map(::getJSONObject)
    }

    private fun View.highlight(color: Int) {
        val highlight = GradientDrawable().apply {
            setColor(color)
            cornerRadius = 12 * resources.displayMetrics.density
            alpha = 95
            setBounds(0, 0, width, height)
        }
        overlay.add(highlight)
        ValueAnimator.ofInt(95, 0).apply {
            startDelay = 300
            duration = 1000
            addUpdateListener { highlight.alpha = it.animatedValue as Int }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    overlay.remove(highlight)
                }
            })
            start()
        }
    }
}
