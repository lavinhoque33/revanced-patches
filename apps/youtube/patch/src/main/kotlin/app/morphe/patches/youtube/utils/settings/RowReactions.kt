// Modified by lavinhoque33, 2026-12-05.
// Modified by lavin33, 2026-12-04.

package app.morphe.patches.youtube.utils.settings

import app.morphe.extension.shared.patches.bindings.PoTokenProviderPatch
import app.morphe.extension.shared.settings.BaseAppSettings
import app.morphe.extension.shared.settings.YouTubeSharedSettings
import app.morphe.extension.shared.settings.preference.bindings.MwebSignInDialog
import app.morphe.extension.shared.settings.preference.bindings.OAuth2SignInDialog
import app.morphe.extension.shared.settings.preference.bindings.PatchInformation
import app.morphe.extension.youtube.settings.preference.bindings.ConfirmChanges
import app.morphe.extension.youtube.settings.preference.bindings.HoldGestureDialogs
import app.morphe.extension.youtube.patches.bindings.CastingPatch
import app.morphe.extension.youtube.patches.utils.bindings.ReturnYouTubeDislikePatch
import app.morphe.extension.youtube.returnyoutubedislike.bindings.ReturnYouTubeDislike
import app.morphe.extension.youtube.settings.AisListSettings
import app.morphe.extension.youtube.settings.AlternativeThumbnailsSettings
import app.morphe.extension.youtube.settings.CaptionsSettings
import app.morphe.extension.youtube.settings.CoreSettings
import app.morphe.extension.youtube.settings.FeedSettings
import app.morphe.extension.youtube.settings.FeedVideoActionsSettings
import app.morphe.extension.youtube.settings.GeminiSettings
import app.morphe.extension.youtube.settings.GeneralNavigationBarSettings
import app.morphe.extension.youtube.settings.GeneralOverrideButtonsSettings
import app.morphe.extension.youtube.settings.GeneralSettings
import app.morphe.extension.youtube.settings.GeneralSnackBarSettings
import app.morphe.extension.youtube.settings.GeneralToolbarSettings
import app.morphe.extension.youtube.settings.LiveChatTranslationSettings
import app.morphe.extension.youtube.settings.MiscellaneousSettings
import app.morphe.extension.youtube.settings.PlayerActionButtonsSettings
import app.morphe.extension.youtube.settings.PlayerAmbientModeSettings
import app.morphe.extension.youtube.settings.PlayerButtonsSettings
import app.morphe.extension.youtube.settings.PlayerCommentsSettings
import app.morphe.extension.youtube.settings.PlayerFullscreenSettings
import app.morphe.extension.youtube.settings.PlayerMiniplayerSettings
import app.morphe.extension.youtube.settings.PlayerSeekbarSettings
import app.morphe.extension.youtube.settings.PlayerSettings
import app.morphe.extension.youtube.settings.ReturnYouTubeDislikeSettings
import app.morphe.extension.youtube.settings.SbSettings
import app.morphe.extension.youtube.settings.ShortsExperimentalFlagsSettings
import app.morphe.extension.youtube.settings.CastingSettings
import app.morphe.extension.youtube.settings.HoldGestureSettings
import app.morphe.extension.youtube.settings.SwipeControlsSettings
import app.morphe.extension.youtube.settings.VideoCodecSettings
import app.morphe.extension.youtube.settings.VideoEffectsSettings
import app.morphe.extension.youtube.settings.VideoPlaybackSpeedSettings
import app.morphe.extension.youtube.settings.VideoQualitySettings
import app.morphe.extension.youtube.settings.VoiceOverTranslationGoogleSettings
import app.morphe.extension.youtube.settings.VoiceOverTranslationYandexSettings
import app.morphe.extension.youtube.settings.preference.bindings.CaptionLanguageDialog
import app.morphe.extension.youtube.settings.preference.bindings.GlassNavigationBarSizeDialog
import app.morphe.extension.youtube.settings.preference.bindings.GuidelinesPopup
import app.morphe.extension.youtube.settings.preference.bindings.NavigationBarOrderDialog
import app.morphe.extension.youtube.settings.preference.bindings.ToolbarButtonOrderPreference
import app.morphe.extension.youtube.settings.preference.bindings.PlaybackListDialog
import app.morphe.extension.youtube.settings.preference.bindings.PlaylistDownloaders
import app.morphe.extension.youtube.settings.preference.bindings.VideoDownloaders
import app.morphe.extension.youtube.settings.preference.bindings.VideoEffectCustomEffectsDialog
import app.morphe.extension.youtube.settings.preference.bindings.VideoEffectListDialog
import app.morphe.extension.youtube.settings.preference.bindings.VideoLongPressDownloaders
import app.morphe.extension.youtube.settings.preference.bindings.VotOAuthDialog
import app.morphe.extension.youtube.settings.preference.bindings.VotOpenRouterModelDialog
import app.morphe.extension.youtube.sponsorblock.bindings.SponsorBlockSettings
import app.morphe.extension.youtube.sponsorblock.ui.bindings.SponsorBlockImportExportDialog
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onChange
import app.reseam.patch.settings.onEnabled
import app.reseam.patch.settings.onSummary
import app.reseam.patch.settings.onValidate

