// Modified by lavinhoque33, 2026-12-03.

package app.morphe.patches.youtube.utils.compatibility

import app.reseam.patch.invoke

object Constants {
    const val YOUTUBE_PACKAGE_NAME = "com.google.android.youtube"

    // Experimental: 21.45.90. Reseam 1.4.0 has no experimental flag; managers recommend the
    // highest version with equal patch coverage. Patch this version with --ignore-versions.
    val COMPATIBILITY_YOUTUBE = YOUTUBE_PACKAGE_NAME(
        "21.39.525",
        "21.13.164",
        "20.05.46",
    )

    val COMPATIBILITY_YOUTUBE_RELOAD_VIDEO = COMPATIBILITY_YOUTUBE
}
