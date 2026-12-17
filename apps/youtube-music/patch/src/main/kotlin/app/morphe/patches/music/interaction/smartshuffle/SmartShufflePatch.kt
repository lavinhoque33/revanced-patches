/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 * Written by lavinhoque33, 2026-11-15.
 */
package app.morphe.patches.music.interaction.smartshuffle

import app.morphe.extension.music.settings.SmartShuffleSettings
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.interaction.playlisttracktap.playlistTrackTapPatch
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.queue.nativeQueue
import app.morphe.patches.music.utils.queue.nativeQueueBridgePatch
import app.morphe.patches.music.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.video.information.videoInformationPatch
import app.morphe.patches.shared.misc.request.authHeadersPatch
import app.reseam.patch.patch

private val SUPPORTED_VERSIONS = setOf("9.15.51", "9.40.51", "9.45.51", "9.50.51")
private const val SKIPPED = "Skipping the entire feature: no toggle or Smart Shuffle hooks were installed."
private val rows = SettingsRows()

internal fun supportsSmartShuffle(version: String?) = version in SUPPORTED_VERSIONS

/** Resolving one prerequisite may fail; no installer is invoked until every prerequisite has resolved. */
internal fun preflightSmartShuffle(vararg resolvers: () -> (() -> Unit)): () -> Unit {
    val installers = resolvers.map { it() }

    return { installers.forEach { it() } }
}

val smartShufflePatch = patch(MusicPatchStrings.smartShuffle) {
    description(MusicPatchStrings.smartShuffleDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(
        sharedExtensionPatch,
        sharedResourceIdPatch,
        authHeadersPatch,
        nativeQueueBridgePatch,
        playlistTrackTapPatch,
        videoInformationPatch,
    )
    settings(musicSettings) { rows.sections() }

    execute {
        val version = manifest.versionName
        if (!supportsSmartShuffle(version)) {
            return@execute log.warn("Smart Shuffle requires Music 9.15.51, 9.40.51, 9.45.51 or 9.50.51. $SKIPPED")
        }
        val queue = nativeQueue ?: return@execute log.warn(
            "Smart Shuffle needs the native queue bridge, which is unavailable on Music $version. $SKIPPED"
        )
        val install = try {
            preflightSmartShuffle(
                { resolveSmartShuffleNative(queue) },
                { resolveSmartShuffleKeep() },
                { resolveSmartShuffleAuto(queue) },
                { resolveSmartShuffleUi(queue) },
            )
        } catch (error: Exception) {
            return@execute log.warn(
                "Smart Shuffle prerequisites are unavailable on Music $version: ${error.message}. $SKIPPED"
            )
        }

        install()
        rows.store(SmartShuffleSettings.smartShuffleEnabled)
    }
}
