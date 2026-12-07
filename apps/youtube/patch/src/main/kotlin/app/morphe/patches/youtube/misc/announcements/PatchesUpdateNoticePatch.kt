// Modified by lavinhoque33, 2026-12-04

package app.morphe.patches.youtube.misc.announcements

import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.mainactivity.mainActivityResolvePatch
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.shared.misc.announcements.patchesUpdateNotice

@Suppress("unused")
val patchesUpdateNoticePatch = patchesUpdateNotice(
    COMPATIBILITY_YOUTUBE, youtubeSettings, YouTubeSettingsPages.misc, settingsPatch, mainActivityResolvePatch,
)
