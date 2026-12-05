// Modified by lavinhoque33, 2026-12-04.
package app.morphe.extension.youtube.patches.spans;

import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;

import app.morphe.extension.shared.patches.spans.Filter;
import app.morphe.extension.shared.patches.spans.SpanType;
import app.morphe.extension.shared.patches.spans.StringFilterGroup;
import app.reseam.runtime.ToggleValue;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.youtube.patches.general.SnackBarPatch;
import app.morphe.extension.youtube.settings.GeneralSnackBarSettings;
import app.morphe.extension.youtube.utils.ThemeUtils;

@SuppressWarnings({"unused", "FieldCanBeLocal"})
public final class SnackBarFilter extends Filter {
    private static final boolean HIDE_SNACK_BAR =
            GeneralSnackBarSettings.hideSnackBar.getValue() || GeneralSnackBarSettings.hideServerSideSnackBar.getValue();
    /** The server-side snack bar text takes the app's colors: a custom background, or glass snack bars. */
    private static final boolean THEME_SERVER_SIDE_TEXT =
            !HIDE_SNACK_BAR && SnackBarPatch.themesServerSideText();
    private static final boolean INVERT_SNACK_BAR_THEME =
            !HIDE_SNACK_BAR && SnackBarPatch.followsAppTheme();

    private final ForegroundColorSpan foregroundColorSpanBlack =
            new ForegroundColorSpan(ResourceUtils.getColor("yt_black1"));
    private final ForegroundColorSpan foregroundColorSpanWhite =
            new ForegroundColorSpan(ResourceUtils.getColor("yt_white1"));

    public SnackBarFilter() {
        // Glass snack bars need their text recolored with the custom background setting off, so the group is then
        // always on. Without it the group follows the custom background setting, as before.
        ToggleValue setting = SnackBarPatch.themesServerSideText()
                ? null : GeneralSnackBarSettings.changeServerSideSnackBarBackground;
        addCallbacks(new StringFilterGroup(setting, "snackbar."));
    }

    private ForegroundColorSpan getForegroundColorSpan() {
        if (INVERT_SNACK_BAR_THEME) {
            return ThemeUtils.isDarkModeEnabled()
                    ? foregroundColorSpanWhite
                    : foregroundColorSpanBlack;
        }
        return ThemeUtils.isDarkModeEnabled()
                ? foregroundColorSpanBlack
                : foregroundColorSpanWhite;
    }

    @Override
    public boolean skip(String conversionContext, SpannableString spannableString, Object span,
                        int start, int end, int flags, boolean isWord, SpanType spanType, StringFilterGroup matchedGroup) {
        if (THEME_SERVER_SIDE_TEXT && spanType == SpanType.FOREGROUND_COLOR) {
            Logger.printDebug(() -> "Snack bar text colored for the app theme: " + conversionContext);
            spannableString.setSpan(
                    getForegroundColorSpan(),
                    start,
                    end,
                    flags
            );
            return true;
        }

        return false;
    }
}
