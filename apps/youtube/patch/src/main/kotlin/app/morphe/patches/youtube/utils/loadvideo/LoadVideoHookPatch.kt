/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 * See NOTICE for the GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.loadvideo

import app.morphe.extension.youtube.patches.bindings.LoadVideoPatch
import app.morphe.patches.shared.paramsLike
import app.morphe.patches.youtube.interaction.reload.MiniAppOpenYtContentCommandEndpointFingerprint
import app.morphe.patches.youtube.interaction.reload.MiniAppOpenYtContentCommandEndpointFingerprintMatch2
import app.morphe.patches.youtube.interaction.reload.MiniAppOpenYtContentCommandEndpointFingerprint2139Match8
import app.morphe.patches.youtube.interaction.reload.backButtonKeepsActivityPatch
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_21_05_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.methodRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch

private const val PACKAGE = "Lapp/morphe/extension/youtube/patches/LoadVideoPatch"
private const val PLAYER = "$PACKAGE\$PlayerInterface;"
private const val ACTIVITY = "$PACKAGE\$MainActivityInterface;"
private const val INTENT = "Landroid/content/Intent;"
private const val PARCELABLE = "Landroid/os/Parcelable;"
private const val MAIN_ACTIVITY = "Lcom/google/android/apps/youtube/app/watchwhile/MainActivity;"

private val intentParcelable = method("load new video from intent") {
    flags(AccessFlags.PUBLIC or AccessFlags.STATIC or AccessFlags.FINAL)
    params(INTENT)
    paramsLike(INTENT)
    strings("android.intent.extra.inventory_identifier", "http", "vnd.youtube", "No video id in the Uri: ")
}

internal val loadVideoHookPatch = patch {
    dependsOn(sharedExtensionPatch, versionCheckPatch, backButtonKeepsActivityPatch)
    execute {
        if (!is_21_05_or_greater) return@execute
        val dismiss = if (MiniAppOpenYtContentCommandEndpointFingerprint.all.isNotEmpty()) {
            MiniAppOpenYtContentCommandEndpointFingerprintMatch2
        } else {
            MiniAppOpenYtContentCommandEndpointFingerprint2139Match8
        }.instruction.methodRef!!
        val player = klass(dismiss.definingClass)
        val factory = intentParcelable.method
        player.classDef.addInterface(PLAYER)
        player.addMethod("patch_getIntentParcelable", "($INTENT)$PARCELABLE") {
            returnValue(callStatic(factory.definingClass, factory.name, "($INTENT)${factory.returnType}", param(0)))
        }
        player.method("<init>").after { LoadVideoPatch.initialize(thisObject) }

        klass(MAIN_ACTIVITY).let { activity ->
            activity.classDef.addInterface(ACTIVITY)
            activity.addMethod("patch_onNewIntent", "($INTENT)V") {
                thisObject.callVirtual(MAIN_ACTIVITY, "onNewIntent", "($INTENT)V", param(0))
                returnVoid()
            }
        }
    }
}
