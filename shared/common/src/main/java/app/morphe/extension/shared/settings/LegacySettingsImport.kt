// Modified by lavinhoque33, 2026-12-05
// Modified by lavin33, 2026-12-04

package app.morphe.extension.shared.settings

import android.content.Context
import android.widget.Toast
import app.reseam.runtime.Export
import app.reseam.runtime.ReseamBundle
import org.json.JSONObject

/** The Music scrobbling logins. Their settings live in the Music module, which this shared code cannot see. */
private val SCROBBLING_LOGIN_KEYS = listOf(
    "morphe_music_lastfm_session_key",
    "morphe_music_lastfm_username",
    "morphe_music_listenbrainz_token",
)

@Suppress("unused")
object LegacySettingsImport {
    /** Set by the export prompt when the user ticked the box; the next export reads and clears it. */
    @Volatile
    private var includeScrobblingLogins = false

    /** Whether the export that follows carries the scrobbling logins. The prompt sets this before every export. */
    @JvmStatic
    fun setIncludeScrobblingLogins(include: Boolean) {
        includeScrobblingLogins = include
    }

    /** Old text exports omit the braces around their JSON properties. */
    @JvmStatic
    @Export
    fun restoreBraces(text: String): String {
        val trimmed = text.trim().trimStart('\uFEFF').trimStart()
        return if (trimmed.startsWith('"')) "{$trimmed}" else trimmed
    }

    /** Handle only flat Morphe backups; the runtime still imports its named-bundle JSON. */
    @JvmStatic
    @Export
    fun importBackup(context: Context, bundle: ReseamBundle, file: JSONObject?, music: Boolean): Boolean {
        if (file == null || file.length() == 0 || !RvxSettingsUi.owns(bundle.name) ||
            file.has("bundle") || file.has("settings")
        ) {
            return false
        }
        importMorpheBackup(context, music, file)
        Toast.makeText(context, SharedSettingsStrings.settingsLegacyImportDone, Toast.LENGTH_LONG).show()
        return true
    }

    /**
     * Morphe did not include the proxy password in a portable backup. The search history stays in the file, as in
     * Morphe, and the scrobbling logins stay out unless the user chose to include them for this export.
     */
    @JvmStatic
    @Export
    fun removeExportSecrets(file: JSONObject, bundle: ReseamBundle) {
        val keepLogins = includeScrobblingLogins
        includeScrobblingLogins = false
        if (RvxSettingsUi.owns(bundle.name)) {
            val values = file.optJSONObject("settings") ?: return
            values.remove(ProxySettings.proxyAuthPassword.key)
            values.remove(BaseAppSettings.settingsColorHistory.key)
            values.remove(SpoofWarningSettings.spoofVideoStreamsClientFailingDialogLastShown.key)
            if (!keepLogins) SCROBBLING_LOGIN_KEYS.forEach { values.remove(it) }
        }
    }
}
