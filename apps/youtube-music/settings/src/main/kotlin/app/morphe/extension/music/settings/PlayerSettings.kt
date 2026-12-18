// Modified by lavinhoque33, 2026-12-04
// Modified by lavin33, 2026-12-04
package app.morphe.extension.music.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.Slider
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.action
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.color
import app.reseam.patch.settings.note
import app.reseam.patch.settings.number
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

object PlayerSettings : SettingsGroup(MusicSettingsStrings) {
    val addMiniplayerNextButton by
        toggle(default = true, key = "revanced_add_miniplayer_next_button")
    val addMiniplayerPreviousButton by
        toggle(default = true, key = "revanced_add_miniplayer_previous_button")
    val miniplayerGlass by toggle(default = false, key = "morphe_music_miniplayer_glass")
    val miniplayerGlassMergeNavigationBar by toggle(
        default = false,
        key = "morphe_music_miniplayer_glass_merge_navigation_bar",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_music_miniplayer_glass_merge_navigation_bar"),
    )
    val miniplayerGlassOpacity by
        number(
            default = 25.0,
            key = "morphe_music_miniplayer_glass_opacity",
            takesEffect = TakesEffect.IMMEDIATELY,
            slider = Slider(0.0, 100.0, 1.0, "%"),
        )
    val miniplayerGlassBlur by
        number(
            default = 20.0,
            key = "morphe_music_miniplayer_glass_blur",
            takesEffect = TakesEffect.IMMEDIATELY,
            slider = Slider(0.0, 40.0, 1.0, "dp", dialog = true),
        )
    val miniplayerGlassRim by
        number(
            default = 30.0,
            key = "morphe_music_miniplayer_glass_rim",
            takesEffect = TakesEffect.IMMEDIATELY,
            slider = Slider(0.0, 100.0, 5.0, "%"),
        )
    val miniplayerGlassLight by
        toggle(
            default = false,
            key = "morphe_music_miniplayer_glass_light",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val miniplayerGlassAlbumTint by
        toggle(
            default = true,
            key = "morphe_music_miniplayer_glass_album_tint",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val miniplayerGlassSpinningArtwork by
        toggle(
            default = false,
            key = "morphe_music_miniplayer_glass_spinning_artwork",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val miniplayerGlassHideProgressBar by
        toggle(
            default = false,
            key = "morphe_music_miniplayer_glass_hide_progress_bar",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val miniplayerGlassCornerRadius by
        number(
            default = 18.0,
            key = "morphe_music_miniplayer_glass_corner_radius",
            takesEffect = TakesEffect.IMMEDIATELY,
            slider = Slider(8.0, 32.0, 1.0, "dp"),
        )
    val miniplayerGlassArtworkPadding by
        number(
            default = 7.0,
            key = "morphe_music_miniplayer_glass_artwork_padding",
            takesEffect = TakesEffect.IMMEDIATELY,
            slider = Slider(4.0, 14.0, 1.0, "dp"),
        )
    val miniplayerGlassBottomSpacing by
        number(
            default = 2.0,
            key = "morphe_music_miniplayer_glass_bottom_spacing",
            takesEffect = TakesEffect.IMMEDIATELY,
            slider = Slider(0.0, 96.0, 2.0, "dp"),
        )
    val changeMiniplayerColor by toggle(default = false, key = "revanced_change_miniplayer_color")
    val changeNavigationBarColor by
        toggle(default = false, key = "revanced_music_change_navigation_bar_color")
    val changePlayerBackgroundColor by
        toggle(default = false, key = "revanced_change_player_background_color")
    val crossfadeEnabled by toggle(
        default = false,
        key = "morphe_music_crossfade_enabled",
        takesEffect = TakesEffect.ON_RESTART,
        icon = PreferenceIcons.icon("morphe_music_crossfade_enabled"),
    )
    val crossfadeCurve by
        choice(
            default = "EQUAL_POWER",
            key = "morphe_music_crossfade_curve",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("morphe_music_crossfade_curve"),
            choices =
                listOf(
                    Choice("EQUAL_POWER", MusicSettingsStrings.crossfadeCurveEqualPower),
                    Choice("EASE_OUT_CUBIC", MusicSettingsStrings.crossfadeCurveEaseOutCubic),
                    Choice("EASE_OUT_QUAD", MusicSettingsStrings.crossfadeCurveEaseOutQuad),
                    Choice("SMOOTHSTEP", MusicSettingsStrings.crossfadeCurveSmoothstep),
                ),
        )
    val crossfadeDuration by
        choice(
            default = "MILLISECONDS_3000",
            key = "morphe_music_crossfade_duration",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("morphe_music_crossfade_duration"),
            choices =
                listOf(
                    Choice(
                        "MILLISECONDS_250",
                        MusicSettingsStrings.crossfadeDurationMilliseconds250,
                    ),
                    Choice(
                        "MILLISECONDS_500",
                        MusicSettingsStrings.crossfadeDurationMilliseconds500,
                    ),
                    Choice(
                        "MILLISECONDS_750",
                        MusicSettingsStrings.crossfadeDurationMilliseconds750,
                    ),
                    Choice(
                        "MILLISECONDS_1000",
                        MusicSettingsStrings.crossfadeDurationMilliseconds1000,
                    ),
                    Choice(
                        "MILLISECONDS_2000",
                        MusicSettingsStrings.crossfadeDurationMilliseconds2000,
                    ),
                    Choice(
                        "MILLISECONDS_3000",
                        MusicSettingsStrings.crossfadeDurationMilliseconds3000,
                    ),
                    Choice(
                        "MILLISECONDS_4000",
                        MusicSettingsStrings.crossfadeDurationMilliseconds4000,
                    ),
                    Choice(
                        "MILLISECONDS_5000",
                        MusicSettingsStrings.crossfadeDurationMilliseconds5000,
                    ),
                    Choice(
                        "MILLISECONDS_6000",
                        MusicSettingsStrings.crossfadeDurationMilliseconds6000,
                    ),
                    Choice(
                        "MILLISECONDS_7000",
                        MusicSettingsStrings.crossfadeDurationMilliseconds7000,
                    ),
                    Choice(
                        "MILLISECONDS_8000",
                        MusicSettingsStrings.crossfadeDurationMilliseconds8000,
                    ),
                    Choice(
                        "MILLISECONDS_9000",
                        MusicSettingsStrings.crossfadeDurationMilliseconds9000,
                    ),
                    Choice(
                        "MILLISECONDS_10000",
                        MusicSettingsStrings.crossfadeDurationMilliseconds10000,
                    ),
                    Choice(
                        "MILLISECONDS_11000",
                        MusicSettingsStrings.crossfadeDurationMilliseconds11000,
                    ),
                    Choice(
                        "MILLISECONDS_12000",
                        MusicSettingsStrings.crossfadeDurationMilliseconds12000,
                    ),
                ),
        )
    val crossfadeOnSkip by
        toggle(
            default = true,
            key = "morphe_music_crossfade_on_skip",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("morphe_music_crossfade_on_skip"),
        )
    val crossfadeOnAutoAdvance by
        toggle(
            default = true,
            key = "morphe_music_crossfade_on_auto_advance",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("morphe_music_crossfade_on_auto_advance"),
        )
    val crossfadeSessionControl by
        toggle(
            default = true,
            key = "morphe_music_crossfade_session_control",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("morphe_music_crossfade_session_control"),
        )
    val fadeOnPauseResume by toggle(
        default = false,
        key = "morphe_music_fade_on_pause_resume",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_music_fade_on_pause_resume"),
    )
    val fadeOnPauseResumeDuration by choice(
        default = "MILLISECONDS_250",
        key = "morphe_music_fade_on_pause_resume_duration",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_music_fade_on_pause_resume_duration"),
        choices = listOf(
            Choice("MILLISECONDS_150", MusicSettingsStrings.crossfadeDurationMilliseconds150),
            Choice("MILLISECONDS_250", MusicSettingsStrings.crossfadeDurationMilliseconds250),
            Choice("MILLISECONDS_400", MusicSettingsStrings.crossfadeDurationMilliseconds400),
            Choice("MILLISECONDS_600", MusicSettingsStrings.crossfadeDurationMilliseconds600),
            Choice("MILLISECONDS_1000", MusicSettingsStrings.crossfadeDurationMilliseconds1000),
        ),
    )
    val crossfadeOnSeek by toggle(
        default = false,
        key = "morphe_music_crossfade_on_seek",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_music_crossfade_on_seek"),
    )
    val crossfadeOnSeekDuration by choice(
        default = "MILLISECONDS_250",
        key = "morphe_music_crossfade_on_seek_duration",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_music_crossfade_on_seek_duration"),
        choices = listOf(
            Choice("MILLISECONDS_150", MusicSettingsStrings.crossfadeDurationMilliseconds150),
            Choice("MILLISECONDS_250", MusicSettingsStrings.crossfadeDurationMilliseconds250),
            Choice("MILLISECONDS_500", MusicSettingsStrings.crossfadeDurationMilliseconds500),
            Choice("MILLISECONDS_750", MusicSettingsStrings.crossfadeDurationMilliseconds750),
            Choice("MILLISECONDS_1000", MusicSettingsStrings.crossfadeDurationMilliseconds1000),
        ),
    )
    val fadeInEnabled by toggle(
        default = false,
        key = "morphe_music_fade_in_enabled",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_music_fade_in_enabled"),
    )
    val fadeInDuration by number(
        default = 3.0,
        key = "morphe_music_fade_in_duration",
        takesEffect = TakesEffect.IMMEDIATELY,
        slider = Slider(1.0, 30.0, 1.0, "s"),
        icon = PreferenceIcons.icon("morphe_music_fade_in_duration"),
    )
    val fadeOutEnabled by toggle(
        default = false,
        key = "morphe_music_fade_out_enabled",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_music_fade_out_enabled"),
    )
    val fadeOutDuration by number(
        default = 3.0,
        key = "morphe_music_fade_out_duration",
        takesEffect = TakesEffect.IMMEDIATELY,
        slider = Slider(1.0, 30.0, 1.0, "s"),
        icon = PreferenceIcons.icon("morphe_music_fade_out_duration"),
    )
    val customPlayerBackgroundColorPrimary by
        color(
            default = 0xFF000000,
            key = "revanced_custom_player_background_color_primary",
        )
    val customPlayerBackgroundColorSecondary by
        color(
            default = 0xFF000000,
            key = "revanced_custom_player_background_color_secondary",
        )
    val changeSeekBarPosition by toggle(default = false, key = "revanced_change_seekbar_position")
    val disableAudioDucking by
        toggle(
            default = false,
            key = "morphe_music_disable_audio_ducking",
            icon = PreferenceIcons.icon("morphe_music_disable_audio_ducking"),
        )
    val casting by
        toggle(
            default = false,
            key = "rvx_music_casting",
            takesEffect = TakesEffect.ON_RESTART,
            icon = PreferenceIcons.icon("rvx_music_casting"),
        )
    val disableMiniplayerGesture by
        toggle(default = false, key = "revanced_disable_miniplayer_gesture")
    val disablePlayerGesture by toggle(default = false, key = "revanced_disable_player_gesture")
    val enableForcedMiniplayer by
        toggle(
            default = true,
            key = "revanced_enable_forced_miniplayer",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val enableSmoothTransitionAnimation by
        toggle(default = true, key = "revanced_enable_smooth_transition_animation")
    val enableSwipeToDismissMiniplayer by
        toggle(default = true, key = "revanced_enable_swipe_to_dismiss_miniplayer")
    val enableThickSeekbar by toggle(default = true, key = "revanced_enable_thick_seekbar")
    val appleMusicArtwork by toggle(default = false, key = "revanced_apple_music_artwork")
    val enableZenMode by
        toggle(
            default = false,
            key = "revanced_enable_zen_mode",
            icon = PreferenceIcons.icon("revanced_enable_zen_mode"),
        )
    val enableZenModePodcast by toggle(default = false, key = "revanced_enable_zen_mode_podcast")
    val hideCommentChannelGuidelines by
        toggle(
            default = true,
            key = "revanced_hide_comment_channel_guidelines",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_comment_channel_guidelines"),
        )
    val hideDoubleTapOverlayFilter by
        toggle(
            default = false,
            key = "revanced_hide_double_tap_overlay_filter",
            icon = PreferenceIcons.icon("revanced_hide_double_tap_overlay_filter"),
        )
    val hideOverlayFilter by
        toggle(
            default = false,
            key = "revanced_hide_overlay_filter",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_overlay_filter"),
        )
    val hidePlayerOverlayFilter by
        toggle(
            default = false,
            key = "revanced_hide_player_overlay_filter",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_player_overlay_filter"),
        )
    val disableNotificationMediaSeekbar by
        toggle(
            default = false,
            key = "revanced_disable_notification_media_seekbar",
            icon = PreferenceIcons.icon("revanced_disable_notification_media_seekbar"),
        )
    val hideNotificationMediaPrevNext by
        toggle(
            default = false,
            key = "revanced_hide_notification_media_prev_next",
            icon = PreferenceIcons.icon("revanced_hide_notification_media_prev_next"),
        )
    val hideCommentTimestampAndEmojiButtons by
        toggle(
            default = false,
            key = "revanced_hide_comment_timestamp_and_emoji_buttons",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_comment_timestamp_and_emoji_buttons"),
        )
    val hideFullscreenShareButton by
        toggle(
            default = false,
            key = "revanced_hide_fullscreen_share_button",
            icon = PreferenceIcons.icon("revanced_hide_action_button_share"),
        )
    val hideLyricsShareButton by
        toggle(
            default = false,
            key = "revanced_hide_lyrics_share_button",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_lyrics_share_button"),
        )
    val hideSongVideoToggle by
        toggle(
            default = false,
            key = "revanced_hide_song_video_toggle",
            icon = PreferenceIcons.icon("revanced_hide_song_video_toggle"),
        )
    val rememberRepeatSate by
        toggle(
            default = true,
            key = "revanced_remember_repeat_state",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_remember_repeat_state"),
        )
    val rememberShuffleSate by
        toggle(
            default = true,
            key = "revanced_remember_shuffle_state",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_flyout_menu_shuffle_play"),
        )
    val alwaysShuffle by
        toggle(
            default = false,
            key = "revanced_always_shuffle",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val restoreOldCommentsPopupPanels by
        toggle(
            default = false,
            key = "revanced_restore_old_comments_popup_panels",
            icon = PreferenceIcons.icon("revanced_hide_action_button_comment"),
        )
    val restoreOldPlayerBackground by
        toggle(default = false, key = "revanced_restore_old_player_background")
    val restoreOldPlayerLayout by
        toggle(default = false, key = "revanced_restore_old_player_layout")
    val crossfadeCurvePreview by note(
        key = "morphe_music_crossfade_curve_preview",
        icon = PreferenceIcons.icon("morphe_music_crossfade_curve_preview"),
    )
    val crossfadeAbout by action(
        key = "morphe_music_crossfade_about",
        icon = PreferenceIcons.icon("morphe_music_crossfade_about"),
    )
    val miniplayerGlassStyle by action(key = "morphe_music_miniplayer_glass_corner_radius_dialog")

    // Playback variants and queue actions.
    val enableAudioVideoSwitch by toggle(
        default = false,
        key = "morphe_music_enable_audio_video_switch",
        icon = PreferenceIcons.icon("morphe_music_enable_audio_video_switch"),
    )
    val autoSongVersion by toggle(
        default = false,
        key = "morphe_music_auto_song_version",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_music_auto_song_version"),
    )
    val fifoAddToQueue by toggle(
        default = false,
        key = "morphe_music_fifo_add_to_queue",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_music_fifo_add_to_queue"),
    )
    val playlistTrackTapAction by choice(
        default = "DEFAULT",
        key = "morphe_music_playlist_track_tap_action",
        takesEffect = TakesEffect.IMMEDIATELY,
        choices = listOf(
            Choice("DEFAULT", MusicSettingsStrings.playlistTrackTapActionEntryDefault),
            Choice("PLAY_SINGLE_TRACK", MusicSettingsStrings.playlistTrackTapActionEntryPlaySingleTrack),
            Choice("ADD_TO_QUEUE", MusicSettingsStrings.playlistTrackTapActionEntryAddToQueue),
        ),
        icon = PreferenceIcons.icon("morphe_music_playlist_track_tap_action"),
    )
    val abRepeat by toggle(
        default = false,
        key = "morphe_music_ab_repeat",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_music_ab_repeat"),
    )
    val playbackSourceInspector by action(
        key = "morphe_music_playback_source_inspector",
        icon = PreferenceIcons.icon("morphe_music_playback_source_inspector"),
    )
}
