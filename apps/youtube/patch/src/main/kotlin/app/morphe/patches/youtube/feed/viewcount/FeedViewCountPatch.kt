/*
 * Copyright 2026 Morphe.
 * See NOTICE for the GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.youtube.feed.viewcount

import app.morphe.extension.youtube.patches.feed.bindings.FeedViewCountPatch
import app.morphe.patches.shared.litho.context.conversionContextPatch
import app.morphe.patches.shared.textcomponent.hookTextComponent
import app.morphe.patches.shared.textcomponent.textComponentPatch
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.feedcards.feedVideoCardsHookPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.before
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.points
import app.reseam.patch.replace

private const val SPANNABLE = "Landroid/text/SpannableString;"
private val rows = SettingsRows()

@Suppress("unused")
val feedViewCountPatch = patch(YouTubePatchStrings.feedViewCount) {
    description(YouTubePatchStrings.feedViewCountDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch, feedVideoCardsHookPatch, conversionContextPatch, textComponentPatch)
    settings(youtubeSettings) { rows.sections() }

    execute {
        val subtitle = methods("Feed subtitle with attachment spans") {
            returns("Ljava/lang/CharSequence;")
            strings("Font fetching future task failed.", "Has attachmentRuns but drawableRequester is missing.")
            calls { owner("Landroid/util/TypedValue;"); name("applyDimension"); params("I", "F", "Landroid/util/DisplayMetrics;") }
        }.points {
            invokeStatic { params(SPANNABLE, "Ljava/lang/Object;", "I", "Z", "I"); returns("V") }
        }.all.lastOrNull()
        if (subtitle == null) {
            log.warn("Feed view count: subtitle text hook not found; keeping stock subtitles.")
            return@execute
        }
        subtitle.captureArgumentAs("subtitle", 0).before {
            val text = capture("subtitle")
            text.assign(FeedViewCountPatch.onFeedSubtitleCreated(text))
        }
        hookTextComponent(FeedViewCountPatch.onLithoTextLoaded)
        FeedViewCountPatch.isPatchIncluded.target.replace { returnTrue() }
        rows.addPreference(arrayOf("SETTINGS: FEED_VIEW_COUNT", "SETTINGS: FEED_ENGAGEMENT"))
    }
}
