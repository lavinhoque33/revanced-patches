// Modified by lavinhoque33, 2026-12-04
package app.morphe.extension.music.patches.navigation;

import app.morphe.extension.music.settings.MusicSettingsStrings;
import app.morphe.extension.music.settings.NavigationBarSettings;
import static app.morphe.extension.shared.utils.Utils.hideViewUnderCondition;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.text.Spanned;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import app.morphe.extension.music.patches.utils.PatchStatus;
import app.morphe.extension.music.patches.utils.MusicLightTheme;
import app.morphe.extension.music.utils.ExtendedUtils;
import app.morphe.extension.shared.patches.NavigationSwipe;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Export;

@SuppressWarnings("unused")
public class NavigationPatch {
    /** Implemented by the stock pivot-tab model at patch time. */
    public interface PivotTab {
        String rvxPivotBrowseId();
    }

    private static final int colorGrey12 = PatchStatus.DarkTheme()
            ? ResourceUtils.getColor("ytm_color_grey_12")
            : ResourceUtils.getColor("revanced_color_grey_12");

    @NonNull
    private static String lastYTNavigationEnumName = "";

    @Export
    public static void setLastAppNavigationEnum(@Nullable Enum<?> ytNavigationEnumName) {
        lastYTNavigationEnumName = ytNavigationEnumName != null ? ytNavigationEnumName.name() : "";
    }

    @Export
    public static int enableCustomNavigationBarColor() {
        try {
            if (NavigationBarSettings.enableCustomNavigationBarColor.getValue()) {
                return Color.parseColor(NavigationBarSettings.enableCustomNavigationBarColorValue.getValue());
            }
        } catch (Exception ex) {
            Utils.showToastShort(MusicSettingsStrings.INSTANCE.getRevancedCustomNavigationBarColorValueInvalidInvalidToast());
            Utils.showToastShort(MusicSettingsStrings.INSTANCE.getRevancedResetToDefaultToast());
            NavigationBarSettings.enableCustomNavigationBarColorValue.reset();
        }

        return MusicLightTheme.isEnabled() ? MusicLightTheme.SURFACE : colorGrey12;
    }

    @Export
    public static void hideNavigationLabel(TextView textview) {
        hideViewUnderCondition(NavigationBarSettings.hideNavigationLabel.getValue(), textview);
    }

    @Export
    @SuppressLint("ClickableViewAccessibility")
    public static void hideNavigationButton(@NonNull View view) {
        // The Settings button has no page to swipe to, so the swipe never lands on it.
        boolean settingsButton = SettingsTab.isSettingsTab(lastYTNavigationEnumName);
        if (NavigationBarSettings.swipeNavigation.getValue() && !settingsButton) {
            NavigationSwipe.register(view);
        }
        if (NavigationBarSettings.hideNavigationBar.getValue() && view.getParent() != null) {
            hideViewUnderCondition(true, (View) view.getParent());
            return;
        }
        if (settingsButton) {
            SettingsTab.bind(view);
            return;
        }

        for (NavigationButton button : NavigationButton.values()) {
            if (button.ytEnumNames.contains(lastYTNavigationEnumName)) {
                if (button.isReplaced()) {
                    Runnable onClickAction = button.onClickAction;
                    if (onClickAction != null) {
                        View.OnTouchListener touchListener = (v, event) -> {
                            int action = event.getAction();
                            if (action == android.view.MotionEvent.ACTION_DOWN) {
                                v.setPressed(true);
                            } else if (action == android.view.MotionEvent.ACTION_UP) {
                                v.setPressed(false);
                                float x = event.getX();
                                float y = event.getY();
                                if (x >= 0 && x <= v.getWidth() && y >= 0 && y <= v.getHeight()) {
                                    onClickAction.run();
                                }
                            } else if (action == android.view.MotionEvent.ACTION_CANCEL) {
                                v.setPressed(false);
                            }
                            return true;
                        };
                        view.setOnTouchListener(touchListener);
                        Utils.runOnMainThreadDelayed(() -> view.setOnTouchListener(touchListener), 500);
                    }
                }
                hideViewUnderCondition(button.hidden.getAsBoolean(), view);
            }
        }
    }

    @Export
    public static String replaceBrowseId(Object component, String browseId, String fieldName) {
        return browseId;
    }

    /**
     * Called before assigning the modern pivot list used by the tab bar and toolbar presence check. The Search tab
     * may leave the list, and a Samples tab and a Settings tab may enter it.
     */
    @Export
    public static List<?> filterSearchTab(List<?> tabs) {
        return SettingsTab.add(SamplesTab.restore(filterSearchTab(tabs, "FEsearch")));
    }

    /** Older Music clients recognize a different native pivot ID. */
    @Export
    public static List<?> filterLegacySearchTab(List<?> tabs) {
        return SettingsTab.add(SamplesTab.restore(filterSearchTab(tabs, "FEmusic_search")));
    }

