// Modified by lavinhoque33, 2026-12-03.

package app.morphe.patches.youtube.misc.proxy

import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.hooks.applicationInitHook
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.patch.PatchList.NETWORK_PROXY
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.shared.misc.proxy.hookCronetProxy
import app.morphe.patches.shared.misc.proxy.proxySettingsSection
import app.reseam.patch.patch

@Suppress("unused")
val networkProxyPatch = patch(NETWORK_PROXY.title) {
    description(NETWORK_PROXY.summary)
    enabledByDefault(false)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch, settingsPatch)

    settings(youtubeSettings) {
        if (NETWORK_PROXY.included) listOf(proxySettingsSection(YouTubeSettingsPages.misc)) else emptyList()
    }

    execute {
        if (hookCronetProxy(applicationInitHook.target)) {
            NETWORK_PROXY.markIncluded()
        } else {
            log.warn("Network proxy is not supported in this version. Use YouTube 20.47 or newer.")
        }
    }
}
