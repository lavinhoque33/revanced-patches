// Modified by lavin33, 2026-12-04
@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package app.morphe.extension.shared.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.SpannableStringBuilder
import app.morphe.extension.shared.patches.CustomBrandingPatch
import app.morphe.extension.shared.settings.preference.SplashIconListPreference
import app.morphe.extension.youtube.settings.preference.PlayerIconStyleListPreference
import app.morphe.extension.youtube.settings.preference.SettingsIconListPreference
import app.morphe.extension.youtube.settings.preference.ShortsIconStyleListPreference
import android.text.Spanned
import android.text.style.ImageSpan
import app.morphe.extension.music.patches.utils.DrawableColorPatch
import app.morphe.extension.youtube.patches.theme.ThemePatch
import app.reseam.runtime.Export
import app.reseam.runtime.ui.BrandDialog
import app.reseam.runtime.ui.Ui

@Suppress("unused")
object AppearancePreviews {
    private val menuIconPreview = SettingsIconListPreference(true)
    private val iconStylePreview = SettingsIconListPreference(false)
    private val artworkPreviews = setOf(
        "morphe_custom_branding_splash_icon", "morphe_player_icon_style", "morphe_shorts_icon_style",
        "revanced_settings_menu_icon", "revanced_settings_icon_style",
    )
    @Export
    interface Option {
        fun patch_previewValue(): String
    }

    /** Decorate the existing labels so the native dialog keeps its selection and save callbacks. */
    @JvmStatic
    @Export
    fun dialogOptions(dialogOptions: List<*>, options: List<*>, key: String, ui: Ui, music: Boolean): List<*> {
        if (key != "morphe_custom_branding_icon" && key != "morphe_dark_theme" && key != "morphe_light_theme"
            && key !in artworkPreviews
        ) {
            return dialogOptions
        }
        val choices = dialogOptions.map { it as BrandDialog.Option }
        val titles = labels(choices.map { it.title }, options, key, ui, music)
        return choices.mapIndexed { index, choice -> BrandDialog.Option(titles[index], choice.image) }
    }

    private fun labels(
        titles: List<CharSequence?>,
        options: List<*>,
        key: String,
        ui: Ui,
        music: Boolean,
    ): List<CharSequence?> {
        val context = ui.context
        val size = ui.px(if (key in artworkPreviews) 48f else 28f)
        return titles.mapIndexed { index, title ->
            if (title == null) return@mapIndexed null
            val value = (options.getOrNull(index) as? Option)?.patch_previewValue() ?: return@mapIndexed title
            val thumbnail = when (key) {
                "morphe_custom_branding_icon" -> launcherIcon(context, value)
                "morphe_custom_branding_splash_icon" -> SplashIconListPreference.preview(context, value)
                "morphe_player_icon_style" -> PlayerIconStyleListPreference.preview(context, value)
                "morphe_shorts_icon_style" -> ShortsIconStyleListPreference.preview(context, value)
                "revanced_settings_menu_icon" -> menuIconPreview.preview(context, value)
                "revanced_settings_icon_style" -> iconStylePreview.preview(context, value)
                else -> themeSwatch(context, key, value, music, ui.px(1f), ui.colors.outline)
            } ?: return@mapIndexed title
            thumbnail.setBounds(0, 0, size, size)
            SpannableStringBuilder("   ").append(title).apply {
                setSpan(ImageSpan(thumbnail, ImageSpan.ALIGN_CENTER), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }

    /** Keep the native label and value list aligned when Android cannot apply arbitrary colors. */
    @JvmStatic
    @Export
    fun visibleThemeOptions(key: String, options: List<*>): List<*> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R || key != "morphe_dark_theme" && key != "morphe_light_theme") {
            return options
        }
        val last = options.lastOrNull() as? Option
        return if (last?.patch_previewValue() == "custom") options.subList(0, options.lastIndex) else options
    }

    internal fun themeSwatch(
        context: Context,
        key: String,
        value: String,
        music: Boolean,
        borderWidth: Int,
        borderColor: Int,
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setStroke(borderWidth, borderColor)
        setColor(when {
            key == "morphe_light_theme" -> ThemePatch.lightThemeColor(context, value)
            music -> DrawableColorPatch.darkThemeColor(context, value)
            else -> ThemePatch.darkThemeColor(context, value)
        })
    }

    private fun launcherIcon(context: Context, value: String): Drawable? {
        if (value == "original") return CustomBrandingPatch.getStockLauncherArtwork(context)
        val pkg = context.packageName
        // Every icon has a numbered alias, including icons that are currently disabled.
        val key = CustomBrandingPatch.launcherAliasKey(context, value)
        val alias = ComponentName(pkg, "$pkg.morphe_${key}_1")
        val activity = try {
            context.packageManager.getActivityInfo(alias, PackageManager.MATCH_DISABLED_COMPONENTS)
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }
        return activity.icon.takeIf { it != 0 }?.let(context::getDrawable)
    }
}
