/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.music.layout.visual

import app.morphe.patches.shared.copyResourceFile
import app.reseam.patch.PatchRuntime
import app.reseam.patch.XmlDocument
import app.reseam.patch.XmlElement

/** The row of the native settings list and of the RVX entry, which starts the icon box at the row padding. */
internal const val HEADER_ICON_LAYOUT = "revanced_preference_header_icon"
private const val HEADER_ICON_FRAME_LAYOUT = "revanced_preference_header_icon_frame"

private const val PREFERENCE_ROW_LAYOUT = "preference_material"
private const val PREFERENCE_ICON_FRAME_LAYOUT = "image_frame"
private const val PREFERENCE_IMAGE_TAG = "androidx.preference.internal.PreferenceImageView"

/** The icon box of the regular and bold styles, and the glyph size of the stock-size style. */
internal const val DEFAULT_PREFERENCE_ICON_SIZE_DP = 48
internal const val STOCK_PREFERENCE_ICON_SIZE_DP = 24

/** Music's own row start padding (`item_extra_extra_large_spacing`), which the RVX settings theme repeats. */
private const val ROW_PADDING_START_DP = 24

/** The framework row of the RVX screens started its icon frame 4 dp before the row padding. */
private const val FRAMEWORK_ICON_FRAME_PULL_DP = 4

/** YouTube's own settings row: a 24 dp icon, then 18 dp to the label. */
private const val STOCK_ICON_LABEL_GAP_DP = 18

/** A 48 dp icon box already holds about 18 dp of air beside its glyph, so the label needs only a thin gutter. */
private const val ICON_BOX_LABEL_GAP_DP = 3

/** The air right of the glyph: in the 48 dp box of the regular and bold styles, and in the stock-size icon. */
internal const val BOX_GLYPH_RIGHT_INSET_DP = 17.9
internal const val STOCK_GLYPH_RIGHT_INSET_DP = 3.0

/** The 24 dp icon view of the RVX screens, which draws the 48 dp box at half its size. */
private const val RVX_ICON_VIEW_DP = 24

internal data class IconRowGeometry(val paddingStartDp: Int, val titleInsetDp: Int, val iconSizeDp: Int)

/**
 * Music's native row keeps the label 80 dp from the row start whatever the icon size, which leaves a 26 dp
 * (regular, bold) to 35 dp (stock size) gap after the glyph, against 19 dp in YouTube's settings.
 * The icon box stays where it is, and the label follows it after [STOCK_ICON_LABEL_GAP_DP] or
 * [ICON_BOX_LABEL_GAP_DP].
 */
internal fun iconRowGeometry(stockIconSize: Boolean, rvxRow: Boolean): IconRowGeometry {
    val iconSizeDp = if (stockIconSize) STOCK_PREFERENCE_ICON_SIZE_DP else DEFAULT_PREFERENCE_ICON_SIZE_DP
    val labelGapDp = if (stockIconSize) STOCK_ICON_LABEL_GAP_DP else ICON_BOX_LABEL_GAP_DP

    val keepsFrameworkIconPosition = rvxRow && !stockIconSize
    val paddingStartDp =
        if (keepsFrameworkIconPosition) ROW_PADDING_START_DP - FRAMEWORK_ICON_FRAME_PULL_DP else ROW_PADDING_START_DP

    return IconRowGeometry(paddingStartDp, paddingStartDp + iconSizeDp + labelGapDp, iconSizeDp)
}

/**
 * The RVX screens draw each icon in a fixed 24 dp view of their own list rows. The end margin of that view
 * that leaves the same glyph-to-label gap as the RVX rows of [iconRowGeometry].
 */
internal fun rvxListIconMarginEndDp(stockIconSize: Boolean): Int {
    val geometry = iconRowGeometry(stockIconSize, rvxRow = true)
    val glyphInset = if (stockIconSize) STOCK_GLYPH_RIGHT_INSET_DP else BOX_GLYPH_RIGHT_INSET_DP
    val gapDp = geometry.titleInsetDp - (geometry.paddingStartDp + geometry.iconSizeDp - glyphInset)
    val drawnInset = glyphInset * RVX_ICON_VIEW_DP / geometry.iconSizeDp
    return Math.round(gapDp - drawnInset).toInt()
}

