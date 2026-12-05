/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.layout.theme

import app.morphe.extension.music.patches.utils.bindings.MusicLightTheme
import app.morphe.patches.shared.mainactivity.mainActivityClass
import app.reseam.patch.PatchRuntime
import app.reseam.patch.before
import app.reseam.patch.method
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.klass
import app.reseam.patch.addMethod

private const val CONTEXT = "Landroid/content/Context;"
private const val ATTACH_NAME = "attachBaseContext"
private const val ATTACH_PROTO = "($CONTEXT)V"
private const val APPLICATION = "Lcom/google/android/apps/youtube/music/application/YouTubeMusicTikTokRoot_Application;"
private const val SETTINGS = "Lcom/google/android/apps/youtube/music/settings/SettingsCompatActivity;"
private const val GOOGLE_API = "Lcom/google/android/gms/common/api/GoogleApiActivity;"

internal fun PatchRuntime.installMusicLightThemeAttachHooks() {
    val application = checkNotNull(bytecode.findClass(APPLICATION)) { "Music Application class missing" }
    // TikTok's generated application base declares the final attach method.
    val attachOwner = generateSequence(application) { it.superclass?.let(bytecode::findClass) }
        .firstOrNull { owner -> owner.virtualMethods.any { it.name == ATTACH_NAME && it.proto == ATTACH_PROTO } }
    installAttachHook(attachOwner ?: application)
    installAttachHook(mainActivityClass.classDef)
    for (descriptor in listOf(SETTINGS, GOOGLE_API)) {
        bytecode.findClass(descriptor)?.let(::installAttachHook)
    }
}

private fun installAttachHook(owner: DexClass) {
    val attach = owner.virtualMethods.singleOrNull { it.name == ATTACH_NAME && it.proto == ATTACH_PROTO }
    if (attach != null) {
        klass(owner.descriptor).method(ATTACH_NAME) { params(CONTEXT) }.before {
            param(0).assign(MusicLightTheme.wrapBaseContext(param(0)))
        }
        return
    }
    val parent = checkNotNull(owner.superclass)
    klass(owner.descriptor).addMethod(ATTACH_NAME, ATTACH_PROTO, AccessFlags.PROTECTED) {
        thisObject.callSuper(parent, ATTACH_NAME, ATTACH_PROTO, MusicLightTheme.wrapBaseContext(param(0)))
        returnVoid()
    }
}
