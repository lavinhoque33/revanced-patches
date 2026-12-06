/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/1856
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
 * Modified by lavinhoque33, 2026-12-05.
 * The row is a Reseam action and summary instead of a Preference class.
 */

package app.morphe.extension.music.settings.preference;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.util.Pair;
import android.util.TypedValue;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import app.morphe.extension.music.patches.scrobbling.listenbrainz.ListenBrainz;
import app.morphe.extension.music.settings.MusicSettingsStrings;
import app.morphe.extension.music.settings.ScrobblingSettings;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.shared.ui.Dim;
import app.morphe.extension.shared.utils.BaseThemeUtils;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Export;
import app.reseam.runtime.Reseam;

/**
 * The ListenBrainz account row: whether a token is saved, and the dialog that saves, checks or clears it.
 * The token is stored on this device only.
 */
public final class ListenBrainzAccountDialog {
    private static final int STATUS_COLOR_ERROR = 0xFFE53935;
    private static final int STATUS_COLOR_SUCCESS = 0xFF43A047;
    private static final String PROFILE_URL = "https://listenbrainz.org/profile/";

    @Nullable
    private static Dialog activeDialog;

    private ListenBrainzAccountDialog() {
    }

    @Export
    public static String summary() {
        return isLoggedIn()
                ? MusicSettingsStrings.INSTANCE.getMorpheMusicListenbrainzTokenSummaryLoggedIn()
                : MusicSettingsStrings.INSTANCE.getMorpheMusicScrobblingSummaryLoggedOut();
    }

    private static boolean isLoggedIn() {
        return !ScrobblingSettings.listenbrainzToken.getValue().isBlank();
    }

    private static void refreshRows() {
        Reseam.bundle(SettingValues.bundle()).refreshRows();
    }

