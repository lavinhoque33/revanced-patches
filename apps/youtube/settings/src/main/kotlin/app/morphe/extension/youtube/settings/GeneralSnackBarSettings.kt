// Modified by lavinhoque33, 2026-12-04.
package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.Slider
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.number
import app.reseam.patch.settings.color
import app.reseam.patch.settings.toggle

object GeneralSnackBarSettings : SettingsGroup(YouTubeSettingsStrings) {
    val hideSnackBar by toggle(default = false, key = "revanced_hide_snack_bar")
    val hideServerSideSnackBar by
        toggle(default = false, key = "revanced_hide_server_side_snack_bar")
    val changeServerSideSnackBarBackground by
        toggle(default = false, key = "revanced_change_server_side_snack_bar_background")
    val invertSnackBarTheme by toggle(default = false, key = "revanced_invert_snack_bar_theme")

    val snackBarCornerRadius by number(
        default = 8.0, key = "revanced_snack_bar_corner_radius", slider = Slider(0.0, 40.0, 0.5, "dp"),
    )
    val snackBarDarkFill by color(
        default = 0xFF0F0F0F, opacity = true, key = "revanced_snack_bar_dark_fill",
    )
    val snackBarLightFill by color(
        default = 0xFFF1F1F1, opacity = true, key = "revanced_snack_bar_light_fill",
    )
    val snackBarBorderPreset by choice(
        default = "CUSTOM",
        key = "revanced_snack_bar_border_preset",
        choices = listOf(
            Choice("CUSTOM", YouTubeSettingsStrings.iconCustom),
            Choice("CHIP", YouTubeSettingsStrings.revancedSnackBarBorderPresetEntryChip),
        ),
    )
    val snackBarStrokeColor by color(
        default = 0xFF3EA6FF, opacity = true, key = "revanced_snack_bar_stroke_color",
    )
    val snackBarStrokeWidth by number(
        default = 0.0, key = "revanced_snack_bar_stroke_width", slider = Slider(0.0, 8.0, 0.5, "dp"),
    )
    val snackBarPlaylistRadius by toggle(
        default = false, key = "revanced_snack_bar_playlist_radius",
    )
    val snackBarPlaylistBorder by toggle(
        default = false, key = "revanced_snack_bar_playlist_border",
    )
}
