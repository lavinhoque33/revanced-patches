/* Modified by lavinhoque33, 2026-12-04. */
package app.morphe.extension.youtube.patches.utils;

import app.reseam.runtime.Export;

import android.util.SparseArray;
import android.view.MenuItem;
import android.view.View;

import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.youtube.settings.GeneralToolbarSettings;
import app.morphe.extension.youtube.settings.PlayerButtonsSettings;

@SuppressWarnings("unused")
public class CastButtonPatch {
    // The Cast and Companion controllers both use menu_cast in stock YouTube.
    private static final class ToolbarMenuIds {
        static final int CAST = ResourceUtils.getIdIdentifier("menu_cast");
        static final int COMPANION = View.generateViewId();
    }

    public interface ToolbarCastView {
        void patch_markToolbarCast();
        boolean patch_isToolbarCast();
    }

    public interface ToolbarCastController {
        void patch_setCompanionButton(Object companionButton);
        Object patch_getCompanionButton();
    }

    @Export(name = "hideToolbarCastVisibility")
    public static boolean hideToolbarCastButton(boolean original) {
        return original && showToolbarCastButton();
    }

    @Export(name = "hideToolbarCastMenuItem")
    public static void hideToolbarCastButton(MenuItem menuItem) {
        if (!showToolbarCastButton()) setToolbarCastHidden(menuItem);
    }


    private static void setToolbarCastHidden(MenuItem menuItem) {
        menuItem.setVisible(false);
        menuItem.setEnabled(false);
    }

    @Export
    public static void initializeToolbarCastButton(MenuItem menuItem) {
        if (!showToolbarCastButton()) {
            setToolbarCastHidden(menuItem);
            return;
        }


        View view = menuItem.getActionView();
        if (view instanceof ToolbarCastView toolbarCastView) {
            toolbarCastView.patch_markToolbarCast();
            view.setVisibility(View.VISIBLE);
            view.setEnabled(true);
        }
    }

    @Export
    public static boolean showToolbarCastButton() {
        return !GeneralToolbarSettings.hideToolbarCastButton.getValue();
    }

    @Export
    public static boolean useStockToolbarCastExperiment(boolean original) {
        return original && !showToolbarCastButton();
    }

    @Export
    public static boolean useCastCompanionOnClick(View view, boolean original) {
        return original && !isToolbarCastView(view);
    }

    @Export
    public static boolean toolbarCastViewEnabled(View view, boolean original) {
        return original || isToolbarCastView(view);
    }

    @Export
    public static int toolbarCastViewVisibility(View view, int original) {
        return isToolbarCastView(view) ? View.VISIBLE : hideCastButton(original);
    }

    private static boolean isToolbarCastView(View view) {
        return view instanceof ToolbarCastView toolbarCastView && toolbarCastView.patch_isToolbarCast();
    }

    @Export
    public static Object keepCompanionButton(Object castButton, Object companionButton) {
        if (!GeneralToolbarSettings.hideToolbarCompanionButton.getValue() && castButton instanceof ToolbarCastController controller) {
            controller.patch_setCompanionButton(companionButton);
        }

        return castButton;
    }

    @Export
    public static int toolbarCompanionButtonId() {
        return ToolbarMenuIds.COMPANION;
    }

    @Export
    public static void addToolbarCompanionButton(SparseArray<Object> buttons) {
        if (GeneralToolbarSettings.hideToolbarCompanionButton.getValue()) return;

        if (buttons.get(ToolbarMenuIds.CAST) instanceof ToolbarCastController controller) {
            Object companionButton = controller.patch_getCompanionButton();
            if (companionButton != null) {
                buttons.put(ToolbarMenuIds.COMPANION, companionButton);
            }
        }
    }

    /**
     * Preserve the existing shared visibility override when both Cast buttons are disabled.
     */
    @Export
    public static int hideCastButton(int original) {
        return GeneralToolbarSettings.hideToolbarCastButton.getValue()
                && PatchStatus.ToolBarComponents()
                && PlayerButtonsSettings.hidePlayerCastButton.getValue()
                && PatchStatus.PlayerButtons()
                ? View.GONE
                : original;
    }
}
