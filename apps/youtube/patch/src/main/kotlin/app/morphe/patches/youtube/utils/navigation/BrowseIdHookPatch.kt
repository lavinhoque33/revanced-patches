/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.navigation

import app.morphe.patches.shared.addInMorpheOrder
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.morpheOrderPatch
import app.morphe.patches.shared.paramsLike
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.reseam.patch.ExtMethod
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.patch
import app.reseam.patch.point

private val browseEndpointField = BrowseFragmentOnCreateViewFingerprintMatch1.field("browseEndpointField")

// Browse data is an extension of the endpoint, and reading it starts with that field.
private val browseDataExtensionField = BrowseFragmentOnCreateViewFingerprintMatch1
    .next { opcode(Opcode.SGET_OBJECT) }
    .field("browseDataExtensionField")

// Matches two 100% identical methods in the same class, either method works here.
private val browseIdMethod = method("browseIdMethod") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
    returns("Ljava/lang/String;")
    params(browseEndpointField.type)
    accesses {
        owner(browseDataExtensionField.owner)
        name(browseDataExtensionField.name)
        type(browseDataExtensionField.type)
    }
    first()
}

// The fragment is handed the endpoint of every page it shows, including a page that
// is returned to and served from cache, which makes no browse request to read.
private val browseEndpointSetter = method("browseEndpointSetter") {
    inClass(classTarget("browseFragmentClass") { BrowseFragmentOnCreateViewFingerprint.method.classDef })
    returns("V")
    params(browseEndpointField.type)
    accesses {
        owner(browseEndpointField.owner)
        name(browseEndpointField.name)
        type(browseEndpointField.type)
    }
}

private val browseEndpointStore = browseEndpointSetter.point {
    opcode(Opcode.IPUT_OBJECT)
    field {
        owner(browseEndpointField.owner)
        name(browseEndpointField.name)
        type(browseEndpointField.type)
    }
}

/**
 * Calls the extension method with the browse id of every browse page that is shown, including
 * a page that is returned to and served from cache. Channel pages use the channel id as browse id.
 *
 * @param hook Static extension method with a single String parameter, which can be null.
 */
fun addBrowseIdHook(hook: ExtMethod) =
    browseEndpointStore.after { call(hook, call(browseIdMethod, param(0))) }

/**
 * Calls the extension method when the search feed is shown. It is not a browse page,
 * so returning to it from a browse page does not call the hooks of [addBrowseIdHook].
 *
 * @param hook Static extension method with no parameters.
 */
fun addSearchResultsHook(hook: ExtMethod) =
    addInMorpheOrder(SearchResultsFragmentOnCreateViewFingerprint, hook) {
        SearchResultsFragmentOnCreateViewFingerprint.before { call(hook) }
    }

/** Publishes only the visible main pane, not endpoints written by a departing fragment. */
internal fun PatchRuntime.addBrowsePaneHooks(activePane: ExtMethod, endpointChanged: ExtMethod): Boolean {
    val replace = methods("Main pane fragment replacement") {
        returns("V")
        paramsLike("I", "L", "Ljava/lang/String;")
        strings("Must use non-zero containerViewId")
    }.all.singleOrNull() ?: return false
    val fragment = replace.parameterTypes[1]
    val fragmentClass = klass(fragment)
    val createView = methods("Restored fragment view creation") {
        inClass(fragmentClass)
        returns("V")
        params("Landroid/view/LayoutInflater;", "Landroid/view/ViewGroup;", "Landroid/os/Bundle;")
        strings("Called getViewLifecycleOwner() but onCreateView() returned null")
    }.all.singleOrNull() ?: return false
    val setArguments = methods("Fragment arguments setter") {
        inClass(fragmentClass)
        returns("V")
        params("Landroid/os/Bundle;")
        strings("Fragment already added and state has been saved")
    }.all.singleOrNull() ?: return false
    val argumentField = setArguments.points {
        opcode(Opcode.IPUT_OBJECT)
        field { owner(fragment); type("Landroid/os/Bundle;") }
    }.all.singleOrNull()?.field() ?: return false
    val launchEndpoint = methods("Main pane launch endpoint reader") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
        returns(browseEndpointField.type)
        params("Landroid/os/Bundle;")
        strings("navigation_endpoint")
    }.all.singleOrNull() ?: return false
    val container = getResourceId(ResourceType.ID, "pane_fragment_container").toInt()
    if (container == -1) return false

    val browse = BrowseFragmentOnCreateViewFingerprint.owner
    val browseClass = klass(browse)
    val browseId = browseClass.addMethod("patch_readChannelNamesBrowseId", "()Ljava/lang/String;") {
        val id = call(browseIdMethod, thisObject.field(browseEndpointField))
        whenNotNull(id) {
            whenFalse(id.callVirtual("Ljava/lang/String;", "isEmpty", "()Z")) { returnValue(id) }
        }
        val arguments = thisObject.field(argumentField)
        whenNotNull(arguments) {
            returnValue(call(browseIdMethod, call(launchEndpoint, arguments)))
        }
        returnNull()
    }
    val notify = fragmentClass.addMethod("patch_activateChannelNamesPane", "(IZ)V") {
        whenEqual(param(0), int(container)) {
            whenInstanceOf(thisObject, browse) {
                val active = thisObject.cast(browse)
                call(activePane, active, active.call(browseId), param(1))
            } otherwise {
                call(activePane, nullObject, nullObject, param(1))
            }
        }
        returnVoid()
    }
    replace.before { param(1).call(notify, param(0), bool(false)) }
    createView.before {
        val parent = param(1)
        whenNotNull(parent) {
            thisObject.call(notify, parent.callVirtual("Landroid/view/View;", "getId", "()I"), bool(true))
        }
    }
    val endpointOwner = browseEndpointSetter.reserveLocal("activeBrowsePane", browse)
    browseEndpointSetter.before { local(endpointOwner).assign(thisObject) }
    browseEndpointStore.after {
        val active = local(endpointOwner)
        call(endpointChanged, active, active.call(browseId))
    }
    return true
}

internal val browseIdHookPatch = patch {
    dependsOn(sharedExtensionPatch, morpheOrderPatch)

    execute {
        listOf(browseIdMethod, browseEndpointSetter, SearchResultsFragmentOnCreateViewFingerprint).forEach { it.method }
        browseEndpointStore.index
    }
}
