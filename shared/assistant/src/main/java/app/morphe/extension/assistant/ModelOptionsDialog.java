/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.assistant;

import static app.morphe.extension.assistant.AssistantText.str;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import java.lang.ref.WeakReference;

import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Reseam;
import app.reseam.runtime.ui.Ui;

/** Status and deliberate download, cancel, and storage actions for both models. */
final class ModelOptionsDialog {
    private static WeakReference<ModelOptionsDialog> open = new WeakReference<>(null);

    private final Activity activity;
    private final Ui ui;
    private final Dialog dialog;
    private final TextView status;
    private final View download;
    private final View cancel;
    private final View delete;
    private final View nanoStorage;

    static void show(Activity activity) {
        ModelOptionsDialog previous = open.get();
        if (previous != null) {
            if (previous.activity == activity && previous.dialog.isShowing()) {
                return;
            }
            previous.dialog.dismiss();
        }

        ModelOptionsDialog options = new ModelOptionsDialog(activity);
        open = new WeakReference<>(options);
        options.render();
        SettingsAssistant.probeNano(activity);
    }

    static boolean isOpen() {
        ModelOptionsDialog options = open.get();
        return options != null && options.dialog.isShowing() && SettingsAssistant.canShow(options.activity);
    }

    static boolean isVisible() {
        ModelOptionsDialog options = open.get();
        if (options == null || !options.dialog.isShowing() || !SettingsAssistant.canShow(options.activity)) {
            return false;
        }
        Window window = options.dialog.getWindow();
        return window != null && window.getDecorView().getWindowVisibility() == View.VISIBLE;
    }

    static void refreshOpenDialog() {
        ModelOptionsDialog options = open.get();
        if (options != null && options.dialog.isShowing() && SettingsAssistant.canShow(options.activity)) {
            options.render();
        }
    }

    private ModelOptionsDialog(Activity activity) {
        this.activity = activity;
        ui = Reseam.bundle(AssistantPrefs.BUNDLE).ui(activity);

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        status = ui.text("", ui.getType().bodyMedium, ui.getColors().onSurface);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(status);

        download = addButton(content, "settings_assistant_model_download_confirm",
                () -> showDownloadConfirmation(activity, SettingsAssistant.getActiveType()));
        cancel = addButton(content, "settings_assistant_model_cancel", SettingsAssistant::cancelDownload);
        delete = addButton(content, "settings_assistant_delete_local_model", this::confirmDelete);
        nanoStorage = addButton(content, "settings_assistant_model_nano_delete", this::showNanoStorage);
        addButton(content, "settings_assistant_licenses", () -> AssistantLicenses.show(activity));

        dialog = AssistantDialog.show(activity, ui.dialog()
                        .title(str("settings_assistant_manage_model"))
                        .view(content)
                        .dismissAction(str("settings_assistant_close")),
                this::close);
    }

