/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.music.patches.components;

import app.morphe.extension.music.settings.GeneralSettings;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

import app.reseam.runtime.Export;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceType;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.patches.components.Filter;
import app.morphe.extension.shared.patches.components.StringFilterGroup;

@SuppressWarnings("unused")
public final class LayoutComponentsFilter extends Filter {
    private static final String LIST_ITEM_EXTRA_DETAILS_PATH = "music_list_item_extra_details.";

    private final StringFilterGroup podcastEpisodeDownloadButton;

    /**
     * Resource id of the search box, resolved on first use.
     */
    private static int searchEditTextId;

    public LayoutComponentsFilter() {

        final StringFilterGroup buttonShelf = new StringFilterGroup(
                GeneralSettings.hideButtonShelf,
                "entry_point_button_shelf."
        );

        final StringFilterGroup carouselShelf = new StringFilterGroup(
                GeneralSettings.hideCarouselShelf,
                "music_grid_item_carousel."
        );

        final StringFilterGroup playlistCardShelf = new StringFilterGroup(
                GeneralSettings.hidePlaylistCardShelf,
                "music_container_card_shelf."
        );

        final StringFilterGroup sampleShelf = new StringFilterGroup(
                GeneralSettings.hideSampleShelf,
                "immersive_card_shelf."
        );

        final StringFilterGroup yourDownloadsShelf = new StringFilterGroup(
                GeneralSettings.hideYourDownloadsShelf,
                "music_downloads_shelf.e"
        );

        final StringFilterGroup horizontalShelves = new StringFilterGroup(
                GeneralSettings.hideHorizontalShelves,
                "music_horizontal_shelf.e"
        );

        final StringFilterGroup listShelves = new StringFilterGroup(
                GeneralSettings.hideListShelves,
                "music_list_item_carousel.e"
        );

        final StringFilterGroup newFromShelf = new StringFilterGroup(
                GeneralSettings.hideNewFromShelf,
                "music_action_card_shelf.e"
        );

        // Ask for music: the template is named after its suggestion cards. The title filter holds the English
        // title as a second way to find it.
        final StringFilterGroup askForMusicShelf = new StringFilterGroup(
                GeneralSettings.hideAskForMusicShelf,
                "music_suggestion_card_carousel.e"
        );

        addPathCallbacks(
                askForMusicShelf,
                horizontalShelves,
                listShelves,
                newFromShelf,
                yourDownloadsShelf
        );

        // Download button under the description of a podcast episode in episode lists.
        podcastEpisodeDownloadButton = new StringFilterGroup(
                GeneralSettings.hidePodcastEpisodeDownloadButton,
                "music_download_button."
        );

        addIdentifierCallbacks(
                buttonShelf,
                carouselShelf,
                playlistCardShelf,
                podcastEpisodeDownloadButton,
                sampleShelf
        );
    }

    /**
     * Only remove suggested-search shelves before typing. If the query cannot be read,
     * leave the response untouched rather than risk hiding typed-query suggestions.
     *
     * @param suggestionsList The search suggestions list.
     * @return If shelves that only hold suggested searches ('You may also like') should be removed.
     */
    public static boolean hideYouMayAlsoLikeSection(@Nullable View suggestionsList) {
        if (!GeneralSettings.hideYouMayAlsoLikeSection.getValue() || suggestionsList == null) {
            return false;
        }

        try {
            if (searchEditTextId == 0) {
                searchEditTextId = ResourceUtils.getIdentifier(ResourceType.ID, "search_edit_text");
            }

            View searchEditText = suggestionsList.getRootView().findViewById(searchEditTextId);
            if (searchEditText instanceof TextView textView) {
                return TextUtils.isEmpty(textView.getText());
            }
        } catch (Exception ex) {
            Logger.printException(() -> "hideYouMayAlsoLikeSection failure", ex);
        }

        return false;
    }

    @Override
    public boolean isFiltered(String path, String identifier, String allValue, byte[] buffer,
                              StringFilterGroup matchedGroup, FilterContentType contentType, int contentIndex) {
        if (matchedGroup == podcastEpisodeDownloadButton) {
            return path.contains(LIST_ITEM_EXTRA_DETAILS_PATH);
        }

        return true;
    }

    /**
     * Injection point.
     * Removes the 'You may also like' shelves from the search suggestions section list, if enabled.
     */
    @Export
    public static void removeYouMayAlsoLikeSection(@Nullable View suggestionsList, Object sectionList) {
        if (hideYouMayAlsoLikeSection(suggestionsList)) {
            SearchSuggestionShelves.removeSuggestedSearchShelves(sectionList);
        }
    }

    /**
     * @return The sections without the shelves that only hold suggested searches,
     *         or the same list when there are none.
     */
    @Export
    public static List<?> removeSuggestedSearchShelves(List<?> sections) {
        List<Object> kept = new ArrayList<>(sections.size());
        for (Object section : sections) {
            if (!onlySuggestedSearches(SearchSuggestionShelves.shelfItems(section))) {
                kept.add(section);
            }
        }
        if (kept.size() == sections.size()) {
            return sections;
        }

        List<Object> copy = SearchSuggestionShelves.mutableCopy(sections, sections.size());
        copy.clear();
        copy.addAll(kept);
        return copy;
    }

    private static boolean onlySuggestedSearches(@Nullable List<?> shelfItems) {
        if (shelfItems == null || shelfItems.isEmpty()) {
            return false;
        }
        for (Object item : shelfItems) {
            if (!SearchSuggestionShelves.isSuggestedSearch(item)) {
                return false;
            }
        }
        return true;
    }
}
