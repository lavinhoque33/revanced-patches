/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-25.
 */

package app.morphe.patches.music.layout.theme

import app.reseam.patch.PatchRuntime
import app.reseam.patch.XmlElement
import app.reseam.patch.resourceRef

private const val LIGHT_QUALIFIER = "mcc816"
private const val SURFACE = "#FFF8F9FA"
private const val RAISED = "#FFFFFFFF"
private const val CONTROL_SURFACE = "#FFF1F3F4"
private const val CONTROL_DISC = "#FFE3E5E8"
private const val FOREGROUND = "#FF0F0F0F"
private const val SECONDARY = "#FF41464C"
private const val MUTED = "#FF5F6368"
private const val ACCENT = "#FF065FD4"
private const val RIPPLE = "#1F000000"
private const val DIVIDER = "#290F0F0F"
private const val NATIVE_LIGHT_THEME = "@style/Themed.YouTube.Light.AppCompat.Light"
private const val APP_BAR_ELEVATION = "design_appbar_elevation"
private const val STOCK_BACK = "@drawable/yt_outline_arrow_left_white_24"
private const val THEMED_BACK = "@drawable/yt_outline_arrow_left_vd_theme_24"

// Some native consumers (including WatchFragment) ask for a color resource ID, not an ARGB
// value. Keep style color items as references so both resource-ID and color lookups work.
private val lightStyleColors = mapOf(
    SURFACE to "morphe_music_light_surface",
    RAISED to "morphe_music_light_raised",
    CONTROL_SURFACE to "morphe_music_light_control_surface",
    FOREGROUND to "morphe_music_light_foreground",
    SECONDARY to "morphe_music_light_secondary",
    MUTED to "morphe_music_light_muted",
    ACCENT to "morphe_music_light_accent",
    RIPPLE to "morphe_music_light_ripple",
)

// Keep literal Music whites/blacks and translucent overlay text intact: they're also used over media.
private val lightColorRoles = mapOf(
    "theme_main_window_background" to SURFACE,
    // Native header setters and the live Search song rows read these colors directly.
    "black_header_color" to SURFACE,
    "ytm_theme_main_color_dark" to SURFACE,
    "general_background_black4" to SURFACE,
    "ytm_text_color_primary" to FOREGROUND,
    "ytm_text_color_secondary" to SECONDARY,
    "ytm_text_color_tertiary" to MUTED,
    "ytm_text_color_active" to ACCENT,
)

private val lightControls = listOf(
    "android:colorForeground" to FOREGROUND,
    "android:colorAccent" to ACCENT,
    "android:colorControlNormal" to FOREGROUND,
    "android:colorControlActivated" to ACCENT,
    "android:colorControlHighlight" to RIPPLE,
    "colorAccent" to ACCENT,
    "colorControlNormal" to FOREGROUND,
    "colorControlActivated" to ACCENT,
    "colorControlHighlight" to RIPPLE,
    "colorSwitchThumbNormal" to MUTED,
)

private val lightWindow = listOf(
    "android:colorBackground" to SURFACE,
    "android:statusBarColor" to SURFACE,
    "android:navigationBarColor" to SURFACE,
    "android:windowLightStatusBar" to "true",
    "android:windowLightNavigationBar" to "true",
    "colorPrimary" to SURFACE,
    "colorPrimaryDark" to SURFACE,
    "colorPrimaryAlternate" to FOREGROUND,
    "colorBackgroundFloating" to RAISED,
    "colorOnSurface" to FOREGROUND,
)

private val lightYouTubeRoles = listOf(
    "ytBaseBackground" to SURFACE,
    "ytBrandBackgroundPrimary" to SURFACE,
    "ytBrandBackgroundSecondary" to RAISED,
    "ytBrandBackgroundSolid" to SURFACE,
    "ytGeneralBackgroundA" to RAISED,
    "ytGeneralBackgroundB" to SURFACE,
    "ytGeneralBackgroundC" to SURFACE,
    "ytRaisedBackground" to RAISED,
    "ytMenuBackground" to RAISED,
    "ytPivotBarBackground" to SURFACE,
    "ytStatusBarBackground" to SURFACE,
    "ytChipBackground" to CONTROL_SURFACE,
    "ytBadgeChipBackground" to CONTROL_SURFACE,
    "yt10PercentLayer" to RIPPLE,
    "ytVerifiedBadgeBackground" to CONTROL_SURFACE,
    "ytTextPrimary" to FOREGROUND,
    "ytTextSecondary" to SECONDARY,
    "ytHeaderIcon" to FOREGROUND,
    "ytIconActiveOther" to FOREGROUND,
    "ytIconInactive" to SECONDARY,
    "ytBrandIconInactive" to SECONDARY,
    // The stock light ancestor otherwise substitutes a lighter value for this static media role.
    "ytStaticDarkBackground1" to "@color/yt_static_dark_background_1_dark",
)

