/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3287
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-11-30
 * Modified by lavinhoque33, 2026-12-04
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.layout.shortsicons

import app.morphe.patches.shared.bundledResourceOrNull
import app.morphe.patches.shared.copyResources
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.patch.PatchList.SHORTS_ICON_STYLE
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.PatchRuntime
import app.reseam.patch.patch

private const val EXTENSION_ICON_DRAWABLE_PATH = "app.morphe.extension.youtube.patches.shortsicons.ShortsIconDrawable"

/** Prefix of the name an app icon is kept under once a wrapper drawable takes its place. */
private const val ORIGINAL_ICON_PREFIX = "morphe_"

private val BITMAP_EXTENSIONS = setOf("png", "webp")

private val rows = SettingsRows()

private const val RESOURCE_DIRECTORY = "youtube/shortsicons"

private const val BITMAP_STYLE_DIRECTORY = "youtube/shorts/actionbuttons"

// The styles that were once chosen with the Custom Shorts action buttons patch, by the name of their folder.
// The drawables of a style end with this name, like morphe_shorts_like_cairo.
private val bitmapStyles = listOf(
    "cairo",
    "outline",
    "outlinecircle",
    "round",
    "youtubeoutline",
)

private val bitmapDensities = listOf(
    "xxxhdpi",
    "xxhdpi",
    "xhdpi",
    "hdpi",
    "mdpi",
)

// The bitmap of a style, by the app icon it replaces, and the base name of the drawables of that role.
private val bitmapRoles = mapOf(
    "ic_right_like_off_shadowed" to "morphe_shorts_like",
    "ic_right_like_on_shadowed" to "morphe_shorts_like_fill",
    "ic_right_like_on_32c" to "morphe_shorts_like_fill_32c",
    "ic_right_dislike_off_shadowed" to "morphe_shorts_dislike",
    "ic_right_dislike_on_shadowed" to "morphe_shorts_dislike_fill",
    "ic_right_dislike_on_32c" to "morphe_shorts_dislike_fill_32c",
    "ic_right_comment_shadowed" to "morphe_shorts_comment",
    "ic_right_share_shadowed" to "morphe_shorts_share",
    "ic_remix_filled_white_shadowed" to "morphe_shorts_remix",
    "ic_remix_filled_white_24" to "morphe_shorts_remix_24",
)

// The vector of a style, like the bitmap above. Only the apps from before 21.13 have these icons.
private val vectorRoles = mapOf(
    "ic_right_like_off_32c" to "morphe_shorts_like_32c",
    "ic_right_dislike_off_32c" to "morphe_shorts_dislike_32c",
    "ic_right_comment_32c" to "morphe_shorts_comment_32c",
    "ic_right_share_32c" to "morphe_shorts_share_32c",
)

// The icons above the Shorts player, by the name they have in the app, with the bold icon of the styles
// that replace them.
private val topBarIcons = mapOf(
    "reel_camera_bold_24dp" to "morphe_shorts_top_camera",
    "reel_more_vertical_bold_24dp" to "morphe_shorts_top_more",
    "reel_search_bold_24dp" to "morphe_shorts_top_search",
)

private val styleSuffixes = listOf(
    "_fluent",
    "_phosphor",
    "_phosphor_light",
    "_phosphor_duotone",
    "_ionicons",
    "_sharp",
)

private val styledIconBaseNames = listOf(
    "morphe_shorts_heart",
    "morphe_shorts_heart_fill",
    "morphe_shorts_comment",
    "morphe_shorts_save",
    "morphe_shorts_save_fill",
    "morphe_shorts_share",
    "morphe_shorts_remix",
    "morphe_shorts_like",
    "morphe_shorts_like_fill",
    "morphe_shorts_dislike",
    "morphe_shorts_dislike_fill",
    // The buttons that this fork adds to the Shorts action buttons.
    "morphe_shorts_download",
    "morphe_shorts_description",
    "morphe_shorts_quality",
)

