/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-03
 */

package app.morphe.patches.music.general.settingsshortcut

import app.morphe.extension.music.patches.general.bindings.SettingsShortcutBridge
import app.morphe.extension.music.patches.general.bindings.SettingsShortcutPatch
import app.morphe.patches.music.navigation.components.ThemeMapConstructorFingerprint
import app.morphe.patches.music.navigation.components.ThemeMapHelperFingerprint
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.patch.PatchList.SETTINGS_SHORTCUT
import app.morphe.patches.music.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.reseam.patch.ClassTarget
import app.reseam.patch.FieldTarget
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.enumConstant
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methodTarget
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point

private const val VIEW = "Landroid/view/View;"

/** The toolbar view that holds the avatar of the account. The shortcut is added beside it. */
private val AvatarActionViewFingerprint = method("AvatarActionViewFingerprint") {
    inClass(klass("com.google.android.apps.youtube.music.ui.avatarmenu.AvatarActionProvider"))
    returns(VIEW)
    params()
    literals(getResourceId(ResourceType.LAYOUT, "avatar_menu_button"))
}

/** The icon types of the app. Their enum holds both the Samples tab and the settings gear. */
private val IconTypeEnum = klass("IconTypeEnum") {
    enumConstants("TAB_SAMPLES", "SETTINGS")
}

private val rows = SettingsRows()

@Suppress("unused")
val settingsShortcutPatch = patch(SETTINGS_SHORTCUT.title) {
    description(SETTINGS_SHORTCUT.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    dependsOn(settingsPatch, sharedResourceIdPatch)

    settings(musicSettings) { rows.sections() }

    execute {
        val avatarReturn = runCatching {
            AvatarActionViewFingerprint.point { literal(getResourceId(ResourceType.LAYOUT, "avatar_menu_button")) }
                .next { opcode(Opcode.RETURN_OBJECT) }
                .also { it.index }
        }.getOrElse {
            log.warn("Settings shortcut: this Music version has no supported avatar toolbar hook; skipping.")
            return@execute
        }

        resources.copyResources(
            "music/settings",
            "drawable",
            "revanced_toolbar_settings_shortcut_icon.xml",
            "revanced_toolbar_settings_shortcut_icon_bold.xml",
        )

        avatarReturn.captureAs("avatar", VIEW).before {
            capture("avatar").assign(SettingsShortcutPatch.addShortcut(capture("avatar")))
        }

        installIconResolver()

        rows.addSwitchPreference(CategoryType.GENERAL, "revanced_settings_shortcut")

        SETTINGS_SHORTCUT.markIncluded()
    }
}

private class IconTheme(val theme: ClassTarget, val lookup: MethodTarget, val settingsIcon: FieldTarget)

/**
 * Lets the extension ask the theme class of the app for the drawable of its settings icon. The app decides there,
 * at the time it draws, whether a screen uses the regular or the thicker icon style, so the shortcut can always
 * match the icons around it.
 *
 * Leaves the app alone, and the gear with its regular icon, when the theme class or its lookup cannot be found.
 */
private fun PatchRuntime.installIconResolver() {
    val iconTheme = runCatching { resolveIconTheme() }.getOrElse {
        log.info("Settings shortcut: the gear keeps its regular icon, ${it.message}")
        return
    }

    SettingsShortcutBridge.appGearIconId.implement {
        returnValue(param(0).cast(iconTheme.theme.descriptor).call(iconTheme.lookup, staticField(iconTheme.settingsIcon)))
    }

    // The theme class is created long before any toolbar is built.
    iconTheme.theme.methods("icon theme constructors") { name("<init>") }.forEach {
        point { opcode(Opcode.RETURN_VOID) }.before { SettingsShortcutPatch.onIconResolverCreated(thisObject) }
    }
}

/**
 * The theme class of the app holds the drawable of every icon type. It is the one class whose code refers to both
 * the Samples and the YouTube Music outline drawables: the constructor of the class in Music 9.15 and older, and
 * a private method that the constructor calls in 9.40.
 */
private fun PatchRuntime.resolveIconTheme(): IconTheme {
    val settingsIcon = IconTypeEnum.enumConstant("SETTINGS")
    val theme = classTarget("icon theme class") {
        (ThemeMapConstructorFingerprint.all.singleOrNull() ?: ThemeMapHelperFingerprint).method.classDef
    }
    val lookup = methodTarget("icon drawable lookup") { drawableLookup(theme, IconTypeEnum) }

    // Resolve everything before the app is changed.
    settingsIcon.name
    lookup.name

    return IconTheme(theme, lookup, settingsIcon)
}

/**
 * The public method of the class that returns the drawable of an icon type: the implementation of the one method
 * of the icon lookup interface the class implements. The other `(IconType)I` method of the class maps icons to labels.
 */
private fun PatchRuntime.drawableLookup(theme: ClassTarget, iconType: ClassTarget): Method {
    val themeClass = theme.classDef
    val declared = themeClass.interfaces.firstNotNullOfOrNull { name ->
        bytecode.findClass(name)?.methods?.singleOrNull { it.takesIconType(iconType.descriptor) }
    } ?: error("the theme class has no drawable lookup.")

    return themeClass.methods.single {
        it.name == declared.name && it.takesIconType(iconType.descriptor) && !it.isStatic
    }
}

private fun Method.takesIconType(iconType: String) = parameterTypes == listOf(iconType) && returnType == "I"
