// Modified by lavinhoque33, 2026-12-04.

package app.morphe.patches.music.utils.fix.androidauto

import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.patch.PatchList.CERTIFICATE_SPOOF
import app.reseam.patch.PatchRuntime
import app.reseam.patch.RunList
import app.reseam.patch.alwaysReturn
import app.reseam.patch.patch

private val bypassed = RunList<Boolean>()

/**
 * Makes the caller certificate check accept every caller. Both the Certificate spoof patch and the full
 * Android Auto patch (YouTube Music 9.15 or newer) ask for it, but it is installed only once.
 */
internal fun PatchRuntime.bypassCertificateCheck() {
    if (bypassed.values.isNotEmpty()) return
    bypassed.add(true)

    log.info("Android Auto anchor: certificate ${certificateCheckFingerprint.descriptor}")
    certificateCheckFingerprint.alwaysReturn(true)
}

@Suppress("unused")
val androidAutoCertificatePatch = patch(CERTIFICATE_SPOOF.title) {
    description(CERTIFICATE_SPOOF.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    execute {
        bypassCertificateCheck()
        CERTIFICATE_SPOOF.markIncluded()
    }
}
