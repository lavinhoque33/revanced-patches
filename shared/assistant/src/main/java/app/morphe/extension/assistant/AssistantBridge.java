/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5927
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.extension.assistant;

import static app.morphe.extension.assistant.AssistantText.str;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import app.morphe.extension.assistant.AssistantCatalog.SettingEntry;
import app.morphe.extension.assistant.AssistantKeywords.KeywordCandidate;
import app.morphe.extension.assistant.AssistantKeywords.MatchResult;
import app.morphe.extension.shared.settings.SettingsAssistantBridge;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.Utils;

/**
 * The settings assistant behind the settings search. Settings found by Gemini Nano, the downloaded search
 * model or keyword ranking are handed back as references above the results of the settings search.
 */
final class AssistantBridge implements SettingsAssistantBridge {
    /**
     * Lowest search model score of a setting that fits the query. Requests that have nothing to
     * do with the app score below it, but so do a few vague requests that do, so it is only used
     * if keyword search finds nothing either.
     */
    private static final float LOCAL_SEARCH_MIN_SCORE = 0.68f;
    private static final float LOCAL_SEARCH_GOOD_SCORE = 0.77f;
    /** Next closest settings shown under the best results. */
    private static final int LOCAL_SEARCH_MORE_RESULTS = 5;
    /** How long the models stay loaded after the last search work. */
    private static final long IDLE_RELEASE_MS = 20_000;
    private static final long NO_REQUEST = Long.MIN_VALUE;

    private static final AssistantBridge INSTANCE = new AssistantBridge();

    private record CandidateBundle(String details, Set<String> keys) {
    }

    /**
     * Ranks settings and builds prompts, so typing stays smooth. One task runs at a time, and a
     * task of a search that was replaced is skipped.
     */
    private static final ExecutorService SEARCH_EXECUTOR = Executors.newSingleThreadExecutor(
            runnable -> AssistantLocalModel.newDaemonThread(runnable, "assistant-search"));

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable releaseIdle = this::deactivate;

    // Replaced on the main thread, read on the search thread. The list is never changed.
    private volatile List<SettingEntry> entries = Collections.emptyList();
    private volatile AssistantApp app;
    @Nullable
    private volatile Listener listener;
    private volatile long activeRequest = NO_REQUEST;
    private long requestCounter;
    private boolean active;
    private boolean modelsPrepared;
    @Nullable
    private String queryWaitingForModel;
    @Nullable
    private List<AssistantLocalModel.SearchDocument> documents;
    @Nullable
    private List<AssistantLocalModel.SearchDocument> indexedDocuments;
    @Nullable
    private AssistantGuide guide;

    static AssistantBridge get() {
        return INSTANCE;
    }

    private AssistantBridge() {
    }

    // region Lifecycle

    @Override
    public boolean isOnDeviceSearchSelected() {
        return SettingsAssistant.isEnabled();
    }

    boolean isActive() {
        return active;
    }

    boolean isGuideVisible() {
        AssistantGuide current = guide;
        return active && current != null && current.isShown();
    }

    private void activate() {
        mainHandler.removeCallbacks(releaseIdle);
        active = true;
    }

    /** Frees the models a while after the last search work, so a new search does not reload them at once. */
    private void scheduleRelease() {
        mainHandler.removeCallbacks(releaseIdle);
        if (active) {
            mainHandler.postDelayed(releaseIdle, IDLE_RELEASE_MS);
        }
    }

    private void deactivate() {
        if (!active) {
            return;
        }
        active = false;
        modelsPrepared = false;
        indexedDocuments = null;
        SettingsAssistant.stopSearchWork();
        SettingsAssistant.releaseIdleNano();
    }

    @Override
    public void cancel() {
        queryWaitingForModel = null;
        activeRequest = NO_REQUEST;
        if (active) {
            AssistantModel.cancelReply();
            AssistantLocalModel.cancelSearch();
            scheduleRelease();
        }
    }

