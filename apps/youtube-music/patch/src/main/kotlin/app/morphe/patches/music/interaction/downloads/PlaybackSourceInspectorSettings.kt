/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.PlaybackSourceInspectorDialog
import app.morphe.patches.shared.ANYWHERE
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.reseam.patch.PatchRuntime
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.dex.Opcode
import app.reseam.patch.method
import app.reseam.patch.point

private const val IMAGE_VIEW = "Landroid/widget/ImageView;"
private const val CLICK_LISTENER = "Landroid/view/View\$OnClickListener;"
private const val WATCH_WHILE = "Lcom/google/android/apps/youtube/music/watchpage"

private val WATCH_WHILE_LAYOUTS = setOf("$WATCH_WHILE/mpp/MppWatchWhileLayout;", "$WATCH_WHILE/ui/WatchWhileLayout;")

/** The expanded player's constructor, which looks up the three-dot menu button of Now Playing. */
private val PlayerMenuFingerprint = method("PlayerMenuFingerprint") {
    name("<init>")
    returns("V")
    literals(getResourceId(ResourceType.ID, "contextual_menu"))
    custom { parameterTypes.firstOrNull() in WATCH_WHILE_LAYOUTS }
}

/**
 * Lets a touch and hold on the Now Playing menu button open the inspector. It binds after the original click
 * listener is set, on the same button. A version that does not resolve keeps the settings row and loses only the
 * shortcut.
 */
internal fun PatchRuntime.installPlayerMenuShortcut() {
    val listener = runCatching {
        PlayerMenuFingerprint.point {
            literal(getResourceId(ResourceType.ID, "contextual_menu"))
            then(within = 2) { invokeVirtual { name("findViewById"); params("I"); returns("Landroid/view/View;") } }
            then(within = 2) { opcode(Opcode.MOVE_RESULT_OBJECT) }
            then(within = 2) { checkCast(IMAGE_VIEW) }
            then(within = ANYWHERE) {
                invokeVirtual { owner(IMAGE_VIEW); name("setOnClickListener"); params(CLICK_LISTENER) }
            }
        }.also { it.index }
    }.getOrElse {
        log.warn("Playback source inspector: Now Playing menu shortcut unavailable: ${it.message}")
        return
    }

    listener.captureArgumentAs("menu", 0).after { PlaybackSourceInspectorDialog.bindPlayerMenu(capture("menu")) }
    PlaybackSourceInspectorDialog.hasNowPlayingShortcut.target.alwaysReturn(true)
    log.info("Playback source inspector: Now Playing menu shortcut hooked.")
}
