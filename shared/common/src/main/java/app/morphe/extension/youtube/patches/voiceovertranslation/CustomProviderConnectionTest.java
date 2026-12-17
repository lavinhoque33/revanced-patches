/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */

package app.morphe.extension.youtube.patches.voiceovertranslation;

import static app.morphe.extension.youtube.patches.voiceovertranslation.TranscriptTranslator.TRANSLATION_SERVICE_CUSTOM;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.os.Bundle;

import androidx.annotation.Nullable;

import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicBoolean;

import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.youtube.settings.VoiceOverTranslationGoogleSettings;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import app.reseam.runtime.Export;
import app.reseam.runtime.Reseam;

/**
 * The "Test connection" button of the custom OpenAI-compatible provider: sends one small request with the
 * saved base URL, API key and model, and shows the model, HTTP status, time and the answer or the error.
 * The result is shown only in the screen that asked for it: it is dropped when that screen is gone.
 */
public final class CustomProviderConnectionTest {

    // One test at a time: a second tap while one runs must not send a second request.
    private static final AtomicBoolean running = new AtomicBoolean();

    private CustomProviderConnectionTest() {
    }

    /** The action of the "Test connection" settings row. Shows "Testing…" on the row while the request runs. */
    @Export
    public static void run(Context context) {
        if (start(findActivity(context), CustomProviderConnectionTest::refreshRows)) refreshRows();
    }

    /** The summary of the "Test connection" row: what it does, or that a test runs. */
    @Export
    public static String summary() {
        return running.get()
                ? YouTubeSettingsStrings.INSTANCE.getMorpheVotCustomTestRunning()
                : YouTubeSettingsStrings.INSTANCE.getGoogleVotCustomTestSummary();
    }

    private static void refreshRows() {
        Reseam.bundle(SettingValues.bundle()).refreshRows();
    }

    @Nullable
    private static Activity findActivity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) return (Activity) context;
            context = ((ContextWrapper) context).getBaseContext();
        }
        return Utils.getActivity();
    }

    /**
     * Runs the test off the main thread and shows the result in a dialog. Does nothing while a test runs.
     * Only a weak reference to the activity is kept while the request runs.
     *
     * @param onFinished called on the main thread when the result is shown or dropped.
     * @return false when a test is running already, and nothing was started.
     */
    public static boolean start(@Nullable Activity activity, Runnable onFinished) {
        Utils.verifyOnMainThread();
        if (!running.compareAndSet(false, true)) return false;

        WeakReference<Activity> host = new WeakReference<>(activity);
        String problem = OpenAiChatClient.customConfigProblem();
        if (problem != null) {
            // Nothing is sent until the base URL and the model are usable.
            finish(host, problem, onFinished);
            return true;
        }

        Utils.runOnBackgroundThread(() -> {
            String report;
            try {
                report = formatReport(OpenAiChatClient.testConnection(),
                        VoiceOverTranslationGoogleSettings.googleVotTranslationService.getValue());
            } catch (Exception ex) {
                Logger.printException(() -> "Custom provider connection test failure", ex);
                report = YouTubeSettingsStrings.INSTANCE.getMorpheVotCustomTestUnexpected();
            }

            String finalReport = report;
            Utils.runOnMainThread(() -> finish(host, finalReport, onFinished));
        });
        return true;
    }

    private static void finish(WeakReference<Activity> host, String report, Runnable onFinished) {
        try {
            showReport(host.get(), report);
        } finally {
            running.set(false);
            onFinished.run();
        }
    }

    private static void showReport(@Nullable Activity activity, String report) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            // The screen that asked is gone. The report holds settings details, so it is not shown elsewhere.
            Logger.printDebug(() -> "Custom provider connection test result dropped: the screen is gone");
            return;
        }

        Dialog dialog = CustomDialog.create(activity,
                YouTubeSettingsStrings.INSTANCE.getMorpheVotCustomTestDialogTitle(), report,
                null, null, () -> {}, null, null, null, true).first;
        DismissOnDestroy.attach(activity, dialog);
        dialog.show();
    }

    /** Dismisses the dialog when its activity is destroyed, and then lets go of both. */
    private static final class DismissOnDestroy implements Application.ActivityLifecycleCallbacks {
        private final WeakReference<Activity> activity;
        private final WeakReference<Dialog> dialog;
        private final Application application;

        private DismissOnDestroy(Activity activity, Dialog dialog) {
            this.activity = new WeakReference<>(activity);
            this.dialog = new WeakReference<>(dialog);
            this.application = activity.getApplication();
        }

        static void attach(Activity activity, Dialog dialog) {
            DismissOnDestroy callbacks = new DismissOnDestroy(activity, dialog);
            callbacks.application.registerActivityLifecycleCallbacks(callbacks);
            dialog.setOnDismissListener(
                    ignored -> callbacks.application.unregisterActivityLifecycleCallbacks(callbacks));
        }

        @Override
        public void onActivityDestroyed(Activity destroyed) {
            Activity host = activity.get();
            if (host != null && host != destroyed) return;

            application.unregisterActivityLifecycleCallbacks(this);
            Dialog shown = dialog.get();
            if (shown != null && shown.isShowing()) shown.dismiss();
        }

        @Override
        public void onActivityCreated(Activity activity, @Nullable Bundle savedInstanceState) {
        }

        @Override
        public void onActivityStarted(Activity activity) {
        }

        @Override
        public void onActivityResumed(Activity activity) {
        }

        @Override
        public void onActivityPaused(Activity activity) {
        }

        @Override
        public void onActivityStopped(Activity activity) {
        }

        @Override
        public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
        }
    }

    /**
     * The dialog text: model, host, status, time and the answer or error. Names the provider that the voice
     * over translation uses when it is not the custom one, as the settings of this test then do not apply to it.
     */
    static String formatReport(OpenAiChatClient.ConnectionTestResult result, String voiceOverService) {
        YouTubeSettingsStrings strings = YouTubeSettingsStrings.INSTANCE;
        StringBuilder report = new StringBuilder()
                .append(strings.morpheVotCustomTestModel(result.model)).append('\n')
                .append(strings.morpheVotCustomTestHost(result.host)).append('\n')
                .append(result.httpStatus > 0
                        ? strings.morpheVotCustomTestStatus(String.valueOf(result.httpStatus))
                        : strings.getMorpheVotCustomTestStatusNone()).append('\n')
                .append(strings.morpheVotCustomTestTime(String.valueOf(result.latencyMs)));

        report.append("\n\n").append(result.success
                ? strings.getMorpheVotCustomTestResponse() : strings.getMorpheVotCustomTestError());
        if (result.httpStatus == 200 && !result.success) {
            report.append('\n').append(strings.getMorpheVotCustomTestNotChatCompletion());
        }
        report.append('\n').append(result.text.isEmpty() ? strings.getMorpheVotCustomTestEmpty() : result.text);

        if (!TRANSLATION_SERVICE_CUSTOM.equals(voiceOverService)) {
            report.append("\n\n").append(strings.morpheVotCustomTestProviderNote(
                    GoogleVotBottomSheet.translationServiceName(voiceOverService)));
        }
        return report.toString();
    }
}