    void restartModels() {
        cancel();
        modelsPrepared = false;
        indexedDocuments = null;
        if (active) {
            prepareModels();
        }
        refreshGuide();
    }

    private void prepareModels() {
        if (modelsPrepared || !SettingsAssistant.isEnabled()) {
            return;
        }
        modelsPrepared = true;
        if (!SettingsAssistant.allowsGeminiNano()) {
            prepareLocalSearch();
            return;
        }
        SettingsAssistant.probeNano(Utils.getContext());
    }

    void onNanoStateChanged() {
        if (SettingsAssistant.allowsGeminiNano() && !AssistantModel.isStatusChecking()) {
            resumeSubmittedQuery();
        }
    }

    /** Builds the search index of the settings of the last search; nothing to index before there was one. */
    void prepareLocalSearch() {
        Context context = Utils.getContext();
        List<SettingEntry> current = entries;
        if (!active || current.isEmpty() || !SettingsAssistant.usesLocalModel()
                || AssistantLocalModel.isUnsupported() || AssistantLocalModel.isSearchFailed()
                || !AssistantLocalModel.isModelInstalled(context)) {
            return;
        }
        List<AssistantLocalModel.SearchDocument> currentDocuments = buildDocuments(current);
        if (currentDocuments.equals(indexedDocuments)
                && (AssistantLocalModel.isSearchReady() || AssistantLocalModel.isSearchPreparing())) {
            return;
        }
        indexedDocuments = currentDocuments;
        AssistantLocalModel.prepareSearch(context, currentDocuments, new AssistantLocalModel.PrepareListener() {
            @Override
            public void onProgress(int percent) {
                SettingsAssistant.PREPARE_LISTENER.onProgress(percent);
                if (queryWaitingForModel != null) {
                    showStatus(activeRequest, indexProgress(percent));
                }
            }

            @Override
            public void onReady() {
                SettingsAssistant.PREPARE_LISTENER.onReady();
                resumeSubmittedQuery();
            }

            @Override
            public void onFailed() {
                SettingsAssistant.PREPARE_LISTENER.onFailed();
                String query = queryWaitingForModel;
                if (query != null && active) {
                    queryWaitingForModel = null;
                    runLocalKeywordFallback(query, activeRequest);
                }
            }
        });
    }

    private List<AssistantLocalModel.SearchDocument> buildDocuments(List<SettingEntry> current) {
        List<AssistantLocalModel.SearchDocument> built = documents;
        if (built != null && built.size() == current.size()) {
            return built;
        }
        built = new ArrayList<>(current.size());
        for (SettingEntry entry : current) {
            built.add(new AssistantLocalModel.SearchDocument(entry.key,
                    AssistantEmbeddingInput.document(
                            entry.title, entry.pagePath, AssistantKeywords.buildSearchText(entry))));
        }
        documents = Collections.unmodifiableList(built);
        return documents;
    }

    private void resumeSubmittedQuery() {
        refreshGuide();
        String query = queryWaitingForModel;
        if (query != null && active) {
            queryWaitingForModel = null;
            runSearch(query, activeRequest);
        }
    }

    // endregion

    // region Guide

    @Nullable
    @Override
    public View guide(Activity activity) {
        if (!SettingsAssistant.isEnabled() || !AiSearchAvailability.isSupported()) {
            return null;
        }
        activate();
        prepareModels();
        scheduleRelease();
        AssistantGuide current = guide;
        if (current == null || !current.isOwnedBy(activity)) {
            current = new AssistantGuide(activity, AssistantApp.of(activity));
            guide = current;
        }
        return current.update() ? current : null;
    }

    void refreshGuide() {
        AssistantGuide current = guide;
        if (current != null) {
            current.update();
        }
    }

    // endregion

    // region Queries

    @Override
    public void submit(String query, List<Entry> catalog, Listener listener) {
        cancel();
        if (query.isEmpty() || !SettingsAssistant.isEnabled() || !AiSearchAvailability.isSupported()) {
            return;
        }
        activate();
        Context context = Utils.getContext();
        this.listener = listener;
        app = AssistantApp.of(context);
        entries = AssistantCatalog.load(catalog);
        documents = null;
        activeRequest = ++requestCounter;
        prepareModels();
        runSearch(query, activeRequest);
    }