// App icon of a Shorts action button and the wrapper that takes its place.
// The yt_delhi icons are the Shorts player since 21.21, the youtube_shorts icons are the older one.
private val shortsIcons = listOf(
    "yt_delhi_heart_outline_24dp" to "DelhiHeart",
    "yt_delhi_heart_fill_white_24dp" to "DelhiHeartFill",
    "yt_delhi_comment_24dp" to "DelhiComment",
    "yt_delhi_bookmark_not_filled_24dp" to "DelhiSave",
    "yt_delhi_bookmark_filled_24dp" to "DelhiSaveFill",
    "yt_delhi_share_24dp" to "DelhiShare",
    "yt_delhi_remix_24dp" to "DelhiRemix",
    "yt_delhi_thumbs_up_not_filled_24dp" to "DelhiLike",
    "yt_delhi_thumbs_up_filled_24dp" to "DelhiLikeFill",
    "yt_delhi_thumbs_down_not_filled_24dp" to "DelhiDislike",
    "yt_delhi_thumbs_down_filled_24dp" to "DelhiDislikeFill",
    "youtube_shorts_heart_outline_32dp" to "ShortsHeart",
    "youtube_shorts_heart_fill_32dp" to "ShortsHeartFill",
    "youtube_shorts_heart_off_32dp" to "ShortsHeartOff",
    "youtube_shorts_comment_outline_32dp" to "ShortsComment",
    "youtube_shorts_save_outline_32dp" to "ShortsSave",
    "youtube_shorts_save_fill_32dp" to "ShortsSaveFill",
    "youtube_shorts_share_outline_32dp" to "ShortsShare",
    "youtube_shorts_remix_outline_32dp" to "ShortsRemix",
    "youtube_shorts_like_outline_32dp" to "ShortsLike",
    "youtube_shorts_like_fill_32dp" to "ShortsLikeFill",
    "youtube_shorts_dislike_outline_32dp" to "ShortsDislike",
    "youtube_shorts_dislike_fill_32dp" to "ShortsDislikeFill",
)

// The icons the Shorts player showed before the youtube_shorts icons, and still has in some layouts.
private val legacyShortsIcons = listOf(
    "ic_right_like_off_shadowed" to "RightLike",
    "ic_right_like_on_shadowed" to "RightLikeFill",
    "ic_right_like_on_32c" to "RightLikeFill32c",
    "ic_right_like_off_32c" to "RightLike32c",
    "ic_right_dislike_off_shadowed" to "RightDislike",
    "ic_right_dislike_on_shadowed" to "RightDislikeFill",
    "ic_right_dislike_on_32c" to "RightDislikeFill32c",
    "ic_right_dislike_off_32c" to "RightDislike32c",
    "ic_right_comment_shadowed" to "RightComment",
    "ic_right_comment_32c" to "RightComment32c",
    "ic_right_share_shadowed" to "RightShare",
    "ic_right_share_32c" to "RightShare32c",
    "ic_remix_filled_white_shadowed" to "RightRemix",
    "ic_remix_filled_white_24" to "RightRemix24",
    "reel_camera_bold_24dp" to "TopCamera",
    "reel_more_vertical_bold_24dp" to "TopMore",
    "reel_search_bold_24dp" to "TopSearch",
)

