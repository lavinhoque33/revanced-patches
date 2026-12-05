/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.youtube.feed.channelnames

import app.morphe.extension.youtube.patches.feed.bindings.HomeFeedChannelNamesPatch
import app.morphe.patches.shared.mapping.resourceMappingPatch
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.navigation.addBrowsePaneHooks
import app.morphe.patches.youtube.utils.navigation.browseIdHookPatch
import app.morphe.patches.youtube.utils.navigation.navigationBarHookPatch
import app.morphe.patches.youtube.utils.playservice.is_20_05_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.proto.elementProtoParserHookPatch
import app.morphe.patches.youtube.utils.proto.hookElement
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.patch

private val rows = SettingsRows()

@Suppress("unused")
val homeFeedChannelNamesPatch = patch(YouTubePatchStrings.homeFeedChannelNames) {
    description(YouTubePatchStrings.homeFeedChannelNamesDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch, versionCheckPatch, resourceMappingPatch, browseIdHookPatch,
        navigationBarHookPatch, elementProtoParserHookPatch)
    settings(youtubeSettings) { rows.sections() }

    execute {
        if (!is_20_05_or_greater) {
            log.warn("Home feed channel names: unsupported version; keeping the original attribution.")
            return@execute
        }
        if (!addBrowsePaneHooks(HomeFeedChannelNamesPatch.setActiveBrowsePane,
                HomeFeedChannelNamesPatch.updateBrowsePaneId)) {
            log.warn("Home feed channel names: main pane hook unavailable; keeping the original attribution.")
            return@execute
        }
        hookElement(HomeFeedChannelNamesPatch.onElementLoaded)
        rows.addPreference(arrayOf("SETTINGS: HOME_FEED_CHANNEL_NAMES"))
    }
}
