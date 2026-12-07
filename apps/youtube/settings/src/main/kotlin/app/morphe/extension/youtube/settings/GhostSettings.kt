// Copyright (C) 2026 lavinhoque33
// Licensed under the GNU General Public License v3.0.
// Modified by lavinhoque33, 2026-12-04.

package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.action
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.toggle

object GhostSettings : SettingsGroup(YouTubeSettingsStrings) {
    val ghostPlayEnabled by toggle(
        default = false,
        key = "morphe_ghost_play_enabled",
        icon = PreferenceIcons.icon("account_switcher_key"),
    )
    val ghostPlayModeActive by toggle(
        default = false,
        key = "morphe_ghost_play_mode_active",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_ghost_play_mode_active"),
    )
    val ghostPlayPersistMode by toggle(
        default = false,
        key = "morphe_ghost_play_persist_mode",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("account_switcher_key"),
    )
    val ghostPlayToolbarButton by toggle(
        default = true,
        key = "morphe_ghost_play_toolbar_button",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("account_switcher_key"),
    )
    val ghostPlayFlyoutButton by toggle(
        default = true,
        key = "morphe_ghost_play_flyout_button",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("account_switcher_key"),
    )
    val ghostPlayPlayerButton by toggle(
        default = true,
        key = "morphe_ghost_play_player_button",
        icon = PreferenceIcons.icon("account_switcher_key"),
    )
    val ghostPlayAnonymizeRequests by toggle(
        default = false,
        key = "morphe_ghost_play_anonymize_requests",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("account_switcher_key"),
    )
    val ghostPlayAutoShorts by toggle(
        default = false,
        key = "morphe_ghost_play_auto_shorts",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("account_switcher_key"),
    )
    val ghostPlayAutoSearch by toggle(
        default = false,
        key = "morphe_ghost_play_auto_search",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("account_switcher_key"),
    )
    val ghostPlayExternalLinks by choice(
        default = "NORMAL", key = "morphe_ghost_play_external_links",
        icon = PreferenceIcons.icon("morphe_ghost_play_external_links"),
        takesEffect = TakesEffect.IMMEDIATELY,
        choices = listOf(
            Choice("NORMAL", YouTubeSettingsStrings.morpheGhostPlayExternalLinksEntryNormal),
            Choice("ASK", YouTubeSettingsStrings.morpheGhostPlayExternalLinksEntryAsk),
            Choice("GHOST", YouTubeSettingsStrings.morpheGhostPlayExternalLinksEntryGhost),
        ),
    )
    val ghostPlayExternalLinksShare by toggle(
        default = false, key = "morphe_ghost_play_external_links_share",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_ghost_play_external_links_share"),
    )

    val ghostPlayLocalHistory by toggle(
        default = false,
        key = "morphe_ghost_play_local_history",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("history_key"),
    )
    val ghostPlayHistoryLimit by choice(
        default = "500", key = "morphe_ghost_play_history_limit",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("history_key"),
        choices = listOf(
            Choice("100", YouTubeSettingsStrings.ghostPlayHistoryLimit100),
            Choice("500", YouTubeSettingsStrings.ghostPlayHistoryLimit500),
            Choice("2000", YouTubeSettingsStrings.ghostPlayHistoryLimit2000),
            Choice("0", YouTubeSettingsStrings.ghostPlayHistoryLimitUnlimited),
        ),
    )
    val ghostPlayChannelsManager by action(
        key = "morphe_ghost_play_channels_manager", icon = PreferenceIcons.icon("account_switcher_key"),
    )
    val ghostPlayHistoryView by action(
        key = "morphe_ghost_play_history_view", icon = PreferenceIcons.icon("history_key"),
    )
}
