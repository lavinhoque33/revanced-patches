/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-29.
 */

package app.morphe.extension.shared.patches.glassmenus;

import android.os.Build;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.Utils;

/**
 * YouTube's Premium controls panel ("Listen while on-the-go with Premium") is an engagement panel: a view inside the
 * activity over the fullscreen player, not a dialog window, so no dialog or sheet hook reaches it. Its host is
 * shared with every other engagement panel (comments, chapters), so the glass lives only while a header of the
 * Premium controls panel is attached to it.
 */
@RequiresApi(Build.VERSION_CODES.S)
final class PlayerPanelGlass implements View.OnAttachStateChangeListener {
    private static final String FULLSCREEN_HOLDER_ID = "fullscreen_engagement_panel_holder";
    /** How many Premium controls headers are attached to each panel root. Main thread only. */
    private static final Map<View, Integer> headersInPanel = new WeakHashMap<>();

    @Nullable private WeakReference<View> frostedPanel;

    /** Frosts the fullscreen panel that holds this header, from every attach of the header until it detaches. */
    static void watch(View header) {
        PlayerPanelGlass watcher = new PlayerPanelGlass();
        header.addOnAttachStateChangeListener(watcher);
        Logger.printDebug(() -> "Glass player panel: watching a header, attached=" + header.isAttachedToWindow()
                + ", chain=" + GlassTrace.chain(header));
        if (header.isAttachedToWindow()) watcher.onViewAttachedToWindow(header);
    }

    @Override
    public void onViewAttachedToWindow(View header) {
        Logger.printDebug(() -> "Glass player panel: header attached, chain=" + GlassTrace.chain(header));
        if (frostedPanel != null) {
            Logger.printDebug(() -> "Glass player panel: already frosting a panel for this header");
            return;
        }
        if (!GlassMenusPatch.isEnabled()) {
            Logger.printDebug(() -> "Glass player panel: Glass menus is off");
            return;
        }

        try {
            View panel = fullscreenPanel(header);
            if (panel == null) return;

            frostedPanel = new WeakReference<>(panel);
            headersInPanel.merge(panel, 1, Integer::sum);
            Logger.printDebug(() -> "Glass player panel: frosting " + GlassTrace.view(panel));
            GlassSurface.apply(panel, panel, null, null, GlassSurface.Shape.PLAYER_PANEL, false);
        } catch (RuntimeException ex) {
            Logger.printException(() -> "Could not attach glass player panel", ex);
        }
    }

    @Override
    public void onViewDetachedFromWindow(View header) {
        View panel = frostedPanel == null ? null : frostedPanel.get();
        frostedPanel = null;
        if (panel == null) return;

        // A newer header can attach to the same root before the previous one leaves.
        int remaining = headersInPanel.getOrDefault(panel, 1) - 1;
        if (remaining > 0) {
            headersInPanel.put(panel, remaining);
            return;
        }

        headersInPanel.remove(panel);
        GlassSurface.release(panel);
    }

    /**
     * The panel root: the header's ancestor placed directly in the fullscreen panel holder. A panel shown below
     * the player in portrait has no such ancestor and keeps its stock look, since no video is behind it.
     */
    @Nullable
    private static View fullscreenPanel(View header) {
        int holderId = Utils.getResourceIdentifier(header.getContext(), FULLSCREEN_HOLDER_ID, "id");
        if (holderId == 0) {
            Logger.printDebug(() -> "Glass player panel: no " + FULLSCREEN_HOLDER_ID + " id in this app");
            return null;
        }

        View child = header;
        while (child.getParent() instanceof View parent) {
            if (parent.getId() == holderId) return child;

            child = parent;
        }
        Logger.printDebug(() -> "Glass player panel: no fullscreen panel holder above the header, chain="
                + GlassTrace.chain(header));
        return null;
    }
}
