/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-20.
 * Modified by lavinhoque33, 2026-12-04.
 *
 * ------------------------------------------------------------------------
 * GPLv3 Section 7 – Additional Terms & Attribution Requirements
 * ------------------------------------------------------------------------
 *
 * This file contains substantial original work by the author(s) listed above.
 *
 * In accordance with Section 7 of the GNU General Public License v3.0,
 * the following additional terms apply to this file:
 *
 * 1. Source Credit Preservation (Section 7(b)): This specific copyright notice
 *    and the list of original authors above must be preserved in any copy
 *    or derivative work. You may add your own copyright notice below it,
 *    but you may not remove the original one.
 *
 * 2. Origin & Modification Marking (Section 7(c)): Modified versions must be
 *    clearly marked as such (e.g., by adding a "Modified by" line or a new
 *    copyright notice) and must not be misrepresented as the original work.
 *
 * 3. Version Control Attribution (Section 7(b)): Any ports or substantial
 *    modifications must retain historical authorship credit in version control
 *    systems (e.g., Git), listing original author(s) appropriately and
 *    modifiers as committers or co-authors.
 *
 * 4. User Interface Attribution (Section 7(b)): Any works containing or
 *    derived from this material must maintain a visible credit or
 *    acknowledgment to the original author(s) within the application's
 *    user interface (e.g., in an "About" or "Credits" section).
 */
package app.morphe.extension.youtube.patches.overlaybutton

import android.content.Context
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.ImageButton
import app.morphe.extension.shared.utils.ResourceType
import app.morphe.extension.shared.utils.ResourceUtils
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings

/** Keeps native button accessibility, click handling, and the overlay's existing slot and animations. */
class VideoQualityLabelButton @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    ImageButton(context, attrs) {
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = resolveTypeface(context)
        val density = resources.displayMetrics.density
        setShadowLayer(2 * density, 0f, density, Color.BLACK)
    }
    private var label = "—"
    private var lastResolution = Int.MIN_VALUE
    private var lastExact = false

    init {
        contentDescription = YouTubeSettingsStrings.revancedOverlayButtonVideoQualityLabel
    }

    internal fun updateQuality(resolution: Int, exact: Boolean) {
        if (resolution == lastResolution && exact == lastExact) return
        lastResolution = resolution
        lastExact = exact

        label = when {
            resolution <= 0 -> "—"
            exact -> resolution.toString()
            else -> when (resolution) {
                in 144..240 -> "LQ"
                in 360..480 -> "SD"
                720 -> "HD"
                1080 -> "FHD"
                1440 -> "2K"
                2160 -> "4K"
                else -> resolution.toString()
            }
        }
        contentDescription = if (resolution > 0) {
            YouTubeSettingsStrings.revancedOverlayButtonVideoQualityCurrent(resolution)
        } else {
            YouTubeSettingsStrings.revancedOverlayButtonVideoQualityLabel
        }
        updateTextSize()
        invalidate()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        updateTextSize()
    }

    private fun updateTextSize() {
        val metrics = resources.displayMetrics
        labelPaint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f, metrics)
        val availableWidth = width - paddingLeft - paddingRight - 8 * metrics.density
        val textWidth = labelPaint.measureText(label)
        if (availableWidth > 0 && textWidth > availableWidth) {
            labelPaint.textSize *= availableWidth / textWidth
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val centerX = (width + paddingLeft - paddingRight) / 2f
        val centerY = (height + paddingTop - paddingBottom) / 2f
        val baseline = centerY - (labelPaint.ascent() + labelPaint.descent()) / 2f
        canvas.drawText(label, centerX, baseline, labelPaint)
    }
}

private fun resolveTypeface(context: Context): Typeface {
    // Honor a Calibri Bold font supplied by the app, or a system-registered Calibri family.
    // Carlito is metrically compatible; use Android's condensed bold sans-serif if neither is present.
    // No proprietary font is bundled by the patch.
    val providedFont = ResourceUtils.getIdentifier("calibri_bold", ResourceType.FONT, context)
    if (providedFont != 0) {
        try {
            return Typeface.create(context.resources.getFont(providedFont), Typeface.BOLD)
        } catch (_: Resources.NotFoundException) {
            // A device may not have the optional resource for its configuration.
        }
    }

    val defaultBold = Typeface.create(null as String?, Typeface.BOLD)
    val calibri = Typeface.create("calibri", Typeface.BOLD)
    if (calibri != defaultBold) return calibri

    val carlito = Typeface.create("carlito", Typeface.BOLD)
    return if (carlito != defaultBold) carlito else Typeface.create("sans-serif-condensed", Typeface.BOLD)
}
