// Modified by lavinhoque33, 2026-12-03

package app.morphe.extension.shared.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

object SpoofWarningSettings : SettingsGroup(SharedSettingsStrings) {
    val spoofVideoStreamsClientFailingDialog by toggle(
        default = false,
        key = "morphe_spoof_video_streams_client_failing_dialog",
        icon = SharedPreferenceIcons.icon("morphe_spoof_video_streams"),
        takesEffect = TakesEffect.IMMEDIATELY,
    )
    val spoofVideoStreamsClientFailingDialogLastShown by text(
        default = "0",
        key = "morphe_spoof_video_streams_client_failing_dialog_last_shown",
        takesEffect = TakesEffect.IMMEDIATELY,
    )
    val spoofVideoStreamsWebviewDialog by toggle(
        default = true,
        key = "morphe_spoof_video_streams_webview_dialog",
        icon = SharedPreferenceIcons.icon("morphe_spoof_video_streams"),
        takesEffect = TakesEffect.IMMEDIATELY,
    )
}
