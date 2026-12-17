/*
 * Copyright (C) 2026 lavinhoque33
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 *
 * Ported from Morphe's "Hold gesture":
 * Copyright 2026 Morphe. https://github.com/MorpheApp/morphe-patches/pull/5099
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.Slider
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.Verbatim
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.number
import app.reseam.patch.settings.toggle

/** Settings of the hold gesture, in Gestures → Hold gesture. */
object HoldGestureSettings : SettingsGroup(YouTubeSettingsStrings) {
    val holdGesture by
        toggle(
            default = false,
            key = "morphe_hold_gesture",
            icon = PreferenceIcons.icon("revanced_swipe_press_to_engage"),
        )
    val holdGestureHapticFeedback by
        toggle(
            default = true,
            key = "morphe_hold_gesture_haptic_feedback",
            icon = PreferenceIcons.icon("revanced_swipe_haptic_feedback"),
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val holdGestureSpeedSwipe by
        toggle(
            default = true,
            key = "morphe_hold_gesture_speed_swipe",
            icon = PreferenceIcons.icon("revanced_swipe_horizontal_zone"),
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val holdGestureSpeedStep by
        choice(
            default = "STEP_025",
            choices =
                listOf(
                    Choice("STEP_005", Verbatim("0.05x")),
                    Choice("STEP_010", Verbatim("0.10x")),
                    Choice("STEP_025", Verbatim("0.25x")),
                    Choice("STEP_050", Verbatim("0.50x")),
                ),
            key = "morphe_hold_gesture_speed_step",
            icon = PreferenceIcons.icon("revanced_overlay_button_speed_dialog"),
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val holdGestureSpeedSensitivity by
        choice(
            default = "NORMAL",
            choices =
                listOf(
                    Choice("LOW", YouTubeSettingsStrings.holdGestureSpeedSensitivityLow),
                    Choice("NORMAL", YouTubeSettingsStrings.holdGestureSpeedSensitivityNormal),
                    Choice("HIGH", YouTubeSettingsStrings.holdGestureSpeedSensitivityHigh),
                ),
            key = "morphe_hold_gesture_speed_sensitivity",
            icon = PreferenceIcons.icon("revanced_swipe_threshold"),
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val holdGestureSpeedMin by
        number(
            default = 0.25,
            key = "morphe_hold_gesture_speed_min",
            slider = Slider(0.1, 8.0, 0.05, "x"),
            icon = PreferenceIcons.icon("revanced_speed_overlay_value"),
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val holdGestureSpeedMax by
        number(
            default = 4.0,
            key = "morphe_hold_gesture_speed_max",
            slider = Slider(0.1, 8.0, 0.05, "x"),
            icon = PreferenceIcons.icon("revanced_speed_overlay_value"),
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val holdGestureLock by
        toggle(
            default = true,
            key = "morphe_hold_gesture_lock",
            icon = PreferenceIcons.icon("revanced_swipe_gestures_lock_mode"),
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val holdGestureLockBadgeAlways by
        toggle(
            default = false,
            key = "morphe_hold_gesture_lock_badge_always",
            icon = PreferenceIcons.icon("revanced_swipe_overlay_style"),
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val holdGestureUnlockOnVideoChange by
        toggle(
            default = true,
            key = "morphe_hold_gesture_unlock_on_video_change",
            icon = PreferenceIcons.icon("morphe_reload_video"),
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val holdGestureLauncher by
        toggle(
            default = true,
            key = "morphe_hold_gesture_launcher",
            icon = PreferenceIcons.icon("revanced_swipe_press_to_engage"),
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val holdGestureLauncherSlotCount by
        choice(
            default = "4",
            choices = listOf("3", "4", "5").map { Choice(it, Verbatim(it)) },
            key = "morphe_hold_gesture_launcher_slot_count",
            icon = PreferenceIcons.icon("revanced_swipe_threshold"),
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val holdGestureLauncherSlot1 by launcherSlot(1, "SCREEN_LOCK")
    val holdGestureLauncherSlot2 by launcherSlot(2, "LOOP")
    val holdGestureLauncherSlot3 by launcherSlot(3, "SCREENSHOT")
    val holdGestureLauncherSlot4 by launcherSlot(4, "WATCH_LATER")
    val holdGestureLauncherSlot5 by launcherSlot(5, "TIMESTAMP_URL")

    private fun launcherSlot(slot: Int, default: String) =
        choice(
            default = default,
            choices = launcherActions(),
            key = "morphe_hold_gesture_launcher_slot_$slot",
            icon = PreferenceIcons.icon("revanced_navigation_bar_order"),
            takesEffect = TakesEffect.IMMEDIATELY,
        )

    /** Every action of the launcher, in Morphe's order. */
    fun launcherActions(): List<Choice> =
        listOf(
            Choice("SCREEN_LOCK", YouTubeSettingsStrings.morpheHoldGestureLauncherActionScreenLock),
            Choice("LOOP", YouTubeSettingsStrings.morpheHoldGestureLauncherActionLoop),
            Choice("SCREENSHOT", YouTubeSettingsStrings.morpheHoldGestureLauncherActionScreenshot),
            Choice("WATCH_LATER", YouTubeSettingsStrings.morpheSaveToWatchLaterFlyoutTitle),
            Choice("TIMESTAMP_URL", YouTubeSettingsStrings.morpheHoldGestureLauncherActionTimestampUrl),
        )
}