// Modern Shorts action button names requested by server-side layouts.
// An older app that does not have them gets them as aliases of the icons it has.
private val modernDrawableAliases = mapOf(
    "youtube_shorts_like_outline_32dp" to "@drawable/ic_right_like_off_shadowed",
    "youtube_shorts_like_fill_32dp" to "@drawable/ic_right_like_on_shadowed",
    "youtube_shorts_thumbs_up_outline_28dp" to "@drawable/ic_right_like_off_shadowed",
    "youtube_shorts_thumbs_up_fill_28dp" to "@drawable/ic_right_like_on_shadowed",
    "youtube_shorts_dislike_outline_32dp" to "@drawable/ic_right_dislike_off_shadowed",
    "youtube_shorts_dislike_fill_32dp" to "@drawable/ic_right_dislike_on_shadowed",
    "youtube_shorts_thumbs_down_outline_28dp" to "@drawable/ic_right_dislike_off_shadowed",
    "youtube_shorts_thumbs_down_fill_28dp" to "@drawable/ic_right_dislike_on_shadowed",
    "youtube_shorts_comment_outline_28dp" to "@drawable/ic_right_comment_shadowed",
    "youtube_shorts_comment_outline_32dp" to "@drawable/ic_right_comment_shadowed",
    "youtube_shorts_share_outline_28dp" to "@drawable/ic_right_share_shadowed",
    "youtube_shorts_share_outline_32dp" to "@drawable/ic_right_share_shadowed",
    "youtube_shorts_remix_outline_28dp" to "@drawable/ic_remix_filled_white_shadowed",
    "youtube_shorts_remix_outline_32dp" to "@drawable/ic_remix_filled_white_shadowed",
    "youtube_shorts_heart_outline_28dp" to "@drawable/youtube_shorts_heart_off_32dp",
    "youtube_shorts_heart_outline_32dp" to "@drawable/youtube_shorts_heart_off_32dp",
    "youtube_shorts_heart_fill_28dp" to "@drawable/youtube_shorts_heart_on_32dp",
    "youtube_shorts_heart_fill_32dp" to "@drawable/youtube_shorts_heart_on_32dp",
    "youtube_shorts_save_outline_28dp" to "@drawable/yt_outline_bookmark_black_24",
    "youtube_shorts_save_outline_32dp" to "@drawable/yt_outline_bookmark_black_24",
    "youtube_shorts_save_fill_28dp" to "@drawable/yt_fill_bookmark_black_24",
    "youtube_shorts_save_fill_32dp" to "@drawable/yt_fill_bookmark_black_24",
    "youtube_shorts_save_fill_selected_32dp" to "@drawable/yt_fill_bookmark_black_24",
    "youtube_shorts_save_fill_unselected_32dp" to "@drawable/yt_outline_bookmark_black_24",
    "youtube_shorts_original_sound_16dp" to "@drawable/quantum_ic_music_note_white_24",
    "youtube_shorts_pivot_fab" to "@drawable/ic_youtube_shorts_24",

    // Other small Shorts resources introduced after 19.16.39.
    "ic_youtube_shorts_24_cairo" to "@drawable/ic_youtube_shorts_24",
    "shorts_creation_secondary_rounded_button_background" to "@drawable/shorts_creation_rounded_button_background",
)

