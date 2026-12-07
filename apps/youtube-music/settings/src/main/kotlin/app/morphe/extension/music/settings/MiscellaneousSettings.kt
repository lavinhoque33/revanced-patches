// Modified by lavinhoque33, 2026-12-04.

package app.morphe.extension.music.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.action
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

object MiscellaneousSettings : SettingsGroup(MusicSettingsStrings) {
    val spoofVideoStreamsClientType by
        choice(
            default = "VISIONOS_1_02",
            key = "morphe_spoof_video_streams_client_type",
            choices =
                listOf(
                    Choice(
                        "ANDROID_MUSIC_NO_SDK",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeAndroidMusicNoSdk,
                    ),
                    Choice(
                        "ANDROID_MUSIC_REEL",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeAndroidMusicReel,
                    ),
                    Choice(
                        "ANDROID_VR_SABR",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeAndroidVrSabr,
                    ),
                    Choice(
                        "ANDROID_VR_DASH",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeAndroidVrDash,
                    ),
                    Choice(
                        "ANDROID_VR_EXPERIMENTAL",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeAndroidVrExperimental,
                    ),
                    Choice(
                        "ANDROID_XR_SABR",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeAndroidXrSabr,
                    ),
                    Choice(
                        "ANDROID_XR_DASH",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeAndroidXrDash,
                    ),
                    Choice(
                        "ANDROID_XR_EXPERIMENTAL",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeAndroidXrExperimental,
                    ),
                    Choice(
                        "ANDROID_CREATOR",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeAndroidCreator,
                    ),
                    Choice("TV_SABR", MusicSettingsStrings.spoofVideoStreamsClientTypeTvSabr),
                    Choice(
                        "TV_SABR_WII_U",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeTvSabrWiiU,
                    ),
                    Choice("TV_DASH", MusicSettingsStrings.spoofVideoStreamsClientTypeTvDash),
                    Choice("TV_SIMPLY", MusicSettingsStrings.spoofVideoStreamsClientTypeTvSimply),
                    Choice("MWEB", MusicSettingsStrings.spoofVideoStreamsClientTypeMweb),
                    Choice(
                        "VISIONOS_1_03",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeVisionos103,
                    ),
                    Choice(
                        "VISIONOS_1_02",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeVisionos102,
                    ),
                    Choice(
                        "VISIONOS_1_06",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeVisionos106,
                    ),
                    Choice(
                        "VISIONOS_1_06_AV1",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeVisionos106Av1,
                    ),
                    Choice("ANDROID", MusicSettingsStrings.spoofVideoStreamsClientTypeAndroid),
                    Choice(
                        "GET_CHANNEL_FROM_ID",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeGetChannelFromId,
                    ),
                    Choice(
                        "SAVE_TO_WATCH_LATER",
                        MusicSettingsStrings.spoofVideoStreamsClientTypeSaveToWatchLater,
                    ),
                ),
        )
    val changeShareSheet by
        toggle(
            default = false,
            key = "revanced_change_share_sheet",
            icon = PreferenceIcons.icon("revanced_hide_action_button_share"),
        )
    // Album playback variants.
    val playAlbumSongs by toggle(
        default = false,
        key = "morphe_music_play_album_songs",
        icon = PreferenceIcons.icon("morphe_music_play_album_songs"),
    )
    val disableMusicVideoInAlbum by
        toggle(
            default = false,
            key = "revanced_disable_music_video_in_album",
            icon = PreferenceIcons.icon("revanced_disable_music_video_in_album"),
        )
    val disableMusicVideoInAlbumRedirectType by
        choice(
            default = "REDIRECT",
            key = "revanced_disable_music_video_in_album_redirect_type",
            choices =
                listOf(
                    Choice(
                        "REDIRECT",
                        MusicSettingsStrings.disableMusicVideoInAlbumRedirectTypeRedirect,
                    ),
                    Choice(
                        "ON_CLICK",
                        MusicSettingsStrings.disableMusicVideoInAlbumRedirectTypeOnClick,
                    ),
                    Choice(
                        "ON_LONG_CLICK",
                        MusicSettingsStrings.disableMusicVideoInAlbumRedirectTypeOnLongClick,
                    ),
                ),
        )
    val externalDownloaderActionButton by
        toggle(
            default = false,
            key = "revanced_external_downloader_action",
            icon = PreferenceIcons.icon("settings_header_downloads_and_storage"),
        )
    val externalDownloaderFlyoutMenu by
        toggle(default = false, key = "revanced_external_downloader_flyout_menu")
    val externalDownloaderPackageName by
        text(
            default = "com.deniscerri.ytdl",
            key = "revanced_external_downloader_package_name",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val downloadMethod by choice(
        key = "morphe_music_download_method",
        default = "STREAM",
        choices = listOf(
            Choice("STREAM", MusicSettingsStrings.morpheMusicDownloadMethodEntryStream),
            Choice("DEVICE_FILES", MusicSettingsStrings.morpheMusicDownloadMethodEntryDeviceFiles),
            Choice("DELEGATED", MusicSettingsStrings.morpheMusicDownloadMethodEntryDelegated),
        ),
        takesEffect = TakesEffect.IMMEDIATELY,
    )
    val downloadMethodSelector by action(
        key = "morphe_music_download_method_selector",
        icon = PreferenceIcons.icon("morphe_music_download_method_selector"),
    )
    val androidAutoDownloadedPlaylists by toggle(
        default = true,
        key = "morphe_music_android_auto_downloaded_playlists",
        icon = PreferenceIcons.icon("morphe_music_android_auto_downloaded_playlists"),
        takesEffect = TakesEffect.IMMEDIATELY,
    )
    val downloadQuality by choice(
        key = "morphe_music_download_quality",
        default = "HIGHEST",
        choices = listOf(
            Choice("HIGHEST", MusicSettingsStrings.morpheMusicDownloadQualityHighest),
            Choice("HIGH", MusicSettingsStrings.morpheMusicDownloadQualityHigh),
            Choice("NORMAL", MusicSettingsStrings.morpheMusicDownloadQualityNormal),
            Choice("LOW", MusicSettingsStrings.morpheMusicDownloadQualityLow),
        ),
        icon = PreferenceIcons.icon("settings_header_downloads_and_storage"),
        takesEffect = TakesEffect.IMMEDIATELY,
    )
    val downloadVideoQuality by choice(
        key = "morphe_music_download_video_quality",
        default = "MEDIUM",
        choices = listOf(
            Choice("LOW", MusicSettingsStrings.morpheMusicDownloadVideoQualityLow),
            Choice("MEDIUM", MusicSettingsStrings.morpheMusicDownloadVideoQualityMedium),
            Choice("MEDIUM_HIGH", MusicSettingsStrings.morpheMusicDownloadVideoQualityMediumHigh),
            Choice("HIGH", MusicSettingsStrings.morpheMusicDownloadVideoQualityHigh),
            Choice("FULL_HD", MusicSettingsStrings.morpheMusicDownloadVideoQualityFullHd),
        ),
        icon = PreferenceIcons.icon("settings_header_downloads_and_storage"),
        takesEffect = TakesEffect.IMMEDIATELY,
    )
    val downloadedCheckmarks by toggle(
        key = "morphe_music_downloaded_checkmarks",
        default = true,
        icon = PreferenceIcons.icon("settings_header_downloads_and_storage"),
        takesEffect = TakesEffect.IMMEDIATELY,
    )
    val startDownloadedInAudio by toggle(
        key = "morphe_music_start_downloaded_in_audio",
        default = true,
        icon = PreferenceIcons.icon("settings_header_downloads_and_storage"),
        takesEffect = TakesEffect.IMMEDIATELY,
    )
    val openDownloads by action(
        key = "morphe_music_open_downloads",
        icon = PreferenceIcons.icon("settings_header_downloads_and_storage"),
    )
    val exportDeviceFiles by action(
        key = "morphe_music_export_device_files",
        icon = PreferenceIcons.icon("settings_header_downloads_and_storage"),
    )
    val streamDownloads by action(
        key = "morphe_music_stream_downloads",
        icon = PreferenceIcons.icon("settings_header_downloads_and_storage"),
    )
    val downloadMethodMigrated by toggle(
        key = "morphe_music_download_method_migrated",
        default = false,
        takesEffect = TakesEffect.IMMEDIATELY,
    )

    val downloadsSort by
        text(
            default = "ARTIST",
            key = "morphe_music_downloads_sort",
            takesEffect = TakesEffect.IMMEDIATELY,
        )
    val debugExportLogsToFile by action(
        key = "revanced_debug_export_logs_to_file",
        icon = PreferenceIcons.icon("revanced_debug_export_logs_to_file"),
    )
    val appInfo by action(key = "revanced_app_info")
    val externalDownloaderPackageNameDialog by action(key = "revanced_external_downloader_package_name_dialog")
}
