/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5671
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.extension.music.settings.preference;

import android.app.Dialog;
import android.content.Context;
import android.util.Pair;
import android.view.WindowManager;
import android.widget.LinearLayout;

import app.morphe.extension.music.patches.discordrpc.DiscordAuth;
import app.morphe.extension.music.patches.discordrpc.DiscordLoginDialog;
import app.morphe.extension.music.patches.discordrpc.DiscordRpcPatch;
import app.morphe.extension.music.settings.MusicSettingsStrings;
import app.morphe.extension.shared.patches.glassmenus.GlassMenusPatch;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Export;
import app.reseam.runtime.Reseam;

/**
 * The Discord account row: logs in to Discord with OAuth2 in a WebView dialog, and logs out.
 */
public final class DiscordAccount {

    private DiscordAccount() {
    }

    /**
     * The row shows who is logged in, or what shows the presence otherwise.
     */
    @Export
    public static String summary() {
        MusicSettingsStrings strings = MusicSettingsStrings.INSTANCE;
        if (DiscordAuth.isLoggedIn()) {
            return strings.morpheMusicDiscordRpcAccountSummaryLoggedIn(DiscordAuth.getDisplayName());
        }
        if (DiscordRpcPatch.isDiscordAppInstalled()) {
            return strings.getMorpheMusicDiscordRpcAccountSummaryDiscordApp();
        }
        return strings.getMorpheMusicDiscordRpcAccountSummaryLoggedOut();
    }

    @Export
    public static void show(Context context) {
        if (!DiscordAuth.isLoggedIn()) {
            DiscordLoginDialog.show(context);
            return;
        }

        try {
            showLogOutDialog(context);
        } catch (WindowManager.BadTokenException ex) {
            Logger.printException(() -> "Could not show the Discord log out dialog", ex);
        }
    }

    /**
     * Shows the account row again, for the summary of a login or logout that happened while it was visible.
     */
    public static void refreshRows() {
        Utils.runOnMainThread(() -> Reseam.bundle(SettingValues.bundle()).refreshRows());
    }

    private static void showLogOutDialog(Context context) {
        MusicSettingsStrings strings = MusicSettingsStrings.INSTANCE;
        Pair<Dialog, LinearLayout> logOut = CustomDialog.create(
                context,
                // Title.
                strings.getDiscordRpcAccount(),
                // Message.
                strings.morpheMusicDiscordRpcAccountSummaryLoggedIn(DiscordAuth.getDisplayName()),
                // No EditText.
                null,
                // OK button text.
                strings.getMorpheMusicDiscordRpcAccountLogOut(),
                // OK button action.
                DiscordAccount::logOut,
                // Cancel button action.
                () -> {
                },
                // Neutral button text.
                null,
                // Neutral button action.
                null,
                // Dismiss dialog when onNeutralClick.
                true
        );
        // The glass panel when glass menus are on, otherwise the dialog keeps its solid fill.
        if (GlassMenusPatch.isPatchIncluded()) GlassMenusPatch.onSlideDialog(logOut.first, logOut.second, context);
        logOut.first.show();
    }

    private static void logOut() {
        DiscordAuth.logOut();
        DiscordRpcPatch.onSettingsChanged();
        refreshRows();
        Utils.showToastShort(MusicSettingsStrings.INSTANCE.getMorpheMusicDiscordRpcAccountLoggedOutToast());
    }
}
