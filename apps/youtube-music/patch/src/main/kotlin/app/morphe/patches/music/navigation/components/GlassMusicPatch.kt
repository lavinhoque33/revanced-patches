/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.patches.music.navigation.components

import app.morphe.extension.music.patches.bindings.MusicGlassMiniplayer
import app.morphe.extension.music.patches.bindings.MusicGlassNavigationBar
import app.morphe.extension.music.settings.NavigationBarSettings
import app.morphe.extension.music.settings.PlayerSettings
import app.morphe.extension.music.settings.preference.bindings.MusicGlassNavigationBarDialog
import app.morphe.extension.music.settings.preference.bindings.MusicGlassMiniplayerDialog
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.player.components.playerComponentsPatch
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.playservice.is_8_51_or_greater
import app.morphe.patches.music.utils.playservice.is_9_39_or_greater
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.shared.insertLiteralOverride
import app.morphe.patches.shared.misc.media.MediaSessionSetPlaybackStateFingerprintMatch0
import app.morphe.patches.shared.misc.media.hookMediaSessionArgument
import app.reseam.patch.PatchRuntime
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onEnabled
import app.reseam.patch.settings.valueOf

private const val MAX_4BIT_REGISTER = 15

private val rows = SettingsRows()

@Suppress("unused")
val glassMusicPatch = patch(MusicPatchStrings.glassMusic) {
    description(MusicPatchStrings.glassMusicDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(navigationBarComponentsPatch, playerComponentsPatch)
    settings(musicSettings) { rows.sections() }

    execute {
        if (!is_8_51_or_greater) {
            log.warn("Music glass UI requires the navigation tab callback from Music 8.51+. Skipping.")
            return@execute
        }

        val timeBar = bytecode.findClass("Lcom/google/android/apps/youtube/music/watchpage/MusicPlaybackControlsTimeBar;")
            ?.superclass?.let(bytecode::findClass)
        if (timeBar == null) {
            log.warn("Music glass UI: the miniplayer time bar hook is unavailable. Skipping.")
            return@execute
        }
        TabLayoutTextFingerprintMatch8.captureArgumentAs("tab", 0).before {
            MusicGlassNavigationBar.navigationTabCreated(capture("tab"))
        }
        hookNavigationButtonIcons()
        WatchWhileLayoutOnMeasureFingerprintMatch1
            .captureArgumentAs("content", 0)
            .captureArgumentAs("height", 2)
            .before {
                capture("height").assign(MusicGlassNavigationBar.getContentHeight(capture("content"), capture("height")))
            }
        timeBar.addInterface($$"Lapp/morphe/extension/music/patches/MusicGlassMiniplayer$TimeBar;")
        MediaSessionSetPlaybackStateFingerprintMatch0.hookMediaSessionArgument(MusicGlassMiniplayer.onSetPlaybackState)

        if (is_9_39_or_greater) {
            FloatingMiniplayerFeatureFlagFingerprint.forEach {
                point { literal(FLOATING_MINIPLAYER_FEATURE_FLAG) }
                    .insertLiteralOverride(MusicGlassNavigationBar.useFloatingMiniplayer)
            }
            for (layout in listOf("watch_while_layout", "watch_while_layout_player", "watch_while_layout_deferred")) {
                if (!resources.exists("layout", layout)) continue
                resources.editXml("layout", layout) {
                    declareNamespace("app", "http://schemas.android.com/apk/res-auto")
                    if (root["app:floatingMiniPlayerHorizontalMargin"] != null) {
                        root["app:floatingMiniPlayerHorizontalMargin"] = "@dimen/item_large_spacing"
                    }
                }
            }
        }

        onAction(PlayerSettings.miniplayerGlassStyle) { MusicGlassMiniplayerDialog.show(activity) }
        onAction(NavigationBarSettings.navigationBarGlassSize) { MusicGlassNavigationBarDialog.show(activity) }
        rows.addSwitchPreference(CategoryType.PLAYER, "morphe_music_miniplayer_glass")
        if (is_9_39_or_greater) {
            val merge = PlayerSettings.miniplayerGlassMergeNavigationBar
            rows.show(CategoryType.PLAYER, merge)
            onEnabled(merge) {
                whenFalse(valueOf(PlayerSettings.miniplayerGlass)) { returnFalse() }
                whenTrue(valueOf(NavigationBarSettings.hideNavigationBar)) { returnFalse() }
                returnValue(valueOf(NavigationBarSettings.navigationBarGlass))
            }
        } else {
            log.warn("Music glass UI: merging the miniplayer and navigation bar requires Music 9.39 or newer.")
        }
        rows.show(CategoryType.PLAYER, PlayerSettings.miniplayerGlassStyle)
        rows.store(
            PlayerSettings.miniplayerGlassCornerRadius,
            PlayerSettings.miniplayerGlassArtworkPadding,
            PlayerSettings.miniplayerGlassRim,
            PlayerSettings.miniplayerGlassOpacity,
            PlayerSettings.miniplayerGlassBottomSpacing,
        )
        rows.add(CategoryType.PLAYER, "morphe_music_miniplayer_glass_blur")
        rows.addSwitchPreference(CategoryType.PLAYER, "morphe_music_miniplayer_glass_light")
        rows.addSwitchPreference(CategoryType.PLAYER, "morphe_music_miniplayer_glass_album_tint")
        rows.addSwitchPreference(CategoryType.PLAYER, "morphe_music_miniplayer_glass_spinning_artwork")
        rows.addSwitchPreference(CategoryType.PLAYER, "morphe_music_miniplayer_glass_hide_progress_bar")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "morphe_music_navigation_bar_glass")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "morphe_music_navigation_bar_glass_light")
        rows.add(CategoryType.NAVIGATION, "morphe_music_navigation_bar_glass_blur")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "morphe_music_navigation_bar_glass_album_tint")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "morphe_music_navigation_bar_glass_hide_indicator")
        rows.show(CategoryType.NAVIGATION, NavigationBarSettings.navigationBarGlassSize)
        rows.addSwitchPreference(CategoryType.NAVIGATION, "morphe_music_navigation_bar_glass_full_width")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "morphe_music_navigation_bar_glass_round")
        rows.store(
            NavigationBarSettings.navigationBarGlassHeight,
            NavigationBarSettings.navigationBarGlassWidth,
            NavigationBarSettings.navigationBarGlassButtonSpacing,
            NavigationBarSettings.navigationBarGlassBottomSpacing,
            NavigationBarSettings.navigationBarGlassOpacity,
            NavigationBarSettings.navigationBarGlassRim,
        )
    }
}

/**
 * The glass bar shows its indicator behind the button the app shows as selected. It is optional: without the hook,
 * or on a version it does not fit, the indicator follows the selected tab of the tab layout.
 */
private fun PatchRuntime.hookNavigationButtonIcons() {
    val method = NavigationButtonIconsFingerprint.all.singleOrNull()?.method
    val site = method?.let { navigationButtonIconSite(it.instructions) }
    if (method == null || site == null) {
        log.warn(
            "Music glass UI: the navigation button icon method is unavailable. " +
                "The glass indicator follows the selected tab of the tab layout instead."
        )
        return
    }
    if (site.selectedRegister > MAX_4BIT_REGISTER || site.iconRegister > MAX_4BIT_REGISTER) {
        log.warn(
            "Music glass UI: the navigation button icon registers are out of range. " +
                "The glass indicator follows the selected tab of the tab layout instead."
        )
        return
    }

    method.ensureOutsSize(2)
    method.insertInstructions(site.castIndex + 1, buildInstructions {
        invoke(
            Opcode.INVOKE_STATIC, MusicGlassNavigationBar.navigationButtonIconSet.ref,
            listOf(site.iconRegister, site.selectedRegister),
        )
    })
}
