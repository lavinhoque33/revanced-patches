/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/1065
 * https://github.com/MorpheApp/morphe-patches/pull/3635
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
 * Modified by lavinhoque33, 2026-10-21.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.interaction.crossfade

import app.morphe.extension.music.patches.bindings.CrossfadeManager
import app.morphe.extension.music.settings.PlayerSettings
import app.morphe.extension.music.settings.preference.bindings.CrossfadeAboutDialog
import app.morphe.extension.music.settings.preference.bindings.CrossfadeCurvePreview
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.mainactivity.mainActivityResolvePatch
import app.morphe.patches.music.utils.mediasession.musicMediaSessionPatch
import app.morphe.patches.music.utils.playservice.is_9_00_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.morpheOrderPatch
import app.reseam.patch.patch
import app.reseam.patch.settings.enabledWhile
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onView

private val rows = SettingsRows()

@Suppress("unused")
val crossfadePatch = patch(MusicPatchStrings.trackCrossfade) {
    description(MusicPatchStrings.trackCrossfadeDescription)
    dependsOn(
        sharedExtensionPatch, settingsPatch, versionCheckPatch, mainActivityResolvePatch,
        musicMediaSessionPatch, morpheOrderPatch,
    )
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    settings(musicSettings) { rows.sections() }

    execute {
        if (!is_9_00_or_greater) {
            return@execute log.warn("Track crossfade requires YouTube Music 9.00 or newer; leaving playback unchanged.")
        }

        val (pcm, installNative, installPcm) = try {
            val pcm = discoverPcmCrossfade()
            val native = NativeCrossfadeBoundary(this, pcm)
            val installNative = prepareNativeCrossfade(native)
            val installPcm = preparePcmCrossfade(pcm)
            requirePcmExports(CrossfadeCurvePreview.create, CrossfadeAboutDialog.show)
            log.info(native.summary(pcm.rendererBranchCount))
            Triple(pcm, installNative, installPcm)
        } catch (failure: Exception) {
            log.warn("Track crossfade native discovery failed; playback unchanged: " + failure.crossfadeDiagnostic())
            return@execute
        }
        val installPlaybackFades = try {
            preparePlaybackFades(pcm)
        } catch (failure: Exception) {
            log.warn("Pause/resume and seek fades unavailable; native sink ABI: " + failure.crossfadeDiagnostic())
            null
        }

        installPcm()
        installNative()
        installPlaybackFades?.invoke()
        resources.copyResources("crossfade", "drawable-nodpi", "morphe_crossfade_about_banner.webp")
        CrossfadeManager.isCrossfadeAvailable.implement { returnTrue() }

        val category = CategoryType.PLAYER
        val section = MusicPatchStrings.trackCrossfadeSection
        listOf(
            PlayerSettings.crossfadeEnabled,
            PlayerSettings.crossfadeCurve,
            PlayerSettings.crossfadeCurvePreview,
            PlayerSettings.crossfadeDuration,
            PlayerSettings.crossfadeOnSkip,
            PlayerSettings.crossfadeOnAutoAdvance,
            PlayerSettings.crossfadeSessionControl,
        ).forEach { rows.show(category, it, section) }

        if (installPlaybackFades != null) {
            CrossfadeManager.isPlaybackFadesAvailable.implement { returnTrue() }
            listOf(
                PlayerSettings.fadeOnPauseResume,
                PlayerSettings.fadeOnPauseResumeDuration,
                PlayerSettings.crossfadeOnSeek,
                PlayerSettings.crossfadeOnSeekDuration,
            ).forEach { rows.show(category, it, section) }
            enabledWhile(PlayerSettings.fadeOnPauseResumeDuration, PlayerSettings.fadeOnPauseResume)
            enabledWhile(PlayerSettings.crossfadeOnSeekDuration, PlayerSettings.crossfadeOnSeek)
        }

        rows.show(category, PlayerSettings.crossfadeAbout, section)
        onView(PlayerSettings.crossfadeCurvePreview) { returnValue(CrossfadeCurvePreview.create(context)) }
        onAction(PlayerSettings.crossfadeAbout) { CrossfadeAboutDialog.show(activity) }
    }
}

private fun Exception.crossfadeDiagnostic(): String {
    val site = stackTrace.firstOrNull { it.className.startsWith("app.morphe.patches.music.interaction.crossfade.") }
    return if (site == null) message.orEmpty() else "$message (${site.fileName}:${site.lineNumber})"
}
