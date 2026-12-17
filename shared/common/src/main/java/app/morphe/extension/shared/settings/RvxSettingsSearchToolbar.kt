/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.shared.settings

import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import app.reseam.runtime.ui.Icons
import app.reseam.runtime.ui.Tokens
import app.reseam.runtime.ui.TopBar
import app.reseam.runtime.ui.Ui

/**
 * The idle pill is a button; text entry and history stay in Reseam's search bar.
 *
 * The pill takes the height and the fully rounded corners of that search bar, so opening search does not change
 * the size of the field. Without a [name] (a sub-page), a search button joins the page's title instead of a pill.
 */
internal class RvxSettingsSearchToolbar(
    toolbar: TopBar,
    private val editor: View,
    ui: Ui,
    private val name: CharSequence?,
    searchDescription: CharSequence,
    openSearch: () -> Unit,
) {
    private val title = toolbar.getChildAt(1) as TextView
    private val shortcuts = (2 until toolbar.childCount).map(toolbar::getChildAt)
    private val opener = if (name == null) {
        toolbar.action(Icons.SEARCH, searchDescription) { openSearch() }
        toolbar.getChildAt(toolbar.childCount - 1)
    } else {
        pill(toolbar, ui, name, searchDescription, openSearch)
    }

    init {
        if (name != null) {
            toolbar.addView(opener, 1, LinearLayout.LayoutParams(0, ui.px(Tokens.SEARCH_BAR.toFloat()), 1f))
        }
        setSearching(false)
    }

    fun setSearching(searching: Boolean) {
        opener.visibility = if (searching) View.GONE else View.VISIBLE
        editor.visibility = if (searching) View.VISIBLE else View.GONE
        if (name == null) return
        title.visibility = if (searching) View.INVISIBLE else View.GONE
        shortcuts.forEach { it.visibility = if (searching) View.GONE else View.VISIBLE }
    }

    private fun pill(
        toolbar: TopBar, ui: Ui, name: CharSequence, searchDescription: CharSequence, openSearch: () -> Unit,
    ) = Button(toolbar.context).apply {
        isAllCaps = false
        text = name
        contentDescription = searchDescription
        setTextColor(ui.colors.onSurface)
        textSize = 16f
        setSingleLine()
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        val padding = ui.px(Tokens.SPACE_MD.toFloat())
        setPaddingRelative(padding, 0, padding, 0)
        val size = ui.px(Tokens.ICON_MD.toFloat())
        val icon = ui.icon(Icons.SEARCH, Tokens.ICON_MD, ui.colors.onSurfaceVariant).drawable
        icon.setBounds(0, 0, size, size)
        setCompoundDrawablesRelative(icon, null, null, null)
        compoundDrawablePadding = ui.px(Tokens.SPACE_SM.toFloat())
        backgroundTintList = null
        background = RippleDrawable(
            ColorStateList.valueOf(ui.colors.onSurface and 0x00ffffff or 0x30000000),
            ui.shape(ui.colors.surfaceContainerHigh, Tokens.SEARCH_BAR / 2f), null,
        )
        setOnClickListener { openSearch() }
    }
}
