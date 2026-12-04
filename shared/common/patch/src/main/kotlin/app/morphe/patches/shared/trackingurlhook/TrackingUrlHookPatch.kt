/* Modified by lavinhoque33, 2026-12-04. */
package app.morphe.patches.shared.trackingurlhook

import app.morphe.extension.shared.patches.bindings.WatchHistoryPatch
import app.reseam.patch.ExtMethod
import app.reseam.patch.after
import app.reseam.patch.patch
import app.reseam.patch.point

private val parsedTrackingUrl =
    trackingUrlModelFingerprint.point { invokeStatic { name("parse") } }.next { resultOf() }

/** Shares the native playback tracking URI between Watch history and Ghost mode. */
val trackingUrlHookPatch = patch {
    execute {
        parsedTrackingUrl.index
    }
}

fun hookWatchHistory() = hookTrackingUrl(WatchHistoryPatch.replaceTrackingUrl)

fun hookTrackingUrl(hook: ExtMethod) = parsedTrackingUrl.captureAs("trackingUrl").after {
    val url = capture("trackingUrl")
    url.assign(call(hook, url))
}
