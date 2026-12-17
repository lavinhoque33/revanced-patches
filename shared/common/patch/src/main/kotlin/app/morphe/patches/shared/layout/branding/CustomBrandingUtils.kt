/*
 * Copyright (C) 2026 anddea
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Original author(s):
 * - anddea (https://github.com/anddea)
 * - COOLak (https://github.com/COOLak)
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04
 * Modified by lavin33, 2026-12-04.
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

package app.morphe.patches.shared.layout.branding

import app.morphe.extension.shared.patches.bindings.CustomBrandingPatch
import app.morphe.patches.shared.SharedPatchStrings

import app.morphe.patches.shared.descendants
import app.morphe.patches.shared.bundledResource
import app.morphe.patches.shared.bundledResourceOrNull
import app.morphe.patches.shared.copyResources
import app.reseam.patch.OptionPath
import app.reseam.patch.PatchBuilder
import app.reseam.patch.PatchRuntime
import app.reseam.patch.RunList
import app.reseam.patch.XmlElement
import app.reseam.patch.before
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.resourceRef
import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.Verbatim
import java.io.StringWriter
import java.util.ArrayDeque
import java.util.UUID
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

// region generated resource contract

private const val SPLASHLESS_LAUNCHER_ACTIVITY_CLASS_NAME =
    $$"app.morphe.extension.shared.patches.CustomBrandingPatch$SplashlessLauncherActivity"
private const val RVX_SETTINGS_ICON_FALLBACK_DRAWABLE_CLASS =
    $$"app.morphe.extension.shared.patches.CustomBrandingPatch$RvxSettingsIconFallbackDrawable"

private const val GENERATED_RESOURCE_PREFIX = "morphe_"
private const val CUSTOM_BRANDING_RESOURCE_PREFIX = "${GENERATED_RESOURCE_PREFIX}custom_branding_"
private const val CUSTOM_ICON_KEY = "custom"
private const val CUSTOM_ICON_LABEL = "Custom"
private const val RESEAM_RESOURCE_ROOT = "shared/custombranding/reseam"
private const val RESEAM_LAYER_INSET = "10.857%"
private const val STOCK_SPLASH = "original"
private const val SAME_SPLASH = "same"
private const val SYSTEM_SPLASH_ALIAS_SUFFIX = "_system"
private const val SYSTEM_SPLASH_THEME_SEPARATOR = "__"
private const val THEME_SPLASH_STYLE_PREFIX = "morphe_theme_splash_"
private const val THEME_SPLASH_NO_ICON_SUFFIX = "_no_icon"
private const val SPLASH_STYLE_QUALIFIER = "v31"

/** Stable icon resource roles shared with the runtime extension. */
private enum class IconResource(private val role: String) {
    ADAPTIVE_BACKGROUND("adaptive_background"),
    ADAPTIVE_FOREGROUND("adaptive_foreground"),
    ADAPTIVE_MONOCHROME("adaptive_monochrome"),
    LAUNCHER("launcher"),
    NOTIFICATION("notification_icon"),
    RVX_SETTINGS("rvx_settings_icon"),
    HEADER("custom_branding_header"),
    SPLASH("custom_branding_splash"),
    SPLASH_PREVIEW("custom_branding_splash_preview");

    fun named(iconKey: String) = "$GENERATED_RESOURCE_PREFIX${role}_$iconKey"
}

/** Fixed generated resources read by name from the runtime extension or Android manifest. */
private enum class BrandingResource(key: String) {
    SPLASHLESS_LAUNCHER_STYLE("splashless_launcher"),
    SYSTEM_SPLASH_STYLE("system_splash"),
    ORIGINAL_APP_NAME("original_app_name"),
    CUSTOM_APP_NAME("name_custom"),
    DEFAULT_ICON("default_icon"),
    DEFAULT_NAME_INDEX("default_name_index"),
    MAIN_ACTIVITY("main_activity"),
    ORIGINAL_LAUNCHER("original_launcher"),
    ALIAS_KEY_PREFIX("alias_key_prefix"),
    USES_SPLASHLESS_LAUNCHER("uses_splashless_launcher");

    val resourceName = "$CUSTOM_BRANDING_RESOURCE_PREFIX$key"
}

// endregion

// region custom resource formats

private val customIconFileExtensions = arrayOf("xml", "png")
private val unsupportedAaptInterpolator = Regex(
    """<aapt:attr\s+name="android:interpolator"[^>]*>.*?</aapt:attr>""",
    setOf(RegexOption.DOT_MATCHES_ALL),
)

private val mipmapDirectories = arrayOf(
    "xxxhdpi",
    "xxhdpi",
    "xhdpi",
    "hdpi",
    "mdpi",
)
private val drawableDirectories = mipmapDirectories.map { "drawable-$it" }
private const val SPLASH_LIGHT_TEXT_COLOR = "#000000"
private const val SPLASH_DARK_TEXT_COLOR = "#ffffff"
private val splashWhiteColor = Regex("#ffffff(?![0-9a-fA-F])", RegexOption.IGNORE_CASE)
private val drawableReference = Regex("""@drawable/([A-Za-z0-9_$]+)""")

// endregion

// region models and options

/**
 * A launcher icon that can be exposed by the in-app selector.
 *
 * Stock entries intentionally have no bundled launcher resource. They point at the original
 * launcher, while themed entries are copied to stable resource names at patch time.
 *
 * [hasLauncherResource] is separate from [hasAdaptiveLayers] because a partial custom folder can
 * provide a standalone XML or density-specific PNG launcher. That resource remains usable even
 * when the adaptive background or foreground is missing.
 */
data class BrandingIcon(
    val key: String,
    val label: String,
    val hasAdaptiveLayers: Boolean,
    val hasMonochromeLayers: Boolean = hasAdaptiveLayers,
    val hasLauncherResource: Boolean = hasAdaptiveLayers,
    val usesOfficialSplash: Boolean = false,
)

private val stockBrandingIcon = BrandingIcon("original", "Stock", false)
val reseamBrandingIcon = BrandingIcon("reseam", "Reseam", true, usesOfficialSplash = true)

private val includeTitles = mapOf(
    "original" to SharedPatchStrings.customBrandingIncludeOriginal,
    "afn_blue" to SharedPatchStrings.customBrandingIncludeAfnBlue,
    "afn_red" to SharedPatchStrings.customBrandingIncludeAfnRed,
    "mmt" to SharedPatchStrings.customBrandingIncludeMmt,
    "mmt_blue" to SharedPatchStrings.customBrandingIncludeMmtBlue,
    "mmt_green" to SharedPatchStrings.customBrandingIncludeMmtGreen,
    "mmt_orange" to SharedPatchStrings.customBrandingIncludeMmtOrange,
    "mmt_pink" to SharedPatchStrings.customBrandingIncludeMmtPink,
    "mmt_turquoise" to SharedPatchStrings.customBrandingIncludeMmtTurquoise,
    "mmt_yellow" to SharedPatchStrings.customBrandingIncludeMmtYellow,
    "reseam" to SharedPatchStrings.customBrandingIncludeReseam,
    "revanced" to SharedPatchStrings.customBrandingIncludeRevanced,
    "revancify_blue" to SharedPatchStrings.customBrandingIncludeRevancifyBlue,
    "revancify_red" to SharedPatchStrings.customBrandingIncludeRevancifyRed,
    "squid_game" to SharedPatchStrings.customBrandingIncludeSquidGame,
    "vanced_black" to SharedPatchStrings.customBrandingIncludeVancedBlack,
    "vanced_light" to SharedPatchStrings.customBrandingIncludeVancedLight,
    "xisr_aurora" to SharedPatchStrings.customBrandingIncludeXisrAurora,
    "xisr_evergreen" to SharedPatchStrings.customBrandingIncludeXisrEvergreen,
    "xisr_special" to SharedPatchStrings.customBrandingIncludeXisrSpecial,
    "xisr_white" to SharedPatchStrings.customBrandingIncludeXisrWhite,
    "xisr_winter" to SharedPatchStrings.customBrandingIncludeXisrWinter,
    "xisr_yellow" to SharedPatchStrings.customBrandingIncludeXisrYellow,
    "youtube" to SharedPatchStrings.customBrandingIncludeYoutube,
    "youtube_black" to SharedPatchStrings.customBrandingIncludeYoutubeBlack,
    "youtube_music" to SharedPatchStrings.customBrandingIncludeYoutubeMusic,
)

