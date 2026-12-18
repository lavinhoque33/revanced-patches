// Modified by lavin33, 2026-12-04

package app.morphe.extension.music.settings.preference;

import app.morphe.extension.music.settings.MusicSettingsStrings;
import app.reseam.runtime.Export;

public final class MusicSettingsRows {

    @Export
    public static String defaultAppSettingsSummary() {
        return MusicSettingsStrings.INSTANCE.getRevancedDefaultAppSettingsSummary();
    }

    @Export
    public static String gmsCoreSettingsSummary() {
        return MusicSettingsStrings.INSTANCE.getGmsCoreSettingsSummary();
    }

    @Export
    public static String enableOpusCodecSummary() {
        return MusicSettingsStrings.INSTANCE.getRevancedEnableOpusCodecSummary();
    }
}
