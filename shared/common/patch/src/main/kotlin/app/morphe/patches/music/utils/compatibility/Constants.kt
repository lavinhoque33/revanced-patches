// Modified by lavinhoque33, 2026-12-04
// Modified by lavin33, 2026-12-04

package app.morphe.patches.music.utils.compatibility

import app.reseam.patch.invoke

object Constants {
    const val YOUTUBE_MUSIC_PACKAGE_NAME = "com.google.android.apps.youtube.music"

    val COMPATIBILITY_YOUTUBE_MUSIC = YOUTUBE_MUSIC_PACKAGE_NAME(
        "9.50.51", // Recommended stable target, listed first.
        "9.45.51", // Experimental; Reseam does not expose an experimental compatibility flag.
        "9.40.51",
        "9.15.51",
        "8.30.54",
        "8.28.54", // This is the latest version that supports the 'Replace Samples button' setting.
        "8.12.54", // This was the latest version supported by the previous RVX patch.
    )

    val COMPATIBILITY_YOUTUBE_MUSIC_THIRD_PARTY_LYRICS =
        YOUTUBE_MUSIC_PACKAGE_NAME("9.50.51", "9.45.51", "9.40.51", "9.15.51")
}
