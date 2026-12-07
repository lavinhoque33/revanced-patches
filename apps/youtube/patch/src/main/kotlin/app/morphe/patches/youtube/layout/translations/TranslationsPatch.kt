// Modified by lavinhoque33, 2026-12-04

package app.morphe.patches.youtube.layout.translations

import app.morphe.extension.shared.settings.TranslationSettings
import app.morphe.patches.shared.SharedPatchStrings
import app.morphe.patches.shared.translations.APP_LANGUAGES
import app.morphe.patches.shared.translations.bindTranslationsLink
import app.morphe.patches.shared.translations.selectTranslations
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.patch.PatchList.TRANSLATIONS_FOR_YOUTUBE
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.reseam.patch.patch
import app.reseam.patch.settings.section

private val SUPPORTED_TRANSLATIONS = setOf(
    "ar", "az-rAZ", "bn", "cs-rCZ", "de-rDE", "el-rGR", "es-rES", "fa-rIR", "fr-rFR", "hu-rHU", "in", "it-rIT",
    "iw-rIL", "ja-rJP", "ko-rKR", "pl-rPL", "pt-rBR", "ru-rRU", "th-rTH", "tr-rTR", "uk-rUA", "vi-rVN",
    "zh-rCN", "zh-rTW",
)

@Suppress("unused")
val translationsPatch = patch(TRANSLATIONS_FOR_YOUTUBE.title) {
    description(TRANSLATIONS_FOR_YOUTUBE.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(settingsPatch)
    settings(
        youtubeSettings,
        section(YouTubeSettingsPages.misc, YouTubeSettingsPages.misc.title, TranslationSettings.translations),
    )

    val customTranslations = pathOption(
        key = "customTranslations",
        title = SharedPatchStrings.translationsCustom,
        description = SharedPatchStrings.translationsCustomDescription,
    )
    val selectedTranslations = stringOption(
        key = "selectedTranslations",
        title = SharedPatchStrings.translationsSelected,
        description = SharedPatchStrings.translationsSelectedDescription,
        default = SUPPORTED_TRANSLATIONS.joinToString(", "),
    )
    val selectedStringResources = stringOption(
        key = "selectedStringResources",
        title = YouTubePatchStrings.translationsSelectedStringResources,
        description = SharedPatchStrings.translationsResourcesDescription,
        default = APP_LANGUAGES.joinToString(", "),
    )

    execute {
        selectTranslations(
            "youtube",
            options.getOrNull(customTranslations), options.getOrNull(selectedTranslations),
            SUPPORTED_TRANSLATIONS, options.getOrNull(selectedStringResources),
        )
        bindTranslationsLink()
        TRANSLATIONS_FOR_YOUTUBE.markIncluded()
    }
}