fun PatchBuilder.addBrandingIconPackOptions(icons: List<BrandingIcon>) =
    (listOf(stockBrandingIcon) + icons).associate { icon ->
        icon.key to boolOption("include_${icon.key}", title = includeTitles.getValue(icon.key), default = true)
    }

/** Application-specific details shared by the YouTube and Music branding wrappers. */
data class CustomBrandingConfig(
    val resourceRoot: String,
    val adaptiveBackgroundFileName: String,
    val adaptiveForegroundFileName: String,
    val monochromeFileName: String,
    val settingsIconFileName: String,
    val originalSettingsIconKey: String,
    val settingsPreferencePaths: List<String>,
    val settingsPreferenceKey: String,
    val originalLauncherIconName: String,
    val applicationNameKeys: Array<String>,
    val originalNameFallback: String,
    val namePresetLabels: List<String>,
    val icons: List<BrandingIcon>,
    val mainActivityName: String,
    val activityAliasNameWithIntents: String,
    val copyAliasIntentFilters: Boolean,
    val useSplashlessLauncherActivity: Boolean = true,
    /** Source drawable base names used for runtime header replacement. */
    val dynamicHeaderResourceNames: List<String> = emptyList(),
    /** Whether each dynamic header has separate light and dark source files. */
    val dynamicHeaderUsesThemes: Boolean = true,
    /** Source splash logo base name used when an animated-vector is unavailable. */
    val dynamicSplashResourceName: String? = null,
    /** Animated splash icon keys that need separate light and dark text variants. */
    val themedSplashIconKeys: Set<String> = emptySet(),
    /** Drawable directories containing the static splash fallback. */
    val dynamicSplashResourceDirectories: List<String> = drawableDirectories,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as CustomBrandingConfig

        if (copyAliasIntentFilters != other.copyAliasIntentFilters) return false
        if (useSplashlessLauncherActivity != other.useSplashlessLauncherActivity) return false
        if (dynamicHeaderUsesThemes != other.dynamicHeaderUsesThemes) return false
        if (resourceRoot != other.resourceRoot) return false
        if (adaptiveBackgroundFileName != other.adaptiveBackgroundFileName) return false
        if (adaptiveForegroundFileName != other.adaptiveForegroundFileName) return false
        if (monochromeFileName != other.monochromeFileName) return false
        if (settingsIconFileName != other.settingsIconFileName) return false
        if (originalSettingsIconKey != other.originalSettingsIconKey) return false
        if (settingsPreferencePaths != other.settingsPreferencePaths) return false
        if (settingsPreferenceKey != other.settingsPreferenceKey) return false
        if (originalLauncherIconName != other.originalLauncherIconName) return false
        if (!applicationNameKeys.contentEquals(other.applicationNameKeys)) return false
        if (originalNameFallback != other.originalNameFallback) return false
        if (namePresetLabels != other.namePresetLabels) return false
        if (icons != other.icons) return false
        if (mainActivityName != other.mainActivityName) return false
        if (activityAliasNameWithIntents != other.activityAliasNameWithIntents) return false
        if (dynamicHeaderResourceNames != other.dynamicHeaderResourceNames) return false
        if (dynamicSplashResourceName != other.dynamicSplashResourceName) return false
        if (themedSplashIconKeys != other.themedSplashIconKeys) return false
        if (dynamicSplashResourceDirectories != other.dynamicSplashResourceDirectories) return false
        return true
    }

    override fun hashCode(): Int {
        var result = copyAliasIntentFilters.hashCode()
        result = 31 * result + useSplashlessLauncherActivity.hashCode()
        result = 31 * result + dynamicHeaderUsesThemes.hashCode()
        result = 31 * result + resourceRoot.hashCode()
        result = 31 * result + adaptiveBackgroundFileName.hashCode()
        result = 31 * result + adaptiveForegroundFileName.hashCode()
        result = 31 * result + monochromeFileName.hashCode()
        result = 31 * result + settingsIconFileName.hashCode()
        result = 31 * result + originalSettingsIconKey.hashCode()
        result = 31 * result + settingsPreferencePaths.hashCode()
        result = 31 * result + settingsPreferenceKey.hashCode()
        result = 31 * result + originalLauncherIconName.hashCode()
        result = 31 * result + applicationNameKeys.contentHashCode()
        result = 31 * result + originalNameFallback.hashCode()
        result = 31 * result + namePresetLabels.hashCode()
        result = 31 * result + icons.hashCode()
        result = 31 * result + mainActivityName.hashCode()
        result = 31 * result + activityAliasNameWithIntents.hashCode()
        result = 31 * result + dynamicHeaderResourceNames.hashCode()
        result = 31 * result + (dynamicSplashResourceName?.hashCode() ?: 0)
        result = 31 * result + themedSplashIconKeys.hashCode()
        result = 31 * result + dynamicSplashResourceDirectories.hashCode()
        return result
    }
}

// region branding application

/**
 * Applies the common runtime branding resources and manifest aliases.
 *
 * The stock app name remains the fallback application label, while aliases provide every
 * supported app-name and project-icon combination to the in-app selectors.
 *
 * @param customIcon Folder of custom branding resources: Android resource folders such as
 * 'mipmap-xxhdpi' or 'drawable' at its root. Every resource is optional, and icon resources
 * accept XML or PNG files. A launcher icon is also used for the RVX settings entry when no
 * dedicated settings icon is present. A complete 'drawable/avd_anim.xml' splash takes priority
 * over static splash images.
 */
/** What the options chose: the settings default to these, and the extension reads them as its defaults too. */
class BrandingDefaults(
    val icon: String,
    val nameIndex: Int,
    val hasRvxSettingsPreference: Boolean,
    val iconChoices: List<Choice>,
    val nameChoices: List<Choice>,
    val splashChoices: List<Choice>,
)

/**
 * An alternative launcher icon the app ships itself, such as the icons of newer YouTube versions.
 *
 * It is only a patch-time choice of the stock icon: it replaces the stock launcher and adds no entry
 * to the in-app icon picker, no alias and no resource of its own.
 */
data class StockLauncherIcon(val key: String, val label: String, val launcherResourceName: String)