private val lightText = listOf(
    "android:textColorPrimary" to "@color/ytm_text_color_primary",
    "android:textColorSecondary" to "@color/ytm_text_color_secondary",
    "android:textColorTertiary" to "@color/ytm_text_color_tertiary",
    "android:textColorLink" to "@color/ytm_text_color_active",
)

private val lightSnackbar = listOf(
    "musicSnackbarBackgroundColor" to RAISED,
    "musicSnackbarTextColor" to FOREGROUND,
    "musicSnackbarActionColor" to ACCENT,
)

internal fun PatchRuntime.supportsMusicLightThemeResources(): Boolean = try {
    // Query a known stock color without changing it. Presence isn't required; parsing the qualifier is.
    resources.exists("color", "yt_black3", LIGHT_QUALIFIER)
    true
} catch (failure: Exception) {
    if (failure.message?.contains("unsupported or out-of-order qualifier '$LIGHT_QUALIFIER'") != true) {
        throw failure
    }
    false
}

internal fun PatchRuntime.addMusicLightThemeResources() {
    addLightColors()
    addLightStyles()
    addLightChrome()
    addLightBrowseChrome()
    addLightSearch()
    addLightSheets()
    addLightDrawables()
    addLightAppBarElevation()
}

private fun PatchRuntime.addLightColors() {
    lightStyleColors.forEach { (color, name) -> resources.addColor(name, color) }
    lightColorRoles.forEach { (name, color) ->
        if (resources.exists("color", name)) resources.addColor(name, color, LIGHT_QUALIFIER)
    }
}

// On Light the Material app bar's shadow would otherwise show bands above and below the Library.
private fun PatchRuntime.addLightAppBarElevation() {
    if (resources.exists("dimen", APP_BAR_ELEVATION)) {
        resources.add("dimen", APP_BAR_ELEVATION, "0.0dp", LIGHT_QUALIFIER)
    }
}

private fun PatchRuntime.addLightStyles() {
    fun style(name: String, items: List<Pair<String, String>>, parent: String? = null) {
        if (!resources.exists("style", name)) return
        val availableParent = parent?.takeIf { resources.exists("style", it.removePrefix("@style/")) }
        resources.styleIn(name, LIGHT_QUALIFIER, availableParent) {
            items.forEach { (attr, value) ->
                if (attr.startsWith("android:") || resources.exists("attr", attr)) {
                    this[attr] = lightStyleColors[value]?.let { "@color/$it" } ?: value
                }
            }
        }
    }

    // This ancestor already supplies Light AppCompat, including the stock light YouTube color
    // and typography chain on newer versions. Restore the NoActionBar flags from the old parent.
    val noActionBar = listOf("windowActionBar" to "false", "windowNoTitle" to "true")
    style(
        "Base.Theme.YouTubeMusic",
        noActionBar + lightWindow + lightControls + lightText + lightYouTubeRoles + listOf(
            "ytErrorBackground" to "?ytInvertedBackground",
            "ytSnackbarBackground" to "?ytInvertedBackground",
        ),
        NATIVE_LIGHT_THEME,
    )
    style("Theme.YouTubeMusic", listOf("colorControlNormal" to FOREGROUND))
    style(
        "Theme.YouTubeMusic.NoActionBar",
        lightSnackbar + listOf(
            "android:homeAsUpIndicator" to THEMED_BACK,
            "homeAsUpIndicator" to THEMED_BACK,
            "colorPrimary" to SURFACE,
            "tabHeaderColor" to SURFACE,
            "loadingFrameTextColor" to FOREGROUND,
        ),
    )

    // Stock Settings already inherits AppCompat Light; keep its preference/list style wiring.
    // Its Light YouTube ancestor also supplies the attrs used by legacy RVX widgets.
    style(
        "Theme.YouTubeMusic.Settings.Compat.Base",
        noActionBar + lightWindow + lightControls + lightText + lightYouTubeRoles + lightSnackbar + listOf(
            "android:windowBackground" to SURFACE,
            "homeAsUpIndicator" to THEMED_BACK,
        ),
        NATIVE_LIGHT_THEME,
    )
    style("PreferenceThemeOverlay.Settings", listOf("android:textColor" to "?android:textColorPrimary"))
    style("Widget.YouTubeMusic.Toolbar", listOf("android:textColor" to FOREGROUND))
    style("Theme.YouTubeMusic.Toolbar.TitleText", listOf("android:textColor" to FOREGROUND))
    style("TextAppearance.YouTubeMusic.SearchInput", listOf("android:textColorHint" to MUTED))

    val raisedWindow = listOf("android:windowBackground" to RAISED)
    style("Theme.YouTubeMusic.Dialog.Solid", raisedWindow)
    style("Theme.YouTubeMusic.FullscreenDialog.Solid", raisedWindow)
    style(
        "Theme.YouTubeMusic.MediaRouter",
        lightControls + listOf("colorBackgroundFloating" to RAISED),
        "@style/Theme.MediaRouter.Light",
    )
    style(
        "AccountSwitcherYtMusic",
        lightWindow + lightControls + listOf("android:windowBackground" to SURFACE),
        "@style/Theme.AppCompat.Light",
    )
    style("PositiveButtonStyle", listOf("android:textColor" to ACCENT))
    style("NegativeButtonStyle", listOf("android:textColor" to ACCENT))
    // Dialog sheets without their own fill (the Charts country menu) take this style's background.
    style("RemixBottomSheetDialogStyle", listOf("android:background" to RAISED))
}

