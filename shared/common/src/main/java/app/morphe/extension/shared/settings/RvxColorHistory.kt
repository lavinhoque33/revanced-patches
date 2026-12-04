// Modified by lavinhoque33, 2026-12-04

package app.morphe.extension.shared.settings

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import app.reseam.runtime.Export
import app.reseam.runtime.ReseamBundle
import app.reseam.runtime.ui.TextField
import app.reseam.runtime.ui.Tokens
import app.reseam.runtime.ui.Ui
import java.util.Locale

@Suppress("unused")
object RvxColorHistory {
    private const val LIMIT = 8
    private const val RGB_MASK = 0xFFFFFF

    @JvmStatic
    @Export
    fun install(editor: View, ui: Ui, bundle: ReseamBundle, opacity: Boolean) {
        if (!RvxSettingsUi.owns(bundle.name)) return
        val body = editor as? LinearLayout ?: return
        val colors = recentColors()
        if (colors.isEmpty()) return
        val field = body.getChildAt(body.childCount - 1) as TextField
        val history = LinearLayout(ui.context).apply { orientation = LinearLayout.VERTICAL }
        val header = LinearLayout(ui.context).apply { gravity = Gravity.CENTER_VERTICAL }
        val label = ui.text(SharedSettingsStrings.settingsColorHistory, ui.type.labelMedium, ui.colors.onSurfaceVariant)
        header.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(ui.button(SharedSettingsStrings.settingsColorHistoryClear) {
            BaseAppSettings.settingsColorHistory.value = ""
            body.removeView(history)
        })
        history.addView(header)
        val swatches = LinearLayout(ui.context)
        for (saved in colors) {
            val color = if (opacity) saved else saved or (0xFF shl 24)
            val code = colorCode(color, opacity)
            swatches.addView(FrameLayout(ui.context).apply {
                val target = ui.px(Tokens.TOUCH_TARGET.toFloat())
                layoutParams = LinearLayout.LayoutParams(target, target)
                isFocusable = true
                contentDescription = String.format(SharedSettingsStrings.settingsColorHistorySelect, code)
                addView(ui.colorSwatch(36).apply { this.color = color }, FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER,
                ))
                setOnClickListener { field.text(code) }
            })
        }
        history.addView(HorizontalScrollView(ui.context).apply { addView(swatches) })
        body.addView(history)
    }

    @JvmStatic
    @Export
    fun afterSave(action: Runnable, bundle: ReseamBundle, key: String, default: Int): Runnable {
        if (!RvxSettingsUi.owns(bundle.name)) return action
        return Runnable {
            val previous = bundle.settings.getColor(key, default)
            action.run()
            val current = bundle.settings.getColor(key, default)
            if (previous != current) {
                val colors = recentColors()
                colors.promote(previous)
                colors.promote(current)
                BaseAppSettings.settingsColorHistory.value = colors.joinToString(",") {
                    colorCode(it, Color.alpha(it) != 255)
                }
            }
        }
    }

    private fun recentColors(): MutableList<Int> {
        val colors = ArrayList<Int>(LIMIT)
        for (code in BaseAppSettings.settingsColorHistory.value.splitToSequence(',')) {
            if (code.firstOrNull() != '#' || code.length != 7 && code.length != 9) continue
            val number = code.substring(1).toLongOrNull(16) ?: continue
            val color = if (code.length == 7) number.toInt() or (0xFF shl 24) else number.toInt()
            if (colors.none { sameRgb(it, color) }) colors.add(color)
            if (colors.size == LIMIT) break
        }
        return colors
    }

    private fun MutableList<Int>.promote(color: Int) {
        removeAll { sameRgb(it, color) }
        add(0, color)
        if (size > LIMIT) removeAt(lastIndex)
    }

    private fun colorCode(color: Int, opacity: Boolean) =
        if (opacity) String.format(Locale.ROOT, "#%08X", color) else String.format(Locale.ROOT, "#%06X", color and RGB_MASK)

    private fun sameRgb(a: Int, b: Int) = (a and RGB_MASK) == (b and RGB_MASK)
}