fun PatchRuntime.applyCustomBranding(
    config: CustomBrandingConfig,
    customName: String? = null,
    customIcon: OptionPath? = null,
    requestedAppIcon: String = "original",
    includedIconKeys: Set<String>,
    stockLauncherIcons: List<StockLauncherIcon> = emptyList(),
): BrandingDefaults {
    require(config.namePresetLabels.size == 4) {
        "Custom branding expects four preset app names."
    }
    val appIcon = applyStockLauncherIcon(config, stockLauncherIcons, requestedAppIcon)
    // Both the settings toolbar and the restart prompt resolve the current launcher here.
    klass("app.reseam.runtime.RestartPromptKt").method("restart") {
        params("Landroid/content/Context;")
    }.before {
        CustomBrandingPatch.prepareLauncherRestart(param(0))
    }

    val keptPresets = config.icons.filter { it.key == appIcon || it.key in includedIconKeys }
    keptPresets.filter { it.hasAdaptiveLayers }.forEach { copyAdaptiveLayers(config, it) }
    val preset = keptPresets.find { it.key == appIcon }
    val brandingIcon = copyCustomIcon(config, customIcon)
    val defaultIcon = when {
        appIcon == "original" -> "original"
        preset != null -> preset.key
        brandingIcon?.hasLauncherResource == true -> CUSTOM_ICON_KEY
        else -> error("The selected custom app icon requires a launcher resource")
    }
    val defaultBrandingIcon = preset.takeIf { defaultIcon != "original" }
        ?: brandingIcon.takeIf { defaultIcon == CUSTOM_ICON_KEY }
    brandingIcon?.takeIf { it.hasLauncherResource }?.let {
        addCustomIconFallbacks(config)
        val notification = IconResource.NOTIFICATION.named(CUSTOM_ICON_KEY)
        if (!resources.exists("drawable", notification)) {
            val source = if (it.hasAdaptiveLayers) IconResource.ADAPTIVE_FOREGROUND else IconResource.LAUNCHER
            addBrandingDrawableFallback(notification, "@mipmap/${source.named(CUSTOM_ICON_KEY)}")
        }
    }

    val keepStock = defaultIcon == "original" || "original" in includedIconKeys
    val keepAllPacks = keepStock && keptPresets.size == config.icons.size
    val pickerIcons = buildList {
        if (keepStock) add(stockBrandingIcon)
        addAll(keptPresets)
        brandingIcon?.let(::add)
    }
    // Keep the old component names for a full catalog. A reduced catalog needs new ones so old
    // enabled/disabled overrides cannot prevent its manifest-default alias from launching.
    val runtimeIcons = if (keepAllPacks && brandingIcon == null) {
        pickerIcons + BrandingIcon(CUSTOM_ICON_KEY, CUSTOM_ICON_LABEL, false)
    } else {
        pickerIcons
    }
    val nameIndex = defaultNameIndex(config, customName)
    val aliasPrefix = if (keepAllPacks) "" else launcherAliasKeyPrefix(runtimeIcons, defaultIcon, nameIndex)
    val splashDrawables = copyDynamicBrandingResources(config, keptPresets)
    val splashIcons = pickerIcons.filter { it.key != "original" && !it.usesOfficialSplash && it.key in splashDrawables }
    val splashChoices = listOf(
        Choice(SAME_SPLASH, Verbatim("Same as app icon")),
        Choice(STOCK_SPLASH, Verbatim("Stock (${config.originalNameFallback} splash)")),
    ) + splashIcons.map { Choice(it.key, Verbatim(it.label)) }
    val originalName = findOriginalAppName(config)
    addBrandingResources(config, originalName, customName, defaultIcon, pickerIcons, splashChoices, aliasPrefix)
    val aliasNameLabels = config.namePresetLabels + (customName ?: CUSTOM_ICON_LABEL)

    // Finds the RVX entry without replacing YouTube's version-specific preference implementation.
    val hasRvxSettingsPreference = config.settingsPreferencePaths
        .map { path -> path.substringAfter("res/").substringBefore('/') to path.substringAfterLast('/').substringBefore('.') }
        .filter { (type, name) -> resources.exists(type, name) }
        .any { (type, name) ->
            resources.xml(type, name).use { document ->
                document.root.descendants().any { preferenceKey(it) == config.settingsPreferenceKey }
            }
        }
    if (hasRvxSettingsPreference) copyRvxSettingsIcons(config, keptPresets)

    val launcherTheme = manifest.edit {
        val application = findByTag("application").single()
        val mainActivity = findByAttribute("android:name", config.mainActivityName).single()
        checkNotNull(mainActivity["android:theme"] ?: application["android:theme"]) {
            "Could not find the main activity theme"
        }
    }
    addLauncherSplashStyles(launcherTheme, splashDrawables + (STOCK_SPLASH to "@mipmap/${config.originalLauncherIconName}"))

    manifest.edit {
        val application = findByTag("application").single()
        application["android:label"] = "@string/${BrandingResource.CUSTOM_APP_NAME.resourceName}"
        if (defaultBrandingIcon?.hasLauncherResource == true) {
            // Android-owned surfaces read manifest icons and cannot follow runtime alias changes.
            val iconReference = "@mipmap/${iconResourceName(config, defaultBrandingIcon)}"
            application["android:icon"] = iconReference
            (findByTag("activity") + findByTag("activity-alias"))
                .filter { it["android:icon"] != null }
                .forEach { it["android:icon"] = iconReference }
        }

        // The launch aliases only declare 'android:icon', so a launcher that prefers the
        // round icon of the app keeps showing the unpatched icon. Adaptive icons replaced
        // round icons in Android 8 and the target apps require Android 8 or later, so the
        // declaration is removed instead of adding an obsolete icon to every alias.
        application.removeAttribute("android:roundIcon")

        val source = findByAttribute("android:name", config.activityAliasNameWithIntents).single()
        val sourceIntentFilters = source.children.filter { it.tag == "intent-filter" }

        // This entry must remain a standard activity. Inheriting the host's singleTask launch mode
        // prevents its forwarded MainActivity intent from opening in the current launcher task.
        if (config.useSplashlessLauncherActivity) {
            application.appendChild(createElement("activity").apply {
                this["android:name"] = SPLASHLESS_LAUNCHER_ACTIVITY_CLASS_NAME
                this["android:theme"] = "@style/${BrandingResource.SPLASHLESS_LAUNCHER_STYLE.resourceName}"
                this["android:exported"] = "false"
                this["android:noHistory"] = "true"
            })
        }

        val nameCount = aliasNameLabels.size
        val defaultLaunchDirectly = config.useSplashlessLauncherActivity && defaultIcon != STOCK_SPLASH &&
            defaultIcon !in splashDrawables

        fun addAlias(icon: BrandingIcon, nameIndex: Int, useSystemSplash: Boolean) {
            val suffix = if (useSystemSplash) SYSTEM_SPLASH_ALIAS_SUFFIX else ""
            val alias = createElement("activity-alias").apply {
                this["android:name"] = ".morphe_$aliasPrefix${icon.key}_$nameIndex$suffix"
                this["android:enabled"] = (useSystemSplash == defaultLaunchDirectly &&
                    icon.key == defaultIcon && nameIndex == defaultNameIndex(config, customName)).toString()
                this["android:exported"] = "true"
                this["android:icon"] = "@mipmap/${iconResourceName(config, icon)}"
                this["android:label"] = nameResourceName(nameIndex, originalName, aliasNameLabels)
                this["android:targetActivity"] =
                    if (useSystemSplash || icon.key == "original" || !config.useSplashlessLauncherActivity) {
                        config.mainActivityName
                    } else {
                        SPLASHLESS_LAUNCHER_ACTIVITY_CLASS_NAME
                    }
            }
            if (config.copyAliasIntentFilters) {
                source.children.forEach { alias.appendChild(it.clone()) }
            } else {
                alias.appendChild(createElement("intent-filter").apply {
                    appendChild(createElement("action").apply { this["android:name"] = "android.intent.action.MAIN" })
                    appendChild(createElement("category").apply {
                        this["android:name"] = "android.intent.category.LAUNCHER"
                    })
                })
            }

            application.appendChild(alias)
        }

        runtimeIcons.forEach { icon ->
            for (nameIndex in 1..nameCount) {
                addAlias(icon, nameIndex, useSystemSplash = false)
                if (icon.key != "original") {
                    addAlias(icon, nameIndex, useSystemSplash = true)
                }
            }
        }

        // Can only be done after adding the new aliases.
        if (!config.copyAliasIntentFilters) {
            // Remove the main action from the original alias, otherwise two app icons
            // can be shown in the launcher.
            sourceIntentFilters.flatMap { it.children }
                .filter { it.tag == "action" && it["android:name"] == "android.intent.action.MAIN" }
                .forEach(XmlElement::remove)
        } else {
            // All intent filters were copied to the new aliases. Remove them from the
            // original alias, otherwise two app icons can be shown in the launcher, and
            // intents such as the search shortcut match two activities of the app and
            // Android asks which one to use.
            sourceIntentFilters.forEach(XmlElement::remove)
        }
    }

    return BrandingDefaults(
        defaultIcon,
        nameIndex,
        hasRvxSettingsPreference,
        pickerIcons.map { Choice(it.key, Verbatim(it.label)) },
        nameLabels(config, customName).mapIndexed { index, label -> Choice((index + 1).toString(), Verbatim(label)) },
        splashChoices,
    )
}

/**
 * Makes the stock launcher the selected [StockLauncherIcon], when [appIcon] names one.
 *
 * The icon is only a different stock icon, so the stock launcher resource itself is replaced and
 * everything that shows the stock icon follows, including mounted installs. The returned app icon is
 * the stock choice. An app version that lacks the icon keeps its own, patching must not fail for it.
 */