private fun PatchRuntime.addLightChrome() {
    listOf("preference_activity", "two_pane_preference_activity", "browser_activity").forEach { name ->
        lightXml("layout", name) { view ->
            replaceAttribute(view, "android:background", "@color/ytm_color_white_at_20pct", DIVIDER)
            if (idOf(view) == "@id/toolbar") {
                replaceAttribute(view, "android:background", "@color/ytm_theme_main_color_dark", SURFACE)
                // The Settings layout references a white PNG directly, bypassing the theme's up indicator.
                replaceAttribute(view, "app:navigationIcon", STOCK_BACK, THEMED_BACK)
            }
        }
    }

    lightXml("layout", "avatar_menu") { view ->
        replaceAttribute(view, "android:background", "@color/black_header_color", SURFACE)
        replaceAttribute(view, "android:background", "@color/ytm_color_black", SURFACE)
        replaceAttribute(view, "android:background", "@color/ytm_color_white_at_10pct", DIVIDER)
        if (idOf(view) == "@id/upgrade_unlimited_button") {
            replaceAttribute(view, "android:textColor", "?android:textColorPrimary", RAISED)
            replaceAttribute(view, "android:textColor", "?android:attr/textColorPrimary", RAISED)
        }
    }

    lightXml("layout", "main_activity_launch_animation") { view ->
        // The separate launch animation keeps its stock background and artwork.
        replaceAttribute(view, "android:background", "?attr/musicBackgroundColor", "@color/ytm_color_black")
        replaceAttribute(view, "android:background", "?musicBackgroundColor", "@color/ytm_color_black")
    }
}

