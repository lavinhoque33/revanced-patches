/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/2964
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.interaction.channelsearch

import app.morphe.extension.youtube.patches.bindings.ChannelSearchPatch
import app.morphe.extension.youtube.settings.GeneralToolbarSettings
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.mapping.resourceMappingPatch
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.utils.toolbar.hookToolBarWithImageView
import app.morphe.patches.youtube.utils.toolbar.toolBarHookPatch
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.stringValue
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.settings.section

private const val MISSING_BROWSE_DATA = "Browse Fragment was given a navigation endpoint without browse data."

@Suppress("unused")
val channelSearchPatch = patch(YouTubePatchStrings.channelSearch) {
    description(YouTubePatchStrings.channelSearchDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch, settingsPatch, resourceMappingPatch, toolBarHookPatch)
    settings(
        youtubeSettings,
        section(
            YouTubeSettingsPages.toolbar,
            YouTubeSettingsStrings.sectionRevancedPreferenceScreenToolbarTitle,
            GeneralToolbarSettings.channelSearch,
        ),
    )

    execute {
        resources.copyResources("youtube/channelsearch", "drawable", "morphe_channel_search_button.xml")
        hookToolBarWithImageView(ChannelSearchPatch.setSearchButtonView)
        hookBrowseEndpoint()

        // A search-results fragment never goes through the browse fragment.
        searchResultsFragment.before { ChannelSearchPatch.clearBrowseId() }
        searchHint.point { literal(defaultSearchHint()) }.next { opcode(Opcode.MOVE_RESULT_OBJECT) }
            .captureAs("hint", "Ljava/lang/String;").after {
                capture("hint").assign(ChannelSearchPatch.getSearchHint(capture("hint")))
            }
        searchSubmit.before {
            whenTrue(ChannelSearchPatch.searchInChannel(param(0))) { returnVoid() }
        }
    }
}

private fun hookBrowseEndpoint() {
    val fragment = browseFragment.method
    val code = fragment.instructions
    val missingData = code.indexOfFirst { it.stringValue == MISSING_BROWSE_DATA }
    val endpointRead = (missingData - 1 downTo 0).first { index ->
        code[index].opcode == Opcode.IGET_OBJECT && code[index].fieldRef?.definingClass == fragment.owner
    }
    val endpoint = checkNotNull(code[endpointRead].fieldRef)
    val browseData = checkNotNull(code.asSequence().drop(endpointRead + 1)
        .first { it.opcode == Opcode.SGET_OBJECT }.fieldRef)

    // Of the readers of this extension, the browse ID getter returns the raw value without
    // normalizing an empty string to null. The fork takes the first if two readers match.
    val idReader = methods("channel browse ID getter") {
        flags(app.reseam.patch.dex.AccessFlags.PUBLIC or app.reseam.patch.dex.AccessFlags.STATIC)
        returns("Ljava/lang/String;")
        params(endpoint.fieldType)
        accesses { owner(browseData.definingClass); name(browseData.name); type(browseData.fieldType) }
        opcodeSequence(Opcode.CONST_4, Opcode.RETURN_OBJECT)
        custom { instructions.any { it.opcode == Opcode.IGET_OBJECT && it.fieldRef?.fieldType == "Ljava/lang/String;" } }
    }.all.first()

    // The endpoint setter also runs for a page served from cache, which makes no browse request.
    method("channel browse endpoint setter") {
        inClass(klass(fragment.owner))
        returns("V")
        params(endpoint.fieldType)
        accesses { owner(endpoint.definingClass); name(endpoint.name); type(endpoint.fieldType) }
        custom { instructions.any { it.opcode == Opcode.IPUT_OBJECT && it.fieldRef == endpoint } }
    }.point {
        opcode(Opcode.IPUT_OBJECT)
        field { owner(endpoint.definingClass); name(endpoint.name); type(endpoint.fieldType) }
    }.after {
        ChannelSearchPatch.setBrowseId(
            callStatic(idReader.owner, idReader.name, "(${endpoint.fieldType})Ljava/lang/String;", param(0)),
        )
    }
}

internal val browseFragment = method("channel browse fragment") {
    returns("Landroid/view/View;")
    params("Landroid/view/LayoutInflater;", "Landroid/view/ViewGroup;", "Landroid/os/Bundle;")
    strings(MISSING_BROWSE_DATA)
}
