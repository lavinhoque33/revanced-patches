/*
 * Copyright (C) 2026 anddea
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Original author(s):
 * - anddea (https://github.com/anddea)
 * - inotia00 (https://github.com/inotia00)
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 *
 * ------------------------------------------------------------------------
 * GPLv3 Section 7 – Additional Terms & Attribution Requirements
 * ------------------------------------------------------------------------
 *
 * This file contains substantial original work by the author(s) listed above.
 *
 * In accordance with Section 7 of the GNU General Public License v3.0,
 * the following additional terms apply to this file:
 *
 * 1. Source Credit Preservation (Section 7(b)): This specific copyright notice
 *    and the list of original authors above must be preserved in any copy
 *    or derivative work. You may add your own copyright notice below it,
 *    but you may not remove the original one.
 *
 * 2. Origin & Modification Marking (Section 7(c)): Modified versions must be
 *    clearly marked as such (e.g., by adding a "Modified by" line or a new
 *    copyright notice) and must not be misrepresented as the original work.
 *
 * 3. Version Control Attribution (Section 7(b)): Any ports or substantial
 *    modifications must retain historical authorship credit in version control
 *    systems (e.g., Git), listing original author(s) appropriately and
 *    modifiers as committers or co-authors.
 *
 * 4. User Interface Attribution (Section 7(b)): Any works containing or
 *    derived from this material must maintain a visible credit or
 *    acknowledgment to the original author(s) within the application's
 *    user interface (e.g., in an "About" or "Credits" section).
 */

package app.morphe.patches.music.misc.album

import app.morphe.extension.music.patches.misc.bindings.AlbumMusicVideoPatch
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.patch.PatchList.DISABLE_MUSIC_VIDEO_IN_ALBUM
import app.morphe.patches.music.utils.queue.target
import app.morphe.patches.music.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.music.video.information.videoIdHook
import app.morphe.patches.music.video.information.videoInformationPatch
import app.morphe.patches.music.video.playerresponse.Hook
import app.morphe.patches.music.video.playerresponse.addPlayerResponseMethodHook
import app.morphe.patches.music.video.playerresponse.playerResponseMethodHookPatch
import app.reseam.patch.PatchRuntime
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.redirectTo
import app.reseam.patch.types.Instruction

private const val VIEW = "Landroid/view/View;"
private const val MOTION_EVENT = "Landroid/view/MotionEvent;"

private val rows = SettingsRows()

@Suppress("unused")
val albumMusicVideoPatch = patch(DISABLE_MUSIC_VIDEO_IN_ALBUM.title) {
    description(DISABLE_MUSIC_VIDEO_IN_ALBUM.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC.copy(
        versions = COMPATIBILITY_YOUTUBE_MUSIC.versions - setOf("6.20.51", "7.25.53")
    ))

    dependsOn(
        settingsPatch,
        sharedResourceIdPatch,
        videoInformationPatch,
        playerResponseMethodHookPatch,
    )

    settings(musicSettings) { rows.sections() }

    execute {
        if (!installAlbumActions()) {
            log.warn("Disable music video in album: this Music version has no compatible Song/Video toggle. Skipping.")
            return@execute
        }

        addPlayerResponseMethodHook(Hook.VideoIdAndPlaylistId(AlbumMusicVideoPatch.newPlayerResponse))
        videoIdHook(AlbumMusicVideoPatch.newVideoLoaded)

        rows.addSwitchPreference(CategoryType.MISC, "revanced_disable_music_video_in_album")
        rows.addListPreference(CategoryType.MISC, "revanced_disable_music_video_in_album_redirect_type")

        DISABLE_MUSIC_VIDEO_IN_ALBUM.markIncluded()
    }
}

