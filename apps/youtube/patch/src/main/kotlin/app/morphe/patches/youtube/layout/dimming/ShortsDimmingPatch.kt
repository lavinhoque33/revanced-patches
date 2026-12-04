// Modified by lavinhoque33, 2026-12-03

package app.morphe.patches.youtube.layout.dimming

import app.morphe.patches.shared.descendants
import app.morphe.patches.youtube.utils.patch.PatchList.HIDE_SHORTS_DIMMING
import app.morphe.patches.youtube.utils.playservice.is_21_39_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.PatchRuntime
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.resourceRef
import app.reseam.patch.types.MethodRef

private const val SCRIM_VIEW = "app.morphe.extension.youtube.patches.shorts.ShortsScrimView"
private const val SCRIM_DESCRIPTOR = "Lapp/morphe/extension/youtube/patches/shorts/ShortsScrimView;"
private const val VIEW = "Landroid/view/View;"
private const val CONTEXT_CONSTRUCTOR = "(Landroid/content/Context;)V"
private const val VERTICAL_SCRIMS = "reel_player_overlay_v2_scrims_vertical"
private const val BOTTOM_SCRIM = "reel_scrim_shorts_while_bottom_gradient"
private val viewConstructor = MethodRef(VIEW, "<init>", CONTEXT_CONSTRUCTOR)
private val setId = MethodRef(VIEW, "setId", "(I)V")

// The three stock layouts use only these attributes on the selected background-only View tags.
private val scrimAttributes = arrayOf(
    "id", "background", "visibility", "layout_width", "layout_height", "layout_gravity",
    "layout_alignParentTop", "layout_alignParentBottom", "layout_above",
)

private fun PatchRuntime.replaceScrims(layout: String, vararg names: String, parentName: String? = null) {
    val ids = names.map { requireNotNull(resources.id("id", it)) }
    val parentId = parentName?.let { requireNotNull(resources.id("id", it)) }
    val paths = resources.paths("layout", layout)
    check(paths.isNotEmpty()) { "Missing Shorts layout $layout" }
    for (path in paths) {
        files.editXml(path) {
            val scrims = root.descendants().filter { element ->
                element.tag == "View" && element.children.isEmpty() && element["android:background"] != null &&
                    element["android:id"]?.let(::resourceRef) in ids &&
                    (parentId == null || element.parent?.get("android:id")?.let(::resourceRef) == parentId)
            }.toList()
            check(scrims.size == ids.size) { "Missing or ambiguous Shorts scrims in $layout ($path)" }
            for (scrim in scrims) {
                // Reseam 1.4 does not expose tag renaming. Recreate only the audited leaf View.
                val replacement = createElement(SCRIM_VIEW)
                for (name in scrimAttributes) {
                    val attribute = "android:$name"
                    val value = scrim[attribute] ?: continue
                    val resource = resourceRef(value)
                    if (resource != null) replacement.setResourceRef(attribute, resource)
                    else replacement[attribute] = value
                }
                requireNotNull(scrim.parent).insertBefore(replacement, scrim)
                scrim.remove()
            }
        }
    }
}

private class ScrimCreation(val method: Method, val index: Int, val view: Int, val context: Int) {
    fun install() {
        // Keep the uninitialized reference in the same register and retain every original branch.
        method.replaceInstruction(index, buildInstructions { newInstance(view, SCRIM_DESCRIPTOR) }.single())
        method.replaceInstruction(index + 1, buildInstructions {
            invokeDirect(SCRIM_DESCRIPTOR, "<init>", CONTEXT_CONSTRUCTOR, view, context)
        }.single())
    }
}

private fun findProgrammaticScrim(id: Long): ScrimCreation {
    val candidates = methods("Shorts programmatic bottom scrim") {
        name("<init>")
        literals(id)
        calls(setId)
    }.all
    val matches = candidates.flatMap { target ->
        val method = target.method
        val code = method.instructions
        (2 until code.lastIndex).mapNotNull { i ->
            val allocation = code[i - 2]
            val constructor = code[i - 1]
            val literal = code[i]
            val setter = code[i + 1]
            if (literal.literal != id || setter.methodRef != setId || setter.opcode != Opcode.INVOKE_VIRTUAL ||
                allocation.opcode != Opcode.NEW_INSTANCE || allocation.typeRef != VIEW ||
                constructor.opcode != Opcode.INVOKE_DIRECT || constructor.methodRef != viewConstructor
            ) return@mapNotNull null

            val view = requireNotNull(allocation.regA)
            val args = requireNotNull(constructor.invokeRegisters)
            val setterArgs = requireNotNull(setter.invokeRegisters)
            if (args[0] != view || setterArgs[0] != view || setterArgs[1] != literal.regA) return@mapNotNull null
            ScrimCreation(method, i - 2, view, args[1])
        }
    }
    return matches.singleOrNull() ?: error("Expected one Shorts bottom scrim constructor, found ${matches.size}")
}

private val rows = SettingsRows()

/** Runtime option in Shorts components; leaving it off retains the stock drawing. */
internal val shortsDimmingPatch = patch {
    dependsOn(settingsPatch, versionCheckPatch)
    settings(youtubeSettings) { rows.sections() }

    execute {
        val programmaticScrim = if (is_21_39_or_greater) {
            findProgrammaticScrim(requireNotNull(resources.id("id", BOTTOM_SCRIM)).toLong())
        } else null

        // On older versions only the XML names this class, so link the extension explicitly.
        klass(SCRIM_DESCRIPTOR).classDef
        replaceScrims(
            "reel_player_overlay_scrims",
            "reel_scrim_vertical_top", "reel_scrim_vertical_bottom_static",
            "reel_scrim_vertical_bottom_gradient", BOTTOM_SCRIM,
            parentName = VERTICAL_SCRIMS,
        )
        replaceScrims("reel_watch_fragment", "reel_scrim_shorts_while_top")
        replaceScrims("reel_player_overlay", BOTTOM_SCRIM)
        programmaticScrim?.install()
        rows.addPreference(arrayOf("SETTINGS: HIDE_SHORTS_DIMMING"))
        HIDE_SHORTS_DIMMING.markIncluded()
    }
}