private fun PatchRuntime.applyStockLauncherIcon(
    config: CustomBrandingConfig,
    stockLauncherIcons: List<StockLauncherIcon>,
    appIcon: String,
): String {
    val icon = stockLauncherIcons.find { it.key == appIcon } ?: return appIcon

    val source = launcherXmlFiles(icon.launcherResourceName).firstNotNullOfOrNull { files.read(it.path) }
    val targets = launcherXmlFiles(config.originalLauncherIconName)
    if (source == null || targets.isEmpty()) {
        log.warn("The app icon '${icon.label}' is unavailable in this app version. Using the stock icon.")
        return "original"
    }

    targets.forEach { files.write(it.path, source) }
    return "original"
}

private fun PatchRuntime.launcherXmlFiles(resourceName: String) =
    if (resources.exists("mipmap", resourceName)) {
        resources.files("mipmap", resourceName).filter { it.path.endsWith(".xml") }
    } else {
        emptyList()
    }

private fun nameLabels(config: CustomBrandingConfig, customName: String?) =
    config.namePresetLabels + listOfNotNull(customName?.let { CUSTOM_ICON_LABEL })

private fun launcherAliasKeyPrefix(icons: List<BrandingIcon>, defaultIcon: String, defaultNameIndex: Int): String {
    val identity = icons.joinToString(",") { it.key } + ":$defaultIcon:$defaultNameIndex"
    return UUID.nameUUIDFromBytes(identity.encodeToByteArray()).toString().replace("-", "") + "_"
}

private fun defaultNameIndex(config: CustomBrandingConfig, customName: String?) =
    if (customName != null) config.namePresetLabels.size + 1 else 1

// endregion

// region custom folder resources

/** A file of the custom branding folder, at `<directory>/<name>.<extension>`. */
private class CustomIconSource(val directory: String, val name: String, val extension: String, val data: ByteArray)

/**
 * Copies every recognized resource from a user-provided custom branding folder.
 *
 * Each file is independent: missing adaptive layers fall back to a custom launcher drawable or the
 * stock launcher, while missing headers, splash images, notification icons, and settings icons use
 * their runtime fallbacks. Returning null only hides the custom selector entry when the folder
 * contains no recognized file.
 */
private fun PatchRuntime.copyCustomIcon(
    config: CustomBrandingConfig,
    customIcon: OptionPath?,
): BrandingIcon? {
    val folder = customIcon ?: return null
    val resourceDirectories = folder.listContents().filter(::isAndroidResourceDirectory).sorted()

    fun findIconSource(directory: String, resourceNames: List<String>): CustomIconSource? {
        resourceNames.distinct().forEach { resourceName ->
            customIconFileExtensions.forEach { extension ->
                folder.readFile("$directory/$resourceName.$extension")?.let {
                    return CustomIconSource(directory, resourceName, extension, it)
                }
            }
        }
        return null
    }

    fun copyIconResource(directory: String, targetResourceName: String, resourceNames: List<String>) =
        findIconSource(directory, resourceNames)?.also { addResourceFile(directory, targetResourceName, it.extension, it.data) }

    fun copyResource(directory: String, targetName: String, sourceName: String): Boolean {
        val data = folder.readFile("$directory/$sourceName.png") ?: return false
        addResourceFile(directory, targetName, "png", data)
        return true
    }

    val customAdaptiveBackground = IconResource.ADAPTIVE_BACKGROUND.named(CUSTOM_ICON_KEY)
    val customAdaptiveForeground = IconResource.ADAPTIVE_FOREGROUND.named(CUSTOM_ICON_KEY)
    val customLauncher = IconResource.LAUNCHER.named(CUSTOM_ICON_KEY)
    val customMonochrome = IconResource.ADAPTIVE_MONOCHROME.named(CUSTOM_ICON_KEY)
    val customNotification = IconResource.NOTIFICATION.named(CUSTOM_ICON_KEY)
    val customRvxSettings = IconResource.RVX_SETTINGS.named(CUSTOM_ICON_KEY)
    val customSplash = IconResource.SPLASH.named(CUSTOM_ICON_KEY)

    val copiedAnimatedSplash = listOf(customSplash, "avd_anim").firstNotNullOfOrNull { name ->
        folder.readFile("drawable/$name.xml")
    }?.let { copyCustomAnimatedVectorSplash(folder, it.decodeToString()) } == true

    var copiedAny = copiedAnimatedSplash
    var copiedAdaptiveBackground = false
    var copiedAdaptiveForeground = false
    var copiedLauncher = false
    val launcherDirectories = mutableListOf<String>()
    val adaptiveBackgroundNames = listOf(
        customAdaptiveBackground,
        config.adaptiveBackgroundFileName,
        "adaptive_background",
        "adaptive_icon_background",
    )
    val adaptiveForegroundNames = listOf(
        customAdaptiveForeground,
        config.adaptiveForegroundFileName,
        "adaptive_foreground",
        "adaptive_icon_foreground",
    )
    val launcherNames = listOf(
        customLauncher,
        config.originalLauncherIconName,
        "app_icon",
        "ic_launcher",
        "ic_launcher_release",
        "launcher_icon",
    )
    resourceDirectories.filter { it == "mipmap" || it.startsWith("mipmap-") }.forEach { directory ->
        copiedAdaptiveBackground =
            copyIconResource(directory, customAdaptiveBackground, adaptiveBackgroundNames) != null ||
                copiedAdaptiveBackground
        copiedAdaptiveForeground =
            copyIconResource(directory, customAdaptiveForeground, adaptiveForegroundNames) != null ||
                copiedAdaptiveForeground
        copyIconResource(directory, customLauncher, launcherNames)?.let {
            copiedLauncher = true
            launcherDirectories += directory
        }
    }
    copiedAny = copiedAny || copiedAdaptiveBackground || copiedAdaptiveForeground || copiedLauncher

    var hasMonochrome = false
    var copiedNotification = false
    var copiedSettingsIcon = false
    val monochromeSources = mutableListOf<CustomIconSource>()
    val monochromeNames = listOf(
        customMonochrome,
        config.monochromeFileName,
        "adaptive_icon_monochrome",
        "adaptive_monochrome",
        "monochrome_icon",
    )
    val notificationNames = listOf(customNotification, "notification", "notification_icon")
    val settingsNames = listOf(
        customRvxSettings,
        config.settingsIconFileName,
        "settings",
        "settings_icon",
        "settings_key",
        "settings_key_icon",
    )
    resourceDirectories.filter { it == "drawable" || it.startsWith("drawable-") }.forEach { directory ->
        copyIconResource(directory, customMonochrome, monochromeNames)?.let { source ->
            hasMonochrome = true
            copiedAny = true
            monochromeSources += source
        }
        copiedNotification =
            copyIconResource(directory, customNotification, notificationNames) != null || copiedNotification
        copiedSettingsIcon =
            copyIconResource(directory, customRvxSettings, settingsNames) != null || copiedSettingsIcon

        config.dynamicHeaderResourceNames.forEach { resourceName ->
            if (config.dynamicHeaderUsesThemes) {
                arrayOf("light", "dark").forEach { theme ->
                    copiedAny = copyResource(
                        directory,
                        IconResource.HEADER.named("${CUSTOM_ICON_KEY}_${resourceName}_$theme"),
                        "${resourceName}_$theme",
                    ) || copiedAny
                }
            } else {
                copiedAny = copyResource(
                    directory,
                    IconResource.HEADER.named("${CUSTOM_ICON_KEY}_$resourceName"),
                    resourceName,
                ) || copiedAny
            }
        }

        if (!copiedAnimatedSplash) {
            config.dynamicSplashResourceName?.let { resourceName ->
                copiedAny = copyResource(directory, customSplash, resourceName) || copiedAny
            }
        }
    }

    // A monochrome adaptive layer is also a valid notification icon. Use it only when the folder
    // does not provide a notification-specific XML or density-specific PNG.
    if (!copiedNotification) {
        monochromeSources.forEach { source ->
            val data = if (source.extension == "xml") {
                normalizedNotificationIcon(source.data) ?: source.data
            } else {
                source.data
            }
            addResourceFile(source.directory, customNotification, source.extension, data)
            copiedNotification = true
        }
    }
    copiedAny = copiedAny || copiedNotification

    val hasAdaptiveLayers = copiedAdaptiveBackground && copiedAdaptiveForeground
    if (hasAdaptiveLayers && "mipmap-anydpi" !in launcherDirectories) {
        addAdaptiveIcon(customLauncher, customAdaptiveBackground, customAdaptiveForeground, customMonochrome.takeIf { hasMonochrome })
    }

    // Keep the launcher resource at its normal size for aliases and the manifest. The settings
    // fallback is a separate drawable wrapper so only the RVX settings row gets the smaller icon.
    if (!copiedSettingsIcon && (hasAdaptiveLayers || copiedLauncher)) {
        addRvxSettingsIconFallback(customRvxSettings)
        copiedSettingsIcon = true
    }
    copiedAny = copiedAny || copiedSettingsIcon

    if (!copiedAny) return null
    return BrandingIcon(
        CUSTOM_ICON_KEY,
        CUSTOM_ICON_LABEL,
        hasAdaptiveLayers,
        hasMonochrome,
        hasAdaptiveLayers || copiedLauncher,
    )
}

