// Modified by lavinhoque33, 2026-12-04.

package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.Slider
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.note
import app.reseam.patch.settings.number
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

object FeedVideoFilterSettings : SettingsGroup(YouTubeSettingsStrings) {
    val hideKeywordContentComments by
        toggle(
            default = false,
            key = "revanced_hide_keyword_content_comments",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_quick_actions_comment_button"),
        )
    val hideKeywordContentHome by
        toggle(
            default = false,
            key = "revanced_hide_keyword_content_home",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_navigation_home_button"),
        )
    val hideKeywordContentSearch by
        toggle(
            default = false,
            key = "revanced_hide_keyword_content_search",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_shorts_shelf_search"),
        )
    val hideKeywordContentSubscriptions by
        toggle(
            default = false,
            key = "revanced_hide_keyword_content_subscriptions",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_hide_navigation_subscriptions_button"),
        )
    val hideKeywordContentPhrases by
        text(
            default = "",
            key = "revanced_hide_keyword_content_phrases",
            takesEffect = TakesEffect.IMMEDIATELY,
            showValue = false,
        )
    val hideKeywordContentUseAndOperator by
        toggle(
            default = false,
            key = "revanced_hide_keyword_content_use_and_operator",
        )
    val hideKeywordContentAbout by note(key = "revanced_hide_keyword_content_about")
    val hideKeywordContentAboutWholeWords by note(key = "revanced_hide_keyword_content_about_whole_words")
    val hideVideoByViewCountsAbout by note(key = "revanced_hide_video_by_view_counts_about")

    val hideVideosByDurationHome by toggle(
        default = false, key = "morphe_hide_videos_by_duration_home",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_hide_videos_by_duration_home"),
    )
    val hideVideosByDurationSearch by toggle(
        default = false, key = "morphe_hide_videos_by_duration_search",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_hide_videos_by_duration_search"),
    )
    val hideVideosByDurationSubscriptions by toggle(
        default = false, key = "morphe_hide_videos_by_duration_subscriptions",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_hide_videos_by_duration_subscriptions"),
    )
    val hideVideosByDurationMinimum by number(
        default = 0.0, key = "morphe_hide_videos_by_duration_minimum",
        slider = Slider(0.0, 1440.0, 1.0), takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_hide_videos_by_duration_minimum"),
    )
    val hideVideosByDurationMaximum by number(
        default = 0.0, key = "morphe_hide_videos_by_duration_maximum",
        slider = Slider(0.0, 1440.0, 1.0), takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("morphe_hide_videos_by_duration_maximum"),
    )
    val hideVideosByDurationAbout by note(key = "morphe_hide_videos_by_duration_about")
}