/** Resolves every required hook before editing, so a missing toggle leaves the app untouched. */
private fun PatchRuntime.installAlbumActions(): Boolean {
    val toggle = audioVideoSwitchToggleConstructorFingerprint.all.singleOrNull() ?: return false
    val code = toggle.method.instructions
    val clickIndex = code.indexOfFirst(::isAudioVideoSwitchSetOnClickListener)
    if (clickIndex < 0) return false

    val registration = code[clickIndex]
    val toggleViewType = registration.methodRef?.definingClass ?: return false
    val listenerRegister = registration.invokeRegisters?.getOrNull(1) ?: return false
    val click = findToggleClick(code, clickIndex, listenerRegister) ?: return false

    hookNativePillTouch(toggleViewType)
    toggle.point { where(::isAudioVideoSwitchSetOnClickListener) }.captureArgumentAs("view", 0).after {
        AlbumMusicVideoPatch.setAudioVideoSwitchToggleOnLongClickListener(capture("view"))
    }
    // The listener can be shared with other views: only a click on the toggle opens the song.
    click.target().before {
        whenTrue(AlbumMusicVideoPatch.openMusicFromToggle(param(0))) { returnVoid() }
    }

    // Snackbar suppression is cosmetic. If it's unavailable, leave the stock snackbar alone.
    snackBarAttributeFingerprint.all.singleOrNull()
        ?.let { attribute -> klass(attribute.owner).classDef.methods.singleOrNull(::isSnackBarShow) }
        ?.target()?.before { whenTrue(AlbumMusicVideoPatch.hideSnackBar()) { returnVoid() } }
    return true
}

/** The onClick of the exact listener the toggle registers, not the first constructor before it. */
private fun PatchRuntime.findToggleClick(
    code: List<Instruction>,
    clickIndex: Int,
    listenerRegister: Int,
): Method? {
    val listenerType = (clickIndex - 1 downTo 0).map(code::get).firstOrNull { instruction ->
        instruction.opcode == Opcode.INVOKE_DIRECT && instruction.methodRef?.name == "<init>" &&
            instruction.invokeRegisters?.firstOrNull() == listenerRegister
    }?.methodRef?.definingClass ?: return null

    return bytecode.findClass(listenerType)?.methods?.singleOrNull { method ->
        method.name == "onClick" && method.returnType == "V" && method.parameterTypes == listOf(VIEW) &&
            method.instructions.isNotEmpty()
    }
}

/**
 * The 9.x toggle runs its own gesture controller, which doesn't dispatch Android's long press. Older builds
 * delegate touch to View and keep the long-click listener only.
 */
private fun PatchRuntime.hookNativePillTouch(toggleViewType: String) {
    val touch = bytecode.findClass(toggleViewType)?.methods?.singleOrNull { method ->
        method.name == "onTouchEvent" && method.returnType == "Z" && method.parameterTypes == listOf(MOTION_EVENT)
    } ?: return
    val code = touch.instructions
    val isPerformClick = { instruction: Instruction ->
        val reference = instruction.methodRef
        instruction.opcode == Opcode.INVOKE_VIRTUAL && reference?.name == "performClick" &&
            reference.definingClass == toggleViewType && reference.returnType == "Z" &&
            reference.parameterTypes.isEmpty()
    }
    if (code.none(isPerformClick)) return

    // Hook the stock gesture-controller path only: its first read of the view's own state.
    val thisRegister = (touch.registersSize ?: return) - (touch.insSize ?: return)
    val isControllerRead = { instruction: Instruction ->
        instruction.opcode == Opcode.IGET_OBJECT && instruction.regB == thisRegister &&
            (instruction.regA ?: thisRegister) < thisRegister && instruction.fieldRef?.definingClass == toggleViewType
    }
    if (code.none(isControllerRead)) {
        log.warn("Disable music video in album: the native Song/Video hold hook is unavailable.")
        return
    }

    // Keep stock release and drag cleanup. Only a click made by a claimed hold is skipped.
    val target = touch.target()
    target.points { where(isPerformClick) }.all.first().redirectTo(AlbumMusicVideoPatch.performNativeToggleClick)
    target.points { where(isControllerRead) }.all.first().before {
        whenTrue(AlbumMusicVideoPatch.onNativeToggleTouch(thisObject, param(0))) { returnTrue() }
    }
}
