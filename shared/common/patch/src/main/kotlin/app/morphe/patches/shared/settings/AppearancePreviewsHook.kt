// Modified by lavin33, 2026-12-04
package app.morphe.patches.shared.settings

import app.morphe.extension.shared.settings.bindings.AppearancePreviews
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.klass
import app.reseam.patch.method

private const val CHOICE = $$"Lapp/reseam/runtime/SchemaSetting$Choice;"
private const val OPTION = $$"Lapp/reseam/runtime/SchemaSetting$Choice$Option;"
private const val STRING = "Ljava/lang/String;"

internal fun installAppearancePreviews(music: Boolean) {
    // Bridge the runtime's internal option type without relying on translated labels or reflection.
    klass(OPTION).apply {
        classDef.addInterface(AppearancePreviews.Option.descriptor)
        addMethod("patch_previewValue", "()$STRING") {
            returnValue(thisObject.callVirtual(OPTION, "getValue", "()$STRING"))
        }
    }

    klass(CHOICE).method("getOptions").after {
        val key = thisObject.callVirtual(CHOICE, "getKey", "()$STRING")
        result.assign(AppearancePreviews.visibleThemeOptions(key, result))
    }

    // Reseam 1.6 builds a choice dialog's options here, after it has resolved their titles.
    klass("app.reseam.runtime.TextualRowsKt").method("dialogOptions").after {
        val setting = param(1)
        val options = setting.callVirtual(CHOICE, "getOptions", "()Ljava/util/List;")
        val key = setting.callVirtual(CHOICE, "getKey", "()$STRING")
        val ui = param(0).callVirtual("Lapp/reseam/runtime/SettingRows;", "getUi", "()Lapp/reseam/runtime/ui/Ui;")
        result.assign(AppearancePreviews.dialogOptions(result, options, key, ui, bool(music)))
    }
}
