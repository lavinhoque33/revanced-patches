// Modified by lavinhoque33, 2026-12-04

package app.morphe.patches.music.layout.translations

import app.morphe.extension.shared.settings.TranslationSettings
import app.morphe.patches.shared.SharedPatchStrings
import app.morphe.patches.shared.translations.APP_LANGUAGES
import app.morphe.patches.shared.translations.bindTranslationsLink
import app.morphe.patches.shared.translations.selectTranslations
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.patch.PatchList.TRANSLATIONS_FOR_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.settings.MusicSettingsPages
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.reseam.patch.patch
import app.reseam.patch.settings.section

private val SUPPORTED_TRANSLATIONS = setOf(
    "ar", "de-rDE", "es-rES", "fr-rFR", "hu-rHU", "in", "it-rIT", "ja-rJP", "ko-rKR", "pl-rPL", "pt-rBR", "ru-rRU",
    "tr-rTR", "uk-rUA", "zh-rCN", "zh-rTW",
)

@Suppress("unused")
val translationsPatch = patch(TRANSLATIONS_FOR_YOUTUBE_MUSIC.title) {
    description(TRANSLATIONS_FOR_YOUTUBE_MUSIC.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(settingsPatch)
    settings(
        musicSettings,
        section(MusicSettingsPages.misc, MusicSettingsPages.misc.title, TranslationSettings.translations),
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
        title = MusicPatchStrings.translationsSelectedStringResources,
        description = SharedPatchStrings.translationsResourcesDescription,
        default = APP_LANGUAGES.joinToString(", "),
    )

    execute {
        selectTranslations(
            "music",
            options.getOrNull(customTranslations), options.getOrNull(selectedTranslations),
            SUPPORTED_TRANSLATIONS, options.getOrNull(selectedStringResources),
        )
        bindTranslationsLink()
        TRANSLATIONS_FOR_YOUTUBE_MUSIC.markIncluded()
    }
}
