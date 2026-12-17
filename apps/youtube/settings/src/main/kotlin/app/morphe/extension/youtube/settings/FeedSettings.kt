// Modified by lavinhoque33, 2026-12-04.

// Modified by lavinhoque33, 2026-12-05.
// Modified by lavin33, 2026-12-04.

package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.Slider
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.note
import app.reseam.patch.settings.number
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

object FeedSettings : SettingsGroup(YouTubeSettingsStrings) {
    val hideAlbumCards by
        toggle(
            default = false,
            key = "revanced_hide_album_card",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_album_card"),
        )
    val hideAutoDubbedLabel by
        toggle(
            default = false,
            key = "morphe_hide_auto_dubbed_label",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_player_flyout_menu_audio_track"),
        )
    val hideChannelButtons by
        toggle(
            default = false,
            key = "morphe_hide_channel_buttons",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("account_switcher_key"),
        )
    val hideFeedCaptionsButton by
        toggle(
            default = false,
            key = "revanced_hide_feed_captions_button",
            icon = PreferenceIcons.icon("captions_key"),
        )
    val hideChipsShelf by
        toggle(
            default = true,
            key = "revanced_hide_chips_shelf",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hideExpandableCard by
        choice(
            default = "HIDE_ALL",
            choices =
                listOf(
                    Choice("SHOW_ALL", YouTubeSettingsStrings.hideExpandableCardShowAll),
                    Choice("HIDE_PRODUCT_ONLY", YouTubeSettingsStrings.hideExpandableCardHideProductOnly),
                    Choice("HIDE_SUMMARY_ONLY", YouTubeSettingsStrings.hideExpandableCardHideSummaryOnly),
                    Choice("HIDE_PRODUCT_AND_SUMMARY", YouTubeSettingsStrings.hideExpandableCardHideProductAndSummary),
                    Choice("HIDE_ALL", YouTubeSettingsStrings.hideExpandableCardHideAll),
                ),
            key = "revanced_hide_expandable_card",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hideExpandableShelf by
        toggle(
            default = true,
            key = "revanced_hide_expandable_shelf",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hideFloatingButton by
        toggle(
            default = false,
            key = "revanced_hide_floating_button",
            icon = PreferenceIcons.icon("revanced_hide_floating_button"),
        )
    val hideImageShelf by
        toggle(
            default = true,
            key = "revanced_hide_image_shelf",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_image_shelf"),
        )
    val hideHypedLabel by
        toggle(
            default = false,
            key = "morphe_hide_hyped_label",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_hype_button"),
        )
    val hideInviteToMessageCard by
        toggle(
            default = true,
            key = "morphe_hide_invite_to_message_card",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hideLatestPosts by
        toggle(
            default = true,
            key = "revanced_hide_latest_posts",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hideLatestVideosButton by
        toggle(
            default = true,
            key = "revanced_hide_latest_videos_button",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hideLiveStreams by
        toggle(
            default = false,
            key = "morphe_hide_live_streams",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hidePremiumExclusiveVideos by toggle(
        default = false, key = "morphe_hide_premium_exclusive_videos",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_hide_premium_exclusive_videos"),
    )

    val hideMembersOnlyVideos by
        toggle(
            default = false,
            key = "morphe_hide_members_only_videos",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_members_shelf"),
        )
    val hideMixPlaylists by
        toggle(
            default = false,
            key = "revanced_hide_mix_playlists",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hideMovieShelf by
        toggle(
            default = false,
            key = "revanced_hide_movie_shelf",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hideNotifyMeButton by
        toggle(
            default = false,
            key = "revanced_hide_notify_me_button",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val postButtonsLayout by
        choice(
            default = "SERVER",
            choices =
                listOf(
                    Choice("SERVER", YouTubeSettingsStrings.postButtonsLayoutServer),
                    Choice("ENFORCED", YouTubeSettingsStrings.postButtonsLayoutEnforced),
                ),
            key = "morphe_post_buttons_layout",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hidePostLikeDislikeButtons by
        toggle(
            default = false,
            key = "morphe_hide_post_like_dislike_buttons",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hidePostDislikeButton by
        toggle(
            default = false,
            key = "morphe_hide_post_dislike_button",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hidePostCommentButton by
        toggle(
            default = false,
            key = "morphe_hide_post_comment_button",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hidePostCommentsPreview by
        toggle(
            default = false,
            key = "morphe_hide_post_comments_preview",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hidePostShareButton by
        toggle(
            default = false,
            key = "morphe_hide_post_share_button",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hidePlayables by
        toggle(
            default = false,
            key = "revanced_hide_playables",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hideFeedSearchBar by
        toggle(
            default = false,
            key = "revanced_hide_feed_search_bar",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hideShowMoreButton by toggle(default = false, key = "revanced_hide_show_more_button")
    val hideSubscribedChannelsBar by
        toggle(default = false, key = "revanced_hide_subscribed_channels_bar")
    val hideSurveys by
        toggle(default = true, key = "revanced_hide_surveys", takesEffect = TakesEffect.IMMEDIATELY)
    val hideTicketShelf by
        toggle(
            default = true,
            key = "revanced_hide_ticket_shelf",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hideVideoRecommendationLabels by
        toggle(
            default = true,
            key = "revanced_hide_video_recommendation_labels",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val hideSectionHeaderInFeed by
        toggle(default = false, key = "revanced_hide_section_header_in_feed")
    val ungroupNotifications by
        toggle(
            default = false,
            key = "morphe_ungroup_notifications",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("notification_key"),
        )
    val disableAutoFeedRefresh by
        toggle(
            default = false,
            key = "morphe_disable_auto_feed_refresh",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("morphe_reload_video"),
        )
    val playbackInFeedsImported by toggle(default = false, key = "morphe_playback_in_feeds_imported")
    val playbackInFeeds by
        choice(
            default = "2",
            choices =
                listOf(
                    Choice("2", YouTubeSettingsStrings.playbackInFeedsEntryAlwaysOn),
                    Choice("1", YouTubeSettingsStrings.playbackInFeedsEntryWifiOnly),
                    Choice("0", YouTubeSettingsStrings.playbackInFeedsEntryOff),
                ),
            key = "morphe_playback_in_feeds",
            icon = PreferenceIcons.icon("revanced_preference_screen_player"),
        )
    val customDpi by
        number(
            default = 0.0,
            key = "morphe_custom_dpi",
            icon = PreferenceIcons.icon("morphe_custom_dpi"),
            slider = Slider(0.0, 1_000.0, 1.0, "dpi"),
        )
    val openChannelOfLiveAvatar by
        toggle(
            default = false,
            key = "morphe_open_channel_of_live_avatar",
            takesEffect = TakesEffect.IMMEDIATELY,
        )

    // Feed shelf and subscriptions channel labels.
    val hideHistoryShelf by toggle(
        default = false,
        key = "revanced_hide_history_shelf",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("revanced_preference_screen_feed"),
    )
    val hideSubscribedChannelsBarNames by toggle(
        default = false,
        key = "revanced_hide_subscribed_channels_bar_names",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("account_switcher_key"),
    )

    // Feed cards and metadata.
    val feedCardLayout by choice(
        default = "DEFAULT",
        choices = listOf(
            Choice("DEFAULT", YouTubeSettingsStrings.morpheFeedCardLayoutEntry0),
            Choice("CLASSIC", YouTubeSettingsStrings.morpheFeedCardLayoutEntry1),
            Choice("CARDS", YouTubeSettingsStrings.morpheFeedCardLayoutEntry2),
            Choice("CARDS_WITH_ACTION_BUTTONS", YouTubeSettingsStrings.morpheFeedCardLayoutEntry3),
        ),
        key = "morphe_feed_card_layout",
        icon = PreferenceIcons.icon("revanced_preference_screen_feed"),
    )
    val feedCardLayoutCornerRadius by number(
        default = 12.0,
        key = "morphe_feed_card_layout_corner_radius",
        slider = Slider(0.0, 28.0, 1.0, "dp"),
        icon = PreferenceIcons.icon("revanced_preference_screen_feed"),
    )
    val feedCardLayoutDynamicColors by toggle(
        default = true, key = "revanced_feed_card_layout_dynamic_colors", takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("revanced_preference_screen_feed"),
    )
    val feedViewCount by toggle(default = false, key = "morphe_feed_view_count",
        icon = PreferenceIcons.icon("revanced_preference_screen_feed"),
    )
    val feedGlassBadges by toggle(default = false, key = "morphe_feed_glass_badges",
        icon = PreferenceIcons.icon("revanced_preference_screen_feed"),
    )
    val feedViewCountPaths by text(default = "", key = "morphe_feed_view_count_paths",
    )
    val hideFeedSubtitleViews by toggle(default = false, key = "morphe_hide_feed_subtitle_views",
        icon = PreferenceIcons.icon("revanced_preference_screen_feed"),
    )
    val hideFeedSubtitleAge by toggle(default = false, key = "morphe_hide_feed_subtitle_age",
        icon = PreferenceIcons.icon("revanced_preference_screen_feed"),
    )
    val homeFeedChannelNames by toggle(default = false, key = "morphe_home_feed_channel_names",
        icon = PreferenceIcons.icon("account_switcher_key"),
    )
    val classicChannelHeader by toggle(default = false, key = "morphe_classic_channel_header",
        icon = PreferenceIcons.icon("morphe_classic_channel_header"),
    )
    val rydFeedLikeCount by toggle(default = false, key = "morphe_ryd_feed_like_count",
        icon = PreferenceIcons.icon("revanced_preference_screen_feed"),
    )
    val rydFeedCountsPosition by choice(
        default = "ABOVE_DURATION", key = "morphe_ryd_feed_counts_position",
        icon = PreferenceIcons.icon("morphe_ryd_feed_counts_position"),
        choices = listOf(
            Choice("ABOVE_DURATION", YouTubeSettingsStrings.morpheRydFeedCountsPositionEntry0),
            Choice("NEXT_TO_VIEW_COUNT", YouTubeSettingsStrings.morpheRydFeedCountsPositionEntry1),
            Choice("MIDDLE_RIGHT", YouTubeSettingsStrings.morpheRydFeedCountsPositionEntry2),
            Choice("TOP_LEFT", YouTubeSettingsStrings.morpheRydFeedCountsPositionEntry3),
        ),
    )

    val rydFeedLikeRatio by toggle(default = false, key = "morphe_ryd_feed_like_ratio",
        icon = PreferenceIcons.icon("revanced_preference_screen_feed"),
    )

    // Watched videos filter.
    val hideWatchedVideos by toggle(
        default = false,
        key = "morphe_hide_watched_videos",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_hide_watched_videos"),
    )
    val watchedVideoPercentage by number(
        default = 90.0,
        key = "morphe_watched_video_percentage",
        slider = Slider(1.0, 100.0, 1.0, "%"),
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_watched_video_percentage"),
    )
    val unwatchedVideosButton by toggle(
        default = false,
        key = "morphe_unwatched_videos_button",
        icon = PreferenceIcons.icon("morphe_unwatched_videos_button"),
    )
    val unwatchedVideosHome by toggle(
        default = true,
        key = "morphe_unwatched_videos_home",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_unwatched_videos_home"),
    )
    val unwatchedVideosSubscriptions by toggle(
        default = true,
        key = "morphe_unwatched_videos_subscriptions",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_unwatched_videos_subscriptions"),
    )
    val unwatchedVideosSearch by toggle(
        default = true,
        key = "morphe_unwatched_videos_search",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_unwatched_videos_search"),
    )
    val unwatchedVideosChannels by toggle(
        default = true,
        key = "morphe_unwatched_videos_channels",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_unwatched_videos_channels"),
    )
    val unwatchedVideosAbout by note(key = "morphe_unwatched_videos_about")
}
