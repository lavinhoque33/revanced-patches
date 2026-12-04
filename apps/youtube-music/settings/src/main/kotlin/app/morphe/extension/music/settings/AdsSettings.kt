// Modified by lavinhoque33, 2026-12-04
package app.morphe.extension.music.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.toggle

object AdsSettings : SettingsGroup(MusicSettingsStrings) {
    val hideGeneralAds by toggle(default = true, key = "revanced_hide_general_ads")
    val hideMusicAds by toggle(default = true, key = "revanced_hide_music_ads")
    val hidePaidPromotionLabel by toggle(default = true, key = "revanced_hide_paid_promotion_label")
    val hidePremiumPromotion by toggle(default = true, key = "revanced_hide_premium_promotion")
    val hidePremiumRenewal by toggle(default = true, key = "revanced_hide_premium_renewal")

    // Premium footer of the account menu and Premium offer under the menu items
    val hideGetPremiumLabel by
        toggle(
            default = true,
            key = "morphe_music_hide_get_premium_label",
            icon = PreferenceIcons.icon("morphe_music_hide_get_premium_label"),
        )
    val hidePremiumMenuPromotion by
        toggle(
            default = true,
            key = "revanced_hide_premium_menu_promotion",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_premium_menu_promotion"),
        )
}
