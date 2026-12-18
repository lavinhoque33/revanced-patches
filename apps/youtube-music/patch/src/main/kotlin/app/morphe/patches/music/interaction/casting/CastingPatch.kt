/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/4891
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.music.interaction.casting

import app.morphe.extension.music.patches.casting.bindings.CastingPatch
import app.morphe.extension.music.settings.GeneralSettings
import app.morphe.patches.music.interaction.audioducking.AudioFocusChangeFingerprint
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.patch.PatchList.CASTING
import app.morphe.patches.music.utils.patch.PatchList.HIDE_LAYOUT_COMPONENTS
import app.morphe.patches.music.utils.playservice.is_8_12_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.MusicSettingsPages
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.bundledResource
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.settings.addValues
import app.reseam.patch.ExtMethod
import app.reseam.patch.MethodsTarget
import app.reseam.patch.PointTarget
import app.reseam.patch.ReseamPatch
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.redirectTo
import app.reseam.patch.settings.section

private const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
private const val FOCUS_LISTENER = $$"Landroid/media/AudioManager$OnAudioFocusChangeListener;"
private const val VIEW = "Landroid/view/View;"
private const val BYTE_BUFFER = "Ljava/nio/ByteBuffer;"
private const val VOLUME_PROVIDER = "Landroid/media/VolumeProvider;"
private const val AUDIO_ATTRIBUTES = "Landroid/media/AudioAttributes;"

private val CASTING_DRAWABLES = listOf("cast", "chevron", "speaker", "volume").map { "rvx_music_casting_$it.xml" }

private val rows = SettingsRows()

/**
 * The Cast button is shown by default where the speaker route is installed, as Morphe does. The Hide Cast button
 * row belongs to the layout components patch, so the default is registered after every selected patch has run,
 * when both the row and the Casting status are known. A user's saved choice is kept.
 */
internal val castButtonDefaultPatch: ReseamPatch = patch {
    dependsOn(musicSettings)

    afterDependents {
        if (!CASTING.included || !HIDE_LAYOUT_COMPONENTS.included) return@afterDependents

        val general = MusicSettingsPages.of(CategoryType.GENERAL)
        musicSettings.register(
            castButtonDefaultPatch,
            listOf(section(general, general.title, GeneralSettings.hideCastButton.copy(default = false))),
        )
    }
}

/**
 * Streams the music without ads to Google Cast, Sonos and UPnP speakers on the local network.
 *
 * Install only: it needs the local network permission in the manifest, which a mounted app keeps from the
 * installed app, so a mounted patch run skips the whole route instead of offering a dead speaker menu.
 */
