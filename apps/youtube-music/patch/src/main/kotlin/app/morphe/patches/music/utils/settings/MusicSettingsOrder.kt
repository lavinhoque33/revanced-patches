// Modified by lavinhoque33, 2026-12-04
// Modified by lavinhoque33, 2026-12-05
// Modified by lavinhoque33, 2026-12-04
package app.morphe.patches.music.utils.settings

import app.morphe.extension.music.settings.AccountSettings
import app.morphe.extension.music.settings.ActionBarSettings
import app.morphe.extension.music.settings.AdsSettings
import app.morphe.extension.music.settings.DiscordSettings
import app.morphe.extension.music.settings.FlyoutMenuSettings
import app.morphe.extension.music.settings.GeneralSettings
import app.morphe.extension.music.settings.JamSettings
import app.morphe.extension.music.settings.LyricsSettings
import app.morphe.extension.music.settings.MiscellaneousSettings
import app.morphe.extension.music.settings.MusicSettingsStrings
import app.morphe.extension.music.settings.NavigationBarSettings
import app.morphe.extension.music.settings.PlayerSettings
import app.morphe.extension.music.settings.ReturnYouTubeDislikeSettings
import app.morphe.extension.music.settings.ScrobblingSettings
import app.morphe.extension.music.settings.SbSettings
import app.morphe.extension.music.settings.VideoSettings
import app.morphe.extension.youtube.settings.VideoEffectsSettings
import app.morphe.extension.shared.settings.RuntimeSettings
import app.morphe.extension.shared.settings.BaseAppSettings
import app.morphe.extension.shared.settings.PatchesUpdateSettings
import app.morphe.extension.shared.settings.TranslationSettings
import app.morphe.extension.shared.settings.SharedSettingsStrings
import app.morphe.extension.shared.settings.YouTubeSharedSettings
import app.reseam.patch.settings.SettingsContribution
import app.reseam.patch.settings.SettingsHostBuilder
import app.reseam.patch.settings.section
import app.reseam.patch.settings.stored