    private void runSearch(String query, long reqId) {
        if (!isCurrent(reqId)) {
            return;
        }
        if (entries.isEmpty()) {
            return;
        }
        if (SettingsAssistant.allowsGeminiNano()) {
            if (AssistantModel.isReady()) {
                showStatus(reqId, str("settings_assistant_suggestions"));
                runModelQuery(query, reqId);
                return;
            }
            if (AssistantModel.isStatusChecking()) {
                waitForModel(query, reqId);
                return;
            }
        } else if (SettingsAssistant.usesLocalModel()) {
            prepareLocalSearch();
            if (AssistantLocalModel.isSearchPreparing()) {
                waitForModel(query, reqId);
                return;
            }
            if (AssistantLocalModel.isSearchReady()) {
                showStatus(reqId, str("settings_assistant_suggestions"));
                runLocalSearch(query, reqId);
                return;
            }
            if (AssistantLocalModel.isSearchFailed()) {
                runLocalKeywordFallback(query, reqId);
                return;
            }
        }
        runKeywordSearch(query, reqId);
    }

    private void waitForModel(String query, long reqId) {
        queryWaitingForModel = query;
        int percent = SettingsAssistant.usesLocalModel() ? AssistantLocalModel.getSearchPreparePercent() : -1;
        showStatus(reqId, percent >= 0 ? indexProgress(percent) : str("settings_assistant_model_loading"));
    }

    private static String indexProgress(int percent) {
        return str("settings_assistant_model_indexing", percent);
    }

    private boolean isCurrent(long reqId) {
        return reqId != NO_REQUEST && reqId == activeRequest;
    }

    /**
     * Runs work on the search thread, and the UI update it returns on the main thread, unless
     * the search was replaced meanwhile.
     */
    private void runInBackground(long reqId, Supplier<Runnable> work) {
        SEARCH_EXECUTOR.execute(() -> {
            if (!isCurrent(reqId)) {
                return;
            }
            Runnable update;
            try {
                update = work.get();
            } catch (Exception ex) {
                Logger.printException(() -> "runInBackground failure", ex);
                Utils.runOnMainThread(() -> {
                    if (isCurrent(reqId)) {
                        showOffTopic(reqId);
                    }
                });
                return;
            }
            Utils.runOnMainThread(() -> {
                if (isCurrent(reqId) && active) {
                    update.run();
                }
            });
        });
    }

    private void runKeywordSearch(String query, long reqId) {
        runInBackground(reqId, () -> buildKeywordResults(query, reqId, null));
    }

    private void runLocalKeywordFallback(String query, long reqId) {
        String failure = str("settings_assistant_model_failed");
        runInBackground(reqId, () -> buildKeywordResults(query, reqId, failure));
    }

    private void runModelQuery(String query, long reqId) {
        Context context = Utils.getContext();
        runInBackground(reqId, () -> {
            String pageMap = AssistantCatalog.getPageMap(entries, app.name);
            Map<String, String> pageTitles = AssistantModel.parsePageTitles(pageMap);
            String routePrompt = AssistantModel.buildRoutePrompt(app.name, pageMap, query);
            return () -> AssistantModel.generateSteady(context, routePrompt,
                    new AssistantModel.TextReplyListener() {
                        @Override
                        public void onReply(String replyText) {
                            if (isCurrent(reqId)) {
                                runInBackground(reqId, () -> handleRouteReply(query, reqId, pageTitles, replyText));
                            }
                        }

                        @Override
                        public void onError() {
                            if (isCurrent(reqId)) {
                                runKeywordSearch(query, reqId);
                            }
                        }
                    });
        });
    }

