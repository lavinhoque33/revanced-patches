// Modified by lavinhoque33, 2026-12-03.

package app.morphe.patches.music.utils.compatibility

import app.reseam.patch.invoke

object Constants {
    const val YOUTUBE_MUSIC_PACKAGE_NAME = "com.google.android.apps.youtube.music"

    // Experimental: 9.45.51. Reseam 1.4.0 has no experimental flag; managers recommend the
    // highest version with equal patch coverage. Patch this version with --ignore-versions.
    val COMPATIBILITY_YOUTUBE_MUSIC = YOUTUBE_MUSIC_PACKAGE_NAME(
        "9.40.51",
        "9.15.51",
        "8.30.54",
        "8.28.54", // This is the latest version that supports the 'Replace Samples button' setting.
        "8.12.54", // This was the latest version supported by the previous RVX patch.
    )

    val COMPATIBILITY_YOUTUBE_MUSIC_THIRD_PARTY_LYRICS =
        YOUTUBE_MUSIC_PACKAGE_NAME("9.40.51", "9.15.51")
}
