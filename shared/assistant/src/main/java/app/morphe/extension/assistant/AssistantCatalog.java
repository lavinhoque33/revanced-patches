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

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.morphe.extension.shared.settings.SettingsAssistantBridge.Entry;

/** The settings the search hands over, in the form the prompts and rankings read. */
final class AssistantCatalog {
    private static final int MAX_PAGE_MAP_CHARS = 6000;

    /** A setting on a page. Only visible text is held; stored values never reach the assistant. */
    static final class SettingEntry {
        final Entry source;
        final String key;
        final String title;
        final String summary;
        final String allSummaryText;
        final String pageId;
        @Nullable
        final String groupId;
        final String pagePath;
        final Set<String> screenKeys;
        @Nullable
        final String[] choiceLabels;
        final String optionsText;
        @Nullable
        final String parentKey;
        @Nullable
        String parentTitle;

        SettingEntry(Entry source) {
            this.source = source;
            key = source.reference.key;
            title = sanitizeField(source.title);
            summary = source.summary;
            allSummaryText = source.summary;
            pagePath = source.path.replace(" \u203a ", " > ").trim();
            List<String> pages = source.pages;
            pageId = pages.isEmpty() ? "root" : pages.get(pages.size() - 1);
            String section = sanitizeField(source.section);
            groupId = pagePath.isEmpty() || section.isEmpty() ? null : pageId + "/" + section;
            screenKeys = new HashSet<>(pages);
            List<String> options = new ArrayList<>(source.options.size());
            for (String option : source.options) {
                String cleaned = sanitizeField(option);
                if (!cleaned.isEmpty()) {
                    options.add(cleaned);
                }
            }
            choiceLabels = options.isEmpty() ? null : options.toArray(new String[0]);
            optionsText = String.join(", ", options);
            parentKey = source.needs;
        }

        boolean matchesScreenKeys(Set<String> targetKeys) {
            if (targetKeys == null || targetKeys.isEmpty()) {
                return false;
            }
            for (String screenKey : screenKeys) {
                if (targetKeys.contains(screenKey)) {
                    return true;
                }
            }
            return false;
        }
    }

    private AssistantCatalog() {
    }

    /** One entry per key, with the title of the setting that turns it on resolved. */
    static List<SettingEntry> load(List<Entry> catalog) {
        List<SettingEntry> entries = new ArrayList<>(catalog.size());
        Map<String, SettingEntry> byKey = new LinkedHashMap<>();
        for (Entry source : catalog) {
            SettingEntry entry = new SettingEntry(source);
            if (!entry.title.isEmpty() && byKey.putIfAbsent(entry.key, entry) == null) {
                entries.add(entry);
            }
        }
        for (SettingEntry entry : entries) {
            SettingEntry parent = entry.parentKey != null ? byKey.get(entry.parentKey) : null;
            if (parent != null) {
                entry.parentTitle = parent.title;
            }
        }
        return Collections.unmodifiableList(entries);
    }

