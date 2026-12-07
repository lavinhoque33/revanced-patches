// Modified by lavinhoque33, 2026-12-04.

package app.morphe.extension.youtube.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.Verbatim
import app.reseam.patch.settings.action
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

object GeneralOverrideButtonsSettings : SettingsGroup(YouTubeSettingsStrings) {
    val overridePlaylistDownloadButton by
        toggle(
            default = false,
            key = "revanced_override_playlist_download_button",
            icon = PreferenceIcons.icon("revanced_overlay_button_play_all"),
        )
    val overridePlayNextInQueue by
        toggle(
            default = false,
            key = "revanced_override_play_next_in_queue",
            icon = PreferenceIcons.icon("revanced_override_play_next_in_queue"),
        )
    val overrideVideoDownloadButton by
        toggle(
            default = false,
            key = "revanced_override_video_download_button",
            icon = PreferenceIcons.icon("revanced_preference_screen_video"),
        )
    val overrideVideoDownloadButtonQueueManager by
        toggle(
            default = false,
            key = "revanced_override_video_download_button_queue_manager",
            icon = PreferenceIcons.icon("revanced_override_play_next_in_queue"),
        )
    val feedDownloadFlyoutButton by
        toggle(
            default = true,
            key = "morphe_feed_download_flyout_button",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_in_app_downloader"),
        )
    val externalDownloaderQuickMenu by
        toggle(
            default = false,
            key = "morphe_external_downloader_quick_menu",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("morphe_external_downloader_quick_menu"),
        )
    val inAppDownloader by
        toggle(
            default = false,
            key = "revanced_in_app_downloader",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_in_app_downloader"),
        )
    val replaceDownloadsPage by
        toggle(
            default = false,
            key = "revanced_replace_downloads_page",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_in_app_downloader"),
        )
    val showOfflineLibraryButton by
        toggle(
            default = true,
            key = "revanced_show_offline_library_button",
            icon = PreferenceIcons.icon("revanced_in_app_downloader"),
        )
    val offlineLibrarySort by
        text(
            default = "NEWEST",
            key = "revanced_offline_library_sort",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val offlineUseYoutubePlayer by
        toggle(
            default = true,
            key = "revanced_offline_use_youtube_player",
            takesEffect = TakesEffect.IMMEDIATELY,
            icon = PreferenceIcons.icon("revanced_offline_use_youtube_player"),
        )
    val offlineAspectMode by text(default = "FIT", key = "revanced_offline_aspect_mode")
    val offlineRemainingTime by toggle(default = false, key = "revanced_offline_remaining_time")
    val offlineSubtitlesInclude by toggle(default = false, key = "revanced_offline_subtitles_include")
    val offlineSponsorblockInclude by toggle(default = false, key = "revanced_offline_sponsorblock_include")
    val offlineVoiceOverInclude by toggle(default = false, key = "revanced_offline_voice_over_include")
    val offlineSubtitlesLanguages by text(default = "", key = "revanced_offline_subtitles_languages")
    val offlineSubtitlesFormat by text(default = "srt", key = "revanced_offline_subtitles_format")
    val offlineSubtitlesStyle by text(
        default = "1,0,0,60,1,,v2,50,0,#FFFFFF",
        key = "revanced_offline_subtitles_style",
    )
    val offlineCodecH264 by offlineToggle("revanced_offline_codec_h264", true)
    val offlineCodecVp9 by offlineToggle("revanced_offline_codec_vp9", true)
    val offlineCodecAv1 by offlineToggle("revanced_offline_codec_av1", true)
    val offlineAudioOpus by offlineToggle("revanced_offline_audio_opus", true)
    val offlineAudioAac by offlineToggle("revanced_offline_audio_aac", true)
    val offlineShowFormatIds by offlineToggle("revanced_offline_show_format_ids", false)
    val offlineShowOptionIcons by offlineToggle("revanced_offline_show_option_icons", false)

    private val downloadHeights = listOf(144, 240, 360, 480, 720, 1080, 1440, 2160, 4320).map { height ->
        val label = when (height) {
            2160 -> "2160p (4K)"
            4320 -> "4320p (8K)"
            else -> "${height}p"
        }
        Choice(height.toString(), Verbatim(label))
    }
    val offlineMinHeight by choice(
        default = "144",
        choices = downloadHeights,
        key = "revanced_offline_min_height",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("revanced_offline_min_height"),
    )
    val offlineMaxHeight by choice(
        default = "4320",
        choices = downloadHeights,
        key = "revanced_offline_max_height",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = PreferenceIcons.icon("revanced_offline_max_height"),
    )
    val offlineVideoFolder by offlineFolder("revanced_offline_video_folder", "RVX/Video")
    val offlineAudioFolder by offlineFolder("revanced_offline_audio_folder", "RVX/Audio")
    val offlineThumbnailFolder by offlineFolder("revanced_offline_thumbnail_folder", "RVX/Thumbnails")
    val offlineSaveThumbnail by offlineToggle("revanced_offline_save_thumbnail", false)
    val offlineFileNameVideoId by offlineToggle("revanced_offline_file_name_video_id", true)
    val markDownloadsAsWatched by offlineToggle("morphe_mark_downloads_as_watched", false)

    private fun offlineToggle(key: String, default: Boolean) =
        toggle(default = default, key = key, takesEffect = TakesEffect.IMMEDIATELY, icon = PreferenceIcons.icon(key))

    private fun offlineFolder(key: String, default: String) =
        text(default = default, key = key, takesEffect = TakesEffect.IMMEDIATELY, icon = PreferenceIcons.icon(key))
    val externalDownloaderPackageNamePlaylist by
        text(
            default = "com.deniscerri.ytdl",
            key = "revanced_external_downloader_package_name_playlist",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val externalDownloaderPackageNameVideo by
        text(
            default = "com.deniscerri.ytdl",
            key = "revanced_external_downloader_package_name_video",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val externalDownloaderPackageNameVideoLongPress by
        text(
            default = "com.maheshtechnicals.sealplus",
            key = "revanced_external_downloader_package_name_video_long_press",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val overrideYoutubeMusicButtons by
        toggle(
            default = false,
            key = "morphe_override_youtube_music_buttons",
            icon = PreferenceIcons.icon("revanced_hide_player_youtube_music_button"),
        )
    val morpheMusicPackageName by
        text(
            default = "anddea.youtube.music",
            key = "morphe_music_package_name",
            showValue = false,
        )
    val openOfflineLibrary by action(
        key = "revanced_open_offline_library",
        icon = PreferenceIcons.icon("revanced_in_app_downloader"),
    )
    val externalDownloaderPackageNamePlaylistDialog by action(
        key = "revanced_external_downloader_package_name_playlist_dialog",
        icon = PreferenceIcons.icon("revanced_overlay_button_play_all"),
    )
    val externalDownloaderPackageNameVideoDialog by action(
        key = "revanced_external_downloader_package_name_video_dialog",
        icon = PreferenceIcons.icon("revanced_in_app_downloader"),
    )
    val externalDownloaderPackageNameVideoLongPressDialog by
        action(key = "revanced_external_downloader_package_name_video_long_press_dialog")
}