    /** Runs on the search thread. */
    private Runnable handleRouteReply(String query, long reqId, Map<String, String> pageTitles, String replyText) {
        if (AssistantModel.isOffTopicReply(replyText)) {
            return buildModelFallbackResults(query, reqId);
        }
        List<String> chosenPages = AssistantModel.parsePageIds(pageTitles, replyText);
        if (chosenPages.isEmpty()) {
            return buildModelFallbackResults(query, reqId);
        }
        CandidateBundle bundle = buildCandidateDetails(query, chosenPages);
        if (bundle.details.isEmpty() || bundle.keys.isEmpty()) {
            return buildModelFallbackResults(query, reqId);
        }
        String detailPrompt = AssistantModel.buildDetailPrompt(app.name, bundle.details, query);
        String firstPageTitle = pageTitles.get(chosenPages.get(0));
        return () -> {
            if (firstPageTitle != null && !firstPageTitle.isEmpty()) {
                showStatus(reqId, str("settings_assistant_looking", firstPageTitle));
            }
            runDetailQuery(query, reqId, bundle, detailPrompt);
        };
    }

    private void runDetailQuery(String query, long reqId, CandidateBundle bundle, String detailPrompt) {
        AssistantModel.generateSteady(Utils.getContext(), detailPrompt, new AssistantModel.TextReplyListener() {
            @Override
            public void onReply(String replyText) {
                if (isCurrent(reqId)) {
                    runInBackground(reqId, () -> handleDetailReply(query, reqId, bundle, replyText));
                }
            }

            @Override
            public void onError() {
                if (isCurrent(reqId)) {
                    runKeywordSearch(query, reqId);
                }
            }
        });
    }

    /** Runs on the search thread. */
    private Runnable handleDetailReply(String query, long reqId, CandidateBundle bundle, String replyText) {
        if (AssistantModel.isOffTopicReply(replyText)) {
            return buildModelFallbackResults(query, reqId);
        }
        AssistantModel.ModelReply reply = AssistantModel.parseModelReply(app, entries, bundle.keys, query, replyText);
        List<MatchResult> exact = reply.exactMatches;
        List<MatchResult> partial = reply.partialMatches;
        if (exact.isEmpty() && partial.isEmpty()) {
            return buildModelFallbackResults(query, reqId);
        }
        if (!exact.isEmpty()) {
            exact = AssistantKeywords.addLinkedSettings(entries, exact);
        }
        List<MatchResult> looseCandidates = new ArrayList<>(partial);
        looseCandidates.addAll(AssistantKeywords.selectMoreKeywords(app, entries, query, null, false));
        List<MatchResult> loose = AssistantKeywords.filterOutSeen(exact, looseCandidates);
        List<MatchResult> exactResults = exact;
        return () -> showResults(reqId, exactResults, loose, true, null);
    }

    /** Shows the settings closest in meaning to the query, then the ones keyword search finds. */
    private void runLocalSearch(String query, long reqId) {
        AssistantLocalModel.search(query, new AssistantLocalModel.SearchListener() {
            @Override
            public void onResults(List<AssistantLocalModel.SearchHit> hits) {
                if (isCurrent(reqId)) {
                    runInBackground(reqId, () -> buildLocalResults(query, reqId, hits));
                }
            }

            @Override
            public void onError() {
                if (isCurrent(reqId)) {
                    runLocalKeywordFallback(query, reqId);
                }
            }
        });
    }

