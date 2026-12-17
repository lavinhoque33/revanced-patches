/*
 * Copyright (C) 2025-2026 anddea
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Original author(s):
 * - anddea (https://github.com/anddea)
 * - inotia00 (https://github.com/inotia00)
 * - kitadai31 (https://github.com/kitadai31)
 * - MondayNitro (https://github.com/MondayNitro)
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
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

package app.morphe.patches.youtube.general.snackbar

import app.morphe.extension.youtube.patches.general.bindings.SnackBarPatch
import app.morphe.patches.shared.drawable.addDrawableColorHook
import app.morphe.patches.shared.drawable.drawableColorHookPatch
import app.morphe.patches.shared.overrideResult
import app.morphe.patches.shared.spans.addSpanFilter
import app.morphe.patches.shared.spans.inclusiveSpanPatch
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.Constants.SPANS_PATH
import app.morphe.patches.youtube.utils.patch.PatchList.SNACK_BAR_COMPONENTS
import app.morphe.patches.youtube.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.redirectTo

private const val FILTER_CLASS_DESCRIPTOR =
    "$SPANS_PATH/SnackBarFilter;"

internal val snackBarComponentsBytecodePatch = patch {
    dependsOn(
        settingsPatch,
        sharedResourceIdPatch,
        drawableColorHookPatch,
        inclusiveSpanPatch,
    )

    execute {
        // Let YouTube skip displaying the snackbar while still running its callbacks.
        SnackbarDisplayFingerprintMatch0.next { opcode(Opcode.MOVE_RESULT) }
            .overrideResult { SnackBarPatch.hideSnackbar(it) }

        BottomUiContainerFingerprintMatch0.before { SnackBarPatch.hideSnackBar(param(0)) }

        val darkThemeField = BottomUiContainerThemeFingerprintMatch0
            .next { opcode(Opcode.SGET_OBJECT) }
            .field("darkThemeField")

        BottomUiContainerThemeFingerprint.points {
            opcode(Opcode.SGET_OBJECT)
            field { owner(darkThemeField.owner); name(darkThemeField.name); type(darkThemeField.type) }
        }.forEach {
            val appThemeRegister = comparedThemeRegister()
            previous {
                opcode(Opcode.MOVE_RESULT_OBJECT)
                if (appThemeRegister != null) where { regA == appThemeRegister }
            }
                .captureAs("appTheme")
                .next {
                    opcode(Opcode.SGET_OBJECT)
                    field { owner(darkThemeField.owner); name(darkThemeField.name); type(darkThemeField.type) }
                }
                .captureAs("darkTheme")
                .after {
                    // The app theme is read as the theme type afterwards.
                    capture("appTheme").assign(
                        SnackBarPatch.invertSnackBarThemeEnum(capture("appTheme"), capture("darkTheme"))
                            .cast(darkThemeField.type)
                    )
                }
        }

        LithoSnackBarFingerprint.before { SnackBarPatch.enterLithoSnackBarCreation() }
        LithoSnackBarFingerprint.after { SnackBarPatch.exitLithoSnackBarCreation() }

        val backGroundColor = LithoSnackBarFingerprint.points {
            invokeVirtual { name("setBackgroundColor") }
        }.all.last()
        backGroundColor.captureArgumentAs("view", 0).next { }.after {
            SnackBarPatch.setLithoSnackBarBackground(capture("view"))
        }
        backGroundColor.redirectTo(SnackBarPatch.setLithoSnackBarBackgroundColor)

        LithoSnackBarFingerprint.points { checkCast("Landroid/widget/FrameLayout;") }.forEach {
            captureAs("view").after { SnackBarPatch.setLithoSnackBarBackground(capture("view")) }
        }

        classTarget("LithoSnackBarFingerprint class") { LithoSnackBarFingerprint.method.classDef }
            .method("<init>")
            .before {
                paramOfType("Landroid/content/Context;").assign(
                    SnackBarPatch.invertSnackBarThemeContext(paramOfType("Landroid/content/Context;"))
                )
                SnackBarPatch.setLithoSnackBarView(paramOfType("Landroid/widget/FrameLayout;"))
                SnackBarPatch.hideLithoSnackBar(paramOfType("Landroid/widget/FrameLayout;"))
            }

        listOf(
            LegacySnackBarConstructorFingerprint,
            YouTubeSnackBarConstructorFingerprint
        ).forEach { fingerprint ->
            fingerprint.point { invokeDirect { name("<init>") } }.after {
                param(0).assign(SnackBarPatch.invertSnackBarThemeContext(param(0)))
            }
        }

        val radius = resources.id("dimen", "snackbar_corner_radius")?.toLong()
        val outline = radius?.let {
            methods("Stock snack bar outline") {
                name("getOutline")
                params("Landroid/view/View;", "Landroid/graphics/Outline;")
                literals(it)
            }.points {
                literal(it)
                then { invokeVirtual { owner("Landroid/content/res/Resources;"); name("getDimension"); params("I") } }
            }.all.singleOrNull()
        }
        if (outline != null) outline.redirectTo(SnackBarPatch.getOutlineRadius)
        else log.warn("Snack bar components: keeping the stock outline; its radius lookup is unavailable.")

        addDrawableColorHook(SnackBarPatch.getLithoColor, passDrawable = true)
        addSpanFilter(FILTER_CLASS_DESCRIPTOR)
    }
}

private const val SNACK_BAR_COLOR_ATTR = "snackBarColor"
private const val SNACK_BAR_COLOR_DARK = "revanced_snack_bar_color_dark"
private const val SNACK_BAR_COLOR_LIGHT = "revanced_snack_bar_color_light"

private val rows = SettingsRows()

@Suppress("unused")
val snackBarComponentsPatch = patch(SNACK_BAR_COMPONENTS.title) {
    description(SNACK_BAR_COMPONENTS.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(
        settingsPatch,
        snackBarComponentsBytecodePatch,
    )

    settings(youtubeSettings) { rows.sections() }

    execute {
        // Snack bars use the inverse appearance of the app by default.
        resources.addColor(SNACK_BAR_COLOR_DARK, "@color/yt_black3")
        resources.addColor(SNACK_BAR_COLOR_LIGHT, "@color/yt_white3")
        resources.addAttr(SNACK_BAR_COLOR_ATTR, "reference|color")
        mapOf(
            "Base.Theme.YouTube.Dark" to SNACK_BAR_COLOR_LIGHT,
            "Base.Theme.YouTube.Light" to SNACK_BAR_COLOR_DARK,
        ).forEach { (theme, color) -> resources.styleIn(theme, "") { this[SNACK_BAR_COLOR_ATTR] = "@color/$color" } }
        resources.addDimen("snackbar_corner_radius", "8.0dip")

        val snackbar = "snackbar_rounded_corners_background"
        resources.addFile(
            "drawable", snackbar, "res/drawable/$snackbar.xml",
            """<drawable xmlns:android="http://schemas.android.com/apk/res/android" class="$SNACK_BAR_DRAWABLE">
                <solid android:color="?attr/$SNACK_BAR_COLOR_ATTR"/>
                <corners android:radius="@dimen/snackbar_corner_radius"/>
            </drawable>""".trimIndent().encodeToByteArray(),
        )
        runtimePlaylistShape("playlist_entry_point_corner_drawable", "Playlist")
        val roundedPlaylist = "playlist_entry_point_rounded_drawable"
        if (resources.exists("drawable", roundedPlaylist)) {
            runtimePlaylistShape(roundedPlaylist, "RoundedPlaylist")
        }
        if (resources.exists("drawable", "media_picker_snackbar_rounded_corners_background")) {
            resources.editXml("drawable", "media_picker_snackbar_rounded_corners_background") {
                val shape = findByTag("shape").single()
                val drawable = createElement("drawable")
                drawable["class"] = "$SNACK_BAR_DRAWABLE\$RadiusOnly"
                for (child in shape.children) drawable.appendChild(child.clone(true))
                drawable.children.single { it.tag == "corners" }.apply {
                    for (corner in listOf("bottomLeftRadius", "bottomRightRadius", "topLeftRadius", "topRightRadius")) {
                        removeAttribute("android:$corner")
                    }
                    this["android:radius"] = "@dimen/snackbar_corner_radius"
                }
                checkNotNull(shape.parent).insertBefore(drawable, shape)
                shape.remove()
            }
        }

        rows.addPreference(arrayOf("PREFERENCE_SCREEN: GENERAL", "SETTINGS: SNACK_BAR_COMPONENTS"))
        SNACK_BAR_COMPONENTS.markIncluded()
    }
}

private const val SNACK_BAR_DRAWABLE = "app.morphe.extension.youtube.patches.general.SnackBarDrawable"

/**
 * The app theme is the other operand of the comparison that follows this dark theme read.
 * Since 21.49 the previous method call returns the context, and not the app theme.
 * Null when no comparison follows, and the previous method call returns the app theme.
 */
