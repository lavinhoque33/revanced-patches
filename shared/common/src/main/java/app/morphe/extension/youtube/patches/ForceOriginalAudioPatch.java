// Modified by lavinhoque33, 2026-12-03.

package app.morphe.extension.youtube.patches;

import app.morphe.extension.youtube.settings.LiveChatTranslationSettings;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.youtube.shared.VideoInformation;
import app.reseam.runtime.Export;

@SuppressWarnings("unused")
public class ForceOriginalAudioPatch {

    /**
     * Injection point.
     */
    @Export
    public static void setEnabled() {
        app.morphe.extension.shared.patches.ForceOriginalAudioPatch.setEnabled(
                SettingValues.enumValue(LiveChatTranslationSettings.spoofVideoStreamsClientType, app.morphe.extension.shared.spoof.ClientType.class)
        );
    }

    @Export
    public static boolean limitVideoFormatsFrameRate(boolean original) {
        // Faster playback needs the actual frame rate to avoid dropped frames.
        return VideoInformation.getPlaybackSpeed() > 1f
                ? original : app.morphe.extension.shared.patches.ForceOriginalAudioPatch.ignoreDefaultAudioStream(original);
    }
}
