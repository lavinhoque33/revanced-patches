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

import androidx.annotation.Nullable;

import app.morphe.extension.shared.utils.Utils;

/** Coordinates local settings search and explicit model management. UI state is main-thread only. */
final class SettingsAssistant {
    private static final long NANO_STATUS_REFRESH_MS = 3_000;
    private static final Handler STATUS_HANDLER = new Handler(Looper.getMainLooper());
    private static final Runnable REFRESH_NANO_STATUS = SettingsAssistant::refreshExternalNanoDownload;

    @Nullable
    private static AiSearchType appliedType;
    @Nullable
    private static String geminiStatus;
    @Nullable
    private static String downloadError;
    private static boolean nanoDownloadFailed;

    private SettingsAssistant() {
    }

    /** Starts to follow the selected type; called once, when the assistant attaches. */
    static void watchType() {
        appliedType = getActiveType();
        AssistantPrefs.settings().addOnChangeListener(key -> {
            if (AssistantPrefs.TYPE_KEY.equals(key)) {
                Utils.runOnMainThreadNowOrLater(SettingsAssistant::applyTypeChange);
            }
        });
    }

    static AiSearchType getActiveType() {
        return AssistantPrefs.getType();
    }

    static boolean isEnabled() {
        return getActiveType() != AiSearchType.NONE;
    }

    static boolean allowsGeminiNano() {
        return getActiveType() == AiSearchType.GEMINI_NANO;
    }

    static boolean usesLocalModel() {
        return getActiveType() == AiSearchType.GEMMA_EMBEDDINGS;
    }

    /** Applies the selection that was just stored: stops what the other backend was doing. */
    static void applyTypeChange() {
        AiSearchType selected = getActiveType();
        if (appliedType == selected) {
            return;
        }
        appliedType = selected;
        if (selected != AiSearchType.GEMINI_NANO) {
            AssistantModel.closeGemini();
            geminiStatus = null;
            nanoDownloadFailed = false;
        }
        if (selected != AiSearchType.GEMMA_EMBEDDINGS) {
            AssistantLocalModel.cancelDownload();
            AssistantLocalModel.resetSearch();
            AssistantLocalModel.closeEngine();
            downloadError = null;
        }
        AssistantPrefs.setGuideDismissed(false);

        AssistantBridge.get().restartModels();
        refreshStatus();
        scheduleNanoStatusRefresh();
    }

    /** Frees the models once the search is closed, unless something deliberate is still going on. */
    static void releaseIdleNano() {
        if (!AssistantBridge.get().isActive() && !AssistantModel.isDownloadRequested()
                && !ModelOptionsDialog.isOpen()) {
            AssistantModel.closeGemini();
            geminiStatus = null;
        }
        scheduleNanoStatusRefresh();
    }

    static void stopSearchWork() {
        AssistantModel.cancelReply();
        AssistantLocalModel.cancelSearch();
        AssistantLocalModel.resetSearch();
        AssistantLocalModel.closeEngine();
    }

    static String getGuideSummary() {
        return str(allowsGeminiNano() ? "settings_assistant_summary_gemini"
                : AssistantLocalModel.hasInstalledModelSetting() ? "settings_assistant_summary_local"
                : "settings_assistant_summary_search");
    }

    @Nullable
    static String getGeminiStatus() {
        return geminiStatus;
    }

    static void setGeminiStatus(@Nullable String status) {
        geminiStatus = status;
        notifyNanoStateChanged();
    }

    private static void notifyNanoStateChanged() {
        if (allowsGeminiNano()) {
            AssistantBridge.get().onNanoStateChanged();
        }
        refreshStatus();
        scheduleNanoStatusRefresh();
    }

    static void onModelDownloadStatus(String message) {
        setGeminiStatus(message.isEmpty() ? null : message);
    }

    static void onModelDownloadCompleted() {
        nanoDownloadFailed = false;
        setGeminiStatus(null);
        releaseIdleNano();
    }

    static boolean hasNanoDownloadFailed() {
        return nanoDownloadFailed;
    }

    static void onModelDownloadFailed() {
        nanoDownloadFailed = true;
        setGeminiStatus(null);
        releaseIdleNano();
    }

    @Nullable
    static String getDownloadError() {
        return downloadError;
    }

    static void showModelOptions(Activity activity) {
        if (canShow(activity)) {
            ModelOptionsDialog.show(activity);
        }
    }

    static void showDownloadConfirmation(Activity activity) {
        if (canShow(activity)) {
            ModelOptionsDialog.showDownloadConfirmation(activity, getActiveType());
        }
    }

    static boolean canShow(Activity activity) {
        return !activity.isFinishing() && !activity.isDestroyed();
    }

    static void probeNano(Context context) {
        if (allowsGeminiNano() && AiSearchAvailability.isGeminiNanoEligible()) {
            AssistantModel.prepare(context.getApplicationContext(), NANO_STATUS);
        }
    }

