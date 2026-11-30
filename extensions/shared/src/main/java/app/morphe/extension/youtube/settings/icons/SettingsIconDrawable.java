/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-30.
 *
 * ------------------------------------------------------------------------
 * GPLv3 Section 7 – Additional Terms & Attribution Requirements
 * ------------------------------------------------------------------------
 *
 * This file contains substantial original work by the author(s) listed above.
 *
 * In accordance with Section 7 of the GNU General Public License v3.0,
 * the following additional terms apply to this file:
 *
 * 1. Source Credit Preservation (Section 7(b)): This specific copyright notice
 *    and the list of original authors above must be preserved in any copy
 *    or derivative work. You may add your own copyright notice below it,
 *    but you may not remove the original one.
 *
 * 2. Origin & Modification Marking (Section 7(c)): Modified versions must be
 *    clearly marked as such (e.g., by adding a "Modified by" line or a new
 *    copyright notice) and must not be misrepresented as the original work.
 *
 * 3. Version Control Attribution (Section 7(b)): Any ports or substantial
 *    modifications must retain historical authorship credit in version control
 *    systems (e.g., Git), listing original author(s) appropriately and
 *    modifiers as committers or co-authors.
 *
 * 4. User Interface Attribution (Section 7(b)): Any works containing or
 *    derived from this material must maintain a visible credit or
 *    acknowledgment to the original author(s) within the application's
 *    user interface (e.g., in an "About" or "Credits" section).
 */

package app.morphe.extension.youtube.settings.icons;

import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;

import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceType;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.youtube.settings.Settings;

/**
 * An icon of the toolbar of the settings, which is thicker for every style except the regular one.
 * <p>
 * The 'Visual preferences icons' patch puts a {@code <drawable class>} of this class where a toolbar icon is,
 * and keeps the regular and the bold icon beside it, named after {@code android:name} and {@code _regular} or
 * {@code _bold}. The wrapper loads the one of the selected style when it is inflated.
 * <p>
 * The icons of the preferences are no wrappers, the app sets the drawable of the selected style, see
 * {@link SettingsIcons}.
 */
@SuppressWarnings("unused")
public final class SettingsIconDrawable extends DrawableWrapper {

    private static final String ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android";

    public SettingsIconDrawable() {
        super(null);
    }

    // The icons are filled with theme attributes, so they are loaded with the theme of the caller.
    @Override
    public void inflate(@NonNull Resources r, @NonNull XmlPullParser parser,
                        @NonNull AttributeSet attrs, @Nullable Resources.Theme theme)
            throws XmlPullParserException, IOException {
        super.inflate(r, parser, attrs, theme);

        String name = attrs.getAttributeValue(ANDROID_NAMESPACE, "name");
        if (name == null) return;

        try {
            SettingsIconStyle style = Settings.SETTINGS_ICON_STYLE.get();
            String[] candidates = {
                    name + (style.isBold() ? SettingsIconStyle.BOLD.suffix : SettingsIconStyle.REGULAR.suffix),
                    name + SettingsIconStyle.REGULAR.suffix
            };

            for (String candidate : candidates) {
                int id = ResourceUtils.getIdentifier(candidate, ResourceType.DRAWABLE);
                if (id != 0) {
                    setDrawable(r.getDrawable(id, theme));
                    return;
                }
            }

            Logger.printDebug(() -> "Settings icon not found for: " + name);
        } catch (Exception ex) {
            Logger.printException(() -> "Could not load settings icon: " + name, ex);
        }
    }

    // Resources caches drawables by their constant state, and a copy made from it would be empty or lose the theme
    // of the caller, which the icons are filled with. Without one every load inflates the wrapper again.
    @Nullable
    @Override
    public ConstantState getConstantState() {
        return null;
    }

    @NonNull
    @Override
    public Drawable mutate() {
        Drawable drawable = getDrawable();
        if (drawable != null) {
            drawable.mutate();
        }
        return this;
    }
}
