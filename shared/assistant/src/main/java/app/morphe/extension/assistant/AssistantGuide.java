/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.assistant;

import static app.morphe.extension.assistant.AssistantText.str;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import app.reseam.runtime.Reseam;
import app.reseam.runtime.ui.Colors;
import app.reseam.runtime.ui.Ui;

/**
 * The card under an empty search bar that explains the assistant and shows its download state. It keeps
 * itself current: {@link #update()} reads the model state again and shows or hides the card.
 */
final class AssistantGuide extends LinearLayout {
    /** What the guide shows under its description. */
    private static final class Status {
        @Nullable
        String text;
        @Nullable
        String buttonText;
        @Nullable
        Runnable buttonAction;
        /** Keep downloads and first-index progress or failure visible when the intro was dismissed. */
        boolean busy;
    }

    private final Activity activity;
    private final Ui ui;
    private final TextView summary;
    private final TextView statusView;
    private final TextView button;
    private final ImageView closeButton;

    AssistantGuide(Activity activity, AssistantApp app) {
        super(activity);
        this.activity = activity;
        ui = Reseam.bundle(AssistantPrefs.BUNDLE).ui(activity);
        Colors colors = ui.getColors();

        setOrientation(VERTICAL);
        int padding = ui.px(16f);
        setPadding(padding, padding, padding, padding);
        setBackground(ui.shape(Colors.withOpacity(colors.primary, 0.10f), 16f));
        LayoutParams margins = new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        margins.setMargins(padding, padding, padding, ui.px(4f));
        setLayoutParams(margins);

        LinearLayout titleRow = new LinearLayout(activity);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        int iconSize = ui.px(24f);
        ImageView sparkle = new ImageView(activity);
        LayoutParams iconParams = new LayoutParams(iconSize, iconSize);
        iconParams.setMarginEnd(ui.px(14f));
        sparkle.setImageDrawable(new SparkleDrawable());
        titleRow.addView(sparkle, iconParams);
        titleRow.addView(ui.text(str("settings_assistant_title"), ui.getType().titleMedium, colors.onSurface),
                new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        closeButton = new ImageView(activity);
        int closeSize = ui.px(32f);
        LayoutParams closeParams = new LayoutParams(closeSize, closeSize);
        // Centered on the title, with a touch area larger than the row and the card padding,
        // so the row keeps the height of the icon and the X lines up with the text edge.
        closeParams.topMargin = (iconSize - closeSize) / 2;
        closeParams.bottomMargin = (iconSize - closeSize) / 2;
        closeParams.setMarginEnd(-ui.px(10f));
        closeButton.setImageDrawable(new CloseDrawable(colors.onSurfaceVariant));
        // Dimmer than the summary, so the X doesn't draw the eye away from the guide.
        closeButton.setAlpha(0.6f);
        closeButton.setContentDescription(str("settings_assistant_close"));
        closeButton.setOnClickListener(v -> {
            AssistantPrefs.setGuideDismissed(true);
            update();
        });
        titleRow.addView(closeButton, closeParams);
        addView(titleRow);

        summary = addText(ui.px(8f), "", colors.onSurfaceVariant);
        addText(0, str(app.inputHintName), colors.onSurfaceVariant);
        statusView = addText(ui.px(8f), "", colors.onSurface);
        button = ui.button("", v -> { });
        LayoutParams buttonParams = new LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonParams.topMargin = ui.px(4f);
        addView(button, buttonParams);
    }

    private TextView addText(int topMargin, CharSequence text, int color) {
        TextView view = ui.text(text, ui.getType().bodyMedium, color);
        LayoutParams params = new LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = topMargin;
        addView(view, params);
        return view;
    }

    boolean isOwnedBy(Activity owner) {
        return activity == owner;
    }

    /** @return If the guide is shown. */
    boolean update() {
        Status status = getStatus();
        boolean dismissed = AssistantPrefs.isGuideDismissed();
        boolean show = SettingsAssistant.isEnabled() && (!dismissed || status.busy);

        summary.setText(SettingsAssistant.getGuideSummary());
        statusView.setText(status.text);
        statusView.setVisibility(status.text != null ? VISIBLE : GONE);
        button.setText(status.buttonText);
        Runnable buttonAction = status.buttonAction;
        button.setOnClickListener(buttonAction != null ? v -> buttonAction.run() : null);
        button.setVisibility(status.buttonText != null ? VISIBLE : GONE);
        // Once closed, the card only comes back while something is busy, and then can't be closed.
        closeButton.setVisibility(dismissed ? GONE : VISIBLE);
        setVisibility(show ? VISIBLE : GONE);
        return show;
    }

    private Status getStatus() {
        Status status = new Status();
        if (SettingsAssistant.allowsGeminiNano()) {
            status.text = SettingsAssistant.getGeminiStatus();
            status.busy = AssistantModel.isDownloading();
            if (SettingsAssistant.hasNanoDownloadFailed()) {
                status.text = str("settings_assistant_model_download_failed");
            }
            if (AssistantModel.isDownloadRequired()) {
                status.buttonText = str("settings_assistant_model_download");
                status.buttonAction = () -> SettingsAssistant.showDownloadConfirmation(activity);
            } else if (AssistantModel.isDownloadRequested()) {
                status.buttonText = str("settings_assistant_model_cancel");
                status.buttonAction = SettingsAssistant::cancelDownload;
            } else if (AssistantModel.isUnavailable()) {
                status.text = str("settings_assistant_unavailable");
            }
        } else if (AssistantLocalModel.isUnsupported()) {
            status.text = str("settings_assistant_unavailable");
        } else if (AssistantLocalModel.isDownloading()) {
            status.text = AssistantLocalModel.isDownloadVerifying()
                    ? str("settings_assistant_model_verifying")
                    : str("settings_assistant_model_downloading",
                            Math.max(0, AssistantLocalModel.getDownloadPercent()));
            status.buttonText = str("settings_assistant_model_cancel");
            status.buttonAction = SettingsAssistant::cancelDownload;
            status.busy = true;
        } else if (!AssistantLocalModel.isDeleting()) {
            addLocalModelStatus(status);
        }
        return status;
    }

    private void addLocalModelStatus(Status status) {
        if (!AssistantLocalModel.isModelInstalled(activity)) {
            String error = SettingsAssistant.getDownloadError();
            status.text = error != null ? error : str("settings_assistant_unavailable_download");
            status.buttonText = str("settings_assistant_model_download");
            status.buttonAction = () -> SettingsAssistant.showDownloadConfirmation(activity);
        } else if (AssistantLocalModel.isSearchFailed()) {
            status.text = str("settings_assistant_model_failed");
            status.busy = true;
        } else if (AssistantLocalModel.getSearchPreparePercent() >= 0) {
            status.text = str("settings_assistant_model_indexing", AssistantLocalModel.getSearchPreparePercent());
            status.busy = true;
        } else if (AssistantLocalModel.isSearchPreparing()) {
            status.text = str("settings_assistant_model_loading");
        }
    }
}
