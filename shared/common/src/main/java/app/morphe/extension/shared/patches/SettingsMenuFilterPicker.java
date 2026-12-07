/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/2029
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.extension.shared.patches;

import app.morphe.extension.shared.settings.SharedSettingsStrings;

import android.content.Context;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import app.morphe.extension.shared.patches.BaseSettingsMenuFilter.DiscoveredNode;
import app.morphe.extension.shared.ui.BrandUi;
import app.reseam.runtime.Export;
import app.reseam.runtime.ui.ListItem;
import app.reseam.runtime.ui.ListScreen;
import app.reseam.runtime.ui.SwitchView;
import app.reseam.runtime.ui.Ui;

/**
 * Selecting a category grays and locks its children because the filter hides descendants
 * recursively, keeping the picker state consistent with what actually gets hidden.
 */
public final class SettingsMenuFilterPicker {
    @Export
    public static void show(Context context) {
        Ui ui = BrandUi.of(context);
        ListScreen screen = ui.listScreen(SharedSettingsStrings.INSTANCE.getMorpheSettingsMenuFilterScreenTitle(), null);
        List<DiscoveredNode> tree = BaseSettingsMenuFilter.discoveredTree();
        if (tree.isEmpty()) {
            screen.group(null, List.of(ui.listItem(SharedSettingsStrings.INSTANCE.getMorpheSettingsMenuFilterPickerEmpty()))).show();
            return;
        }

        Map<String, DiscoveredNode> roots = new LinkedHashMap<>();
        Map<String, Map<String, DiscoveredNode>> childrenByParent = new LinkedHashMap<>();
        Map<String, Integer> labelCounts = new HashMap<>();
        for (DiscoveredNode node : tree) {
            String parent = node.parentIdentity();
            if (parent == null) roots.putIfAbsent(node.identity(), node);
            else childrenByParent.computeIfAbsent(parent, k -> new LinkedHashMap<>())
                    .putIfAbsent(node.identity(), node);
            labelCounts.merge(node.title(), 1, Integer::sum);
        }

        List<Entry> entries = new ArrayList<>();
        Runnable refresh = () -> {
            Predicate<DiscoveredNode> selected = BaseSettingsMenuFilter.selectionSnapshot();
            entries.forEach(entry -> entry.show(selected));
        };

        screen.group(null, List.of(ui.listItem(SharedSettingsStrings.INSTANCE.getRevancedSettingsReset()).onClick(v -> {
            BaseSettingsMenuFilter.clearFilter();
            refresh.run();
        })));
        List<ListItem> leaves = new ArrayList<>();
        for (DiscoveredNode root : roots.values()) {
            Map<String, DiscoveredNode> children = childrenByParent.get(root.identity());
            if (children == null || children.isEmpty()) {
                leaves.add(entry(ui, root, null, labelCounts, entries, refresh));
                continue;
            }
            List<ListItem> category = new ArrayList<>();
            category.add(entry(ui, root, null, labelCounts, entries, refresh));
            children.values().forEach(child -> category.add(entry(ui, child, root, labelCounts, entries, refresh)));
            screen.group(null, category);
        }
        if (!leaves.isEmpty()) screen.group(null, leaves);
        refresh.run();
        screen.show();
    }

    private static ListItem entry(Ui ui, DiscoveredNode node, @Nullable DiscoveredNode parent,
                                  Map<String, Integer> labelCounts, List<Entry> entries, Runnable refresh) {
        SwitchView toggle = ui.switchView();
        ListItem item = ui.listItem(displayTitle(node, labelCounts)).trailing(toggle).onClick(v -> toggle.toggle());
        toggle.setOnCheckedChangeListener((view, checked) -> {
            BaseSettingsMenuFilter.toggleDiscoveredRow(node);
            refresh.run();
        });
        entries.add(new Entry(node, parent, item, toggle));
        return item;
    }

    /** Rows that share a label are told apart by their native key, which stays the same in every language. */
    private static String displayTitle(DiscoveredNode node, Map<String, Integer> labelCounts) {
        boolean ambiguous = node.key() != null && labelCounts.get(node.title()) > 1;
        return ambiguous ? node.title() + " (" + node.key() + ")" : node.title();
    }

    private record Entry(DiscoveredNode node,
                         @Nullable DiscoveredNode parent, ListItem item, SwitchView toggle) {
        void show(Predicate<DiscoveredNode> selected) {
            boolean locked = parent != null && selected.test(parent);
            toggle.setChecked(locked || selected.test(node));
            toggle.setClickable(!locked);
            item.setEnabled(!locked);
        }
    }
}
