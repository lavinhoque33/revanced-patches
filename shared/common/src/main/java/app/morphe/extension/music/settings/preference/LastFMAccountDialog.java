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
import android.text.InputType;
import android.util.Pair;
import android.util.TypedValue;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import app.morphe.extension.music.patches.scrobbling.lastfm.LastFM;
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
 * The Last.fm account row: whether a session is saved, and the dialog that logs in or out.
 * The session key and user name are stored on this device only.
 */
public final class LastFMAccountDialog {
    private static final int STATUS_COLOR_ERROR = 0xFFE53935;
    private static final int STATUS_COLOR_SUCCESS = 0xFF43A047;

    @Nullable
    private static Dialog activeDialog;

    private LastFMAccountDialog() {
    }

    @Export
    public static String summary() {
        return isLoggedIn()
                ? MusicSettingsStrings.INSTANCE.morpheMusicLastfmTokenSummaryLoggedIn(
                ScrobblingSettings.lastfmUsername.getValue())
                : MusicSettingsStrings.INSTANCE.getMorpheMusicScrobblingSummaryLoggedOut();
    }

    private static boolean isLoggedIn() {
        return !ScrobblingSettings.lastfmSessionKey.getValue().isBlank()
                && !ScrobblingSettings.lastfmUsername.getValue().isBlank();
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
        final String currentUsername = ScrobblingSettings.lastfmUsername.getValue();

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView instruction = new TextView(context);
        instruction.setText(MusicSettingsStrings.INSTANCE.getMorpheMusicLastfmTokenDialogInstruction());
        instruction.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        instruction.setTextColor(BaseThemeUtils.getAppForegroundColor());
        LinearLayout.LayoutParams instructionParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        instructionParams.bottomMargin = Dim.dp12;
        content.addView(instruction, instructionParams);

        EditText usernameInput = ThemedInput.create(context);
        usernameInput.setHint(MusicSettingsStrings.INSTANCE.getMorpheMusicLastfmTokenDialogUsernameHint());
        if (!currentUsername.isEmpty()) {
            usernameInput.setText(currentUsername);
            usernameInput.setSelection(currentUsername.length());
        }
        content.addView(usernameInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        EditText passwordInput = ThemedInput.create(context);
        passwordInput.setHint(MusicSettingsStrings.INSTANCE.getMorpheMusicLastfmTokenDialogPasswordHint());
        passwordInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams passwordParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        passwordParams.topMargin = Dim.dp8;
        content.addView(passwordInput, passwordParams);

        TextView status = new TextView(context);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        status.setTextColor(BaseThemeUtils.getAppForegroundColor());
        status.setVisibility(View.GONE);

        Pair<Dialog, LinearLayout> dialogPair = CustomDialog.create(
                context,
                MusicSettingsStrings.INSTANCE.getLastfmAccount(),
                null,
                null,
                null,
                null,
                () -> { },
                loggedIn ? MusicSettingsStrings.INSTANCE.getMorpheMusicScrobblingLogOut() : null,
                loggedIn ? LastFMAccountDialog::logOut : null,
                true
        );

        Dialog dialog = dialogPair.first;
        LinearLayout mainLayout = dialogPair.second;

        Button loginButton = CustomDialog.createButton(context, null,
                MusicSettingsStrings.INSTANCE.getMorpheMusicLastfmTokenDialogLogin(),
                () -> logIn(usernameInput, passwordInput, status),
                false, false);

        LinearLayout.LayoutParams loginParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Dim.dp36);
        loginParams.topMargin = Dim.dp12;
        content.addView(loginButton, loginParams);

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
            Logger.printDebug(() -> "Last.fm account dialog could not be shown", ex);
        }
    }

    private static void logOut() {
        ScrobblingSettings.lastfmSessionKey.reset();
        ScrobblingSettings.lastfmUsername.reset();
        refreshRows();
        Utils.showToastShort(MusicSettingsStrings.INSTANCE.getMorpheMusicScrobblingLoggedOutToast());
    }

    private static void logIn(EditText usernameInput, EditText passwordInput, TextView status) {
        final String username = usernameInput.getText().toString().trim();
        final String password = passwordInput.getText().toString();
        if (username.isEmpty() || password.isEmpty()) {
            showStatus(status, MusicSettingsStrings.INSTANCE.getMorpheMusicLastfmTokenStatusEmpty(),
                    STATUS_COLOR_ERROR);
            return;
        }

        showStatus(status, MusicSettingsStrings.INSTANCE.getMorpheMusicLastfmTokenStatusLoggingIn(),
                BaseThemeUtils.getAppForegroundColor());
        Utils.runOnBackgroundThread(() -> {
            try {
                LastFM.Session session = LastFM.getMobileSession(username, password);
                Utils.runOnMainThread(() -> onSession(session, status));
            } catch (Exception ex) {
                Utils.runOnMainThread(() -> showStatus(status,
                        MusicSettingsStrings.INSTANCE.morpheMusicLastfmTokenStatusFailed(failureReason(ex)),
                        STATUS_COLOR_ERROR));
            }
        });
    }

    private static void onSession(LastFM.Session session, TextView status) {
        if (session.key == null) {
            showStatus(status, MusicSettingsStrings.INSTANCE.getMorpheMusicLastfmTokenStatusNoSession(),
                    STATUS_COLOR_ERROR);
            return;
        }

        showStatus(status, MusicSettingsStrings.INSTANCE.getMorpheMusicLastfmTokenStatusSuccess(),
                STATUS_COLOR_SUCCESS);
        ScrobblingSettings.lastfmSessionKey.setValue(session.key);
        ScrobblingSettings.lastfmUsername.setValue(session.name);
        refreshRows();
        Utils.showToastShort(MusicSettingsStrings.INSTANCE.getMorpheMusicLastfmTokenToastSaved());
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
