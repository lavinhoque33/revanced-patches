// Modified by lavinhoque33, 2026-12-03.

package app.morphe.patches.music.misc.proxy

import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.hooks.applicationInitHook
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.patch.PatchList.NETWORK_PROXY
import app.morphe.patches.music.utils.settings.MusicSettingsPages
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.misc.proxy.hookCronetProxy
import app.morphe.patches.shared.misc.proxy.proxySettingsSection
import app.reseam.patch.patch

@Suppress("unused")
val networkProxyPatch = patch(NETWORK_PROXY.title) {
    description(NETWORK_PROXY.summary)
    enabledByDefault(false)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(sharedExtensionPatch, settingsPatch)

    settings(musicSettings) {
        if (NETWORK_PROXY.included) listOf(proxySettingsSection(MusicSettingsPages.misc)) else emptyList()
    }

    execute {
        if (hookCronetProxy(applicationInitHook.target)) {
            NETWORK_PROXY.markIncluded()
        } else {
            log.warn("Network proxy is not supported in this version. Use YouTube Music 9.15 or newer.")
        }
    }
}
