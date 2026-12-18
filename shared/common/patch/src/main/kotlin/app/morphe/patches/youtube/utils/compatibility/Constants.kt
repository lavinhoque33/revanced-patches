// Modified by lavinhoque33, 2026-12-04
// Modified by lavin33, 2026-12-04.

package app.morphe.patches.youtube.utils.compatibility

import app.reseam.patch.invoke

object Constants {
    const val YOUTUBE_PACKAGE_NAME = "com.google.android.youtube"

    val COMPATIBILITY_YOUTUBE = YOUTUBE_PACKAGE_NAME(
        "21.49.128", // Recommended stable target, listed first.
        "21.45.90", // Experimental; Reseam does not expose an experimental compatibility flag.
        "21.39.525",
        "21.13.164",
        "20.05.46",
    )

    val COMPATIBILITY_YOUTUBE_RELOAD_VIDEO = COMPATIBILITY_YOUTUBE
}
