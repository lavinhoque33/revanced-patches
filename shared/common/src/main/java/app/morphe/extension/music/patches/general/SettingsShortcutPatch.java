/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-03
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.extension.music.patches.general;

import android.content.Context;
import android.content.Intent;
import android.content.res.TypedArray;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import app.morphe.extension.music.settings.GeneralSettings;
import app.morphe.extension.music.settings.MusicSettingsStrings;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Export;
import app.reseam.runtime.Reseam;

@SuppressWarnings("unused")
public final class SettingsShortcutPatch {
    private SettingsShortcutPatch() {
    }

    /** Knows the drawable of the gear icon the app draws right now, or 0 for none. */
    interface IconResolver {
        int gearDrawableId();
    }

    private static final String BOLD_ICON = "revanced_toolbar_settings_shortcut_icon_bold";
    private static final String REGULAR_ICON = "revanced_toolbar_settings_shortcut_icon";

    private static final String NATIVE_SETTINGS_ACTIVITY =
            "com.google.android.apps.youtube.music.settings.SettingsCompatActivity";
    private static final String NATIVE_SETTINGS_ROOT_FRAGMENT =
            "com.google.android.apps.youtube.music.settings.fragment.SettingsHeadersFragment";

    private static volatile IconResolver iconResolver;

    /**
     * Injection point. Called when the app creates its theme class, which is long before it builds any toolbar.
     * The theme class holds the drawable of every icon type.
     */
    @Export
    public static void onIconResolverCreated(Object themeClass) {
        iconResolver = () -> SettingsShortcutBridge.appGearIconId(themeClass);
    }

    /**
     * Injection point. Wraps only the avatar action view, leaving native menu items, listeners and ordering intact.
     */
    @Export
    public static View addShortcut(View avatar) {
        if (!GeneralSettings.settingsShortcut.getValue()) return avatar;

        Context context = avatar.getContext();
        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        actions.addView(createButton(context));
        actions.addView(avatar);
        return actions;
    }

    private static ImageButton createButton(Context context) {
        ImageButton button = new ImageButton(context);
        int touchSize = Math.round(48 * context.getResources().getDisplayMetrics().density);
        button.setLayoutParams(new LinearLayout.LayoutParams(touchSize, touchSize));
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setImageDrawable(context.getDrawable(shortcutIconId(iconResolver, boldIconId(),
                ResourceUtils.getDrawableIdentifier(REGULAR_ICON))));
        button.setContentDescription(context.getString(ResourceUtils.getStringIdentifier("settings")));
        button.setTooltipText(MusicSettingsStrings.INSTANCE.getSettingsShortcutSummary());

        applyTheme(context, button);
        button.setOnClickListener(view -> context.startActivity(nativeSettingsIntent(context)));
        button.setOnLongClickListener(view -> {
            Reseam.openSettings(SettingValues.bundle());
            return true;
        });
        button.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                        AccessibilityNodeInfo.ACTION_LONG_CLICK,
                        MusicSettingsStrings.INSTANCE.getSettingsShortcutLongClick()));
            }
        });
        return button;
    }

    /** The bold gear ships with the patch and is only used while the app draws its icons in the bold style. */
    private static int boldIconId() {
        return Utils.appIsUsingBoldIcons() ? ResourceUtils.getDrawableIdentifier(BOLD_ICON) : 0;
    }

    /**
     * The icon of the shortcut. The bold icon wins while the app uses bold icons. Otherwise the shortcut draws the
     * gear the app draws for its own settings icon type, which keeps the weight of the icons beside it whatever icon
     * style the app is showing. The regular icon is the last resort.
     */
    static int shortcutIconId(@Nullable IconResolver resolver, int boldIconId, int regularIconId) {
        if (boldIconId != 0) {
            return boldIconId;
        }

        int appIconId = appGearIconId(resolver);
        return appIconId != 0 ? appIconId : regularIconId;
    }

    private static int appGearIconId(@Nullable IconResolver resolver) {
        if (resolver == null) {
            return 0;
        }

        try {
            return resolver.gearDrawableId();
        } catch (Exception ex) {
            Logger.printException(() -> "Could not resolve the app gear icon", ex);
            return 0;
        }
    }

    private static void applyTheme(Context context, ImageButton button) {
        int[] attributes = {
                ResourceUtils.getAttrIdentifier("selectableItemBackgroundBorderless"),
                ResourceUtils.getAttrIdentifier("ytTextPrimary")
        };
        TypedArray theme = context.obtainStyledAttributes(attributes);
        try {
            button.setBackground(theme.getDrawable(0));
            button.setImageTintList(theme.getColorStateList(1));
        } finally {
            theme.recycle();
        }
    }

    /** Opens the RVX settings when {@code rvx} is set, the YouTube Music settings otherwise. */
    public static void openSettings(Context context, boolean rvx) {
        if (rvx) {
            Reseam.openSettings(SettingValues.bundle());
        } else {
            context.startActivity(nativeSettingsIntent(context));
        }
    }

    /**
     * The intent of the YouTube Music settings. SettingsCompatActivity does not select a root fragment on its own,
     * so it gets the same headers destination and extras as the native profile menu.
     */
    static Intent nativeSettingsIntent(Context context) {
        return new Intent()
                .setClassName(context.getPackageName(), NATIVE_SETTINGS_ACTIVITY)
                .putExtra(":android:show_fragment", NATIVE_SETTINGS_ROOT_FRAGMENT)
                .putExtra(":android:no_headers", true);
    }
}
