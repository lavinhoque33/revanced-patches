/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * Portions of this file are modified by anddea:
 * Copyright (C) 2026 anddea
 * https://github.com/anddea/revanced-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-11-30
 */

package app.morphe.extension.youtube.patches.general;

import static app.morphe.extension.youtube.utils.ExtendedUtils.isSpoofingToLessThan;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.util.HashMap;
import java.util.Map;

import app.morphe.extension.shared.settings.SharedYouTubeSettings;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.youtube.settings.Settings;
import app.morphe.extension.youtube.settings.icons.SettingsIconStyle;

@SuppressWarnings({"deprecation", "unused"})
public class FixPreferenceIconPatch {
    private static final boolean REMOVE_BROKEN_PREFERENCE_ICON =
            Settings.RESTORE_OLD_SETTINGS_MENUS.get() || isSpoofingToLessThan("19.35.36");

    private static final String[][] PREFERENCE_ICONS = {
            {"parent_tools_key", "parent_tools_key_icon"},
            {"general_key", "general_key_icon"},
            {"account_switcher_key", "account_switcher_key_icon"},
            {"time_management_key", "time_management_key_icon"},
            {"data_saving_settings_key", "data_saving_settings_key_icon"},
            {"auto_play_key", "auto_play_key_icon"},
            {"playback_key", "auto_play_key_icon"},
            {"video_quality_settings_key", "video_quality_settings_key_icon"},
            {"offline_key", "offline_key_icon"},
            {"pair_with_tv_key", "pair_with_tv_key_icon"},
            {"history_key", "history_key_icon"},
            {"your_data_key", "your_data_key_icon"},
            {"privacy_key", "privacy_key_icon"},
            {"premium_early_access_browse_page_key", "premium_early_access_browse_page_key_icon"},
            {"subscription_product_setting_key", "subscription_product_setting_key_icon"},
            {"billing_and_payment_key", "billing_and_payment_key_icon"},
            {"notification_key", "notification_key_icon"},
            {"connected_accounts_browse_page_key", "connected_accounts_browse_page_key_icon"},
            {"live_chat_key", "live_chat_key_icon"},
            {"captions_key", "captions_key_icon"},
            {"accessibility_settings_key", "accessibility_settings_key_icon"},
            {"about_key", "about_key_icon"},
    };

    private static final int STOCK_ICON_SIZE_DIP = 24;
    private static final int STOCK_ICON_INSET_DIP = 18;

    private static Map<String, String> preferenceIconMap;

    /**
     * Injection point.
     */
    public static boolean removePreferenceIcon() {
        return REMOVE_BROKEN_PREFERENCE_ICON;
    }

    /** Returns the selected branding icon for the RVX settings entry. */
    public static int getRvxSettingsIconResourceIdentifier() {
        if (!SharedYouTubeSettings.CUSTOM_BRANDING_APPLY_TO_RVX_SETTINGS.get()) {
            return 0;
        }

        // The YouTube icon style owns the icon of the entry, branding must not replace the magic wand.
        if (Settings.SETTINGS_ICON_STYLE.get() == SettingsIconStyle.YOUTUBE) {
            return 0;
        }

        String selectedIcon = SharedYouTubeSettings.CUSTOM_BRANDING_ICON.get();
        if (selectedIcon.isEmpty()) {
            selectedIcon = "original";
        }
        return ResourceUtils.getDrawableIdentifier("morphe_rvx_settings_icon_" + selectedIcon);
    }

    /**
     * Cairo renders the RVX icon in a custom layout instead of the AndroidX Preference icon.
     * Intercepting the framework ImageView source keeps that layout dynamic without referencing
     * YouTube's obfuscated preference methods.
     */
    @SuppressLint("AppCompatCustomView")
    public static final class RvxSettingsIconView extends ImageView {
        public RvxSettingsIconView(Context context) {
            super(context);
        }

        public RvxSettingsIconView(Context context, AttributeSet attrs) {
            super(context, attrs);
        }

        public RvxSettingsIconView(Context context, AttributeSet attrs, int defStyleAttr) {
            super(context, attrs, defStyleAttr);
        }

        // The layout has the size of the regular icons, the stock size has the icon of the app's own settings.
        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();

            try {
                applyStockSize();
            } catch (Exception ex) {
                Logger.printException(() -> "applyStockSize failure", ex);
            }
        }

        private void applyStockSize() {
            if (!Settings.SETTINGS_ICON_STYLE.get().stockSize) return;

            if (!(getLayoutParams() instanceof LinearLayout.LayoutParams params)
                    || !(getParent() instanceof View row)) {
                return;
            }

            int size = dimensionPixelSize(STOCK_ICON_SIZE_DIP);
            int inset = dimensionPixelSize(STOCK_ICON_INSET_DIP);

            params.width = size;
            params.height = size;
            params.leftMargin = 0;
            params.rightMargin = inset;
            setLayoutParams(params);
            setClipToOutline(false);

            row.setPadding(inset, row.getPaddingTop(), row.getPaddingRight(), row.getPaddingBottom());
        }

        // The size a layout gets for a dimension.
        private int dimensionPixelSize(int dip) {
            return Math.round(dip * getResources().getDisplayMetrics().density);
        }

        @Override
        public void setImageResource(int resourceId) {
            int selectedResource = getRvxSettingsIconResourceIdentifier();
            super.setImageResource(selectedResource == 0 ? resourceId : selectedResource);
        }

        @Override
        public void setImageDrawable(Drawable drawable) {
            int selectedResource = getRvxSettingsIconResourceIdentifier();
            super.setImageDrawable(selectedResource == 0
                    ? drawable
                    : getContext().getDrawable(selectedResource));
        }
    }

    private static Map<String, String> getPreferenceIconMap() {
        if (preferenceIconMap != null) {
            return preferenceIconMap;
        }

        Map<String, String> map = new HashMap<>();
        for (String[] entry : PREFERENCE_ICONS) {
            map.put(entry[0], entry[1]);

            int stringIdentifier = ResourceUtils.getStringIdentifier(entry[0]);
            if (stringIdentifier != 0) {
                map.put(ResourceUtils.getResources().getString(stringIdentifier), entry[1]);
            }
        }

        preferenceIconMap = map;
        return preferenceIconMap;
    }

    /**
     * Injection point.
     */
    public static int getPreferenceIconResourceIdentifier(String preferenceKey) {
        if (!removePreferenceIcon() || preferenceKey == null) {
            return 0;
        }

        String drawableName = getPreferenceIconMap().get(preferenceKey);
        if (drawableName == null) {
            return 0;
        }

        return ResourceUtils.getDrawableIdentifier(drawableName);
    }
}
