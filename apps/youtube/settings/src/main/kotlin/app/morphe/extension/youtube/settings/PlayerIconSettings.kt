// Modified by lavinhoque33, 2026-12-04
package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.choice

object PlayerIconSettings : SettingsGroup(YouTubeSettingsStrings) {
    val playerIconStyle by choice(
        key = "morphe_player_icon_style",
        default = "AUTO",
        icon = PreferenceIcons.icon("revanced_preference_screen_player_buttons"),
        choices = listOf(
            Choice("AUTO", YouTubeSettingsStrings.morphePlayerIconStyleEntryAuto),
            Choice("REGULAR", YouTubeSettingsStrings.morphePlayerIconStyleEntryRegular),
            Choice("BOLD", YouTubeSettingsStrings.morphePlayerIconStyleEntryBold),
            Choice("FLUENT", YouTubeSettingsStrings.morphePlayerIconStyleEntryFluent),
            Choice("PHOSPHOR", YouTubeSettingsStrings.morphePlayerIconStyleEntryPhosphor),
            Choice("PHOSPHOR_LIGHT", YouTubeSettingsStrings.morphePlayerIconStyleEntryPhosphorLight),
            Choice("PHOSPHOR_FILL", YouTubeSettingsStrings.morphePlayerIconStyleEntryPhosphorFill),
            Choice("PHOSPHOR_DUOTONE", YouTubeSettingsStrings.morphePlayerIconStyleEntryPhosphorDuotone),
            Choice("IONICONS", YouTubeSettingsStrings.morphePlayerIconStyleEntryIonicons),
            Choice("SHARP", YouTubeSettingsStrings.morphePlayerIconStyleEntrySharp),
        ),
    )
}
