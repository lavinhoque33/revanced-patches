/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6239
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.feed.glassbadges

import app.morphe.extension.shared.patches.glassmenus.bindings.GlassMenusPatch
import app.morphe.extension.youtube.patches.bindings.GlassThumbnailBadgesPatch
import app.morphe.extension.youtube.settings.FeedSettings
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.feedcards.feedVideoCardsHookPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.patch
import app.reseam.patch.replace
import app.reseam.patch.settings.onShown

private val rows = SettingsRows()

@Suppress("unused")
val glassThumbnailBadgesPatch = patch(YouTubePatchStrings.glassThumbnailBadges) {
    description(YouTubePatchStrings.glassThumbnailBadgesDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch, settingsPatch, feedVideoCardsHookPatch)
    settings(youtubeSettings) { rows.sections() }

    execute {
        rows.addPreference(arrayOf("PREFERENCE_SCREEN: FEED", "SETTINGS: GLASS_THUMBNAIL_BADGES"))
        // The glass needs the render effects of Android 12, so the row is not shown on older devices.
        onShown(FeedSettings.feedGlassBadges) { returnValue(GlassMenusPatch.isSupported()) }
        GlassThumbnailBadgesPatch.isPatchIncluded.target.replace { returnTrue() }
    }
}