    @Export
    public static void show(Context context) {
        if (context instanceof Activity activity && (activity.isFinishing() || activity.isDestroyed())) {
            return;
        }
        if (activeDialog != null && activeDialog.isShowing()) {
            return;
        }

        final boolean loggedIn = isLoggedIn();

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView instruction = new TextView(context);
        instruction.setText(MusicSettingsStrings.INSTANCE.getMorpheMusicListenbrainzTokenDialogInstruction());
        instruction.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        instruction.setTextColor(BaseThemeUtils.getAppForegroundColor());
        LinearLayout.LayoutParams instructionParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        instructionParams.bottomMargin = Dim.dp12;
        content.addView(instruction, instructionParams);

        EditText tokenInput = ThemedInput.create(context);
        tokenInput.setHint(MusicSettingsStrings.INSTANCE.getMorpheMusicListenbrainzTokenDialogHint());
        if (loggedIn) {
            final String currentToken = ScrobblingSettings.listenbrainzToken.getValue();
            tokenInput.setText(currentToken);
            tokenInput.setSelection(currentToken.length());
        }
        content.addView(tokenInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView status = new TextView(context);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        status.setTextColor(BaseThemeUtils.getAppForegroundColor());
        status.setVisibility(View.GONE);

        Pair<Dialog, LinearLayout> dialogPair = CustomDialog.create(
                context,
                MusicSettingsStrings.INSTANCE.getListenbrainzAccount(),
                null,
                null,
                MusicSettingsStrings.INSTANCE.getMorpheSettingsSave(),
                () -> saveToken(tokenInput.getText().toString().trim()),
                null,
                loggedIn ? MusicSettingsStrings.INSTANCE.getMorpheMusicScrobblingLogOut() : null,
                loggedIn ? ListenBrainzAccountDialog::logOut : null,
                true
        );

        Dialog dialog = dialogPair.first;
        LinearLayout mainLayout = dialogPair.second;

        Button getTokenButton = CustomDialog.createButton(context, null,
                MusicSettingsStrings.INSTANCE.getMorpheMusicTokenDialogGetToken(),
                () -> ThemedInput.openInBrowser(context, PROFILE_URL, "ListenBrainz get token button"),
                false, false);

        Button verifyButton = CustomDialog.createButton(context, null,
                MusicSettingsStrings.INSTANCE.getMorpheMusicListenbrainzTokenDialogVerify(),
                () -> verifyToken(tokenInput.getText().toString().trim(), status),
                false, false);

        LinearLayout actionRow = new LinearLayout(context);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionRowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        actionRowParams.topMargin = Dim.dp12;
        LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(0, Dim.dp36, 1.0f);
        leftParams.rightMargin = Dim.dp4;
        LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(0, Dim.dp36, 1.0f);
        rightParams.leftMargin = Dim.dp4;
        actionRow.addView(getTokenButton, leftParams);
        actionRow.addView(verifyButton, rightParams);
        content.addView(actionRow, actionRowParams);

        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        statusParams.topMargin = Dim.dp12;
        content.addView(status, statusParams);

        // CustomDialog layout order: [title, content, buttonContainer]. Insert before the buttons.
        mainLayout.addView(content, mainLayout.getChildCount() - 1,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));

        activeDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (activeDialog == d) {
                activeDialog = null;
            }
        });
        try {
            dialog.show();
        } catch (WindowManager.BadTokenException ex) {
            activeDialog = null;
            Logger.printDebug(() -> "ListenBrainz account dialog could not be shown", ex);
        }
    }

    private static void logOut() {
        ScrobblingSettings.listenbrainzToken.reset();
        refreshRows();
        Utils.showToastShort(MusicSettingsStrings.INSTANCE.getMorpheMusicScrobblingLoggedOutToast());
    }

    /** An empty field clears the token. A saved one is checked afterwards, and a warning shows when it is invalid. */
    private static void saveToken(String token) {
        if (token.isEmpty()) {
            ScrobblingSettings.listenbrainzToken.reset();
            refreshRows();
            Utils.showToastShort(MusicSettingsStrings.INSTANCE.getMorpheMusicListenbrainzTokenToastCleared());
            return;
        }

        ScrobblingSettings.listenbrainzToken.setValue(token);
        refreshRows();
        Utils.showToastShort(MusicSettingsStrings.INSTANCE.getMorpheMusicListenbrainzTokenToastSaved());
        Utils.runOnBackgroundThread(() -> {
            try {
                ListenBrainz.TokenValidation validation = ListenBrainz.validateToken(token);
                if (!validation.valid) {
                    Utils.showToastLong(
                            MusicSettingsStrings.INSTANCE.getMorpheMusicListenbrainzTokenToastInvalidWarning());
                }
            } catch (Exception ex) {
                Logger.printDebug(() -> "ListenBrainz validateToken failure", ex);
            }
        });
    }

    private static void verifyToken(String token, TextView status) {
        if (token.isEmpty()) {
            showStatus(status, MusicSettingsStrings.INSTANCE.getMorpheMusicListenbrainzTokenStatusEmpty(),
                    STATUS_COLOR_ERROR);
            return;
        }

        showStatus(status, MusicSettingsStrings.INSTANCE.getMorpheMusicListenbrainzTokenStatusValidating(),
                BaseThemeUtils.getAppForegroundColor());
        Utils.runOnBackgroundThread(() -> {
            try {
                ListenBrainz.TokenValidation validation = ListenBrainz.validateToken(token);
                Utils.runOnMainThread(() -> showValidation(validation, status));
            } catch (Exception ex) {
                Utils.runOnMainThread(() -> showStatus(status,
                        MusicSettingsStrings.INSTANCE.morpheMusicListenbrainzTokenStatusFailed(failureReason(ex)),
                        STATUS_COLOR_ERROR));
            }
        });
    }

    private static void showValidation(ListenBrainz.TokenValidation validation, TextView status) {
        if (validation.valid) {
            showStatus(status,
                    MusicSettingsStrings.INSTANCE.morpheMusicListenbrainzTokenStatusValid(validation.userName),
                    STATUS_COLOR_SUCCESS);
            return;
        }

        final String reason = validation.message != null
                ? validation.message
                : MusicSettingsStrings.INSTANCE.getMorpheMusicListenbrainzTokenStatusInvalidUnknown();
        showStatus(status, MusicSettingsStrings.INSTANCE.morpheMusicListenbrainzTokenStatusInvalid(reason),
                STATUS_COLOR_ERROR);
    }

    private static String failureReason(Exception ex) {
        return ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
    }

    private static void showStatus(TextView status, CharSequence text, int color) {
        status.setText(text);
        status.setTextColor(color);
        status.setVisibility(View.VISIBLE);
    }
}