private fun PointTarget.comparedThemeRegister(): Int? {
    val comparison = method.method.instructions.getOrNull(index + 1) ?: return null
    if (comparison.opcode != Opcode.IF_NE && comparison.opcode != Opcode.IF_EQ) return null

    return if (comparison.regA == instruction.regA) comparison.regB else comparison.regA
}

private fun PatchRuntime.runtimePlaylistShape(name: String, subclass: String) {
    val wrapper = """<drawable xmlns:android="http://schemas.android.com/apk/res/android"
        class="$SNACK_BAR_DRAWABLE${'$'}$subclass"/>""".trimIndent().encodeToByteArray()
    for (file in resources.files("drawable", name)) {
        if (!file.path.endsWith(".xml")) continue
        // XML handles are cached by path. Read the stock binary from a separate path before replacing it.
        val stockPath = "${file.path}.rvx-stock"
        files.write(stockPath, checkNotNull(files.read(file.path)))
        try {
            files.xml(stockPath).use { stock ->
                resources.addFile("drawable", name, file.path, wrapper, file.qualifiers)
                files.editXml(file.path) {
                    for (attribute in listOf("shape", "innerRadius", "innerRadiusRatio", "thickness", "thicknessRatio", "useLevel")) {
                        val key = "android:$attribute"
                        stock.root[key]?.let { root[key] = it }
                    }
                    for (child in stock.root.children) root.appendChild(adopt(child))
                }
            }
        } finally {
            files.delete(stockPath)
        }
    }
}
