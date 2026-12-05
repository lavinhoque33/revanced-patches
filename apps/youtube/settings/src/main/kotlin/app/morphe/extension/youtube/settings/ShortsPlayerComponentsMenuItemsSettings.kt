package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.toggle

object ShortsPlayerComponentsMenuItemsSettings : SettingsGroup(YouTubeSettingsStrings) {
    val hideShortsMenuReport by
        toggle(
            default = false,
            key = "revanced_hide_shorts_menu_report",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_report_button"),
        )
    val hideShortsMenuSendFeedback by
        toggle(
            default = false,
            key = "revanced_hide_shorts_menu_send_feedback",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_help_feedback_menu"),
        )
    val hideShortsMenuStatsForNerds by
        toggle(
            default = false,
            key = "revanced_hide_shorts_menu_stats_for_nerds",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_player_flyout_menu_stats_for_nerds"),
        )
}
