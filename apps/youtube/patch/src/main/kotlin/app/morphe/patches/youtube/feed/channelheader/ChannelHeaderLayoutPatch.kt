/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.feed.channelheader

import app.morphe.extension.youtube.patches.feed.bindings.ChannelHeaderLayoutPatch
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.YOUTUBE_PACKAGE_NAME
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_21_49_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.proto.elementProtoParserHookPatch
import app.morphe.patches.youtube.utils.proto.hookElement
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.invoke
import app.reseam.patch.patch

private val rows = SettingsRows()

@Suppress("unused")
val channelHeaderLayoutPatch = patch(YouTubePatchStrings.classicChannelHeader) {
    description(YouTubePatchStrings.classicChannelHeaderDescription)
    // The native Elements header this rewrites first ships in YouTube 21.49.
    compatibleWith(YOUTUBE_PACKAGE_NAME("21.49.128"))
    dependsOn(sharedExtensionPatch, versionCheckPatch, elementProtoParserHookPatch)
    settings(youtubeSettings) { rows.sections() }

    execute {
        if (!is_21_49_or_greater) {
            log.warn("Classic channel header: YouTube 21.49 or later is required; keeping the stock header.")
            return@execute
        }

        hookElement(ChannelHeaderLayoutPatch.onElementLoaded)
        rows.addPreference(arrayOf("SETTINGS: CLASSIC_CHANNEL_HEADER"))
    }
}
