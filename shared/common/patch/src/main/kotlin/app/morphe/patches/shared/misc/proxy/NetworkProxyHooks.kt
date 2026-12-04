/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/1823
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-03.
 */

package app.morphe.patches.shared.misc.proxy

import app.morphe.extension.shared.patches.bindings.NetworkProxyPatch
import app.morphe.extension.shared.settings.ProxySettings
import app.morphe.extension.shared.settings.SharedSettingsStrings
import app.morphe.patches.shared.exactFlags
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.settings.SettingsPage
import app.reseam.patch.settings.section

private const val CRONET = "Lorg/chromium/net/CronetEngine;"
private const val BUILDER = "Lorg/chromium/net/CronetEngine\$Builder;"
private const val PROXY = "Lorg/chromium/net/Proxy;"
private const val OPTIONS = "Lorg/chromium/net/ProxyOptions;"

private val buildExperimental = method("CronetEngine.Builder.buildExperimental") {
    inClass(klass(BUILDER))
    name("buildExperimental")
    returns("Lorg/chromium/net/ExperimentalCronetEngine;")
    params()
}

private val mainEngine = method("main Cronet engine") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
    returns(CRONET)
    strings("Could not create CronetEngine")
}

/** Returns false without installing hooks when the stock APK lacks Cronet's proxy API. */
fun PatchRuntime.hookCronetProxy(appInit: MethodTarget): Boolean {
    val options = bytecode.findClass(OPTIONS) ?: return false
    val overloads = options.methods.filter { it.name == "fromProxyList" && it.returnType == OPTIONS }
    val useProxyListInt = when {
        overloads.any { it.parameterTypes == listOf("Ljava/util/List;", "I") } -> true
        overloads.any { it.parameterTypes == listOf("Ljava/util/List;") } -> false
        else -> return false
    }
    val proxyParams = listOf("I", "Ljava/lang/String;", "I", "Ljava/util/concurrent/Executor;",
        "Lorg/chromium/net/Proxy\$HttpConnectCallback;")
    if (bytecode.findClass(PROXY)?.methods?.any {
            it.name == "createHttpProxy" && it.parameterTypes == proxyParams && it.returnType == PROXY
        } != true || bytecode.findClass(BUILDER)?.methods?.any {
            it.name == "setProxyOptions" && it.parameterTypes == listOf(OPTIONS) && it.returnType == BUILDER
        } != true
    ) return false

    NetworkProxyPatch.useProxyListInt.target.alwaysReturn(useProxyListInt)
    appInit.before { NetworkProxyPatch.initialize() }
    buildExperimental.before { NetworkProxyPatch.applyProxyOptions(thisObject) }
    buildExperimental.after { NetworkProxyPatch.recordCronetEngine(result) }
    mainEngine.after { NetworkProxyPatch.setMainCronetEngine(result) }
    return true
}

fun proxySettingsSection(page: SettingsPage) = section(
    page, SharedSettingsStrings.proxyTitle,
    ProxySettings.proxyEnabled, ProxySettings.proxyHost, ProxySettings.proxyPort, ProxySettings.proxyHttps,
    ProxySettings.proxyAuthEnabled, ProxySettings.proxyAuthUsername, ProxySettings.proxyAuthPassword,
    ProxySettings.proxyAllowDirectFallback,
)