    /** Runs on the search thread. */
    private Runnable buildLocalResults(String query, long reqId, List<AssistantLocalModel.SearchHit> hits) {
        Map<String, SettingEntry> entriesByKey = new HashMap<>();
        for (SettingEntry entry : entries) {
            entriesByKey.put(entry.key, entry);
        }

        List<MatchResult> goodHits = new ArrayList<>();
        List<MatchResult> looseHits = new ArrayList<>();
        for (AssistantLocalModel.SearchHit hit : hits) {
            SettingEntry entry = entriesByKey.get(hit.key());
            if (entry == null) {
                continue;
            }
            if (hit.score() >= LOCAL_SEARCH_GOOD_SCORE) {
                goodHits.add(new MatchResult(entry));
            } else if (hit.score() >= LOCAL_SEARCH_MIN_SCORE) {
                looseHits.add(new MatchResult(entry));
            }
        }

        List<KeywordCandidate> scored = AssistantKeywords.scoreKeywordCandidates(app, entries, query);
        // Every query has a closest setting, so a weak match with no keyword or app word
        // is taken as a request that has nothing to do with the app.
        AssistantLocalModel.SearchHit bestHit = hits.isEmpty() ? null : hits.get(0);
        boolean weak = bestHit == null || bestHit.score() < LOCAL_SEARCH_MIN_SCORE;
        if (bestHit == null || (weak && scored.isEmpty() && !AssistantKeywords.hasAppWord(app, query))) {
            return () -> showOffTopic(reqId);
        }

        int split = Math.min(AssistantKeywords.MAX_RESULTS, goodHits.size());
        List<MatchResult> exact = split > 0
                ? AssistantKeywords.addLinkedSettings(entries, goodHits.subList(0, split))
                : Collections.emptyList();
        List<MatchResult> more = new ArrayList<>();
        for (int i = split; i < goodHits.size() && more.size() < LOCAL_SEARCH_MORE_RESULTS; i++) {
            more.add(goodHits.get(i));
        }
        for (int i = 0; i < looseHits.size() && more.size() < LOCAL_SEARCH_MORE_RESULTS; i++) {
            more.add(looseHits.get(i));
        }
        boolean weakOnly = exact.isEmpty() && more.isEmpty()
                && AssistantKeywords.selectTopKeywords(scored).isEmpty()
                && !scored.isEmpty();
        more.addAll(AssistantKeywords.selectMoreKeywords(app, entries, query, scored, weakOnly));
        List<MatchResult> loose = AssistantKeywords.filterOutSeen(exact, more);
        return () -> showResults(reqId, exact, loose, true, null);
    }

    private CandidateBundle buildCandidateDetails(String query, List<String> chosenPages) {
        List<SettingEntry> ordered = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();

        for (String chosenId : chosenPages) {
            int slash = chosenId.indexOf('/');
            String pageId = slash >= 0 ? chosenId.substring(0, slash) : chosenId;
            String groupId = slash >= 0 ? chosenId : null;
            for (SettingEntry entry : entries) {
                if (!pageId.equals(entry.pageId)) {
                    continue;
                }
                if (groupId != null && !groupId.equals(entry.groupId)) {
                    continue;
                }
                if (seenKeys.add(entry.key)) {
                    ordered.add(entry);
                }
            }
        }

        int pageEntryCount = ordered.size();
        for (int i = 0; i < pageEntryCount; i++) {
            for (SettingEntry linked : AssistantCatalog.findLinkedEntries(ordered.get(i), entries)) {
                if (seenKeys.add(linked.key)) {
                    ordered.add(linked);
                }
            }
        }

        for (MatchResult keyword : AssistantKeywords.rankByKeywords(
                app, entries, query, AssistantKeywords.MAX_RESULTS)) {
            if (seenKeys.add(keyword.entry.key)) {
                ordered.add(keyword.entry);
            }
        }

        StringBuilder details = new StringBuilder();
        Set<String> includedKeys = new HashSet<>();
        for (SettingEntry entry : ordered) {
            String detail = AssistantCatalog.getSettingDetail(entry, entries, app.name);
            if (cannotAppendDetailBlock(details, detail)) {
                break;
            }
            includedKeys.add(entry.key);
        }
        return new CandidateBundle(details.toString(), includedKeys);
    }

    /**
     * Appends {@code detail} to {@code sb} if it fits within {@link AssistantModel#MAX_DETAIL_CHARS},
     * returning {@code true} if appending it would exceed the limit.
     */
    private static boolean cannotAppendDetailBlock(StringBuilder sb, String detail) {
        if (detail.isEmpty()) {
            return false;
        }
        boolean hasPrevious = sb.length() != 0;
        int extra = hasPrevious ? 2 + detail.length() : detail.length();
        if (hasPrevious && sb.length() + extra > AssistantModel.MAX_DETAIL_CHARS) {
            return true;
        }
        if (hasPrevious) {
            sb.append("\n\n");
        }
        sb.append(detail);
        return false;
    }