    /**
     * Reflects downloads started by Android or another app. This only checks feature status;
     * it cannot start or resume a download.
     */
    private static void scheduleNanoStatusRefresh() {
        STATUS_HANDLER.removeCallbacks(REFRESH_NANO_STATUS);
        if (allowsGeminiNano() && AssistantModel.isDownloading() && !AssistantModel.isDownloadRequested()
                && (AssistantBridge.get().isActive() || ModelOptionsDialog.isOpen())) {
            STATUS_HANDLER.postDelayed(REFRESH_NANO_STATUS, NANO_STATUS_REFRESH_MS);
        }
    }

    private static void refreshExternalNanoDownload() {
        if (!allowsGeminiNano() || !AssistantModel.isDownloading() || AssistantModel.isDownloadRequested()) {
            return;
        }
        if (!AssistantModel.isStatusChecking() && isNanoStatusVisible()) {
            probeNano(Utils.getContext());
        } else {
            scheduleNanoStatusRefresh();
        }
    }

    private static boolean isNanoStatusVisible() {
        if (ModelOptionsDialog.isVisible()) {
            return true;
        }
        return AssistantBridge.get().isGuideVisible();
    }

    /** Only the positive action of the consent dialog can call this method. */
    static void startConfirmedDownload(Activity activity, AiSearchType type) {
        if (!canShow(activity) || type == AiSearchType.NONE || getActiveType() != type) {
            return;
        }
        if (!Utils.isInternetReachable()) {
            Utils.showToastShort(str("settings_assistant_model_offline"));
            return;
        }

        Context context = activity.getApplicationContext();
        if (type == AiSearchType.GEMINI_NANO && AssistantModel.isDownloadRequired() && !AssistantModel.isDownloading()) {
            nanoDownloadFailed = false;
            AssistantModel.startDownload(context, NANO_STATUS);
            notifyNanoStateChanged();
            return;
        }
        if (type == AiSearchType.GEMMA_EMBEDDINGS && !AssistantLocalModel.isUnsupported()
                && !AssistantLocalModel.isDownloading() && !AssistantLocalModel.isDeleting()
                && !AssistantLocalModel.isModelInstalled(context)) {
            downloadError = null;
            AssistantLocalModel.resetSearch();
            AssistantLocalModel.startDownload(context, LOCAL_DOWNLOAD_STATUS);
        }
        refreshStatus();
    }

    static void cancelDownload() {
        if (allowsGeminiNano()) {
            AssistantModel.cancelDownload();
            nanoDownloadFailed = false;
            setGeminiStatus(null);
            probeNano(Utils.getContext());
            return;
        }
        if (usesLocalModel()) {
            AssistantLocalModel.cancelDownload();
        }
        refreshStatus();
    }

    static void onLocalInstallCorrupt() {
        downloadError = str("settings_assistant_model_integrity_failed");
        refreshStatus();
    }

    static void removeDownload(Context context) {
        AssistantLocalModel.deleteModel(context.getApplicationContext(), () -> {
            downloadError = null;
            refreshStatus();
        });
        refreshStatus();
    }

    static void refreshStatus() {
        Utils.runOnMainThreadNowOrLater(() -> {
            AssistantBridge.get().refreshGuide();
            ModelOptionsDialog.refreshOpenDialog();
        });
    }

    private static final AssistantModel.StatusListener NANO_STATUS = new AssistantModel.StatusListener() {
        @Override
        public void onReady() {
            onModelDownloadCompleted();
        }

        @Override
        public void onStatusMessage(String message) {
            onModelDownloadStatus(message);
        }

        @Override
        public void onUnavailable() {
            setGeminiStatus(null);
        }

        @Override
        public void onDownloadRequired() {
            setGeminiStatus(null);
        }

        @Override
        public void onDownloadFailed() {
            onModelDownloadFailed();
        }
    };

    private static final AssistantLocalModel.DownloadListener LOCAL_DOWNLOAD_STATUS =
            new AssistantLocalModel.DownloadListener() {
                @Override
                public void onProgress(int percent) {
                    refreshStatus();
                }

                @Override
                public void onVerifying() {
                    refreshStatus();
                }

                @Override
                public void onCompleted() {
                    if (usesLocalModel()) {
                        AssistantBridge.get().prepareLocalSearch();
                    }
                    refreshStatus();
                }

                @Override
                public void onFailed(@Nullable String message) {
                    downloadError = message;
                    refreshStatus();
                }
            };

    static final AssistantLocalModel.PrepareListener PREPARE_LISTENER =
            new AssistantLocalModel.PrepareListener() {
                @Override
                public void onProgress(int percent) {
                    refreshStatus();
                }

                @Override
                public void onReady() {
                    refreshStatus();
                }

                @Override
                public void onFailed() {
                    refreshStatus();
                }
            };
}
