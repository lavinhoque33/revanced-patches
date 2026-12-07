// Modified by lavinhoque33, 2026-12-04.

package app.morphe.patches.music.utils.fix.androidauto

import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.patch.PatchList.CERTIFICATE_SPOOF
import app.reseam.patch.alwaysReturn
import app.reseam.patch.patch

internal val androidAutoCertificatePredicatePatch = patch {
    execute {
        log.info("Android Auto anchor: certificate ${certificateCheckFingerprint.descriptor}")
        certificateCheckFingerprint.alwaysReturn(true)
    }
}

@Suppress("unused")
val androidAutoCertificatePatch = patch(CERTIFICATE_SPOOF.title) {
    description(CERTIFICATE_SPOOF.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(androidAutoCertificatePredicatePatch)

    execute {
        CERTIFICATE_SPOOF.markIncluded()
    }
}