    /** Runs on the search thread. */
    private Runnable buildModelFallbackResults(String query, long reqId) {
        List<KeywordCandidate> scored = AssistantKeywords.scoreKeywordCandidates(app, entries, query);
        if (scored.isEmpty() && !AssistantKeywords.hasAppWord(app, query)) {
            return () -> showOffTopic(reqId);
        }
        boolean weakOnly = AssistantKeywords.selectTopKeywords(scored).isEmpty() && !scored.isEmpty();
        List<MatchResult> loose = AssistantKeywords.selectMoreKeywords(app, entries, query, scored, weakOnly);
        return () -> showResults(reqId, Collections.emptyList(), loose, true, null);
    }

    /** Runs on the search thread. */
    private Runnable buildKeywordResults(String query, long reqId, @Nullable String failure) {
        List<KeywordCandidate> scored = AssistantKeywords.scoreKeywordCandidates(app, entries, query);
        List<MatchResult> top = AssistantKeywords.selectTopKeywords(scored);
        boolean weakOnly = top.isEmpty() && !scored.isEmpty();
        if (top.isEmpty() && scored.isEmpty() && !AssistantKeywords.hasAppWord(app, query)) {
            return () -> {
                if (failure != null) {
                    showStatus(reqId, failure);
                } else {
                    showOffTopic(reqId);
                }
            };
        }
        if (weakOnly) {
            top = AssistantKeywords.toMatchResults(scored, Math.min(AssistantKeywords.MAX_RESULTS, scored.size()));
        }
        List<MatchResult> topResults = AssistantKeywords.addLinkedSettings(entries, top);
        List<MatchResult> more = AssistantKeywords.filterOutSeen(topResults,
                AssistantKeywords.selectMoreKeywords(app, entries, query, scored, weakOnly));
        return () -> showResults(reqId, topResults, more, false, failure);
    }

    // endregion

    // region Results

    private void showStatus(long reqId, CharSequence text) {
        Listener current = listener;
        if (current != null && isCurrent(reqId) && active) {
            current.onStatus(text);
        }
    }

    /** A search with nothing to do with the app shows no AI rows, only the ordinary search results. */
    private void showOffTopic(long reqId) {
        deliver(reqId, Collections.emptyList(), Collections.emptyList(), "", "");
    }

    /**
     * @param ai If a model found the settings, rather than keyword ranking.
     * @param failure Why the model could not be used and keyword ranking answered, or null.
     */
    private void showResults(long reqId, List<MatchResult> exact, List<MatchResult> loose, boolean ai,
                             @Nullable String failure) {
        String label = str(ai ? "settings_assistant_suggestions" : "settings_assistant_best_matches");
        if (exact.isEmpty() && loose.isEmpty()) {
            showStatus(reqId, failure != null ? failure : str("settings_assistant_no_match"));
        } else if (exact.isEmpty()) {
            // Loose matches are the suggestions, instead of a no match message above settings
            // that may be what the user wants.
            deliver(reqId, loose, Collections.emptyList(), label, "");
        } else {
            deliver(reqId, exact, loose, label, str("settings_assistant_more"));
        }
    }

    private void deliver(long reqId, List<MatchResult> best, List<MatchResult> more, String label,
                         String moreLabel) {
        Listener current = listener;
        if (current == null || !isCurrent(reqId) || !active) {
            return;
        }
        current.onSuggestions(new Suggestions(label, references(best), moreLabel, references(more)));
    }

    private static List<Reference> references(List<MatchResult> matches) {
        List<Reference> references = new ArrayList<>(matches.size());
        for (MatchResult match : matches) {
            references.add(match.entry.source.reference);
        }
        return references;
    }

    // endregion
}
