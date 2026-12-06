/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/1065
 * https://github.com/MorpheApp/morphe-patches/pull/3635
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.interaction.crossfade

import app.reseam.patch.classTarget
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.types.MethodRef

private const val OBJECT = "Ljava/lang/Object;"
internal const val MEDIA_SESSION = "Landroid/media/session/MediaSession;"
internal const val PLAYBACK_STATE = "Landroid/media/session/PlaybackState;"
internal val SEND_BROADCAST = MethodRef("Landroid/content/Context;", "sendBroadcast", "(Landroid/content/Intent;)V")
internal val PUBLISH_PLAYBACK_STATE = MethodRef(MEDIA_SESSION, "setPlaybackState", "($PLAYBACK_STATE)V")
internal val RELEASE_MEDIA_SESSION = MethodRef(MEDIA_SESSION, "release", "()V")

internal val StopVideoFingerprint = method("Crossfade Medialib stop") {
    returns("V")
    params("I")
    stringsStartingWith("MedialibPlayer.stopVideo()")
}

private val medialib = classTarget("Crossfade Medialib player") { StopVideoFingerprint.method.classDef }

internal val PauseVideoFingerprint = method("Crossfade Medialib pause") {
    inClass(medialib)
    returns("V")
    params("I")
    stringsStartingWith("MedialibPlayer.pauseVideo()")
}

internal val PlayVideoFingerprint = method("Crossfade Medialib play") {
    inClass(medialib)
    returns("V")
    params()
    stringsStartingWith("MedialibPlayer.playVideo()")
}

internal val LoadVideoFingerprint = method("Crossfade Medialib load") {
    inClass(medialib)
    returns("V")
    paramCount(1)
    stringsStartingWith("MedialibPlayer.loadVideo(")
}

internal val MedialibNextFingerprint = method("Crossfade Medialib next") {
    inClass(medialib)
    returns("V")
    params()
    stringsStartingWith("MedialibPlayer.playNextInQueue")
}

internal fun CoordinatorNextFingerprint(owner: String) = method("Crossfade coordinator gapless next") {
    inClass(klass(owner))
    returns("V")
    params()
    stringsContaining("gapless.seek.next")
}

internal val AudioVideoToggleFingerprint = method("Crossfade audio/video toggle") {
    returns("V")
    params()
    strings("Failed to update user last selected audio")
}

internal val LoopStateAdapterFingerprint = method("Crossfade MediaSession repeat state") {
    returns("V")
    params(OBJECT)
    stringsStartingWith("attempted to update repeat mode but media session was null")
}

internal val HandleDismissWatchEventFingerprint = method("Crossfade watch dismiss event") {
    returns("V")
    calls { owner("Lcom/google/android/apps/youtube/music/watchpage/ui/WatchWhileLayout;") }
    name("handleDismissWatchEvent")
    paramCount(1)
}

internal val WatchWhileDismissedFingerprint = method("Crossfade watch dismissed") {
    returns("V")
    params()
    strings("onWatchWhileDismissed")
}

internal val sleepStates = klass("Crossfade sleep state enum") {
    extends("Ljava/lang/Enum;")
    enumConstants("INACTIVE", "ACTIVE_TIMER", "ACTIVE_END_OF_TRACK")
}

internal fun SleepStateBinding(type: String) = method("Crossfade sleep-state setter") {
    returns("V")
    params(type)
    custom { !isStatic && classDef.methods.any { it.parameterTypes.isEmpty() && it.returnType == type } }
}

internal val AudioEffectSessionFingerprint = method("Crossfade effects-session constructor") {
    name("<init>")
    strings(
        "android.media.action.OPEN_AUDIO_EFFECT_CONTROL_SESSION",
        "android.media.action.CLOSE_AUDIO_EFFECT_CONTROL_SESSION",
    )
}

private val effectsSession = classTarget("Crossfade effects-session owner") {
    AudioEffectSessionFingerprint.method.classDef
}

internal val CloseAudioEffectSessionFingerprint = method("Crossfade close effects-session") {
    inClass(effectsSession)
    returns("V")
    params("I")
    strings("android.media.extra.AUDIO_SESSION")
    calls(SEND_BROADCAST)
}

internal fun OpenAudioEffectSessionFingerprint(owner: String) = method("Crossfade open effects-session") {
    returns("V")
    params("I")
    accesses { type(owner) }
    calls(SEND_BROADCAST)
}

internal val MediaSessionReleaseMethods = methods("Crossfade MediaSession release") { calls(RELEASE_MEDIA_SESSION) }