/** Uses the custom launcher on in-app surfaces when the folder has no dedicated artwork. */
private fun PatchRuntime.addCustomIconFallbacks(config: CustomBrandingConfig) {
    val names = mutableListOf(IconResource.SPLASH.named(CUSTOM_ICON_KEY))
    config.dynamicHeaderResourceNames.forEach { header ->
        val base = IconResource.HEADER.named("${CUSTOM_ICON_KEY}_$header")
        if (config.dynamicHeaderUsesThemes) names.addAll(listOf("${base}_light", "${base}_dark"))
        else names.add(base)
    }
    names.filterNot { resources.exists("drawable", it) }.forEach { name ->
        addBrandingDrawableFallback(name, "@mipmap/${IconResource.LAUNCHER.named(CUSTOM_ICON_KEY)}")
    }
}

/** Keeps a drawable resource ID for consumers that cannot resolve a mipmap directly. */
private fun PatchRuntime.addBrandingDrawableFallback(name: String, reference: String) =
    addResourceFile(
        "drawable",
        name,
        "xml",
        """<?xml version="1.0" encoding="utf-8"?>
            <layer-list xmlns:android="http://schemas.android.com/apk/res/android">
                <item android:drawable="$reference" />
            </layer-list>
        """.trimIndent().encodeToByteArray(),
    )

private fun isAndroidResourceDirectory(name: String) =
    name == "drawable" || name.startsWith("drawable-") ||
        name == "mipmap" || name.startsWith("mipmap-")

/**
 * Copies a complete custom animated-vector graph to stable names.
 *
 * A missing local companion makes the animation unusable, so the method skips the animation and
 * leaves the stock or static splash in place. References to drawables of the app remain unchanged.
 */
private fun PatchRuntime.copyCustomAnimatedVectorSplash(folder: OptionPath, source: String): Boolean {
    val companionSources = linkedMapOf<String, CustomIconSource>()
    val visitedResources = mutableSetOf<String>()
    val pendingResources = ArrayDeque<String>().apply {
        drawableReference.findAll(source).forEach { addLast(it.groupValues[1]) }
    }

    while (pendingResources.isNotEmpty()) {
        val sourceResourceName = pendingResources.removeFirst()
        if (!visitedResources.add(sourceResourceName)) continue

        val companionSource = customIconFileExtensions.firstNotNullOfOrNull { extension ->
            folder.readFile("drawable/$sourceResourceName.$extension")
                ?.let { CustomIconSource("drawable", sourceResourceName, extension, it) }
        }
        if (companionSource == null) {
            if (!resources.exists("drawable", sourceResourceName)) return false
            continue
        }

        companionSources[sourceResourceName] = companionSource
        if (companionSource.extension == "xml") {
            drawableReference.findAll(companionSource.data.decodeToString()).forEach {
                pendingResources.addLast(it.groupValues[1])
            }
        }
    }

    val targetResourceNames = companionSources.keys.mapIndexed { index, sourceResourceName ->
        sourceResourceName to IconResource.SPLASH.named("${CUSTOM_ICON_KEY}_part_$index")
    }.toMap()

    // Companions are added first, so the drawables that reference them compile.
    companionSources.values.reversed().forEach { companion ->
        val data = if (companion.extension == "xml") {
            rewriteDrawableReferences(companion.data.decodeToString(), targetResourceNames).encodeToByteArray()
        } else {
            companion.data
        }
        addResourceFile("drawable", targetResourceNames.getValue(companion.name), companion.extension, data)
    }
    addResourceFile(
        "drawable",
        IconResource.SPLASH.named(CUSTOM_ICON_KEY),
        "xml",
        rewriteDrawableReferences(source, targetResourceNames).encodeToByteArray(),
    )
    return true
}

// Inline interpolators are dropped: the optional wrapper keeps the animated vector valid
// without them, and Android then uses its default interpolator.
private fun rewriteDrawableReferences(
    sourceXml: String,
    targetResourceNames: Map<String, String>,
    textColor: String? = null,
): String {
    var rewritten = unsupportedAaptInterpolator.replace(sourceXml, "")
    targetResourceNames.forEach { (sourceResourceName, targetResourceName) ->
        rewritten = rewritten.replace(
            "@drawable/$sourceResourceName",
            "@drawable/$targetResourceName",
        )
    }
    textColor?.let { rewritten = splashWhiteColor.replace(rewritten, it) }
    return rewritten
}

// endregion

// region bundled branding resources

private fun PatchRuntime.copyAdaptiveLayers(
    config: CustomBrandingConfig,
    icon: BrandingIcon,
) {
    if (icon == reseamBrandingIcon) {
        copyReseamAdaptiveLayers()
        return
    }

    val sourceDirectory = "${config.resourceRoot}/branding/${icon.key}/launcher"

    mipmapDirectories.forEach { density ->
        copyBundledResource(
            sourceDirectory,
            "mipmap-$density",
            config.adaptiveBackgroundFileName,
            IconResource.ADAPTIVE_BACKGROUND.named(icon.key),
        )
        copyBundledResource(
            sourceDirectory,
            "mipmap-$density",
            config.adaptiveForegroundFileName,
            IconResource.ADAPTIVE_FOREGROUND.named(icon.key),
        )
        copyBundledResource(
            sourceDirectory,
            "mipmap-$density",
            config.originalLauncherIconName,
            IconResource.LAUNCHER.named(icon.key),
        )
    }

    if (icon.hasMonochromeLayers) {
        val monochrome = bundledResource(
            "${config.resourceRoot}/branding/${icon.key}/monochrome",
            "drawable/${config.monochromeFileName}.xml",
        )
        addResourceFile("drawable", IconResource.ADAPTIVE_MONOCHROME.named(icon.key), "xml", monochrome)
        addResourceFile(
            "drawable",
            IconResource.NOTIFICATION.named(icon.key),
            "xml",
            checkNotNull(normalizedNotificationIcon(monochrome)) {
                "Cannot normalize the bundled notification icon: ${config.resourceRoot}/${icon.key}"
            },
        )
    } else {
        addBrandingDrawableFallback(
            IconResource.NOTIFICATION.named(icon.key),
            "@mipmap/${IconResource.ADAPTIVE_FOREGROUND.named(icon.key)}",
        )
    }

    addAdaptiveIcon(
        IconResource.LAUNCHER.named(icon.key),
        IconResource.ADAPTIVE_BACKGROUND.named(icon.key),
        IconResource.ADAPTIVE_FOREGROUND.named(icon.key),
        IconResource.ADAPTIVE_MONOCHROME.named(icon.key).takeIf { icon.hasMonochromeLayers },
    )
}

