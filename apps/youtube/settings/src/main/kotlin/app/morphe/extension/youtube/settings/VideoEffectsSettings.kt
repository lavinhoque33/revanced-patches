// Written by lavinhoque33, 2026-12-05.

package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.action
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

/**
 * Video effects: the selected effect, the effects the user can change, and the Player flyout menu item.
 * The two text settings are stored only; the rows that edit them are the two actions.
 */
object VideoEffectsSettings : SettingsGroup(YouTubeSettingsStrings) {
    val videoEffect by
        text(default = "", key = "morphe_video_effect", takesEffect = TakesEffect.IMMEDIATELY)
    val videoEffectDialog by action(
        key = "morphe_video_effect_dialog", icon = PreferenceIcons.icon("morphe_video_effect"),
    )
    val videoEffectsCustom by
        text(
            default = VideoEffectPresets.DEFAULT_CUSTOM_EFFECTS,
            key = "morphe_video_effects_custom",
            multiline = true,
            showValue = false,
        )
    val videoEffectsCustomEditor by action(
        key = "morphe_video_effects_custom_editor",
        icon = PreferenceIcons.icon("morphe_video_effects_custom_editor"),
    )
    val videoEffectButtonFlyout by toggle(
        default = true, key = "morphe_video_effect_button_flyout", takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_video_effect"),
    )
}
