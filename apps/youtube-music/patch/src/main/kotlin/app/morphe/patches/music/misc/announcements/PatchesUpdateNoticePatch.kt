// Modified by lavinhoque33, 2026-12-04

package app.morphe.patches.music.misc.announcements

import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.mainactivity.mainActivityResolvePatch
import app.morphe.patches.music.utils.settings.MusicSettingsPages
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.misc.announcements.patchesUpdateNotice

@Suppress("unused")
val patchesUpdateNoticePatch = patchesUpdateNotice(
    COMPATIBILITY_YOUTUBE_MUSIC, musicSettings, MusicSettingsPages.misc, settingsPatch, mainActivityResolvePatch,
)