private fun PatchRuntime.addLightBrowseChrome() {
    lightXml("layout", "top_bar_menu_item") { view ->
        if (idOf(view) == "@id/top_bar_menu_item_image_view") {
            // The notification presenter tints its drawable before assigning it to this ImageView.
            view["android:tint"] = FOREGROUND
        }
    }
    lightXml("layout", "library_browse_fragment") { view ->
        if (idOf(view) == "@id/header_container") {
            view["android:tag"] = "morphe_light_library_chip_header"
        }
    }
    // The cover header of albums and playlists fades into the page; its host is found through this tag.
    lightXml("layout", "music_element_header") { view ->
        if (idOf(view) == "@id/music_element_header_container") {
            view["android:tag"] = "morphe_light_cover_header"
        }
    }
    // The playlist and album chip strip mounts in the same header container as the Library's.
    for (layout in listOf("detail_page_tabbed_fragment", "detail_page_fragment")) {
        lightXml("layout", layout) { view ->
            when (idOf(view)) {
                // The native title placeholder is separate from the Elements cover title.
                "@id/title_place_holder" ->
                    if (layout == "detail_page_tabbed_fragment") view["android:textColor"] = FOREGROUND
                "@id/header_container" -> view["android:tag"] = "morphe_light_detail_chip_header"
                // The track list sits under the header; its Elements rows paint opaque black in stock.
                "@id/content_container" -> view["android:tag"] = "morphe_light_detail_body"
            }
        }
    }
    lightXml("layout", "music_shelf_header") { view ->
        // The native presenter attaches the leading icon as a compound drawable on the title.
        if (idOf(view) == "@id/title") view["android:drawableTint"] = FOREGROUND
    }
    // The "New" and "This week" bands of the Activity page are native views. Stock paints them pure black under
    // light grey text, and the Light palette cannot reach those two color roles without recoloring other screens.
    lightXml("layout", "item_section_header_item") { view ->
        replaceAttribute(view, "android:background", "@color/yt_black_pure", CONTROL_SURFACE)
        replaceAttribute(view, "android:textColor", "@color/yt_grey1", SECONDARY)
    }
    lightXml("layout", "loading_status_error_view") { view ->
        when (idOf(view)) {
            "@id/loading_error_icon" -> {
                if (view["app:tint"] != null) view["app:tint"] = SECONDARY
                view["android:tint"] = SECONDARY
            }
            "@id/error_title" -> view["android:textColor"] = FOREGROUND
            "@id/error_message_text" -> view["android:textColor"] = SECONDARY
        }
    }
    lightXml("layout", "music_two_row_item") { view ->
        if (idOf(view) == "@id/title") {
            replaceAttribute(view, "android:textColor", "@color/ytm_color_white", FOREGROUND)
        }
    }
    listOf("message_item", "message_item_horizontal").forEach { name ->
        lightXml("layout", name) { view ->
            val secondary = "@color/ytm_text_color_secondary"
            when (idOf(view)) {
                "@id/message_icon" -> {
                    if (view["app:tint"] != null) view["app:tint"] = secondary
                    view["android:tint"] = secondary
                }
                "@id/message_text", "@id/simple_header_message_text" ->
                    view["android:textColor"] = secondary
                "@id/message_subtext" ->
                    view["android:textColor"] = "@color/ytm_text_color_tertiary"
            }
        }
    }
}

private fun PatchRuntime.addLightSearch() {
    listOf("search_input_fragment", "search_result_fragment", "playlist_filter_search_input_fragment").forEach { name ->
        lightXml("layout", name) { view ->
            replaceAttribute(view, "android:background", "@color/ytm_color_black", SURFACE)
            if (idOf(view) == "@id/search_clear") tintSearchGlyph(view)
        }
    }

    listOf("search_toolbar_view", "search_toolbar_view_v2").forEach { name ->
        lightXml("layout", name) { view ->
            when (idOf(view)) {
                "@id/toolbar_back_navigation", "@id/toolbar_search_logo", "@id/search_clear",
                "@id/voice_search", "@id/sound_search" -> tintSearchGlyph(view)
            }
        }
    }
    lightXml("layout", "search_button") { view ->
        if (idOf(view) == "@id/action_search_button") tintSearchGlyph(view)
    }
    lightXml("layout", "search_suggestion_entry") { view ->
        if (idOf(view) in listOf("@id/search_type_icon", "@id/edit_suggestion")) tintSearchGlyph(view)
    }
    lightXml("layout", "search_suggestions_section_header") { view ->
        replaceAttribute(view, "android:textColor", "@color/ytm_color_grey_06", SECONDARY)
    }
    lightXml("layout", "music_two_column_item") { view ->
        when (idOf(view)) {
            "@id/contextual_menu_anchor", "@id/drag_handle_indicator" -> tintSearchGlyph(view)
            "@id/title" -> replaceAttribute(view, "android:textColor", "@color/ytm_color_white", FOREGROUND)
            "@id/subtitle" -> view["android:textColor"] = SECONDARY
        }
    }
    lightXml("layout", "chip_cloud_chip") { view ->
        if (idOf(view) == "@id/chip_cloud_chip_text") {
            replaceAttribute(view, "android:textColor", "@color/ytm_color_white", FOREGROUND)
        }
    }
}

