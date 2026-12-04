/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.youtube.patches.queue;

import android.view.MotionEvent;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityNodeInfo;

import com.facebook.litho.ComponentHost;

import java.util.Map;
import java.util.WeakHashMap;

import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import app.reseam.runtime.Export;

/** Uses the existing Litho host and its node provider; adds no Android views to the card. */
public final class ThumbnailQueueHost {
    private static final Map<ComponentHost, ThumbnailQueueButton> buttons = new WeakHashMap<>();
    private static final int[] hostLocation = new int[2];
    private static final int[] ownerLocation = new int[2];
    private static ThumbnailQueueButton pressed;

    private ThumbnailQueueHost() {}

    private static ComponentHost root(ComponentHost host) {
        ViewParent parent = host.getParent();
        while (parent instanceof ComponentHost next) {
            host = next;
            parent = host.getParent();
        }
        return host;
    }

    @Export
    public static void onLayout(ComponentHost host) {
        if (!ThumbnailQueuePatch.isEnabled() || host.getParent() instanceof ComponentHost) return;
        ThumbnailQueueButton button = ThumbnailQueueButton.bind(host, buttons.get(host));
        if (button == null) {
            buttons.remove(host);
        } else {
            buttons.put(host, button);
        }
    }

    @Export
    public static boolean onTouch(ComponentHost host, MotionEvent event) {
        if (!ThumbnailQueuePatch.isEnabled()) return false;
        ThumbnailQueueButton button = buttons.get(root(host));
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (pressed != null) pressed.setPressed(false);
            pressed = null;
            if (button == null || !button.hit(host, event.getX(), event.getY(), hostLocation, ownerLocation)) {
                return false;
            }
            pressed = button;
            button.setPressed(true);
            return true;
        }
        if (pressed == null) return false;
        boolean hit = button == pressed && button.hit(host, event.getX(), event.getY(), hostLocation, ownerLocation);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            pressed.setPressed(false);
            pressed = null;
            if (action == MotionEvent.ACTION_UP && hit) button.click();
        } else {
            pressed.setPressed(hit);
        }
        return true;
    }

    @Export
    public static void addAccessibilityAction(ComponentHost host, AccessibilityNodeInfo info) {
        if (!ThumbnailQueuePatch.isEnabled()) return;
        ThumbnailQueueButton button = buttons.get(root(host));
        if (button != null) {
            button.addAccessibilityAction(host, info, YouTubeSettingsStrings.INSTANCE.getRevancedQueueManagerAddToQueue());
        }
    }

    @Export
    public static boolean performAccessibilityAction(ComponentHost host, int id) {
        if (!ThumbnailQueuePatch.isEnabled() || !ThumbnailQueueButton.isQueueActionId(id)) return false;
        ThumbnailQueueButton button = buttons.get(root(host));
        return button != null && button.performAccessibilityAction(host, id);
    }

    static void invalidateButtons() {
        for (ThumbnailQueueButton button : buttons.values()) button.invalidateSelf();
    }
}