private fun PatchRuntime.copyReseamAdaptiveLayers() {
    val launcher = "$RESEAM_RESOURCE_ROOT/launcher"
    val key = reseamBrandingIcon.key
    val background = IconResource.ADAPTIVE_BACKGROUND.named(key)
    val foreground = IconResource.ADAPTIVE_FOREGROUND.named(key)
    val monochrome = IconResource.ADAPTIVE_MONOCHROME.named(key)
    addResourceFile("drawable", background, "xml", bundledResource(launcher, "drawable/reseam_adaptive_background.xml"))
    addResourceFile("drawable", foreground, "xml", bundledResource(launcher, "drawable/reseam_adaptive_foreground.xml"))
    addResourceFile(
        "drawable", monochrome, "xml",
        bundledResource("$RESEAM_RESOURCE_ROOT/monochrome", "drawable/reseam_adaptive_monochrome.xml"),
    )
    addResourceFile(
        "drawable", IconResource.NOTIFICATION.named(key), "xml",
        bundledResource("$RESEAM_RESOURCE_ROOT/notification", "drawable/reseam_notification_icon.xml"),
    )
    val launcherName = IconResource.LAUNCHER.named(key)
    mipmapDirectories.forEach { density ->
        copyBundledResource(launcher, "mipmap-$density", "reseam_launcher", launcherName)
    }
    addAdaptiveIcon(launcherName, background, foreground, monochrome, "drawable", RESEAM_LAYER_INSET)
}

private fun PatchRuntime.addAdaptiveIcon(
    name: String,
    background: String,
    foreground: String,
    monochrome: String?,
    layerType: String = "mipmap",
    inset: String? = null,
) {
    fun layer(tag: String, reference: String) = if (inset == null) {
        """<$tag android:drawable="$reference" />"""
    } else {
        """<$tag><inset android:drawable="$reference" android:inset="$inset" /></$tag>"""
    }
    val monochromeLayer = monochrome?.let { layer("monochrome", "@drawable/$it") }.orEmpty()
    addResourceFile(
        if (inset == null) "mipmap-anydpi" else "mipmap-anydpi-v26",
        name,
        "xml",
        """<?xml version="1.0" encoding="utf-8"?>
            <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
                <background android:drawable="@$layerType/$background" />
                ${layer("foreground", "@$layerType/$foreground")}
                $monochromeLayer
            </adaptive-icon>
        """.trimIndent().encodeToByteArray(),
    )
}

/** Copies icon-specific header and splash resources to stable names consumed by the extension. */
private fun PatchRuntime.copyDynamicBrandingResources(
    config: CustomBrandingConfig,
    icons: List<BrandingIcon>,
): Map<String, String> {
    if (reseamBrandingIcon in icons) copyReseamHeaders(config)
    icons.filter { it.hasAdaptiveLayers && !it.usesOfficialSplash }.forEach { icon ->
        val headerDirectory = "${config.resourceRoot}/branding/${icon.key}/header"
        config.dynamicHeaderResourceNames.forEach { resourceName ->
            drawableDirectories.forEach { directory ->
                if (config.dynamicHeaderUsesThemes) {
                    arrayOf("light", "dark").forEach { theme ->
                        copyBundledResource(
                            headerDirectory,
                            directory,
                            "${resourceName}_$theme",
                            IconResource.HEADER.named("${icon.key}_${resourceName}_$theme"),
                        )
                    }
                } else {
                    copyBundledResource(
                        headerDirectory,
                        directory,
                        resourceName,
                        IconResource.HEADER.named("${icon.key}_$resourceName"),
                    )
                }
            }
        }
    }

    val splashResourceName = config.dynamicSplashResourceName ?: return emptyMap()
    fun copySplash(sourceKey: String, targetKey: String) {
        val splashDirectory = "${config.resourceRoot}/branding/$sourceKey/splash"
        val animatedVector = bundledResourceOrNull(splashDirectory, "drawable/avd_anim.xml")
        val themed = sourceKey in config.themedSplashIconKeys
        bundledResourceOrNull(splashDirectory, "drawable/avd_preview.xml")?.decodeToString()?.let { preview ->
            fun addPreview(suffix: String, color: String?) {
                addResourceFile(
                    "drawable", IconResource.SPLASH_PREVIEW.named("$targetKey$suffix"), "xml",
                    rewriteDrawableReferences(preview, emptyMap(), color).encodeToByteArray(),
                )
            }
            addPreview("", null)
            if (themed) {
                addPreview("_light", SPLASH_LIGHT_TEXT_COLOR)
                addPreview("_dark", SPLASH_DARK_TEXT_COLOR)
            }
        }

        if (animatedVector != null) {
            copyAnimatedVectorSplash(
                splashDirectory,
                animatedVector.decodeToString(),
                targetKey,
                themed,
            )
        } else {
            config.dynamicSplashResourceDirectories.forEach { directory ->
                copyBundledResource(
                    splashDirectory,
                    directory,
                    splashResourceName,
                    IconResource.SPLASH.named(targetKey),
                )
            }
        }
    }

    val artworkIcons = icons.filterNot(BrandingIcon::usesOfficialSplash)
    artworkIcons.forEach { copySplash(it.key, it.key) }
    val officialIcons = icons.filter(BrandingIcon::usesOfficialSplash)
    val fallbackName = if (officialIcons.isNotEmpty()) {
        val stockKey = config.originalSettingsIconKey
        val fallbackKey = if (artworkIcons.any { it.key == stockKey }) stockKey else {
            "launcher_only_fallback".also { copySplash(stockKey, it) }
        }
        IconResource.SPLASH.named(fallbackKey).takeIf { resources.exists("drawable", it) }
    } else {
        null
    }
    return buildMap {
        for (key in icons.map { it.key } + CUSTOM_ICON_KEY) {
            val splash = IconResource.SPLASH.named(key)
            if (resources.exists("drawable", splash)) put(key, "@drawable/$splash")
        }
        if (fallbackName != null) {
            officialIcons.forEach { icon ->
                resources.addString("${CUSTOM_BRANDING_RESOURCE_PREFIX}splash_fallback_${icon.key}", fallbackName)
                put(icon.key, "@drawable/$fallbackName")
            }
        }
    }
}

private fun PatchRuntime.copyReseamHeaders(config: CustomBrandingConfig) {
    val foreground = IconResource.ADAPTIVE_FOREGROUND.named(reseamBrandingIcon.key)
    if (!config.dynamicHeaderUsesThemes) {
        val stock = listOf("action_bar_logo_ringo2", "action_bar_logo")
            .firstOrNull { resources.exists("drawable", it) } ?: return
        val header = """
            <layer-list xmlns:android="http://schemas.android.com/apk/res/android">
                <item android:width="48dp" android:height="48dp" android:gravity="center_vertical"
                    android:drawable="@drawable/$foreground" />
                <item android:left="42dp" android:gravity="left|center_vertical"
                    android:drawable="@drawable/$stock" />
            </layer-list>
        """.trimIndent()
        addResourceFile("drawable", IconResource.HEADER.named("reseam_action_bar_logo"), "xml", header.encodeToByteArray())
        return
    }

    val directory = "${config.resourceRoot}/branding/reseam/header"
    for (layout in listOf("", "ringo2_")) {
        for (theme in listOf("light", "dark")) {
            val base = "yt_${layout}wordmark_header_$theme"
            val template = bundledResource(directory, "drawable/reseam_header_$layout$theme.xml")
                .decodeToString().replace("@drawable/reseam_adaptive_foreground", "@drawable/$foreground")
            for (premium in listOf("", "premium_")) {
                val stock = "yt_$layout${premium}wordmark_header_$theme"
                if (!resources.exists("drawable", stock)) continue
                val header = if (premium.isEmpty()) template else {
                    template.replace("@drawable/$base", "@drawable/$stock")
                        .replace("android:width=\"122dp\"", "android:width=\"129dp\"")
                }
                addResourceFile("drawable", IconResource.HEADER.named("reseam_$stock"), "xml", header.encodeToByteArray())
            }
        }
    }
}

/**
 * Copies an animated-vector splash and its generated companion drawables.
 *
 * Some bundled vectors reference names such as {@code $avd_anim__0}, whose animator XML can then
 * reference additional resources such as {@code $$avd_anim__1__0}. Those names are shared by
 * multiple source icons, so traverse the complete graph and rewrite every local reference to a
 * stable, icon-specific resource name.
 */