    private static List<?> filterSearchTab(@Nullable List<?> tabs, String searchId) {
        if (tabs == null || !NavigationBarSettings.hideNavigationSearchTab.getValue()) {
            return tabs;
        }

        List<Object> visibleTabs = null;
        int size = tabs.size();
        for (int index = 0; index < size; index++) {
            Object tab = tabs.get(index);
            if (tab instanceof PivotTab pivotTab && searchId.equals(pivotTab.rvxPivotBrowseId())) {
                if (visibleTabs == null) {
                    visibleTabs = new ArrayList<>(size - 1);
                    for (int previous = 0; previous < index; previous++) {
                        visibleTabs.add(tabs.get(previous));
                    }
                }
            } else if (visibleTabs != null) {
                visibleTabs.add(tab);
            }
        }

        return visibleTabs == null ? tabs : visibleTabs;
    }

    /**
     * The icon type the tab bar draws for a tab whose button the user replaced: Search for Samples and Settings for
     * Upgrade. Only the code that draws and reselects the tabs asks, so the original type keeps its own icon on every
     * other screen, such as the Samples button of an artist page.
     */
    @Export
    @Nullable
    public static Enum<?> replaceNavigationIconType(@Nullable Enum<?> iconType) {
        if (iconType == null) {
            return null;
        }

        String name = iconType.name();
        for (NavigationButton button : NavigationButton.values()) {
            String replacement = button.replacementIconType;
            if (replacement != null && button.isReplaced() && button.ytEnumNames.contains(name)) {
                return iconTypeNamed(iconType, replacement);
            }
        }

        return iconType;
    }

    @Export
    public static Spanned replaceNavigationLabel(@NonNull Spanned sourceStyle) {
        for (NavigationButton button : NavigationButton.values()) {
            if (button.ytEnumNames.contains(lastYTNavigationEnumName) && button.isReplaced()) {
                String label = button.label;
                if (!label.isEmpty()) {
                    return Utils.newSpanUsingStylingOfAnotherSpan(sourceStyle, label);
                }
            }
        }

        return sourceStyle;
    }

    /** The constant of the enum of [sibling] with the given name, or [sibling] itself when there is none. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Enum<?> iconTypeNamed(@NonNull Enum<?> sibling, @NonNull String name) {
        try {
            return Enum.valueOf((Class) sibling.getDeclaringClass(), name);
        } catch (IllegalArgumentException ex) {
            Logger.printException(() -> "No icon type named " + name, ex);
            return sibling;
        }
    }

    private enum NavigationButton {
        HOME(
                List.of("TAB_HOME"),
                () -> NavigationBarSettings.hideNavigationHomeButton.getValue(),
                "FEmusic_home"
        ),
        SAMPLES(
                List.of("TAB_SAMPLES"),
                () -> NavigationBarSettings.hideNavigationSamplesButton.getValue(),
                () -> NavigationBarSettings.replaceNavigationSamplesButton.getValue(),
                "FEmusic_immersive",
                "search",
                "SEARCH",
                ExtendedUtils::openSearch
        ),
        EXPLORE(
                List.of("TAB_EXPLORE"),
                () -> NavigationBarSettings.hideNavigationExploreButton.getValue(),
                "FEmusic_explore"
        ),
        LIBRARY(
                List.of(
                        "LIBRARY_MUSIC",
                        "TAB_BOOKMARK" // YouTube Music 8.24+
                ),
                () -> NavigationBarSettings.hideNavigationLibraryButton.getValue(),
                "FEmusic_library_landing"
        ),
        UPGRADE(
                List.of("TAB_MUSIC_PREMIUM"),
                () -> NavigationBarSettings.hideNavigationUpgradeButton.getValue(),
                () -> NavigationBarSettings.replaceNavigationUpgradeButton.getValue(),
                "SPunlimited",
                "settings",
                "SETTINGS",
                ExtendedUtils::openSetting
        );

        private final List<String> ytEnumNames;
        private final BooleanSupplier hidden;
        @Nullable
        private final BooleanSupplier replace;
        @NonNull
        private final String browseId;
        @NonNull
        private final String label;
        /** The name of the icon type the tab bar draws while the button is replaced. */
        @Nullable
        private final String replacementIconType;
        @Nullable
        private final Runnable onClickAction;

        NavigationButton(@NonNull List<String> ytEnumNames, @NonNull BooleanSupplier hidden,
                         @NonNull String browseId) {
            this(ytEnumNames, hidden, null, browseId, null, null, null);
        }

        NavigationButton(@NonNull List<String> ytEnumNames, @NonNull BooleanSupplier hidden,
                         @Nullable BooleanSupplier replace, @NonNull String browseId, @Nullable String label,
                         @Nullable String replacementIconType, @Nullable Runnable onClickAction) {
            this.ytEnumNames = ytEnumNames;
            this.hidden = hidden;
            this.replace = replace;
            this.browseId = browseId;
            this.label = label != null ? ResourceUtils.getString(label) : "";
            this.replacementIconType = replacementIconType;
            this.onClickAction = onClickAction;
        }

        private boolean isReplaced() {
            return replace != null && replace.getAsBoolean();
        }
    }
}