    static String getPageMap(List<SettingEntry> entries, String appName) {
        Map<String, String> pageLabels = new LinkedHashMap<>();
        Map<String, List<String>> pageTitles = new LinkedHashMap<>();

        for (SettingEntry entry : entries) {
            String id = entry.groupId != null ? entry.groupId : entry.pageId;
            String page = !entry.pagePath.isEmpty() ? sanitizePath(entry.pagePath) : sanitizeField(appName);
            if (!pageLabels.containsKey(id)) {
                pageLabels.put(id, page);
                pageTitles.put(id, new ArrayList<>());
            }
            pageTitles.get(id).add(sanitizeField(entry.title));
        }

        List<String> ids = new ArrayList<>(pageTitles.keySet());
        List<List<String>> titleLists = new ArrayList<>(ids.size());
        boolean[] truncated = new boolean[ids.size()];
        for (String id : ids) {
            titleLists.add(pageTitles.get(id));
        }

        trimPageMapToCap(ids, pageLabels, titleLists, truncated);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            appendPageLine(sb, ids.get(i), pageLabels.get(ids.get(i)), titleLists.get(i), truncated[i]);
        }
        return sb.toString();
    }

    /**
     * Drops titles from the end of the longest lists until the page map fits the cap.
     */
    private static void trimPageMapToCap(
            List<String> ids,
            Map<String, String> pageLabels,
            List<List<String>> titleLists,
            boolean[] truncated) {
        int count = ids.size();
        int[] lineLengths = new int[count];
        int total = Math.max(0, count - 1); // Line breaks.
        for (int i = 0; i < count; i++) {
            lineLengths[i] = getPageLineLength(ids, pageLabels, titleLists, truncated, i);
            total += lineLengths[i];
        }
        while (total > MAX_PAGE_MAP_CHARS) {
            int bestIdx = -1;
            int maxCount = 1;
            for (int i = 0; i < count; i++) {
                int titleCount = titleLists.get(i).size();
                if (titleCount > maxCount) {
                    maxCount = titleCount;
                    bestIdx = i;
                }
            }
            if (bestIdx < 0) {
                // Lines with one title still exceed the cap, so drop the title of the longest.
                int longestLineLen = -1;
                for (int i = 0; i < count; i++) {
                    if (!titleLists.get(i).isEmpty() && lineLengths[i] > longestLineLen) {
                        longestLineLen = lineLengths[i];
                        bestIdx = i;
                    }
                }
            }
            if (bestIdx < 0) {
                break;
            }
            List<String> list = titleLists.get(bestIdx);
            list.remove(list.size() - 1);
            truncated[bestIdx] = true;
            int newLength = getPageLineLength(ids, pageLabels, titleLists, truncated, bestIdx);
            total += newLength - lineLengths[bestIdx];
            lineLengths[bestIdx] = newLength;
        }
    }

    private static int getPageLineLength(
            List<String> ids,
            Map<String, String> pageLabels,
            List<List<String>> titleLists,
            boolean[] truncated,
            int index) {
        StringBuilder line = new StringBuilder();
        String id = ids.get(index);
        appendPageLine(line, id, pageLabels.get(id), titleLists.get(index), truncated[index]);
        return line.length();
    }

    private static void appendPageLine(
            StringBuilder sb, String id, String page, List<String> titles, boolean isTruncated) {
        sb.append(id).append(" | ").append(page).append(" | ");
        if (!titles.isEmpty()) {
            sb.append(String.join(", ", titles));
            if (isTruncated) {
                sb.append(", …");
            }
        } else if (isTruncated) {
            sb.append('…');
        }
    }

    static String getSettingDetail(
            SettingEntry entry, List<SettingEntry> allEntries, String appName) {
        if (entry.title.isEmpty()) {
            return "";
        }
        String where = !entry.pagePath.isEmpty()
                ? sanitizePath(entry.pagePath)
                : sanitizeField(appName);

        StringBuilder sb = new StringBuilder();
        sb.append('[').append(entry.key).append(']');
        sb.append("\nwhere: ").append(where);
        sb.append("\ntitle: ").append(sanitizeField(entry.title));

        if (!entry.summary.isEmpty()) {
            sb.append("\ndoes: ").append(sanitizeField(entry.summary));
        }

        if (!entry.optionsText.isEmpty()) {
            sb.append("\noptions: ").append(entry.optionsText);
        }

        if (entry.parentTitle != null && !entry.parentTitle.isEmpty()) {
            sb.append("\nneeds: ").append(sanitizeField(entry.parentTitle)).append(" turned on");
        }

        List<SettingEntry> related = findLinkedEntries(entry, allEntries);
        if (!related.isEmpty()) {
            List<String> relatedTitles = new ArrayList<>(related.size());
            for (SettingEntry rel : related) {
                if (!rel.title.isEmpty()) {
                    relatedTitles.add(sanitizeField(rel.title));
                }
            }
            if (!relatedTitles.isEmpty()) {
                sb.append("\nrelated: ").append(String.join(", ", relatedTitles));
            }
        }

        return sb.toString();
    }

    static List<SettingEntry> findLinkedEntries(
            SettingEntry entry, List<SettingEntry> allEntries) {
        String normalizedSummary = AssistantKeywords.normalizeText(entry.summary);
        if (normalizedSummary.isEmpty()) {
            return Collections.emptyList();
        }
        List<SettingEntry> linked = new ArrayList<>();
        for (SettingEntry other : allEntries) {
            if (other.key.equals(entry.key)) {
                continue;
            }
            String normalizedOther = AssistantKeywords.normalizeText(other.title);
            if (!normalizedOther.isEmpty()
                    && AssistantKeywords.matchesWholeTerm(normalizedSummary, normalizedOther)) {
                linked.add(other);
            }
        }
        return linked;
    }

    @Nullable
    static SettingEntry findEntry(List<SettingEntry> entries, @Nullable String key) {
        if (key == null) {
            return null;
        }
        for (SettingEntry entry : entries) {
            if (key.equals(entry.key)) {
                return entry;
            }
        }
        return null;
    }

    private static String sanitizePath(String path) {
        String[] parts = path.split(" > ");
        List<String> cleaned = new ArrayList<>(parts.length);
        for (String part : parts) {
            String s = sanitizeField(part);
            if (!s.isEmpty()) {
                cleaned.add(s);
            }
        }
        return String.join(" > ", cleaned);
    }

    private static String sanitizeField(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return value.replace('|', ' ').replace('\n', ' ').replace('\r', ' ').trim();
    }
}
