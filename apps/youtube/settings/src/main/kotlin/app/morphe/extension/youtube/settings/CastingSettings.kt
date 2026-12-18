/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5441
 *
 * Modified by lavin33, 2026-12-04
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.toggle

/** Settings of casting to a TV, in Player → Casting. */
object CastingSettings : SettingsGroup(YouTubeSettingsStrings) {
    val restoreOldCastBehavior by
        toggle(
            default = false,
            key = "rvx_restore_old_cast_behavior",
            takesEffect = TakesEffect.ON_RESTART,
            icon = PreferenceIcons.icon("revanced_hide_player_cast_button"),
        )

    /** Casting without ads, which an install build of YouTube 21.23 and newer offers in the Cast menu. */
    val castAdFreeCastMenu by
        toggle(
            default = true,
            key = "rvx_cast_ad_free_cast_menu",
            takesEffect = TakesEffect.ON_RESTART,
            icon = PreferenceIcons.icon("rvx_cast_ad_free_cast_menu"),
        )
    val castAdFreeQuality by
        choice(
            default = "P1080",
            choices =
                listOf(
                    Choice("P2160", YouTubeSettingsStrings.castAdFreeQualityP2160),
                    Choice("P1440", YouTubeSettingsStrings.castAdFreeQualityP1440),
                    Choice("P1080", YouTubeSettingsStrings.castAdFreeQualityP1080),
                    Choice("P720", YouTubeSettingsStrings.castAdFreeQualityP720),
                    Choice("P480", YouTubeSettingsStrings.castAdFreeQualityP480),
                ),
            key = "rvx_cast_ad_free_quality",
            icon = PreferenceIcons.icon("rvx_cast_ad_free_quality"),
        )
    val castAdFreeCodecs by
        choice(
            default = "VP9",
            choices =
                listOf(
                    Choice("H264", YouTubeSettingsStrings.castAdFreeCodecsH264),
                    Choice("VP9", YouTubeSettingsStrings.castAdFreeCodecsVp9),
                    Choice("AV1", YouTubeSettingsStrings.castAdFreeCodecsAv1),
                ),
            key = "rvx_cast_ad_free_codecs",
            icon = PreferenceIcons.icon("rvx_cast_ad_free_codecs"),
        )
}