private fun PatchRuntime.copyAnimatedVectorSplash(
    sourceDirectory: String,
    source: String,
    iconKey: String,
    useThemeVariants: Boolean,
) {
    val companionSources = linkedMapOf<String, String>()
    val visitedResources = mutableSetOf<String>()
    val pendingResources = ArrayDeque<String>().apply {
        drawableReference.findAll(source).forEach { addLast(it.groupValues[1]) }
    }

    while (pendingResources.isNotEmpty()) {
        val sourceResourceName = pendingResources.removeFirst()
        if (!visitedResources.add(sourceResourceName)) continue

        val companionSource = bundledResourceOrNull(sourceDirectory, "drawable/$sourceResourceName.xml")
            ?.decodeToString() ?: continue

        companionSources[sourceResourceName] = companionSource
        drawableReference.findAll(companionSource).forEach {
            pendingResources.addLast(it.groupValues[1])
        }
    }

    fun addSplashVariant(suffix: String, textColor: String?) {
        val variantResourceNames = companionSources.keys.mapIndexed { index, sourceResourceName ->
            sourceResourceName to IconResource.SPLASH.named("${iconKey}${suffix}_part_$index")
        }.toMap()

        // Companions are added first, so the drawables that reference them compile.
        companionSources.entries.reversed().forEach { (sourceResourceName, companionSource) ->
            addResourceFile(
                "drawable",
                variantResourceNames.getValue(sourceResourceName),
                "xml",
                rewriteDrawableReferences(companionSource, variantResourceNames, textColor).encodeToByteArray(),
            )
        }
        addResourceFile(
            "drawable",
            IconResource.SPLASH.named("$iconKey$suffix"),
            "xml",
            rewriteDrawableReferences(source, variantResourceNames, textColor).encodeToByteArray(),
        )
    }

    addSplashVariant("", null)
    if (useThemeVariants) {
        addSplashVariant("_light", SPLASH_LIGHT_TEXT_COLOR)
        addSplashVariant("_dark", SPLASH_DARK_TEXT_COLOR)
    }
}

// endregion

// region launcher and settings integration

/** A generated system splash style, with the items it sets on Android 12 and later. */
private class SystemSplashStyle(val name: String, val splashItems: Map<String, String>)

private val systemSplashStyles = RunList<SystemSplashStyle>()
private val themeSplashStyles = RunList<String>()

/**
 * Registers [styleName], a preset background style of a theme patch for the system splash screen.
 * Call from `execute` of a patch that depends on [customBrandingSplashThemePatch].
 */
fun addThemeSplashStyle(styleName: String) = themeSplashStyles.add(styleName)

/**
 * Combines Theme's concrete preset backgrounds with branding's generated splash animations.
 *
 * Android resolves the starting-window style before the app process can install its runtime color
 * overlay. A child style for every available preset keeps that background process-safe while
 * inheriting the selected branding icon attributes on Android 12 and later. Custom branding and
 * the theme patches both depend on this patch, which combines their styles once both have run,
 * so Custom branding remains usable without forcing Theme as a dependency.
 */
val customBrandingSplashThemePatch = patch {
    afterDependents {
        val themeStyles = themeSplashStyles.values.distinct().filter {
            it.startsWith(THEME_SPLASH_STYLE_PREFIX) && !it.endsWith(THEME_SPLASH_NO_ICON_SUFFIX)
        }
        systemSplashStyles.values.forEach { systemStyle ->
            themeStyles.forEach { themeStyle ->
                val themeKey = themeStyle.removePrefix(THEME_SPLASH_STYLE_PREFIX)
                val combinedStyleName = systemStyle.name + SYSTEM_SPLASH_THEME_SEPARATOR + themeKey
                // Only the extension's API 31+ path reads these styles, so they need no default configuration.
                resources.styleIn(combinedStyleName, SPLASH_STYLE_QUALIFIER, "@style/$themeStyle") {
                    systemStyle.splashItems.forEach { (name, value) -> this[name] = value }
                }
            }
        }
    }
}

/**
 * Adds the two launcher handoff paths used by custom branding.
 *
 * Normal aliases clear Android 12's starting-window artwork and forward to the main activity,
 * where the custom animation's size and timing remain controllable. System-splash aliases launch
 * the main activity directly. Since an activity alias cannot override its target activity's theme,
 * the runtime extension persists the stable generated system-splash style before the next launch.
 * The original theme remains the parent to preserve all app- and version-specific window
 * attributes.
 *
 * Each style is added to the Android 12 configuration first, so it does not start from the items
 * of the default configuration.
 */
private fun PatchRuntime.addLauncherSplashStyles(
    parent: String,
    splashDrawables: Map<String, String>,
) {
    val styleName = BrandingResource.SPLASHLESS_LAUNCHER_STYLE.resourceName

    resources.styleIn(styleName, SPLASH_STYLE_QUALIFIER, parent) {
        this["android:windowDisablePreview"] = "true"
        // Clear every artwork layer because OEM splash implementations may retain the branding
        // image or icon background even when the primary animated icon is transparent.
        arrayOf(
            "android:windowSplashScreenAnimatedIcon",
            "android:windowSplashScreenBrandingImage",
            "android:windowSplashScreenIconBackgroundColor",
        ).forEach { this[it] = "@android:color/transparent" }
        this["android:windowSplashScreenAnimationDuration"] = "0"
    }

    // Android 11 and earlier have no platform splash API. The forwarding activity is only a
    // transparent host for the custom AVD, so do not let its inherited starting window show
    // before the main activity attaches the animation in its first frame.
    resources.styleIn(styleName, "", parent) {
        this["android:windowDisablePreview"] = "true"
        this["android:windowIsTranslucent"] = "true"
        this["android:windowBackground"] = "@android:color/transparent"
        this["android:windowAnimationStyle"] = "@null"
        this["android:backgroundDimEnabled"] = "false"
    }

    splashDrawables.forEach { (iconKey, drawable) ->
        val customSplash = iconKey != STOCK_SPLASH
        val splashItems = buildMap {
            put("android:windowSplashScreenAnimatedIcon", drawable)
            put("android:windowSplashScreenBrandingImage", "@android:color/transparent")
            put("android:windowSplashScreenIconBackgroundColor", "@android:color/transparent")
            put("android:windowSplashScreenAnimationDuration", if (customSplash) "1000" else "0")
            if (customSplash) put("android:windowSplashScreenBehavior", "icon_preferred")
        }
        val systemStyle = SystemSplashStyle(systemSplashStyleName(iconKey), splashItems)

        resources.styleIn(systemStyle.name, SPLASH_STYLE_QUALIFIER, parent) {
            splashItems.forEach { (name, value) -> this[name] = value }
        }
        resources.styleIn(systemStyle.name, "", parent) { }
        systemSplashStyles.add(systemStyle)
    }
}

private fun systemSplashStyleName(iconKey: String) =
    "${BrandingResource.SYSTEM_SPLASH_STYLE.resourceName}_$iconKey"

/** Copies an optional dedicated settings icon, otherwise uses that preset's launcher at runtime. */
private fun PatchRuntime.copyRvxSettingsIcons(config: CustomBrandingConfig, icons: List<BrandingIcon>) {
    fun copy(sourceIconKey: String, targetIconKey: String) {
        val targetResourceName = IconResource.RVX_SETTINGS.named(targetIconKey)
        val source = if (sourceIconKey == reseamBrandingIcon.key) {
            bundledResourceOrNull("$RESEAM_RESOURCE_ROOT/settings", "drawable/reseam_settings_icon.xml")
        } else {
            bundledResourceOrNull(
                "${config.resourceRoot}/branding/$sourceIconKey/settings",
                "drawable/${config.settingsIconFileName}.xml",
            )
        }
        if (source == null) addRvxSettingsIconFallback(targetResourceName)
        else addResourceFile("drawable", targetResourceName, "xml", source)
    }

    copy(config.originalSettingsIconKey, "original")
    icons.forEach { icon -> copy(icon.key, icon.key) }
}

/** Adds the runtime wrapper used when a launcher is the only available branding icon. */
private fun PatchRuntime.addRvxSettingsIconFallback(resourceName: String) =
    addResourceFile("drawable", resourceName, "xml", drawableOfClass(RVX_SETTINGS_ICON_FALLBACK_DRAWABLE_CLASS))

