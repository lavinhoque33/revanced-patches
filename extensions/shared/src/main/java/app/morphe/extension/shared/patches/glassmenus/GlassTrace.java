/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-29.
 */

package app.morphe.extension.shared.patches.glassmenus;

import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.Nullable;

import app.morphe.extension.shared.utils.Logger;

/** Debug descriptions of views and drawables, so a glass log line names exactly what it is about. */
final class GlassTrace {
    private static final int CHAIN_LIMIT = 24;

    /** A view's class, resource id, size, visibility and background in one line. */
    static String view(View node) {
        StringBuilder text = new StringBuilder(name(node));
        text.append(' ').append(node.getWidth()).append('x').append(node.getHeight())
                .append(" vis=").append(node.getVisibility())
                .append(" bg=").append(drawable(node.getBackground()));
        if (node.getAlpha() != 1f) text.append(" alpha=").append(node.getAlpha());
        if (node.getClipToOutline()) text.append(" clip");
        return text.toString();
    }

    /** The view and its ancestors up to the window, nearest first, each as class and resource id. */
    static String chain(@Nullable Object node) {
        StringBuilder text = new StringBuilder();
        for (int depth = 0; node != null; depth++) {
            if (depth > 0) text.append(" < ");
            if (depth == CHAIN_LIMIT) return text.append("...").toString();

            text.append(node instanceof View view ? name(view) : type(node));
            node = node instanceof View view ? view.getParent() : null;
        }
        return text.toString();
    }

    /** Logs the view and its descendants, one line each and indented by depth, up to a node limit. */
    static void tree(View root, int nodeLimit) {
        logNode(root, 0, new int[] {nodeLimit});
    }

    /** A drawable's class and, when it is a single solid color, that color with its bounds. */
    static String drawable(@Nullable Drawable drawable) {
        if (drawable == null) return "none";

        Drawable leaf = SolidColors.leafOf(drawable);
        String name = type(drawable);
        return leaf == null ? name + "(not solid)"
                : name + String.format("#%08x", SolidColors.leafColor(leaf)) + drawable.getBounds().toShortString();
    }

    /** The simple class name, followed by the superclass for app classes whose own names are obfuscated. */
    static String type(Object object) {
        Class<?> type = object.getClass();
        Class<?> parent = type.getSuperclass();
        String name = type.getSimpleName().isEmpty() ? type.getName() : type.getSimpleName();
        return parent == null || type.getName().startsWith("android.") ? name : name + ">" + parent.getSimpleName();
    }

    private static String name(View node) {
        return node.getId() == View.NO_ID ? type(node) : type(node) + '#' + idName(node);
    }

    private static void logNode(View node, int depth, int[] budget) {
        if (budget[0] <= 0) return;

        budget[0]--;
        Logger.printDebug(() -> "Glass tree " + "  ".repeat(depth) + view(node));
        if (!(node instanceof ViewGroup group)) return;

        for (int index = 0, count = group.getChildCount(); index < count; index++) {
            logNode(group.getChildAt(index), depth + 1, budget);
        }
    }

    private static String idName(View node) {
        try {
            return node.getResources().getResourceEntryName(node.getId());
        } catch (Resources.NotFoundException ex) {
            return Integer.toHexString(node.getId());
        }
    }

    private GlassTrace() {
    }
}
