// Modified by lavinhoque33, 2026-12-04
package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.toggle

object VisualIconSettings : SettingsGroup(YouTubeSettingsStrings) {
    val menuIcon by choice(
        key = "revanced_settings_menu_icon",
        default = "EXTENSION",
        icon = PreferenceIcons.icon("revanced_settings_menu_icon"),
        choices = listOf(
            Choice("EXTENSION", YouTubeSettingsStrings.revancedSettingsMenuIconEntryExtension),
            Choice("GEAR", YouTubeSettingsStrings.revancedSettingsMenuIconEntryGear),
            Choice("YT_ALT", YouTubeSettingsStrings.revancedSettingsMenuIconEntryYtAlt),
            Choice("REVANCED", YouTubeSettingsStrings.revancedSettingsMenuIconEntryRevanced),
            Choice("REVANCED_COLORED", YouTubeSettingsStrings.revancedSettingsMenuIconEntryRevancedColored),
            Choice("RVX_LETTERS", YouTubeSettingsStrings.revancedSettingsMenuIconEntryRvxLetters),
            Choice("RVX_LETTERS_BOLD", YouTubeSettingsStrings.revancedSettingsMenuIconEntryRvxLettersBold),
        ),
    )
    val style by choice(
        key = "revanced_settings_icon_style",
        default = "REGULAR",
        icon = PreferenceIcons.icon("revanced_settings_icon_style"),
        choices = listOf(
            Choice("REGULAR", YouTubeSettingsStrings.revancedSettingsIconStyleEntryRegular),
            Choice("BOLD", YouTubeSettingsStrings.revancedSettingsIconStyleEntryBold),
            Choice("BOLD_STOCK", YouTubeSettingsStrings.revancedSettingsIconStyleEntryBoldStock),
            Choice("YOUTUBE", YouTubeSettingsStrings.revancedSettingsIconStyleEntryYoutube),
        ),
    )
    val applyToAll by toggle(
        key = "revanced_settings_icon_apply_to_all",
        default = true,
        icon = PreferenceIcons.icon("revanced_settings_icon_apply_to_all"),
    )
}
