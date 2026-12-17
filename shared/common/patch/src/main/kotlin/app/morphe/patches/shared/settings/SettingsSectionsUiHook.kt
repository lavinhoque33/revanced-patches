/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.shared.settings

import app.morphe.extension.shared.settings.bindings.RvxSettingsSectionsUi
import app.reseam.patch.MethodTarget
import app.reseam.patch.PointTarget
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.jumps
import app.reseam.patch.point
import app.reseam.patch.points

private const val TOP_BAR = "Lapp/reseam/runtime/ui/TopBar;"
private const val SCROLL = "Landroid/widget/ScrollView;"

internal fun installSettingsSectionsUi() {
    val page = SettingsScreen.settingsPage.target
    val groups = page.point {
        invokeStatic { owner("app.reseam.runtime.PageContentsKt"); name("pageContents") }
    }.next { resultOf() }.captureAs("groups", "Ljava/util/List;")
    val about = page.point {
        invokeStatic { owner("app.reseam.runtime.AboutCardKt"); name("aboutCard") }
    }
    val backup = page.point {
        invokeVirtual { owner("app.reseam.runtime.SettingsSchema"); name("getStoresValues") }
    }
    page.moveRootControls(about)
    page.moveRootControls(backup)
    groups.after {
        val pageId = param(2).openPageId()
        capture("groups").assign(RvxSettingsSectionsUi.groupRootLinks(capture("groups"), param(0), pageId))
    }
    page.after {
        whenTrue(param(2).openPageId().callVirtual("Ljava/lang/String;", "isEmpty", "()Z")) {
            val view = result.callVirtual("app.reseam.runtime.BuiltPage", "getView", "()Landroid/view/View;")
                .cast("Landroid/view/ViewGroup;")
            val bar = view.callVirtual("Landroid/view/ViewGroup;", "getChildAt", "(I)Landroid/view/View;", int(0))
                .cast(TOP_BAR)
            val scroll = result.callVirtual("app.reseam.runtime.BuiltPage", "getScroll", "()$SCROLL")
            RvxSettingsSectionsUi.installSearchToolbar(bar, scroll, param(0), param(1))
        }
    }
}

/** Redirect only the root guards; keep the renderer, About card, transfer controls and handlers. */
private fun MethodTarget.moveRootControls(firstCall: PointTarget) {
    val guard = firstCall.previous { opcode(Opcode.IF_EQZ) }
    val skipIndex = checkNotNull(method.jumps(guard.index)?.branch)
    check(skipIndex > firstCall.index) { "Not a settings root guard before ${firstCall.instruction}" }
    val skip = points { where { true } }.all.single { it.index == skipIndex }
    val show = guard.next { where { true } }
    guard.before {
        whenFalse(RvxSettingsSectionsUi.showBackupControls(param(0), param(2).openPageId())) { jumpTo(skip) }
        jumpTo(show)
    }
}