/** The summaries, checks and follow-ups that RVX's own preference rows had. */
internal fun reactLikeRvxRows() {
    onSummary(MiscellaneousSettings.appName) { returnValue(PatchInformation.appName()) }
    onSummary(MiscellaneousSettings.appVersion) { returnValue(PatchInformation.appVersion()) }
    onSummary(MiscellaneousSettings.patchesVersion) { returnValue(PatchInformation.patchesVersion()) }
    onSummary(MiscellaneousSettings.patchedDate) { returnValue(PatchInformation.patchedDate()) }
    onSummary(YouTubeSharedSettings.spoofVideoStreamsSignInAndroidVrAbout) { returnValue(OAuth2SignInDialog.summary()) }
    onSummary(YouTubeSharedSettings.spoofVideoStreamsSignInMwebAbout) { returnValue(MwebSignInDialog.summary()) }
    onEnabled(YouTubeSharedSettings.spoofVideoStreamsSignInAndroidVrAbout) { returnValue(OAuth2SignInDialog.isEnabled()) }
    onEnabled(YouTubeSharedSettings.spoofVideoStreamsSignInMwebAbout) { returnValue(MwebSignInDialog.isEnabled()) }
    onSummary(YouTubeSharedSettings.potokenProvider) { returnValue(PoTokenProviderPatch.summary()) }
    onSummary(CaptionsSettings.preferredCaptionLanguageDialog) { returnValue(CaptionLanguageDialog.summary(bool(true))) }
    onSummary(CoreSettings.secondaryCaptionLanguageDialog) { returnValue(CaptionLanguageDialog.summary(bool(false))) }
    onAction(GeneralToolbarSettings.toolbarButtonOrderDialog) { ToolbarButtonOrderPreference.show(activity) }
    onSummary(GeneralToolbarSettings.toolbarButtonOrderDialog) {
        returnValue(ToolbarButtonOrderPreference.summary())
    }
    onSummary(GeneralNavigationBarSettings.navigationBarOrderDialog) { returnValue(NavigationBarOrderDialog.summary()) }
    onSummary(VoiceOverTranslationYandexSettings.votOauthSignIn) { returnValue(VotOAuthDialog.summary()) }
    onSummary(SbSettings.sbImportExport) { returnValue(SponsorBlockImportExportDialog.summary()) }
    onValidate(SbSettings.sbPrivateUserId) { returnValue(SponsorBlockSettings.userIdProblem(value)) }
    onValidate(SbSettings.sbApiUrl) { returnValue(SponsorBlockSettings.serverAddressProblem(value)) }
    onValidate(SbSettings.sbSegmentMinDuration) { returnValue(SponsorBlockSettings.minDurationProblem(value)) }
    onValidate(SbSettings.sbCreateNewSegmentStep) { returnValue(SponsorBlockSettings.newSegmentStepProblem(value)) }
    onValidate(AlternativeThumbnailsSettings.dearrowVoteTimeStep) { returnValue(SponsorBlockSettings.positiveStepProblem(value)) }
    reactToSponsorBlockChanges()
    onChange(AlternativeThumbnailsSettings.dearrowVoteButton) { GuidelinesPopup.deArrow(activity) }
    onChange(ReturnYouTubeDislikeSettings.rydEnabled) { ReturnYouTubeDislikePatch.onRYDStatusChange() }
    onChange(ReturnYouTubeDislikeSettings.rydDislikePercentage) { ReturnYouTubeDislike.clearAllUICaches() }
    onChange(ReturnYouTubeDislikeSettings.rydCompactLayout) { ReturnYouTubeDislike.clearAllUICaches() }
    onChange(LiveChatTranslationSettings.forceAvcCodec) { ConfirmChanges.forceAvcCodec(activity, previous) }
    onChange(GeneralNavigationBarSettings.navigationBarStyle) { ConfirmChanges.navigationBarStyle(activity, previous) }
    onChange(YouTubeSharedSettings.potokenProvider) { ConfirmChanges.potokenProvider(activity, previous) }
    onChange(VideoQualitySettings.rememberLivestreamPosition) { ConfirmChanges.rememberLivestreamPosition(activity, previous) }
    onChange(YouTubeSharedSettings.spoofVideoStreams) { ConfirmChanges.spoofVideoStreams(activity, previous) }
    onChange(CaptionsSettings.spoofVideoStreamsAv1) { ConfirmChanges.spoofVideoStreamsAv1(activity, previous) }
    onChange(PlayerActionButtonsSettings.videoActionBarLayout) { ConfirmChanges.videoActionBarLayout(activity, previous) }
    onChange(LiveChatTranslationSettings.videoQualityPrioritize) { ConfirmChanges.videoQualityPrioritize(activity, previous) }
    onChange(GeneralSettings.changeFormFactor) { ConfirmChanges.changeFormFactor(activity, previous) }
    onChange(GeneralSnackBarSettings.changeServerSideSnackBarBackground) { ConfirmChanges.changeServerSideSnackBarBackground(activity, previous) }
    onChange(PlayerSettings.disableAutoSwitchMixPlaylists) { ConfirmChanges.disableAutoSwitchMixPlaylists(activity, previous) }
    onChange(GeneralSettings.disableLayoutUpdates) { ConfirmChanges.disableLayoutUpdates(activity, previous) }
    onChange(MiscellaneousSettings.enableWatchNextProcessingDelay) { ConfirmChanges.enableWatchNextProcessingDelay(activity, previous) }
    onChange(GeneralSettings.fixHypeButtonIcon) { ConfirmChanges.fixHypeButtonIcon(activity, previous) }
    onChange(VideoCodecSettings.forceHdrVideo) { ConfirmChanges.forceHdrVideo(activity, previous) }
    onChange(PlayerCommentsSettings.hideCommentsCarousel) { ConfirmChanges.hideCommentsCarousel(activity, previous) }
    onChange(GeneralToolbarSettings.hideYoutubeDoodles) { ConfirmChanges.hideYoutubeDoodles(activity, previous) }
    onChange(FeedVideoActionsSettings.overlayButtonExternalDownloaderQueueManager) { ConfirmChanges.overlayButtonExternalDownloaderQueueManager(activity, previous) }
    onChange(GeneralOverrideButtonsSettings.overrideVideoDownloadButtonQueueManager) { ConfirmChanges.overrideVideoDownloadButtonQueueManager(activity, previous) }
    onChange(GeneralSettings.setTranscriptCookies) { ConfirmChanges.setTranscriptCookies(activity, previous) }
    onChange(GeneralSettings.spoofAppVersion) { ConfirmChanges.spoofAppVersion(activity, previous) }
    onChange(BaseAppSettings.spoofStreamingData) { ConfirmChanges.spoofStreamingData(activity, previous) }
    onChange(BaseAppSettings.spoofStreamingDataUseJs) { ConfirmChanges.spoofStreamingDataUseJs(activity, previous) }
    onSummary(CastingSettings.restoreOldCastBehavior) { returnValue(CastingPatch.restoreOldCastBehaviorSummary()) }
    onChange(HoldGestureSettings.holdGesture) { HoldGestureDialogs.holdGestureChanged(activity, previous) }
    onSummary(HoldGestureSettings.holdGesture) { returnValue(HoldGestureDialogs.holdGestureSummary()) }
    onChange(SwipeControlsSettings.swipePressToEngage) { HoldGestureDialogs.pressToSwipeChanged(activity, previous) }
    onChange(GeneralNavigationBarSettings.switchCreateWithNotificationsButton) { ConfirmChanges.switchCreateWithNotificationsButton(activity, previous) }
    onAction(CaptionsSettings.preferredCaptionLanguageDialog) { CaptionLanguageDialog.show(activity, bool(true)) }
    onAction(CoreSettings.secondaryCaptionLanguageDialog) { CaptionLanguageDialog.show(activity, bool(false)) }
    onAction(GeneralNavigationBarSettings.navigationBarGlassSize) { GlassNavigationBarSizeDialog.show(activity) }
    onAction(VoiceOverTranslationGoogleSettings.googleVotOpenrouterModelDialog) { VotOpenRouterModelDialog.show(activity) }
    onSummary(VoiceOverTranslationGoogleSettings.googleVotOpenrouterModelDialog) { returnValue(VotOpenRouterModelDialog.summary()) }
    onAction(VideoPlaybackSpeedSettings.defaultPlaybackSpeedDialog) { PlaybackListDialog.show(activity, int(0)) }
    onSummary(VideoPlaybackSpeedSettings.defaultPlaybackSpeedDialog) { returnValue(PlaybackListDialog.summary(int(0))) }
    onAction(VideoPlaybackSpeedSettings.defaultPlaybackSpeedShortsDialog) { PlaybackListDialog.show(activity, int(1)) }
    onSummary(VideoPlaybackSpeedSettings.defaultPlaybackSpeedShortsDialog) { returnValue(PlaybackListDialog.summary(int(1))) }
    onAction(VideoPlaybackSpeedSettings.defaultPlaybackAudioPitchDialog) { PlaybackListDialog.show(activity, int(2)) }
    onSummary(VideoPlaybackSpeedSettings.defaultPlaybackAudioPitchDialog) { returnValue(PlaybackListDialog.summary(int(2))) }
    onAction(VideoEffectsSettings.videoEffectDialog) { VideoEffectListDialog.show(activity) }
    onSummary(VideoEffectsSettings.videoEffectDialog) { returnValue(VideoEffectListDialog.summary()) }
    onAction(VideoEffectsSettings.videoEffectsCustomEditor) { VideoEffectCustomEffectsDialog.show(activity) }
    onAction(GeneralOverrideButtonsSettings.externalDownloaderPackageNamePlaylistDialog) { PlaylistDownloaders.show(activity) }
    onAction(GeneralOverrideButtonsSettings.externalDownloaderPackageNameVideoDialog) { VideoDownloaders.show(activity) }
    onAction(GeneralOverrideButtonsSettings.externalDownloaderPackageNameVideoLongPressDialog) { VideoLongPressDownloaders.show(activity) }
}

/** The changes of SponsorBlock rows that reach the player and the categories while they are on screen. */
private fun reactToSponsorBlockChanges() {
    onChange(SbSettings.sbEnabled) { SponsorBlockSettings.applyToPlayer() }
    onChange(SbSettings.sbCreateNewSegment) {
        GuidelinesPopup.sponsorBlock(activity)
        SponsorBlockSettings.applyToPlayer()
    }
    onChange(SbSettings.sbSquareLayout) { SponsorBlockSettings.applyToPlayer() }
    onChange(SbSettings.sbCompactSkipButton) { SponsorBlockSettings.applyToPlayer() }
    onChange(SbSettings.sbNewSegmentAlignment) { SponsorBlockSettings.newSegmentAlignmentChanged(previous) }
    sponsorBlockCategories.forEach { (behavior, color, _) ->
        onChange(behavior) { SponsorBlockSettings.categoryChanged() }
        onChange(color) { SponsorBlockSettings.categoryChanged() }
    }
}
