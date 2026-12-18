/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/4891
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.music.interaction.casting

import app.reseam.patch.classTarget
import app.reseam.patch.dex.Opcode
import app.reseam.patch.klass
import app.reseam.patch.method

internal const val AUDIO_TRACK = "Landroid/media/AudioTrack;"
internal const val MEDIA_SESSION = "Landroid/media/session/MediaSession;"
internal const val EXTENSION_NAMESPACE = "Lapp/morphe/extension/"

private const val MDX_MEDIA_ROUTE_BUTTON = "Lcom/google/android/libraries/youtube/mdx/mediaroute/MdxMediaRouteButton;"

/** `(selector, flags)Z` with an obfuscated selector type. */
internal val ROUTE_AVAILABLE_PROTO = Regex("""\(L[^;]+;I\)Z""")

private val MediaRouteButtonControllerFingerprint = method("MediaRouteButtonControllerFingerprint") {
    name("<clinit>")
    stringsContaining("MediaRouteButtonController")
}

/**
 * Updates the availability shared by the native Cast buttons. The matched instructions are
 * `MediaRouter.isRouteAvailable(selector, flags)`, its `move-result` and the field read that follows.
 */
internal val MediaRouteButtonControllerUpdateFingerprint = method("MediaRouteButtonControllerUpdateFingerprint") {
    inClass(classTarget("MediaRouteButtonController class") { MediaRouteButtonControllerFingerprint.method.classDef })
    returns("V")
    params()
    callsMethod { ROUTE_AVAILABLE_PROTO.matches(proto) }
    opcodeSequence(Opcode.INVOKE_STATIC, Opcode.MOVE_RESULT, Opcode.IGET_BOOLEAN)
    firstInAppOrder()
}

/** The shared click target for opening the native route picker or the connected Cast controller. */
internal val MdxMediaRouteButtonPerformClickFingerprint = method("MdxMediaRouteButtonPerformClickFingerprint") {
    inClass(klass(MDX_MEDIA_ROUTE_BUTTON))
    name("performClick")
    returns("Z")
    params()
}

/** Identifies the native player sink rather than the notification or other AudioTrack users. */
internal val AudioSinkWriteFingerprint = method("AudioSinkWriteFingerprint") {
    returns("V")
    params()
    calls {
        owner(AUDIO_TRACK)
        name("write")
        params("Ljava/nio/ByteBuffer;", "I", "I")
        returns("I")
    }
    firstInAppOrder()
}

internal val AudioSinkSetVolumeFingerprint = method("AudioSinkSetVolumeFingerprint") {
    inClass(classTarget("AudioSinkWriteFingerprint class") { AudioSinkWriteFingerprint.method.classDef })
    returns("V")
    params()
    calls {
        owner(AUDIO_TRACK)
        name("setVolume")
        params("F")
        returns("I")
    }
    firstInAppOrder()
}

// Scope these to AndroidX's native publishing methods, not extension-created sessions or lyric nudges.
internal val CastingMetadataFingerprint = method("CastingMetadataFingerprint") {
    returns("V")
    params("Landroid/support/v4/media/MediaMetadataCompat;")
    calls {
        owner(MEDIA_SESSION)
        name("setMetadata")
        params("Landroid/media/MediaMetadata;")
        returns("V")
    }
    firstInAppOrder()
}

internal val CastingPlaybackStateFingerprint = method("CastingPlaybackStateFingerprint") {
    returns("V")
    params("Landroid/support/v4/media/session/PlaybackStateCompat;")
    calls {
        owner(MEDIA_SESSION)
        name("setPlaybackState")
        params("Landroid/media/session/PlaybackState;")
        returns("V")
    }
    firstInAppOrder()
}
