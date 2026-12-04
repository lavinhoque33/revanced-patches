// Modified by lavinhoque33, 2026-12-03

package app.morphe.extension.shared.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

object ProxySettings : SettingsGroup(SharedSettingsStrings) {
    private fun icon(suffix: String) = SharedPreferenceIcons.icon("morphe_proxy_" + suffix)

    val proxyEnabled by toggle(false, key = "morphe_proxy_enabled", icon = icon("enabled"))
    val proxyHost by text("", key = "morphe_proxy_host", icon = icon("host"))
    val proxyPort by text("8080", key = "morphe_proxy_port", icon = icon("port"))
    val proxyHttps by toggle(false, key = "morphe_proxy_https", icon = icon("https"))
    val proxyAuthEnabled by toggle(false, key = "morphe_proxy_auth_enabled", icon = icon("auth_enabled"))
    val proxyAuthUsername by text("", key = "morphe_proxy_auth_username", icon = icon("auth_username"))
    val proxyAuthPassword by text(
        "", key = "morphe_proxy_auth_password", icon = icon("auth_password"), showValue = false,
    )
    val proxyAllowDirectFallback by toggle(
        false, key = "morphe_proxy_allow_direct_fallback", icon = icon("allow_direct_fallback"),
    )
}