/**
 * Copies the app's AndroidX material row to [HEADER_ICON_LAYOUT] with the icon box and label of
 * [iconRowGeometry]. Returns false, after a warning, when the app has no such row, so the rows keep their spacing.
 */
internal fun PatchRuntime.installHeaderIconRow(stockIconSize: Boolean): Boolean {
    val hasRow = resources.exists("layout", PREFERENCE_ROW_LAYOUT)
    if (!hasRow || !resources.exists("layout", PREFERENCE_ICON_FRAME_LAYOUT)) {
        log.warn("Icon spacing: material preference layout not found; keeping the current spacing.")
        return false
    }
    val hasIconFrame = resources.xml("layout", PREFERENCE_ROW_LAYOUT).use { it.findByTag("include").size == 1 } &&
        resources.xml("layout", PREFERENCE_ICON_FRAME_LAYOUT).use { it.findByTag(PREFERENCE_IMAGE_TAG).size == 1 }
    if (!hasIconFrame) {
        log.warn("Icon spacing: material icon frame not found; keeping the current spacing.")
        return false
    }

    val geometry = iconRowGeometry(stockIconSize, rvxRow = false)
    // The frame stays a layout of its own, included by the row. Moving it into the row would need the res-auto
    // namespace there, and Reseam 1.6 writes a namespace declared on a compiled layout before its string pool,
    // which Android rejects as a corrupt XML file.
    copyResourceFile("layout", PREFERENCE_ICON_FRAME_LAYOUT, HEADER_ICON_FRAME_LAYOUT)
    resources.editXml("layout", HEADER_ICON_FRAME_LAYOUT) {
        buildPreferenceIconFrame(geometry, keepAppIconView = !stockIconSize)
    }
    copyResourceFile("layout", PREFERENCE_ROW_LAYOUT, HEADER_ICON_LAYOUT)
    resources.editXml("layout", HEADER_ICON_LAYOUT) { buildPreferenceIconRow(geometry) }
    return true
}

/**
 * The row padding places the icon box, and the icon frame, which the row's include now names, is exactly wide
 * enough to start the label at the title inset. Start and end padding stay relative, so right-to-left mirrors.
 */
private fun XmlDocument.buildPreferenceIconRow(geometry: IconRowGeometry) {
    root["android:paddingLeft"] = "${geometry.paddingStartDp}dp"
    root["android:paddingStart"] = "${geometry.paddingStartDp}dp"
    root["android:minHeight"] = "54dp"

    findByTag("include").single()["layout"] = "@layout/$HEADER_ICON_FRAME_LAYOUT"
}

/** The icon frame of the row: its width ends where the label starts, and stock-size icons get a fixed view. */
private fun XmlDocument.buildPreferenceIconFrame(geometry: IconRowGeometry, keepAppIconView: Boolean) {
    val frameWidthDp = geometry.titleInsetDp - geometry.paddingStartDp
    root["android:id"] = "@android:id/icon_frame"
    root["android:layout_width"] = "${frameWidthDp}dp"
    root["android:minWidth"] = "${frameWidthDp}dp"
    root["android:paddingRight"] = "0dp"
    root["android:paddingEnd"] = "0dp"
    if (keepAppIconView) return

    val oldImage = findByTag(PREFERENCE_IMAGE_TAG).single()
    val image = createElement("ImageView")
    image["android:id"] = "@android:id/icon"
    image["android:layout_width"] = "${geometry.iconSizeDp}dp"
    image["android:layout_height"] = "${geometry.iconSizeDp}dp"
    oldImage.parent!!.insertBefore(image, oldImage)
    oldImage.remove()
}

/** Apply only to icon-bearing rows; preserve categories and purpose-built preference layouts. */
internal fun setHeaderIconLayout(preference: XmlElement) {
    if (preference.tag.endsWith("PreferenceCategory") || preference["android:icon"] == null ||
        preference["android:layout"] != null
    ) return

    preference["android:layout"] = "@layout/$HEADER_ICON_LAYOUT"
}
