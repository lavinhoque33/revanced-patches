/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04
 */
package app.morphe.patches.youtube.layout.visual

import app.morphe.extension.youtube.settings.icons.bindings.SettingsIcons
import app.reseam.patch.ExtClass
import app.reseam.patch.PatchRuntime
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.point
import app.reseam.patch.reserveLocal

private const val SETTING_ROWS = "Lapp/reseam/runtime/SettingRows;"
private const val SCHEMA_SETTING = "Lapp/reseam/runtime/SchemaSetting;"
private const val LIST_ITEM = "Lapp/reseam/runtime/ui/ListItem;"
private const val UI = "Lapp/reseam/runtime/ui/Ui;"
private const val STRING = "Ljava/lang/String;"
private const val BUNDLE = "Lapp/reseam/runtime/ReseamBundle;"
private const val PAGE = "Lapp/reseam/runtime/SettingsSchema\$Page;"

private object SettingRows : ExtClass(SETTING_ROWS) {
    val create by method(SCHEMA_SETTING, returns = LIST_ITEM)
    val ui by field(UI)
}

/** A missing stock glyph leaves the corresponding RVX icon in place. */
internal fun PatchRuntime.addYouTubeScreenIcons() {
    val prefix = "yt_outline_experimental_"
    for ((key, glyph) in youtubeStockIcons) {
        copyStockGlyph("${prefix}${glyph}_vd_theme_24", "${key}_icon_youtube")
    }
    val wand = "${prefix}magic_wand_vd_theme_24"
    copyStockGlyph(wand, "revanced_settings_key_icon_youtube")
    copyStockGlyph(wand, "revanced_settings_cairo_key_icon_youtube")
}

private fun PatchRuntime.copyStockGlyph(source: String, target: String) {
    if (!resources.exists("drawable", source, "")) return

    val path = resources.path("drawable", source)
    if (!path.endsWith(".xml")) return

    val artwork = files.read(path) ?: return
    val output = "res/drawable/$target.xml"
    files.write(output, artwork)
    resources.addFile("drawable", target, output)
}

/** Reuses Reseam's icon slot, so changing styles does not shift the text baseline or margins. */
internal fun installSettingsIconRows() {
    SettingRows.create.target.after {
        val key = param(0).callVirtual(SCHEMA_SETTING, "getKey", "()$STRING")
        val bundle = thisObject.callVirtual(SETTING_ROWS, "getBundle", "()$BUNDLE")
        SettingsIcons.applyRow(bundle, result, key, thisObject.field(SettingRows.ui), bool(false))
    }

    val page = klass("app.reseam.runtime.SettingsScreenKt").method("settingsPage")
    val pageKey = page.reserveLocal("rvxPageIconKey", STRING)
    val icon = page.point { invokeVirtual { owner(PAGE); name("getIcon") } }
    icon.captureArgumentAs("page", 0, PAGE).before {
        local(pageKey).assign(capture("page").callVirtual(PAGE, "getId", "()$STRING"))
    }
    // Runs after the move-result, so the invoke keeps its result register.
    icon.next { invokeVirtual { owner(LIST_ITEM); name("icon") } }
        .next { resultOf() }.captureAs("row", LIST_ITEM).after {
            SettingsIcons.applyRow(param(0), capture("row"), local(pageKey), param(1), bool(true))
        }
}
