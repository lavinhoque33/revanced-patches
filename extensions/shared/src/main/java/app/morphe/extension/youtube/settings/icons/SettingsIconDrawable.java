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
import java.util.function.Supplier;

import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceType;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.youtube.settings.Settings;

/**
 * An icon of the settings in the selected {@link SettingsIconStyle}.
 * <p>
 * The 'Visual preferences icons' patch puts a {@code <drawable class>} of one of these classes where an icon
 * is, and keeps the icon of every style beside it. The wrapper loads the one of the selected style when
 * it is inflated, so a layout or a preference that names the icon gets it without knowing about the style.
 */
@SuppressWarnings("unused")
public abstract class SettingsIconDrawable extends DrawableWrapper {

    private static final String ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android";

    /**
     * The icon of a preference. {@code android:name} is the key of the preference, and {@code android:tag} the key
     * of the preference that has the drawable, when it is shared with other preferences.
     */
    public static final class PreferenceIcon extends SettingsIconDrawable {
        @Override
        String[] getCandidates(String name, @Nullable String tag) {
            String shared = (tag == null ? name : tag) + "_icon";
            SettingsIconStyle style = Settings.SETTINGS_ICON_STYLE.get();

            if (style == SettingsIconStyle.YOUTUBE) {
                // The icons of the app are for one preference each, the rounded icons are the ones for all.
                return new String[]{
                        name + "_icon" + SettingsIconStyle.YOUTUBE.suffix,
                        shared + SettingsIconStyle.BOLD_STOCK.suffix,
                        shared + SettingsIconStyle.REGULAR.suffix
                };
            }

            return new String[]{shared + style.suffix, shared + SettingsIconStyle.REGULAR.suffix};
        }

        @Override
        Supplier<SettingsIconDrawable> getFactory() {
            return PreferenceIcon::new;
        }
    }

    /**
     * The icon of the RVX settings entry. {@code android:name} is the drawable of the entry, and the drawable
     * of each icon and style has the name of the icon and the style after it, such as
     * {@code revanced_settings_key_icon_gear_bold}.
     */
    public static final class RvxSettingsMenuIcon extends SettingsIconDrawable {
        @Override
        String[] getCandidates(String name, @Nullable String tag) {
            SettingsIconStyle style = Settings.SETTINGS_ICON_STYLE.get();
            String icon = name + "_" + Settings.SETTINGS_MENU_ICON.get().drawableName;
            String defaultIcon = name + "_" + RvxSettingsIcon.EXTENSION.drawableName;

            if (style == SettingsIconStyle.YOUTUBE) {
                // The app's own icon of the entry, where the app has one.
                return new String[]{
                        name + SettingsIconStyle.YOUTUBE.suffix,
                        icon + SettingsIconStyle.BOLD_STOCK.suffix,
                        defaultIcon + SettingsIconStyle.BOLD_STOCK.suffix
                };
            }

            return new String[]{
                    icon + style.suffix,
                    icon + SettingsIconStyle.REGULAR.suffix,
                    defaultIcon + SettingsIconStyle.REGULAR.suffix
            };
        }

        @Override
        Supplier<SettingsIconDrawable> getFactory() {
            return RvxSettingsMenuIcon::new;
        }
    }

    /**
     * An icon of the toolbar of the settings, which is thicker for every style except the regular one.
     */
    public static final class ToolbarIcon extends SettingsIconDrawable {
        @Override
        String[] getCandidates(String name, @Nullable String tag) {
            SettingsIconStyle style = Settings.SETTINGS_ICON_STYLE.get();
            return new String[]{
                    name + (style.isBold() ? SettingsIconStyle.BOLD.suffix : SettingsIconStyle.REGULAR.suffix),
                    name + SettingsIconStyle.REGULAR.suffix
            };
        }

        @Override
        Supplier<SettingsIconDrawable> getFactory() {
            return ToolbarIcon::new;
        }
    }

    SettingsIconDrawable() {
        super(null);
    }

    /**
     * @param name The {@code android:name} of the wrapper.
     * @param tag  The {@code android:tag} of the wrapper, if it has one.
     * @return Drawable names, the first one that exists is the icon.
     */
    abstract String[] getCandidates(String name, @Nullable String tag);

    /**
     * Makes another icon of the same kind, for a copy of a drawable that has this icon.
     */
    abstract Supplier<SettingsIconDrawable> getFactory();

    // The icons are tinted with theme attributes, so they are loaded with the theme of the caller.
    @Override
    public void inflate(@NonNull Resources r, @NonNull XmlPullParser parser,
                        @NonNull AttributeSet attrs, @Nullable Resources.Theme theme)
            throws XmlPullParserException, IOException {
        super.inflate(r, parser, attrs, theme);

        String name = attrs.getAttributeValue(ANDROID_NAMESPACE, "name");
        if (name == null) return;

        try {
            for (String candidate : getCandidates(name, attrs.getAttributeValue(ANDROID_NAMESPACE, "tag"))) {
                int id = ResourceUtils.getIdentifier(candidate, ResourceType.DRAWABLE);
                if (id != 0) {
                    setDrawable(r.getDrawable(id, theme));
                    return;
                }
            }
        } catch (Exception ex) {
            Logger.printException(() -> "Could not load settings icon: " + name, ex);
        }
    }

    // A selector shares the icons it has between its copies when an icon has no constant state,
    // so the icon makes the constant state of the icon it shows.
    @Nullable
    @Override
    public ConstantState getConstantState() {
        Drawable icon = getDrawable();
        ConstantState iconState = icon == null ? null : icon.getConstantState();

        return iconState == null ? null : new IconState(getFactory(), iconState);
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

    private static final class IconState extends ConstantState {
        private final Supplier<SettingsIconDrawable> factory;
        private final ConstantState iconState;

        IconState(Supplier<SettingsIconDrawable> factory, ConstantState iconState) {
            this.factory = factory;
            this.iconState = iconState;
        }

        @NonNull
        @Override
        public Drawable newDrawable() {
            SettingsIconDrawable drawable = factory.get();
            drawable.setDrawable(iconState.newDrawable());
            return drawable;
        }

        @NonNull
        @Override
        public Drawable newDrawable(@Nullable Resources res) {
            SettingsIconDrawable drawable = factory.get();
            drawable.setDrawable(iconState.newDrawable(res));
            return drawable;
        }

        @Override
        public int getChangingConfigurations() {
            return iconState.getChangingConfigurations();
        }
    }
}