@Suppress("unused")
val shortsIconStylePatch = patch(SHORTS_ICON_STYLE.title) {
    description(SHORTS_ICON_STYLE.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(settingsPatch)

    settings(youtubeSettings) { rows.sections() }

    execute {
        rows.addPreference(arrayOf("SETTINGS: SHORTS_ICON_STYLE"))
        SHORTS_ICON_STYLE.markIncluded()

        resources.copyResources(
            RESOURCE_DIRECTORY,
            "drawable",
            *styledIconBaseNames.flatMap { baseName ->
                styleSuffixes.map { suffix -> "$baseName$suffix.xml" }
            }.toTypedArray()
        )

        addModernDrawableAliases()
        copyBitmapStyles()
        copyTopBarIcons()
    }

    // The icons are replaced once every other patch has executed, so the original kept here
    // is the icon the app ends up with.
    afterDependents {
        val wrapped = wrapAppIcons(shortsIcons + legacyShortsIcons)
        if (wrapped == 0) {
            log.warn("No Shorts action button icon found, the Shorts icon style has no effect.")
        }
    }
}

/** Adds a bundled file as a resource of this name, or does nothing if the bundle does not have it. */
private fun PatchRuntime.copyBundledFileAs(
    sourceDirectory: String,
    sourceFile: String,
    type: String,
    name: String,
    qualifiers: String = "",
) {
    val bytes = bundledResourceOrNull(sourceDirectory, sourceFile) ?: return
    val directory = if (qualifiers.isEmpty()) type else "$type-$qualifiers"
    resources.addFile(type, name, "res/$directory/$name.${sourceFile.substringAfterLast('.')}", bytes, qualifiers)
}

/**
 * Copies the bitmaps and vectors of the styles that came from the Custom Shorts action buttons patch,
 * under the base name of the role they play with the name of the style at the end.
 */
private fun PatchRuntime.copyBitmapStyles() {
    val hasVectorIcons = vectorRoles.keys.any { appName -> resources.exists("drawable", appName) }

    bitmapStyles.forEach { style ->
        val sourceDirectory = "$BITMAP_STYLE_DIRECTORY/$style"

        bitmapDensities.forEach { density ->
            bitmapRoles.forEach { (appName, roleName) ->
                copyBundledFileAs(
                    sourceDirectory, "drawable-$density/$appName.webp", "drawable", "${roleName}_$style", density,
                )
            }
        }

        // A newer app does not have these icons, so it does not get vectors it would never load.
        if (!hasVectorIcons) return@forEach

        vectorRoles.forEach { (appName, roleName) ->
            copyBundledFileAs(sourceDirectory, "drawable/$appName.xml", "drawable", "${roleName}_$style")
        }
    }
}

/** Copies the bold icons above the Shorts player, which the styles with a bold top bar use. */
private fun PatchRuntime.copyTopBarIcons() {
    topBarIcons.forEach { (appName, roleName) ->
        copyBundledFileAs("$BITMAP_STYLE_DIRECTORY/shared", "drawable/$appName.xml", "drawable", roleName)
    }
}

/**
 * Adds the drawable names that the layouts of the Shorts player ask for and an older app does not have,
 * as aliases of the icons it has. The icons replaced by the style wrappers are reached through them as well.
 */
private fun PatchRuntime.addModernDrawableAliases() {
    var addedAliases = 0
    var skippedAliases = 0

    modernDrawableAliases.forEach { (name, value) ->
        val targetName = value.removePrefix("@drawable/")
        if (resources.exists("drawable", name) || !resources.exists("drawable", targetName)) {
            skippedAliases++
            return@forEach
        }

        resources.add("drawable", name, value)
        addedAliases++
    }

    log.info("Shorts icon style: added $addedAliases drawable aliases, skipped $skippedAliases existing aliases.")
}

/**
 * Replaces the app icons with wrappers, which keep the original icon for the default style.
 *
 * @param icons The app icon names, each with its wrapper class.
 * @return The number of icons that were replaced.
 */
private fun PatchRuntime.wrapAppIcons(icons: List<Pair<String, String>>) =
    icons.count { (appName, wrapperClass) -> replaceAppIcon(appName, iconWrapper(wrapperClass)) }

/**
 * Replaces an app icon with a wrapper drawable and keeps the icon itself under [ORIGINAL_ICON_PREFIX] and its name.
 *
 * A density specific bitmap wins over a default drawable, so the wrapper is also put in drawable-anydpi,
 * which wins over every density. An icon that is a vector drawable is replaced where it is.
 *
 * @return Whether the app has the icon. An icon the app does not have is left out.
 */
private fun PatchRuntime.replaceAppIcon(appName: String, wrapper: String): Boolean {
    if (!resources.exists("drawable", appName)) return false

    val iconFiles = resources.files("drawable", appName)
    if (iconFiles.isEmpty()) return false

    val original = "$ORIGINAL_ICON_PREFIX$appName"
    var hasBitmap = false
    for (file in iconFiles) {
        val bytes = files.read(file.path) ?: continue
        val extension = file.path.substringAfterLast('.')
        val directory = file.path.substringBeforeLast('/')
        val keptPath = "$directory/$original.$extension"

        files.write(keptPath, bytes)
        resources.addFile("drawable", original, keptPath, file.qualifiers)

        if (extension in BITMAP_EXTENSIONS) {
            hasBitmap = true
        } else {
            addWrapper(appName, wrapper, file.qualifiers)
        }
    }

    if (hasBitmap) addWrapper(appName, wrapper, "anydpi")
    return true
}

private fun PatchRuntime.addWrapper(appName: String, wrapper: String, qualifiers: String) {
    val directory = if (qualifiers.isEmpty()) "drawable" else "drawable-$qualifiers"
    resources.addFile("drawable", appName, "res/$directory/$appName.xml", wrapper.encodeToByteArray(), qualifiers)
}

private fun iconWrapper(wrapperClass: String) = """
    <drawable xmlns:android="http://schemas.android.com/apk/res/android"
        class="$EXTENSION_ICON_DRAWABLE_PATH${'$'}$wrapperClass" />
""".trimIndent()
