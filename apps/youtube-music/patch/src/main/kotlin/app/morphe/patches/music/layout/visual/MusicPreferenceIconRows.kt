// Modified by lavinhoque33, 2026-12-04
package app.morphe.patches.music.layout.visual

import app.morphe.extension.youtube.settings.icons.bindings.SettingsIcons
import app.reseam.patch.ExtClass
import app.reseam.patch.after

private const val UI = "Lapp/reseam/runtime/ui/Ui;"
private const val SETTING = "Lapp/reseam/runtime/SchemaSetting;"
private object SettingRows : ExtClass("app.reseam.runtime.SettingRows") {
    val create by method(SETTING, returns = "Lapp/reseam/runtime/ui/ListItem;")
    val ui by field(UI)
}

internal fun installMusicPreferenceIconRows() {
    SettingRows.create.target.after {
        val key = param(0).callVirtual(SETTING, "getKey", "()Ljava/lang/String;")
        val bundle = thisObject.callVirtual(SettingRows.descriptor, "getBundle", "()Lapp/reseam/runtime/ReseamBundle;")
        SettingsIcons.applyMusicRow(bundle, result, key, thisObject.field(SettingRows.ui))
    }
}
