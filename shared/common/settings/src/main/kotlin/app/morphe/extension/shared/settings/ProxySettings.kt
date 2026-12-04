// Modified by lavinhoque33, 2026-12-03

package app.morphe.extension.shared.settings

import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.Vector
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

object ProxySettings : SettingsGroup(SharedSettingsStrings) {
    val proxyEnabled by toggle(false, key = "morphe_proxy_enabled", icon = Vector.lucide("network"))
    val proxyHost by text("", key = "morphe_proxy_host", icon = Vector.lucide("server"))
    val proxyPort by text("8080", key = "morphe_proxy_port", icon = Vector.lucide("hash"))
    val proxyHttps by toggle(false, key = "morphe_proxy_https", icon = Vector.lucide("shield"))
    val proxyAuthEnabled by toggle(false, key = "morphe_proxy_auth_enabled", icon = Vector.lucide("lock"))
    val proxyAuthUsername by text("", key = "morphe_proxy_auth_username", icon = Vector.lucide("user"))
    val proxyAuthPassword by text(
        "", key = "morphe_proxy_auth_password", icon = Vector.lucide("key-round"), showValue = false,
    )
    val proxyAllowDirectFallback by toggle(
        false, key = "morphe_proxy_allow_direct_fallback", icon = Vector.lucide("route"),
    )
}