private fun PatchRuntime.addLightSheets() {
    lightFill("context_menu_background", "@color/ytm_theme_main_color_primary", RAISED)
    // The title's close button is tinted white in code, then given this ImageView, which applies its own tint last.
    lightXml("layout", "generic_button_image_item") { view ->
        if (idOf(view) == "@id/generic_button_image_item") view["android:tint"] = FOREGROUND
    }
    lightXml("layout", "music_menu_item_divider") { view ->
        replaceAttribute(view, "android:background", "@color/music_shelf_divider_white_15", DIVIDER)
    }
    lightXml("layout", "music_menu_item") { view ->
        // Tint the row glyph, not its media thumbnail.
        if (idOf(view) == "@id/icon") view["android:tint"] = FOREGROUND
    }

    listOf("comment_dialog", "comment_dialog_with_dismiss_button").forEach { name ->
        lightXml("layout", name) { view ->
            when (idOf(view)) {
                "@id/comment_dialog_wrapper" -> view["android:background"] = RAISED
                "@id/comment_dialog_root" -> {
                    if (name == "comment_dialog") view["android:background"] = RAISED
                }
                "@id/comment" -> {
                    view["android:textColor"] = FOREGROUND
                    view["android:textColorHint"] = MUTED
                }
            }
        }
    }
}

private fun PatchRuntime.addLightDrawables() {
    lightFill("splash_screen", "@color/ytm_theme_main_color_dark", SURFACE)
    lightFill("search_query_background", "@color/ytm_color_white_at_10pct", CONTROL_SURFACE)
    lightFill("action_button_background", "@color/ytm_color_white_at_10pct", CONTROL_SURFACE)
    lightFill("chip_cloud_chip_translucent_background", "@color/yt_white1_opacity10", CONTROL_SURFACE)
    lightFill("clear_search_chip_background_rectangular", "@color/ytm_color_white", CONTROL_SURFACE)
    // The sort/filter pill (Charts country, Library sort) is only inflated by that one native presenter.
    lightXml("drawable", "rounded_large_corner_grey_button_shape") { element ->
        when (element.tag) {
            "solid" -> replaceAttribute(element, "android:color", "@color/ytm_color_white_at_10pct", CONTROL_SURFACE)
            "stroke" -> replaceAttribute(element, "android:color", "@color/ytm_color_white_at_10pct", DIVIDER)
        }
    }
    // Some server variants of that pill add a trailing disc behind the chevron; keep it a light disc under the
    // dark chevron that the presenter hook sets.
    lightFill("music_sort_filter_button_icon_background", "#1f1f1f", CONTROL_DISC)
    listOf("dialog_background", "popup_window_background").forEach { name ->
        lightXml("drawable", name) { element ->
            when (element.tag) {
                "solid" -> replaceAttribute(element, "android:color", "@color/ytm_theme_main_color_primary", RAISED)
                "stroke" -> replaceAttribute(element, "android:color", "@color/ytm_color_divider", DIVIDER)
            }
        }
    }
}

private fun PatchRuntime.lightFill(name: String, stock: String, light: String) =
    lightXml("drawable", name) { element ->
        if (element.tag == "solid" || element.tag == "stroke") {
            replaceAttribute(element, "android:color", stock, light)
        }
    }

private fun PatchRuntime.lightXml(type: String, name: String, edit: (XmlElement) -> Unit) {
    for (source in resources.files(type, name)) {
        if (!source.path.endsWith(".xml")) continue
        val qualifier = listOf(LIGHT_QUALIFIER, source.qualifiers).filter(String::isNotEmpty).joinToString("-")
        val target = "res/$type-$qualifier/$name.xml"
        val content = files.read(source.path) ?: continue
        files.write(target, content)
        resources.addFile(type, name, target, qualifier)
        files.editXml(target) {
            declareNamespace("app", "http://schemas.android.com/apk/res-auto")
            fun editTree(element: XmlElement) {
                edit(element)
                element.children.forEach(::editTree)
            }
            editTree(root)
        }
    }
}

private fun PatchRuntime.namedReference(value: String?): String? =
    value?.let { resourceRef(it)?.let(resources::reference) ?: it }

private fun PatchRuntime.idOf(element: XmlElement) = namedReference(element["android:id"])

private fun PatchRuntime.replaceAttribute(element: XmlElement, attribute: String, old: String, value: String) {
    if (namedReference(element[attribute]) == old) element[attribute] = value
}

private fun tintSearchGlyph(element: XmlElement) {
    if (element["app:tint"] != null) element["app:tint"] = FOREGROUND
    element["android:tint"] = FOREGROUND
}
