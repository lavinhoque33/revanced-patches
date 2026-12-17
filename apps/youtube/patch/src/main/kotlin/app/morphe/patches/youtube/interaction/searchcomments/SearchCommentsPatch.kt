/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3942
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04: the section list hook is shared with the unwatched videos toggle.
 */

package app.morphe.patches.youtube.interaction.searchcomments

import app.morphe.extension.youtube.patches.components.bindings.CommentsSearchFilter
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.litho.addLithoFilter
import app.morphe.patches.shared.mapping.resourceMappingPatch
import app.morphe.patches.shared.morpheOrderPatch
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.engagement.engagementPanelHookPatch
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.litho.lithoFilterPatch
import app.morphe.patches.youtube.utils.patch.PatchList.SEARCH_COMMENTS
import app.morphe.patches.youtube.utils.playservice.is_19_25_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.sectionlist.isSectionListHooked
import app.morphe.patches.youtube.utils.sectionlist.sectionListHookPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.video.information.videoInformationPatch
import app.reseam.patch.after
import app.reseam.patch.patch

private val rows = SettingsRows()

internal val searchCommentsResourcesPatch = patch {
    execute {
        resources.copyResources(
            "searchcomments",
            "drawable",
            "morphe_search_comments_button.xml",
            "morphe_search_comments_button_active.xml",
            "morphe_search_comments_button_bold.xml",
            "morphe_search_comments_button_active_bold.xml"
        )
    }
}

@Suppress("unused")
val searchCommentsPatch = patch(SEARCH_COMMENTS.title) {
    description(SEARCH_COMMENTS.summary)
    dependsOn(
        morpheOrderPatch,
        sharedExtensionPatch,
        resourceMappingPatch,
        settingsPatch,
        lithoFilterPatch,
        engagementPanelHookPatch,
        videoInformationPatch,
        versionCheckPatch,
        sectionListHookPatch,
        searchCommentsResourcesPatch,
    )

    compatibleWith(COMPATIBILITY_YOUTUBE)

    settings(youtubeSettings) { rows.sections() }

    execute {
        if (!is_19_25_or_greater) {
            log.warn("\"Search comments\" is not supported in this version. Use YouTube 19.28 or greater.")
            return@execute
        }
        if (!isSectionListHooked) {
            log.warn("\"Search comments\" needs the section list hook, which was not found.")
            return@execute
        }

        rows.addPreference(arrayOf("PREFERENCE_SCREEN: GENERAL", "SETTINGS: SEARCH_COMMENTS"))
        SEARCH_COMMENTS.markIncluded()

        addLithoFilter(CommentsSearchFilter.descriptor)

        // The search button is added next to the close button of the comments panel.
        PanelCloseButton.captureAs("closeButton", "Landroid/view/View;").after {
            CommentsSearchFilter.onPanelHeaderBound(capture("closeButton"))
        }
    }
}