@Suppress("unused")
val castingPatch = patch(CASTING.title) {
    description(CASTING.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(sharedExtensionPatch, settingsPatch, versionCheckPatch, castButtonDefaultPatch)

    settings(musicSettings) { rows.sections() }

    execute {
        if (!is_8_12_or_greater) {
            return@execute log.warn("Casting requires YouTube Music 8.12 or newer. Skipping the older audio sink.")
        }

        // Resolve every native site before changing anything, including the paired sink write and volume calls.
        val hooks = try {
            prepareCastingHooks()
        } catch (failure: Exception) {
            val reason = failure.message
            return@execute log.warn("Casting: incompatible Music playback or Cast routing. Skipping: $reason")
        }

        allowLocalNetworkAccess()
        resources.copyResources("music/settings", "drawable", *CASTING_DRAWABLES.toTypedArray())
        addValues(bundledResource("casting", "values/strings.xml").inputStream())
        hooks.forEach { it() }
        CastingPatch.isCastingAvailable.implement { returnTrue() }

        rows.addSwitchPreference(CategoryType.PLAYER, "rvx_music_casting")

        CASTING.markIncluded()
    }
}

/** Android 17 asks for this permission before an app reaches a device on the local network. */
private fun app.reseam.patch.PatchRuntime.allowLocalNetworkAccess() = manifest.edit {
    val declared = findByTag("uses-permission").any { it["android:name"] == LOCAL_NETWORK_PERMISSION }
    if (!declared) {
        root.appendChild(createElement("uses-permission").apply { this["android:name"] = LOCAL_NETWORK_PERMISSION })
    }
}

/**
 * Every call of the app to the platform [setter] taking [parameter]. Calls in the extension are not included, and
 * newer releases have none at all, because the native routing moved out of MediaSessionCompat.
 */
private fun nativeCalls(label: String, setter: String, parameter: String): List<PointTarget> {
    val callers: MethodsTarget = methods(label) {
        calls {
            owner(MEDIA_SESSION)
            name(setter)
            params(parameter)
            returns("V")
        }
    }
    return runCatching {
        callers.points("$label calls") {
            invokeVirtual {
                owner(MEDIA_SESSION)
                name(setter)
                params(parameter)
            }
        }.all
    }.getOrDefault(emptyList())
}

private fun PointTarget.redirected(hook: ExtMethod): () -> Unit = { redirectTo(hook) }

/**
 * The comparison of the old availability with the new one. Branches that assign the availability without asking the
 * MediaRouter reach the same register, so the hook captures the new value where it is compared, and `before` also
 * runs for a jump to the comparison.
 */
private fun availabilityBranch(routeCall: PointTarget): PointTarget {
    val result = routeCall.next { opcode(Opcode.MOVE_RESULT) }
    val stored = result.next { opcode(Opcode.IGET_BOOLEAN) }
    val branch = stored.next { opcode(Opcode.IF_EQ, Opcode.IF_NE) }
    val (resultRegister, storedRegister) = result.instruction.regA to stored.instruction.regA
    val operands = branch.instruction.regA to branch.instruction.regB
    val argument = when (operands) {
        storedRegister to resultRegister -> 1
        resultRegister to storedRegister -> 0
        else -> error("The availability comparison does not compare the Cast route result")
    }
    return branch.captureArgumentAs("available", argument, "Z")
}

/** Resolves every site first, then returns the installers, so an incompatible site leaves the app untouched. */
private fun prepareCastingHooks(): List<() -> Unit> {
    val routeCall = MediaRouteButtonControllerUpdateFingerprint.point("route availability") {
        opcode(Opcode.INVOKE_STATIC, Opcode.INVOKE_STATIC_RANGE)
        where { methodRef?.proto?.let(ROUTE_AVAILABLE_PROTO::matches) == true }
    }
    val availability = availabilityBranch(routeCall)
    val click = MdxMediaRouteButtonPerformClickFingerprint
    val focus = AudioFocusChangeFingerprint
    val write = AudioSinkWriteFingerprint.points("sink write") {
        invokeVirtual { owner(AUDIO_TRACK); name("write"); params(BYTE_BUFFER, "I", "I") }
    }.all.first()
    val volume = AudioSinkSetVolumeFingerprint.points("sink volume") {
        invokeVirtual { owner(AUDIO_TRACK); name("setVolume"); params("F") }
    }.all.first()
    val metadata = CastingMetadataFingerprint.point("session metadata") {
        invokeVirtual { owner(MEDIA_SESSION); name("setMetadata") }
    }.captureArgumentAs("session", 0, MEDIA_SESSION).captureArgumentAs("metadata", 1, "Landroid/media/MediaMetadata;")
    val state = CastingPlaybackStateFingerprint.point("session playback state") {
        invokeVirtual { owner(MEDIA_SESSION); name("setPlaybackState") }
    }.captureArgumentAs("state", 1, "Landroid/media/session/PlaybackState;")
    val toRemote = nativeCalls("playback to remote", "setPlaybackToRemote", VOLUME_PROVIDER)
    val toLocal = nativeCalls("playback to local", "setPlaybackToLocal", AUDIO_ATTRIBUTES)

    // Touch every target now: a site that does not resolve throws here, before any hook is installed.
    listOf(availability, write, volume, metadata, state).forEach { it.index }
    listOf(click, focus).forEach { it.method }

    return buildList {
        // Replacements first, so later insertions cannot shift the native setter they redirect.
        toRemote.forEach { add(it.redirected(CastingPatch.setPlaybackToRemote)) }
        toLocal.forEach { add(it.redirected(CastingPatch.setPlaybackToLocal)) }
        add {
            availability.before {
                capture("available").assign(CastingPatch.isCastButtonAvailable(capture("available")))
            }
        }
        add {
            click.before {
                whenTrue(CastingPatch.onCastButtonClick(thisObject.cast(VIEW))) { returnTrue() }
            }
        }
        add(volume.redirected(CastingPatch.setVolume))
        add(write.redirected(CastingPatch.writeAudio))
        add {
            focus.before {
                whenTrue(CastingPatch.deferAudioFocusChange(thisObject.cast(FOCUS_LISTENER), param(0))) { returnVoid() }
            }
        }
        add { metadata.before { CastingPatch.onSetMetadata(capture("session"), capture("metadata")) } }
        add { state.before { CastingPatch.onSetPlaybackState(capture("state")) } }
    }
}
