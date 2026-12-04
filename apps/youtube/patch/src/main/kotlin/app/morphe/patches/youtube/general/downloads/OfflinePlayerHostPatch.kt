// Modified by lavinhoque33, 2026-12-03

package app.morphe.patches.youtube.general.downloads

import app.morphe.extension.youtube.patches.general.offline.bindings.OfflineScreens
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.method
import app.reseam.patch.patch

private const val ON_CREATE = "(Landroid/os/Bundle;)V"
private val licenseOnCreate = method("LicenseActivity.onCreate") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    name("onCreate")
    params("Landroid/os/Bundle;")
    returns("V")
    custom { owner == "Lcom/google/android/libraries/social/licenses/LicenseActivity;" }
}

/** Only the downloader borrows LicenseActivity; ordinary software-license launches remain stock. */
internal val offlinePlayerHostPatch = patch {
    dependsOn(sharedExtensionPatch)

    execute {
        val host = classTarget("offline player host") { licenseOnCreate.method.classDef }
        val superclass = requireNotNull(host.classDef.info.superclass)

        licenseOnCreate.before {
            whenTrue(OfflineScreens.isOfflineLaunch(thisObject)) {
                thisObject.callSuper(superclass, "onCreate", ON_CREATE, param(0))
                OfflineScreens.initialize(thisObject, param(0))
                returnVoid()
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
