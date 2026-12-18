/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-03
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.layout.music

import app.morphe.extension.youtube.patches.bindings.OverrideYouTubeMusicButtonsPatch
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.patch.PatchList.OVERRIDE_YOUTUBE_MUSIC_BUTTONS
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.alwaysReturn
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.redirectTo

private const val INTENT = "android.content.Intent"
private const val ACTION_MAIN = "android.intent.action.MAIN"
private const val CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER"

private val appDeepLink = method("Music app deep link endpoint") {
    returns("V")
    paramCount(2)
    param(1, "Ljava/util/Map;")
    strings("com.google.android.libraries.youtube.innertube.endpoint.tag")
    calls { owner("Landroid/content/pm/PackageManager;"); name("getApplicationInfo"); params("Ljava/lang/String;", "I") }
    calls { owner("Landroid/content/pm/PackageManager;"); name("getLaunchIntentForPackage") }
}

private val rows = SettingsRows()

@Suppress("unused")
val overrideYouTubeMusicButtonsPatch = patch(OVERRIDE_YOUTUBE_MUSIC_BUTTONS.title) {
    description(OVERRIDE_YOUTUBE_MUSIC_BUTTONS.summary)
    dependsOn(settingsPatch)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    settings(youtubeSettings) { rows.sections() }

    execute {
        rows.addPreference(
            arrayOf(
                "PREFERENCE_SCREEN: GENERAL",
                "SETTINGS: HOOK_BUTTONS",
                "SETTINGS: OVERRIDE_YOUTUBE_MUSIC_BUTTONS"
            )
        )
        OVERRIDE_YOUTUBE_MUSIC_BUTTONS.markIncluded()
        OverrideYouTubeMusicButtonsPatch.isPatchIncluded.target.alwaysReturn(true)

        val packageLookup = appDeepLink.point {
            invoke { owner("Landroid/content/pm/PackageManager;"); name("getApplicationInfo"); params("Ljava/lang/String;", "I") }
        }
        packageLookup.redirectTo(OverrideYouTubeMusicButtonsPatch.getApplicationInfo)

        bytecode.redirectCalls(INTENT, "setPackage", OverrideYouTubeMusicButtonsPatch.overrideSetPackage)
        bytecode.redirectCalls(INTENT, "setData", OverrideYouTubeMusicButtonsPatch.overrideSetData)
        bytecode.redirectCalls(INTENT, "setComponent", OverrideYouTubeMusicButtonsPatch.overrideSetComponent)
    }
}

/**
 * Install-only: discovering any launchable client without QUERY_ALL_PACKAGES needs a launcher query in the manifest.
 * A mounted app keeps the manifest of the installed app and asks RVX Runtime to look the clients up instead.
 */
@Suppress("unused")
val overrideYouTubeMusicButtonsLauncherQueryPatch = patch(YouTubePatchStrings.overrideYoutubeMusicButtonsLauncherQuery) {
    description(YouTubePatchStrings.overrideYoutubeMusicButtonsLauncherQueryDescription)
    dependsOn(overrideYouTubeMusicButtonsPatch)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    execute {
        // Discover arbitrary launchable clients without QUERY_ALL_PACKAGES. The manifest change
        // makes this patch install-only, not the settings host or any other YouTube patch.
        manifest.edit {
            val queries = findByTag("queries")
            val hasLauncherQuery = queries.flatMap { it.children }.any { intent ->
                intent.tag == "intent" &&
                        intent.children.any { it.tag == "action" && it["android:name"] == ACTION_MAIN } &&
                        intent.children.any { it.tag == "category" && it["android:name"] == CATEGORY_LAUNCHER }
            }
            if (!hasLauncherQuery) {
                val intent = createElement("intent").apply {
                    appendChild(createElement("action").apply { this["android:name"] = ACTION_MAIN })
                    appendChild(createElement("category").apply { this["android:name"] = CATEGORY_LAUNCHER })
                }
                queries.firstOrNull()?.appendChild(intent) ?: root.insertBefore(
                    createElement("queries").apply { appendChild(intent) },
                    findByTag("application").single(),
                )
            }
        }
    }
}