    private View addButton(LinearLayout layout, String label, Runnable action) {
        TextView button = ui.button(str(label), v -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = ui.px(8f);
        layout.addView(button, params);
        return button;
    }

    private void render() {
        AiSearchType type = SettingsAssistant.getActiveType();
        boolean nano = type == AiSearchType.GEMINI_NANO;
        boolean local = type == AiSearchType.GEMMA_EMBEDDINGS;
        boolean installed = AssistantLocalModel.isModelInstalled(activity);
        boolean deleting = AssistantLocalModel.isDeleting();
        boolean downloading = nano ? AssistantModel.isDownloading() : local && AssistantLocalModel.isDownloading();
        boolean canDownload = nano
                ? AiSearchAvailability.isGeminiNanoEligible() && AssistantModel.isDownloadRequired()
                : local && !AssistantLocalModel.isUnsupported() && !deleting && !installed;

        status.setText(switch (type) {
            case NONE -> str(deleting ? "settings_assistant_model_deleting"
                    : "settings_ai_search_type_entry_none");
            case GEMINI_NANO -> str("settings_ai_search_type_entry_gemini_nano") + '\n' + nanoStatus();
            case GEMMA_EMBEDDINGS -> str("settings_ai_search_type_entry_gemma_embeddings") + '\n'
                    + localStatus(installed, deleting, downloading);
        });
        setVisible(download, canDownload && !downloading);
        setVisible(cancel, nano ? AssistantModel.isDownloadRequested() : downloading);
        setVisible(delete, !deleting && !AssistantLocalModel.isDownloading()
                && (installed || AssistantLocalModel.hasModelFiles(activity)));
        setVisible(nanoStorage, nano && AiSearchAvailability.isGeminiNanoEligible());
    }

    private static String nanoStatus() {
        if (AssistantModel.isReady()) {
            return str("settings_assistant_model_ready");
        }
        String progress = SettingsAssistant.getGeminiStatus();
        if (progress != null) {
            return progress;
        }
        if (SettingsAssistant.hasNanoDownloadFailed()) {
            return str("settings_assistant_model_download_failed");
        }
        if (!AiSearchAvailability.isGeminiNanoEligible() || AssistantModel.isUnavailable()) {
            return str("settings_ai_search_gemini_nano_unavailable");
        }
        if (AssistantModel.isDownloadRequired()) {
            return str("settings_assistant_model_not_installed");
        }
        return str(AssistantModel.isDownloading() ? "settings_assistant_downloading_starting"
                : "settings_assistant_model_loading");
    }

    private static String localStatus(boolean installed, boolean deleting, boolean downloading) {
        if (deleting) {
            return str("settings_assistant_model_deleting");
        }
        if (AssistantLocalModel.isUnsupported()) {
            return str("settings_assistant_unavailable");
        }
        if (downloading) {
            return AssistantLocalModel.isDownloadVerifying() ? str("settings_assistant_model_verifying")
                    : str("settings_assistant_model_downloading",
                            Math.max(0, AssistantLocalModel.getDownloadPercent()));
        }
        if (installed) {
            if (AssistantLocalModel.isSearchFailed()) {
                return str("settings_assistant_model_failed");
            }
            int indexPercent = AssistantLocalModel.getSearchPreparePercent();
            if (indexPercent >= 0) {
                return str("settings_assistant_model_indexing", indexPercent);
            }
            if (AssistantLocalModel.isSearchPreparing()) {
                return str("settings_assistant_model_loading");
            }
            return str(AssistantLocalModel.isSearchReady() ? "settings_assistant_model_ready"
                    : "settings_assistant_model_downloaded");
        }
        String failure = SettingsAssistant.getDownloadError();
        return failure != null ? failure : str("settings_assistant_model_not_installed");
    }

    private void close() {
        if (open.get() == this) {
            open.clear();
            SettingsAssistant.releaseIdleNano();
        }
    }

    private static void setVisible(View view, boolean visible) {
        view.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    /** The only way to start a download: the user reads what is fetched and confirms. */
    static void showDownloadConfirmation(Activity activity, AiSearchType type) {
        if (!SettingsAssistant.canShow(activity) || type == AiSearchType.NONE) {
            return;
        }
        if (!Utils.isInternetReachable()) {
            Utils.showToastShort(str("settings_assistant_model_offline"));
            return;
        }

        String message = type == AiSearchType.GEMINI_NANO
                ? str("settings_assistant_model_nano_download_message")
                : str("settings_assistant_model_download_message", downloadSize(activity));
        showDialog(activity, "settings_assistant_model_download_title", message,
                "settings_assistant_model_download_confirm",
                () -> SettingsAssistant.startConfirmedDownload(activity, type));
    }

    private void confirmDelete() {
        showDialog(activity, "settings_ai_search_delete_title", str("settings_ai_search_delete_message"),
                "settings_ai_search_delete_confirm", () -> SettingsAssistant.removeDownload(activity));
    }

    private void showNanoStorage() {
        showDialog(activity, "settings_assistant_model_nano_delete",
                str("settings_assistant_model_nano_managed"), null, null);
    }

    private static String downloadSize(Activity activity) {
        return AssistantLocalModel.formatSize(activity, AssistantLocalModel.getDownloadSizeBytes());
    }

    private static void showDialog(Activity activity, String title, String message,
                                   @Nullable String actionLabel, @Nullable Runnable action) {
        Ui ui = Reseam.bundle(AssistantPrefs.BUNDLE).ui(activity);
        var builder = ui.dialog().title(str(title)).message(message);
        if (actionLabel != null && action != null) {
            builder.action(str(actionLabel), action)
                    .dismissAction(activity.getText(android.R.string.cancel));
        } else {
            builder.dismissAction(str("settings_assistant_close"));
        }
        AssistantDialog.show(activity, builder, null);
    }
}
