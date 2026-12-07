// Modified by lavinhoque33, 2026-12-03
// Modified by lavinhoque33, 2026-12-04.

package app.morphe.patches.youtube.general.downloads

import app.morphe.extension.youtube.patches.general.offline.bindings.OfflineScreens
import app.morphe.extension.youtube.patches.general.offline.bindings.OfflineServiceHooks
import app.morphe.extension.youtube.settings.GeneralOverrideButtonsSettings
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.invoke
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.section

internal const val START_NOT_STICKY = 2
private const val BUNDLE = "Landroid/os/Bundle;"
private const val STATE_CALLBACK = "(${BUNDLE})V"
private val licenseOnCreate = method("LicenseActivity.onCreate") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    name("onCreate")
    params(BUNDLE)
    returns("V")
    custom { owner == "Lcom/google/android/libraries/social/licenses/LicenseActivity;" }
}

/** Keep YouTube's stock mediaPlayback service lifecycle; intercept only fork intent actions. */
internal val offlinePlaybackServicePatch = patch {
    dependsOn(sharedExtensionPatch)

    execute {
        val onCreate = backgroundPlayerServiceOnCreateFingerprint.single()
        onCreate.point {
            invoke(Opcode.INVOKE_SUPER, Opcode.INVOKE_SUPER_RANGE) { name("onCreate"); params(); returns("V") }
        }.after { OfflineServiceHooks.onPlaybackServiceCreate(thisObject) }
        backgroundPlayerServiceOnStartCommandFingerprint.single().before {
            whenTrue(OfflineServiceHooks.onPlaybackServiceStartCommand(thisObject, param(0), param(2))) {
                returnValue(int(START_NOT_STICKY))
            }
        }
        backgroundPlayerServiceOnBindFingerprint.single().before { OfflineServiceHooks.onPlaybackServiceBind(thisObject) }
        backgroundPlayerServiceOnTaskRemovedFingerprint.single().before {
            OfflineServiceHooks.onPlaybackServiceTaskRemoved(thisObject)
        }
        backgroundPlayerServiceOnDestroyFingerprint.single().before {
            OfflineServiceHooks.onPlaybackServiceDestroy(thisObject)
        }
    }
}

/** The offline library borrows LicenseActivity without changing ordinary software-license launches. */
internal val offlinePlayerHostPatch = patch {
    dependsOn(sharedExtensionPatch, settingsPatch, offlinePlaybackServicePatch)

    settings(youtubeSettings) {
        listOf(
            section(
                YouTubeSettingsPages.hookButtons,
                YouTubeSettingsStrings.sectionRevancedPreferenceScreenHookButtonsTitle,
                GeneralOverrideButtonsSettings.openOfflineLibrary,
            ),
        )
    }

    execute {
        onAction(GeneralOverrideButtonsSettings.openOfflineLibrary) { OfflineScreens.openLibrary(activity) }
        resources.copyResources(
            "youtube/settings", "drawable",
            "revanced_offline_aspect.xml", "revanced_offline_audio_track.xml", "revanced_offline_back.xml",
            "revanced_offline_check.xml", "revanced_offline_close.xml", "revanced_offline_closed_captions.xml",
            "revanced_offline_download.xml", "revanced_offline_next.xml", "revanced_offline_pause.xml",
            "revanced_offline_play.xml", "revanced_offline_previous.xml", "revanced_offline_repeat.xml",
            "revanced_offline_rotate.xml", "revanced_offline_search.xml", "revanced_offline_sort.xml",
            "revanced_offline_speed.xml", "revanced_offline_sponsorblock.xml", "revanced_offline_voice_over.xml",
        )

        val host = classTarget("offline player host") { licenseOnCreate.method.classDef }
        val superclass = requireNotNull(host.classDef.info.superclass)

        licenseOnCreate.before {
            whenTrue(OfflineScreens.isOfflineLaunch(thisObject)) {
                thisObject.callSuper(superclass, "onCreate", STATE_CALLBACK, param(0))
                OfflineScreens.initialize(thisObject, param(0))
                returnVoid()
            }
        }

        // The stock overrides read views that only its onCreate initializes. Keep the superclass lifecycle
        // for offline screens so Android still dispatches their saved-state callbacks and view restoration.
        for (callback in listOf("onSaveInstanceState", "onRestoreInstanceState")) {
            if (host.classDef.methods.none { it.name == callback && it.proto == STATE_CALLBACK }) continue
            host.method(callback) { params(BUNDLE); returns("V") }.before {
                whenTrue(OfflineScreens.isOfflineLaunch(thisObject)) {
                    thisObject.callSuper(superclass, callback, STATE_CALLBACK, param(0))
                    returnVoid()
                }
            }
        }

        // The platform dispatcher handles predictive Back; this supports older/opted-out hosts.
        val existingBack = host.classDef.methods.singleOrNull { it.name == "onBackPressed" && it.proto == "()V" }
        if (existingBack == null) {
            host.addMethod("onBackPressed", "()V", AccessFlags.PUBLIC) {
                whenFalse(OfflineScreens.handleBackPress(thisObject)) {
                    thisObject.callSuper(superclass, "onBackPressed", "()V")
                }
                returnVoid()
            }
        } else {
            host.method("onBackPressed") { params(); returns("V") }.before {
                whenTrue(OfflineScreens.handleBackPress(thisObject)) { returnVoid() }
            }
        }
    }
}