/** Where RVX's settings screen put each row, which the settings host keeps. */
internal val MUSIC_SETTINGS_ORDER: Array<SettingsContribution> = arrayOf(
        section(MusicSettingsPages.general, GeneralSettings.settingsMenuFilterScreen, GeneralSettings.changeStartPage, GeneralSettings.disableDislikeRedirection, BaseAppSettings.disableAutoCaptions, GeneralSettings.enableLandscapeMode, YouTubeSharedSettings.forceOriginalAudio, GeneralSettings.forcePortraitOrientation, GeneralSettings.customFilter, GeneralSettings.customFilterStrings, GeneralSettings.hideCastButton, GeneralSettings.hideHistoryButton, GeneralSettings.hideNotificationButton, GeneralSettings.hideSearchButton, GeneralSettings.hideSoundSearchButton, GeneralSettings.hideVoiceSearchButton, GeneralSettings.removeViewerDiscretionDialog, GeneralSettings.restoreOldStyleLibraryShelf, GeneralSettings.settingsShortcut, GeneralSettings.spoofAppVersionForLyrics, GeneralSettings.spoofAppVersionForLyricsTarget),
        section(MusicSettingsPages.themeSettings, SharedSettingsStrings.sectionRvxSettingsTitle, YouTubeSharedSettings.settingsAccentColor, YouTubeSharedSettings.settingsWinterStyle),
        section(MusicSettingsPages.themeSettings, SharedSettingsStrings.sectionAppThemeTitle, YouTubeSharedSettings.customBrandingName, YouTubeSharedSettings.settingsName, YouTubeSharedSettings.customBrandingIcon, YouTubeSharedSettings.customBrandingSplashIcon, YouTubeSharedSettings.customBrandingSplashAnimationSize, YouTubeSharedSettings.customBrandingApplyToRvxSettings, GeneralSettings.darkTheme, GeneralSettings.darkThemeCustomColor, GeneralSettings.notificationDotColor, GeneralSettings.disableCairoSplashAnimation),
        section(MusicSettingsPages.account, AccountSettings.hideAccountMenu, AccountSettings.hideAccountMenuFilterStrings, AccountSettings.hideAccountMenuEmptyComponent, AccountSettings.hideHandle, AccountSettings.hideTermsContainer),
        section(MusicSettingsPages.actionBar, ActionBarSettings.hideActionButtonLikeDislike, ActionBarSettings.hideActionButtonLyrics, ActionBarSettings.hideActionButtonComment, ActionBarSettings.hideActionButtonAddToPlaylist, ActionBarSettings.hideActionButtonDetails, ActionBarSettings.hideActionButtonShare, ActionBarSettings.hideActionButtonDownload, ActionBarSettings.hideActionButtonRadio, ActionBarSettings.hideActionButtonLiveChatReplay, ActionBarSettings.hideActionButtonSongVideo, ActionBarSettings.hideActionButtonDisabled, ActionBarSettings.replaceActionButtonLike, ActionBarSettings.replaceActionButtonLikeType),
        section(MusicSettingsPages.ads, BaseAppSettings.hideFullscreenAds, AdsSettings.hideGeneralAds, AdsSettings.hideGetPremiumLabel, AdsSettings.hideMusicAds, AdsSettings.hidePaidPromotionLabel, AdsSettings.hidePremiumMenuPromotion, AdsSettings.hidePremiumPromotion, AdsSettings.hidePremiumRenewal, BaseAppSettings.hidePromotionAlertBanner),
        section(
            MusicSettingsPages.feed,
            GeneralSettings.hideAlbumsForYouShelf,
            GeneralSettings.hideAskForMusicShelf,
            GeneralSettings.hidePodcastEpisodeDownloadButton,
            GeneralSettings.hideButtonShelf,
            GeneralSettings.hideCategoryBar,
            GeneralSettings.hideCarouselShelf,
            GeneralSettings.hideHorizontalShelves,
            GeneralSettings.hideKeepListeningShelf,
            GeneralSettings.hideListShelves,
            GeneralSettings.hideLivePerformancesShelf,
            GeneralSettings.hideFloatingButton,
            GeneralSettings.hideNewFromShelf,
            GeneralSettings.hidePlaylistCardShelf,
            GeneralSettings.hideRecapsShelf,
            GeneralSettings.hideSampleShelf,
            GeneralSettings.hideShowsForYouShelf,
            GeneralSettings.hideSpeedDialShelf,
            GeneralSettings.hideYouMayAlsoLikeSection,
            GeneralSettings.hideYourDownloadsShelf,
        ),
        section(MusicSettingsPages.flyout, FlyoutMenuSettings.hideFlyoutMenu3ColumnComponent, FlyoutMenuSettings.hideFlyoutMenuLikeDislike, FlyoutMenuSettings.hideFlyoutMenuAddToQueue, FlyoutMenuSettings.hideFlyoutMenuCaptions, FlyoutMenuSettings.hideFlyoutMenuDeletePlaylist, FlyoutMenuSettings.hideFlyoutMenuDismissQueue, FlyoutMenuSettings.hideFlyoutMenuDontRecommendArtist, FlyoutMenuSettings.hideFlyoutMenuDownload, FlyoutMenuSettings.hideFlyoutMenuEditPlaylist, FlyoutMenuSettings.hideFlyoutMenuGoToAlbum, FlyoutMenuSettings.hideFlyoutMenuGoToArtist, FlyoutMenuSettings.hideFlyoutMenuGoToEpisode, FlyoutMenuSettings.hideFlyoutMenuGoToPodcast, FlyoutMenuSettings.hideFlyoutMenuHelp, FlyoutMenuSettings.hideFlyoutMenuNotInterested, FlyoutMenuSettings.hideFlyoutMenuPinToSpeedDial, FlyoutMenuSettings.hideFlyoutMenuUnpinFromSpeedDial, FlyoutMenuSettings.hideFlyoutMenuTasteMatch, FlyoutMenuSettings.hideFlyoutMenuPlayNext, FlyoutMenuSettings.hideFlyoutMenuQuality, FlyoutMenuSettings.hideFlyoutMenuRemoveFromLibrary, FlyoutMenuSettings.hideFlyoutMenuRemoveFromPlaylist, FlyoutMenuSettings.hideFlyoutMenuReport, FlyoutMenuSettings.hideFlyoutMenuSaveEpisodeForLaterSaveToLibrary, FlyoutMenuSettings.hideFlyoutMenuSaveToPlaylist, FlyoutMenuSettings.hideFlyoutMenuShare, FlyoutMenuSettings.hideFlyoutMenuShufflePlay, FlyoutMenuSettings.hideFlyoutMenuSleepTimer, FlyoutMenuSettings.hideFlyoutMenuStartRadio, FlyoutMenuSettings.hideFlyoutMenuStatsForNerds, FlyoutMenuSettings.hideFlyoutMenuSubscribe, FlyoutMenuSettings.hideFlyoutMenuViewSongCredit, FlyoutMenuSettings.replaceFlyoutMenuDismissQueue, FlyoutMenuSettings.replaceFlyoutMenuDismissQueueContinueWatch, FlyoutMenuSettings.replaceFlyoutMenuReport, FlyoutMenuSettings.replaceFlyoutMenuReportOnlyPlayer),
        section(MusicSettingsPages.lyrics, LyricsSettings.lyricsEnabled, LyricsSettings.lyricsWordSmoothSweep, LyricsSettings.lyricsRelaxScroll, LyricsSettings.lyricsBlurInactive, LyricsSettings.lyricsDuetOppositeSide),
        section(MusicSettingsPages.lyrics, MusicSettingsStrings.sectionMorpheMusicLyricsSourceTitle, LyricsSettings.lyricsSourceDialog, LyricsSettings.lyricsSourceAdvice, LyricsSettings.lyricsTranslationProvidersDialog, LyricsSettings.lyricsTranslationLanguageDialog, LyricsSettings.lyricsRomanizationProvidersDialog, LyricsSettings.lyricsRomanizeLanguageDialog, LyricsSettings.lyricsAllowTransliteration, LyricsSettings.lyricsClearCache),
        section(MusicSettingsPages.lyrics, MusicSettingsStrings.sectionMorpheMusicLyricsSectionDisplayTitle, LyricsSettings.lyricsTextSize, LyricsSettings.lyricsWordSync, LyricsSettings.lyricsSpringScroll, LyricsSettings.lyricsGapDots, LyricsSettings.lyricsFocusSpotlight, LyricsSettings.lyricsLineScale, LyricsSettings.lyricsSplitBackground, LyricsSettings.lyricsShowSection, LyricsSettings.lyricsUseAiSection, LyricsSettings.lyricsHidePlayed, LyricsSettings.lyricsHideUnplayed, LyricsSettings.lyricsHideInfo, LyricsSettings.lyricsForceCapitalize, LyricsSettings.lyricsStripTrailingPunctuation, LyricsSettings.lyricsHanForm, LyricsSettings.lyricsSwapTransRoma, LyricsSettings.lyricsForceCenter),
        section(MusicSettingsPages.lyrics, MusicSettingsStrings.sectionMorpheMusicLyricsSectionPanelTitle, LyricsSettings.lyricsTapToSeek, LyricsSettings.lyricsKeepScreenOn, LyricsSettings.lyricsDynamicBackground, LyricsSettings.lyricsDynamicBackgroundAnimated, LyricsSettings.lyricsShowCopyButton, LyricsSettings.lyricsShowRefreshButton, LyricsSettings.lyricsShowTranslateButton, LyricsSettings.lyricsShowRomanizeButton, LyricsSettings.lyricsShowCurrentButton),
        section(MusicSettingsPages.lyrics, MusicSettingsStrings.sectionMorpheMusicLyricsSectionSyncTitle, LyricsSettings.lyricsOffsetMs, LyricsSettings.lyricsSbMatching, LyricsSettings.lyricsPlayerLive, LyricsSettings.lyricsMiniplayer, LyricsSettings.lyricsMediasession, LyricsSettings.lyricsMiniTrackFormatDialog, LyricsSettings.lyricsMiniEncapsulation, LyricsSettings.lyricsMiniCharLimitDialog, LyricsSettings.lyricsMiniInstrumental, LyricsSettings.lyricsMiniNextOffsetMs),
        section(MusicSettingsPages.lyrics, MusicSettingsStrings.sectionMorpheSettingsMusicLyricsMetadataTitle, LyricsSettings.lyricsCustomRegex, LyricsSettings.lyricsTextFilter, LyricsSettings.lyricsCreditLineRegex),
        section(MusicSettingsPages.lyrics, LyricsSettings.lyricsAbout),
        section(MusicSettingsPages.navigation, NavigationBarSettings.swipeNavigation, NavigationBarSettings.enableCustomNavigationBarColor, NavigationBarSettings.enableCustomNavigationBarColorValue, NavigationBarSettings.hideNavigationHomeButton, NavigationBarSettings.restoreNavigationSamplesTab, NavigationBarSettings.hideNavigationSamplesButton, NavigationBarSettings.hideToolbarSamplesButton, NavigationBarSettings.hideNavigationSearchTab, NavigationBarSettings.hideNavigationExploreButton, NavigationBarSettings.hideNavigationLibraryButton, NavigationBarSettings.showNavigationSettingsButton, NavigationBarSettings.hideNavigationUpgradeButton, NavigationBarSettings.replaceNavigationSamplesButton, NavigationBarSettings.replaceNavigationUpgradeButton, NavigationBarSettings.hideNavigationBar, NavigationBarSettings.hideNavigationLabel, NavigationBarSettings.replaceNavigationButtonAbout, NavigationBarSettings.navigationBarGlass, NavigationBarSettings.navigationBarGlassLight, NavigationBarSettings.navigationBarGlassBlur, NavigationBarSettings.navigationBarGlassAlbumTint, NavigationBarSettings.navigationBarGlassHideIndicator, NavigationBarSettings.navigationBarGlassSize, NavigationBarSettings.navigationBarGlassFullWidth, NavigationBarSettings.navigationBarGlassRound),
        section(MusicSettingsPages.player, PlayerSettings.changePlayerBackgroundColor, PlayerSettings.customPlayerBackgroundColorPrimary, PlayerSettings.customPlayerBackgroundColorSecondary, PlayerSettings.changeSeekBarPosition, PlayerSettings.disableAudioDucking, PlayerSettings.disableMiniplayerGesture, PlayerSettings.disablePlayerGesture, BaseAppSettings.enableCommentsScrollTop, PlayerSettings.enableThickSeekbar, PlayerSettings.enableZenMode, PlayerSettings.enableZenModePodcast, PlayerSettings.hideCommentChannelGuidelines, PlayerSettings.hideDoubleTapOverlayFilter, PlayerSettings.hideOverlayFilter, PlayerSettings.hidePlayerOverlayFilter, PlayerSettings.disableNotificationMediaSeekbar, PlayerSettings.hideNotificationMediaPrevNext, PlayerSettings.hideCommentTimestampAndEmojiButtons, BaseAppSettings.hideCommentsInformationButton, PlayerSettings.hideLyricsShareButton, PlayerSettings.hideFullscreenShareButton, PlayerSettings.hideSongVideoToggle, PlayerSettings.rememberRepeatSate, PlayerSettings.rememberShuffleSate, YouTubeSharedSettings.skipSilence, YouTubeSharedSettings.skipSilenceMinimumPause, PlayerSettings.playbackSourceInspector, PlayerSettings.casting),
        section(
            MusicSettingsPages.crossfade,
            PlayerSettings.crossfadeEnabled,
            PlayerSettings.crossfadeCurve,
            PlayerSettings.crossfadeCurvePreview,
            PlayerSettings.crossfadeDuration,
            PlayerSettings.crossfadeOnSkip,
            PlayerSettings.crossfadeOnAutoAdvance,
            PlayerSettings.crossfadeSessionControl,
            PlayerSettings.fadeOnPauseResume,
            PlayerSettings.fadeOnPauseResumeDuration,
            PlayerSettings.crossfadeOnSeek,
            PlayerSettings.crossfadeOnSeekDuration,
            PlayerSettings.crossfadeAbout,
        ),
        section(
            MusicSettingsPages.miniplayer,
            PlayerSettings.addMiniplayerNextButton,
            PlayerSettings.addMiniplayerPreviousButton,
            PlayerSettings.changeMiniplayerColor,
            PlayerSettings.changeNavigationBarColor,
            PlayerSettings.enableForcedMiniplayer,
            PlayerSettings.enableSwipeToDismissMiniplayer,
            PlayerSettings.miniplayerGlass,
            PlayerSettings.miniplayerGlassMergeNavigationBar,
            PlayerSettings.miniplayerGlassStyle,
            PlayerSettings.miniplayerGlassBlur,
            PlayerSettings.miniplayerGlassLight,
            PlayerSettings.miniplayerGlassAlbumTint,
            PlayerSettings.miniplayerGlassSpinningArtwork,
            PlayerSettings.miniplayerGlassHideProgressBar,
        ),
        section(MusicSettingsPages.jam, JamSettings.jamEnabled, JamSettings.jamDownload, JamSettings.jamControls, JamSettings.jamCompanionPackage),
        section(
            MusicSettingsPages.fade,
            PlayerSettings.fadeInEnabled,
            PlayerSettings.fadeInDuration,
            PlayerSettings.fadeOutEnabled,
            PlayerSettings.fadeOutDuration,
        ),
        section(
            MusicSettingsPages.video,
            BaseAppSettings.disableDrcAudio,
            BaseAppSettings.enableOpusCodec,
            VideoSettings.rememberPlaybackSpeedLastSelected,
            VideoSettings.customPlaybackSpeeds,
            VideoSettings.rememberPlaybackSpeedLastSelectedToast,
            VideoSettings.rememberVideoQualityLastSelected,
            VideoSettings.rememberVideoQualityLastSelectedToast,
            VideoEffectsSettings.videoEffectDialog,
            VideoEffectsSettings.videoEffectsCustomEditor,
            VideoSettings.videoEffectMenu,
        ),
        section(MusicSettingsPages.returnYoutubeDislike, ReturnYouTubeDislikeSettings.rydEnabled, ReturnYouTubeDislikeSettings.rydDislikePercentage, ReturnYouTubeDislikeSettings.rydCompactLayout, ReturnYouTubeDislikeSettings.rydEstimatedLike, ReturnYouTubeDislikeSettings.rydToastOnConnectionError),
        section(MusicSettingsPages.returnYoutubeDislike, MusicSettingsStrings.sectionMorpheMusicCrossfadeAboutTitle, ReturnYouTubeDislikeSettings.rydAttribution),
        section(MusicSettingsPages.returnYoutubeUsername, BaseAppSettings.returnYoutubeUsernameEnabled, BaseAppSettings.returnYoutubeUsernameDisplayFormat, BaseAppSettings.returnYoutubeUsernameYoutubeDataApiV3DeveloperKey, BaseAppSettings.returnYoutubeUsernameYoutubeDataApiV3About),
        section(MusicSettingsPages.sponsorBlock, SbSettings.sbEnabled, SbSettings.sbToastOnSkip, SbSettings.sbToastOnConnectionError, SbSettings.sbApiUrl),
        section(MusicSettingsPages.sponsorBlock, MusicSettingsStrings.sectionRevancedSbDiffSegments, SbSettings.sbCategorySponsorColor, SbSettings.sbCategorySelfPromoColor, SbSettings.sbCategoryInteractionColor, SbSettings.sbCategoryIntroColor, SbSettings.sbCategoryOutroColor, SbSettings.sbCategoryPreviewColor, SbSettings.sbCategoryHookColor, SbSettings.sbCategoryFillerColor, SbSettings.sbCategoryMusicOfftopicColor),
        section(MusicSettingsPages.sponsorBlock, MusicSettingsStrings.sectionMorpheMusicCrossfadeAboutTitle, SbSettings.sbAboutApi),
        section(MusicSettingsPages.scrobbling, MusicSettingsStrings.sectionMorpheMusicListenbrainzTitle, ScrobblingSettings.listenbrainzEnabled, ScrobblingSettings.listenbrainzAccount, ScrobblingSettings.listenbrainzNowPlaying, ScrobblingSettings.listenbrainzMinSongDuration, ScrobblingSettings.listenbrainzDelayPercent, ScrobblingSettings.listenbrainzDelaySeconds),
        section(MusicSettingsPages.scrobbling, MusicSettingsStrings.sectionMorpheMusicLastfmTitle, ScrobblingSettings.lastfmEnabled, ScrobblingSettings.lastfmAccount, ScrobblingSettings.lastfmNowPlaying, ScrobblingSettings.lastfmLoveOnLike, ScrobblingSettings.lastfmMinSongDuration, ScrobblingSettings.lastfmDelayPercent, ScrobblingSettings.lastfmDelaySeconds),
        section(MusicSettingsPages.scrobbling, MusicSettingsStrings.sectionMorpheSettingsMusicScrobblingMetadataTitle, ScrobblingSettings.scrobblingMetadataCleanup, ScrobblingSettings.scrobblingCustomRegex, ScrobblingSettings.scrobblingParseTitle, ScrobblingSettings.scrobblingGuessAlbum),
        section(MusicSettingsPages.scrobbling, MusicSettingsStrings.sectionMorpheMusicCrossfadeAboutTitle, ScrobblingSettings.scrobblingAbout),
        section(
            MusicSettingsPages.misc, RuntimeSettings.runtimeStatus, YouTubeSharedSettings.settingsNewIndicatorDays,
            BaseAppSettings.settingsSearchHistory, BaseAppSettings.showSliderSummaries,
            YouTubeSharedSettings.appRefreshRateDialog, BaseAppSettings.bypassImageRegionRestrictions,
            MiscellaneousSettings.changeShareSheet, BaseAppSettings.disableQuicProtocol,
            MiscellaneousSettings.disableMusicVideoInAlbum, MiscellaneousSettings.disableMusicVideoInAlbumRedirectType,
            YouTubeSharedSettings.potokenProvider, YouTubeSharedSettings.spoofVideoStreams,
            MiscellaneousSettings.spoofVideoStreamsClientType, YouTubeSharedSettings.spoofVideoStreamsSignInAndroidVrAbout,
            YouTubeSharedSettings.spoofVideoStreamsSignInMwebAbout, MiscellaneousSettings.downloadMethodSelector,
            MiscellaneousSettings.downloadQuality, MiscellaneousSettings.downloadVideoQuality,
            MiscellaneousSettings.externalDownloaderActionButton, MiscellaneousSettings.externalDownloaderPackageNameDialog,
            MiscellaneousSettings.externalDownloaderFlyoutMenu, MiscellaneousSettings.downloadedCheckmarks,
            MiscellaneousSettings.startDownloadedInAudio, MiscellaneousSettings.openDownloads,
            MiscellaneousSettings.androidAutoDownloadedPlaylists,
            MiscellaneousSettings.exportDeviceFiles, MiscellaneousSettings.streamDownloads, BaseAppSettings.debug,
            BaseAppSettings.debugProtobuffer, BaseAppSettings.debugSpannable, MiscellaneousSettings.debugExportLogsToFile,
            YouTubeSharedSettings.sanitizeSharingLinks,
            YouTubeSharedSettings.replaceMusicLinksWithYoutube, BaseAppSettings.watchHistoryType,
            BaseAppSettings.defaultAppSettings, BaseAppSettings.gmsCoreSettings, BaseAppSettings.gmsShowDialog,
            TranslationSettings.translations,
            PatchesUpdateSettings.patchesUpdateNotice, PatchesUpdateSettings.patchesUpdateCheck,
            MiscellaneousSettings.appInfo,
        ),
        section(MusicSettingsPages.discordRpc, DiscordSettings.discordRpcEnabled, DiscordSettings.discordRpcAccount),
        section(MusicSettingsPages.discordRpc, MusicSettingsStrings.sectionMorpheMusicDiscordRpcDisplayTitle, DiscordSettings.discordRpcShowTimestamps, DiscordSettings.discordRpcShowAlbum, DiscordSettings.discordRpcShowButtons, DiscordSettings.discordRpcHideWhenPaused, DiscordSettings.discordRpcMetadataCleanup),
        section(MusicSettingsPages.discordRpc, MusicSettingsStrings.sectionMorpheMusicDiscordRpcTextTitle, DiscordSettings.discordRpcActivityName, DiscordSettings.discordRpcDetailsTemplate, DiscordSettings.discordRpcStateTemplate, DiscordSettings.discordRpcButtonLabel),
        section(MusicSettingsPages.discordRpc, MusicSettingsStrings.sectionMorpheMusicCrossfadeAboutTitle, DiscordSettings.discordRpcAbout),
        stored(GeneralSettings.settingsMenuFilterStrings, LyricsSettings.lyricsMiniTrackFormat, LyricsSettings.lyricsMiniArtistMinMs, LyricsSettings.lyricsMiniArtistMaxMs, LyricsSettings.lyricsMiniCharLimit, LyricsSettings.lyricsMiniArtistCharLimit, LyricsSettings.lyricsMiniFullWidthMultiplier),
)

/** The page rows RVX put among a parent page's settings, after the setting each follows. */
internal fun SettingsHostBuilder.placePagesLikeRvx() {
    place(MusicSettingsPages.crossfade, after = YouTubeSharedSettings.skipSilenceMinimumPause)
    place(MusicSettingsPages.miniplayer, after = YouTubeSharedSettings.skipSilenceMinimumPause)
    place(MusicSettingsPages.jam, after = YouTubeSharedSettings.skipSilenceMinimumPause)
    place(MusicSettingsPages.fade, after = YouTubeSharedSettings.skipSilenceMinimumPause)
}
