// Modified by lavin33, 2026-12-04

package app.morphe.extension.shared.settings

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import app.morphe.extension.shared.settings.preference.PatchInformation
import app.reseam.runtime.Export
import app.reseam.runtime.ReseamBundle
import app.reseam.runtime.ui.Icons
import app.reseam.runtime.ui.ItemGroup
import app.reseam.runtime.ui.ListItem
import app.reseam.runtime.ui.SliderView
import app.reseam.runtime.ui.Ui
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Suppress("unused")
object RvxSettingsUi {
    internal fun owns(bundle: String) = bundle == YouTubeSharedSettings.settingsNewIndicatorDays.bundle

    @JvmStatic
    @Export
    fun exportFileName(context: Context, bundle: ReseamBundle, defaultName: String): String {
        if (!owns(bundle.name)) return defaultName
        val app = context.applicationInfo.loadLabel(context.packageManager)
        val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(Date())
        return "$app Settings $timestamp.json"
    }

    @JvmStatic
    @Export
    fun centerAbout(card: View, ui: Ui, bundle: ReseamBundle, winterLogo: Int) {
        if (!owns(bundle.name) || card !is LinearLayout) return
        val identity = card.getChildAt(0) as LinearLayout
        val brand = identity.getChildAt(0) as LinearLayout
        brand.orientation = LinearLayout.VERTICAL
        brand.gravity = Gravity.CENTER_HORIZONTAL
        (brand.getChildAt(0) as? ImageView)?.apply {
            RvxWinterStyle.bindLogo(this, bundle, winterLogo)
            scaleType = ImageView.ScaleType.FIT_CENTER
            (layoutParams as? LinearLayout.LayoutParams)?.apply {
                width = (width * 1.5f + 0.5f).toInt()
                height = (height * 1.5f + 0.5f).toInt()
                marginEnd = 0
                bottomMargin = (8 * card.resources.displayMetrics.density + 0.5f).toInt()
            }
        }
        (brand.getChildAt(brand.childCount - 1) as TextView).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
        }
        // The RVX About card always has its social links immediately after the identity block.
        (card.getChildAt(1) as? LinearLayout)?.let { links ->
            links.gravity = Gravity.CENTER_HORIZONTAL
            (links.layoutParams as? LinearLayout.LayoutParams)?.marginStart = 0
            // Leave Reseam's touch target intact and fit the artwork into a 28 dp square.
            val iconSize = (28 * card.resources.displayMetrics.density + 0.5f).toInt()
            for (i in 0 until links.childCount) {
                val icon = links.getChildAt(i) as? ImageView ?: continue
                val padding = ((icon.minimumWidth - iconSize) / 2).coerceAtLeast(0)
                icon.setPadding(padding, padding, padding, padding)
                icon.scaleType = ImageView.ScaleType.FIT_CENTER
            }
        }
        val copy = ui.listItem(SharedSettingsStrings.aboutCopyDebug).icon(Icons.CLIPBOARD).onClick {
            val info = String.format(Locale.ROOT, SharedSettingsStrings.aboutDebugFormat,
                PatchInformation.patchesVersion(), PatchInformation.appName(), PatchInformation.appVersion(),
                PatchInformation.patchedDate(), Build.VERSION.RELEASE, Build.VERSION.SDK_INT,
                Build.MANUFACTURER, Build.MODEL,
            )
            copyText(ui.context, SharedSettingsStrings.aboutCopyDebug, info)
        }
        card.addView(ui.itemGroup().apply { add(copy) }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = ui.px(8f) })
    }

    @JvmStatic
    @Export
    fun enablePatchInfoCopy(row: ListItem, key: String) {
        if (!key.startsWith("revanced_patch_information_") && key !in patchInfoKeys) return
        val value = noteText(row) ?: return
        row.setOnLongClickListener { copyText(it.context, SharedSettingsStrings.aboutCopied, value) }
    }

    @JvmStatic
    @Export
    fun enablePatchInfoSectionCopy(scroll: ScrollView, page: String) {
        if (page != "revanced_preference_screen_patch_information") return
        val body = scroll.getChildAt(0) as LinearLayout
        val content = body.getChildAt(body.childCount - 1) as LinearLayout
        for (i in 0 until content.childCount) {
            // A section label is the first child of its group, above the rows.
            val group = content.getChildAt(i) as? ItemGroup ?: continue
            val heading = group.getChildAt(0) as? TextView ?: continue
            val notes = (1 until group.childCount).mapNotNull { n ->
                val row = group.getChildAt(n) as ListItem
                if (row.isLongClickable) noteText(row) else null
            }
            if (notes.isNotEmpty()) {
                val value = (listOf(heading.text.toString()) + notes).joinToString("\n")
                heading.setOnLongClickListener { copyText(it.context, heading.text, value) }
            }
        }
    }

    private val patchInfoKeys = setOf(
        "revanced_app_name", "revanced_app_version", "revanced_patches_version", "revanced_patched_date",
    )

    private fun noteText(row: ListItem): String? {
        val labels = row.getChildAt(1) as LinearLayout
        val title = (labels.getChildAt(0) as TextView).text
        val summary = (labels.getChildAt(1) as TextView).text
        if (title.isEmpty()) return summary.toString().takeIf(String::isNotEmpty)
        return if (summary.isEmpty()) title.toString() else "$title: $summary"
    }

    private fun copyText(context: Context, label: CharSequence, value: String): Boolean {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, value))
        if (Build.VERSION.SDK_INT < 33) {
            Toast.makeText(context, SharedSettingsStrings.aboutCopied, Toast.LENGTH_SHORT).show()
        }
        return true
    }

    /** Keep the native dialog shape, control spacing and text colors while showing the page behind it. */
    @JvmStatic
    @Export
    fun glassDialog(dialog: Dialog, content: View, ui: Ui) {
        if (ui.theme.brand.name != "RVX") return
        content.background.mutate().alpha = 232
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dialog.window?.apply {
                addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                attributes = attributes.apply { blurBehindRadius = ui.px(22f) }
            }
        }
    }

    /**
     * Step the currently selected thumb through the slider's existing save and range logic. Reseam puts its own
     * step buttons around the value of a single slider, so only range sliders still end with the bare value.
     */
    @JvmStatic
    @Export
    fun addSliderSteps(ui: Ui, bundle: String, content: LinearLayout, slider: SliderView) {
        if (!owns(bundle)) return
        PreciseSlider.install(slider, ui)
        val value = content.getChildAt(content.childCount - 1) as? TextView ?: return
        content.removeView(value)
        content.addView(LinearLayout(content.context).apply {
            gravity = Gravity.CENTER
            addView(ui.button("−") {
                slider.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, null)
            })
            addView(value, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(ui.button("+") {
                slider.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null)
            })
        })
    }
}