private fun drawableOfClass(drawableClass: String) =
    """<?xml version="1.0" encoding="utf-8"?>
        <drawable xmlns:android="http://schemas.android.com/apk/res/android"
            class="$drawableClass" />
    """.trimIndent().encodeToByteArray()

/**
 * Preserves the currently selected static Music settings icon as a fallback, then replaces its
 * public resource with a drawable that resolves the in-app branding choice at inflation time.
 */
fun PatchRuntime.installDynamicRvxSettingsIcon(settingsIconFileName: String) {
    if (!resources.exists("drawable", settingsIconFileName)) return
    val drawableClass =
        $$"app.morphe.extension.shared.patches.CustomBrandingPatch$RvxSettingsIconDrawable"
    if (resources.xml("drawable", settingsIconFileName).use { it.root["class"] == drawableClass }) return

    copyResourceFile("drawable", settingsIconFileName, "morphe_rvx_settings_icon_fallback")
    addResourceFile("drawable", settingsIconFileName, "xml", drawableOfClass(drawableClass))
}

/** Installs the Cairo RVX row used by both dynamic branding and static visual-icon fallbacks. */
fun PatchRuntime.installYouTubeRvxSettingsIconLayout() {
    if (!resources.exists("drawable", "revanced_settings_key_icon")) return

    copyResourceFile("drawable", "revanced_settings_key_icon", "revanced_settings_cairo_key_icon")
    resources.editXml("drawable", "revanced_settings_cairo_key_icon") {
        findByTag("group").forEach { group ->
            group["android:scaleX"] = "0.6"
            group["android:scaleY"] = "0.6"
        }
    }

    addResourceFile(
        "drawable",
        "revanced_circle_mask",
        "xml",
        """<?xml version="1.0" encoding="utf-8"?>
            <shape xmlns:android="http://schemas.android.com/apk/res/android"
                android:shape="oval">
                <solid android:color="#00000000" />
            </shape>
        """.trimIndent().encodeToByteArray(),
    )
    resources.addId("revanced_custom_icon")
    addResourceFile(
        "layout",
        "revanced_preference_with_icon",
        "xml",
        $$"""<?xml version="1.0" encoding="utf-8"?>
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                android:orientation="horizontal"
                android:layout_width="fill_parent"
                android:layout_height="wrap_content"
                android:minHeight="54.0dp">
                <view
                    class="app.morphe.extension.youtube.patches.general.FixPreferenceIconPatch$RvxSettingsIconView"
                    android:id="@id/revanced_custom_icon"
                    android:layout_width="48dp"
                    android:layout_height="48dp"
                    android:layout_gravity="center|end"
                    android:layout_marginHorizontal="6.0dp"
                    android:contentDescription="@null"
                    android:scaleType="fitCenter"
                    android:background="@drawable/revanced_circle_mask"
                    android:clipToOutline="true"
                    android:src="@drawable/revanced_settings_cairo_key_icon" />
                <TextView
                    android:id="@android:id/title"
                    android:layout_width="fill_parent"
                    android:layout_height="wrap_content"
                    android:layout_gravity="center_vertical"
                    android:gravity="center"
                    android:textAlignment="viewStart"
                    android:textColor="?attr/ytTextPrimary"
                    android:textSize="@dimen/medium_font_size" />
            </LinearLayout>
        """.trimIndent().encodeToByteArray(),
    )

    if (!resources.exists("xml", "settings_fragment_cairo")) return
    resources.editXml("xml", "settings_fragment_cairo") {
        root.descendants()
            .filter { preferenceKey(it) == "revanced_settings_key" }
            .forEach { preference ->
                preference["android:icon"] = "@drawable/revanced_settings_cairo_key_icon"
                preference["android:layout"] = "@layout/revanced_preference_with_icon"
            }
    }
}

// endregion

// region resource helpers

/** Adds `<directory>/<name>.<extension>`, typed and qualified by its directory, such as `mipmap-xxhdpi`. */
private fun PatchRuntime.addResourceFile(directory: String, name: String, extension: String, data: ByteArray) {
    resources.addFile(
        directory.substringBefore('-'),
        name,
        "res/$directory/$name.$extension",
        data,
        directory.substringAfter('-', ""),
    )
}

private fun PatchRuntime.copyBundledResource(
    sourceDirectory: String,
    directory: String,
    sourceName: String,
    targetName: String,
) {
    bundledResourceOrNull(sourceDirectory, "$directory/$sourceName.png")?.let {
        addResourceFile(directory, targetName, "png", it)
    }
}

/** Adds resource [copy] of [type] with the compiled file of resource [source]. */
private fun PatchRuntime.copyResourceFile(type: String, source: String, copy: String) {
    val path = "res/$type/$copy.xml"
    files.write(path, requireNotNull(files.read(resources.path(type, source))))
    resources.addFile(type, copy, path)
}

/** The key of a preference, whether it is written as text or as a string resource. */
private fun PatchRuntime.preferenceKey(preference: XmlElement): String? =
    preference["android:key"]?.let { key -> resourceRef(key)?.let { resources.getString(it) } ?: key }


/** [normalizeNotificationIcon] on vector XML text, or null when the drawable is left intact. */
private fun normalizedNotificationIcon(xml: ByteArray): ByteArray? {
    val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.inputStream())
    if (!normalizeNotificationIcon(document)) return null
    return StringWriter().also {
        TransformerFactory.newInstance().newTransformer().transform(DOMSource(document), StreamResult(it))
    }.toString().encodeToByteArray()
}

private fun PatchRuntime.findOriginalAppName(config: CustomBrandingConfig): String =
    config.applicationNameKeys.firstNotNullOfOrNull { key ->
        resources.getString(key)?.takeIf { it.isNotBlank() && !it.startsWith("@string/") }
    } ?: config.originalNameFallback

private fun PatchRuntime.addBrandingResources(
    config: CustomBrandingConfig,
    originalName: String,
    customName: String?,
    defaultIcon: String,
    iconEntries: List<BrandingIcon>,
    splashChoices: List<Choice>,
    aliasPrefix: String,
) {
    val nameLabels = nameLabels(config, customName)

    resources.addString(BrandingResource.ORIGINAL_APP_NAME.resourceName, originalName)
    // Keep the generated defaults aligned with YouTubeSharedSettings. A value equal to a
    // Setting's default is intentionally removed from SharedPreferences, so these defaults
    // must not be a different, patch-time-only value or the next launch would undo the user's
    // selection.
    resources.addString(BrandingResource.CUSTOM_APP_NAME.resourceName, customName ?: originalName)
    resources.addString(BrandingResource.DEFAULT_ICON.resourceName, defaultIcon)
    resources.addString(BrandingResource.DEFAULT_NAME_INDEX.resourceName, defaultNameIndex(config, customName).toString())
    resources.addString(BrandingResource.MAIN_ACTIVITY.resourceName, config.mainActivityName)
    resources.addString(BrandingResource.ORIGINAL_LAUNCHER.resourceName, config.originalLauncherIconName)
    if (aliasPrefix.isNotEmpty()) resources.addString(BrandingResource.ALIAS_KEY_PREFIX.resourceName, aliasPrefix)
    if (config.useSplashlessLauncherActivity) {
        resources.addString(BrandingResource.USES_SPLASHLESS_LAUNCHER.resourceName, "true")
    }
    config.applicationNameKeys.forEach { key -> resources.addString(key, originalName) }

    resources.setStringArray("morphe_custom_branding_name_entries", nameLabels)
    resources.setStringArray("morphe_custom_branding_icon_entries", iconEntries.map { it.label })
    resources.setStringArray("morphe_custom_branding_icon_entry_values", iconEntries.map { it.key })
    resources.setStringArray("morphe_custom_branding_splash_icon_entry_values", splashChoices.map { it.value })
}

private fun iconResourceName(
    config: CustomBrandingConfig,
    icon: BrandingIcon,
) = if (icon.hasLauncherResource) {
    IconResource.LAUNCHER.named(icon.key)
} else {
    config.originalLauncherIconName
}

private fun nameResourceName(index: Int, originalName: String, labels: List<String>) =
    if (index == 1) originalName else labels[index - 1]

// endregion
