/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-11: the section lists of the comments search, which load their list view
 * after the constructor hook of older app versions.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.extension.youtube.shared;

import android.view.View;
import android.view.ViewParent;

import androidx.annotation.Nullable;

import app.reseam.runtime.Export;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.UnwatchedChannelButton;

/**
 * Section lists, such as the feeds, the channel tabs and the list of the comments panel.
 */
public final class SectionList {

    /**
     * Section list controllers by their list view. The patch gives {@link SectionListAccess} access to the
     * controllers.
     */
    private static final Map<View, WeakReference<Object>> lists =
            Collections.synchronizedMap(new WeakHashMap<>());

    private SectionList() {
    }

    /**
     * Injection point.
     * Called when the controller of a section list is created.
     */
    @Export
    public static void onCreated(Object sectionList) {
        // Older controllers initialize their view in a subclass, after this constructor hook.
        Utils.runOnMainThread(() -> {
            try {
                View listView = SectionListAccess.listView(sectionList);
                if (listView != null) {
                    lists.put(listView, new WeakReference<>(sectionList));
                    UnwatchedChannelButton.onSectionListCreated(listView);
                }
            } catch (Exception ex) {
                Logger.printException(() -> "onCreated failure", ex);
            }
        });
    }

    /**
     * Reloads the shown list closest to the view, which is the list of the page or panel of the view.
     *
     * @return If the list is reloaded.
     */
    public static boolean reloadClosest(View view) {
        Object sectionList = findClosest(view);
        if (sectionList == null) {
            Logger.printDebug(() -> "No section list found");
            return false;
        }
        return SectionListAccess.reload(sectionList);
    }

    /**
     * Refreshes the shown list closest to the view, which is the list of the page or panel of the view.
     *
     * @return If a list is refreshed.
     */
    public static boolean refreshClosest(View view) {
        Object sectionList = findClosest(view);
        if (sectionList == null) {
            Logger.printDebug(() -> "No section list found");
            return false;
        }
        SectionListAccess.refresh(sectionList);
        return true;
    }

    @Nullable
    private static Object findClosest(View view) {
        List<ViewParent> ancestors = new ArrayList<>();
        for (ViewParent parent = view.getParent(); parent != null; parent = parent.getParent()) {
            ancestors.add(parent);
        }

        Object closestList = null;
        int closestDistance = Integer.MAX_VALUE;
        synchronized (lists) {
            for (Map.Entry<View, WeakReference<Object>> entry : lists.entrySet()) {
                View listView = entry.getKey();
                Object sectionList = entry.getValue().get();
                if (sectionList == null || !listView.isShown()) {
                    continue;
                }
                // The distance to the first ancestor of the view that is also an ancestor of the list.
                for (ViewParent parent = listView.getParent(); parent != null; parent = parent.getParent()) {
                    final int distance = ancestors.indexOf(parent);
                    if (distance >= 0) {
                        if (distance < closestDistance) {
                            closestDistance = distance;
                            closestList = sectionList;
                        }
                        break;
                    }
                }
            }
        }
        return closestList;
    }
}
