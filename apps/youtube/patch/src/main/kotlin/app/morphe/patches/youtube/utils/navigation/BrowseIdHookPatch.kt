/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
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
import app.reseam.patch.PointTarget
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.typeRef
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
 * Calls the extension method with the browse fragment and its browse id, every time the fragment is handed the
 * endpoint of the page it shows, including a page that is returned to and served from cache.
 *
 * @param hook Static extension method `(Ljava/lang/Object;Ljava/lang/String;)V`. The id can be null.
 */
fun addBrowsePageHook(hook: ExtMethod) =
    browseEndpointStore.after { call(hook, thisObject, call(browseIdMethod, param(0))) }

/**
 * Calls the extension methods with the browse fragment when it starts to create its view, and with the view it
 * returns from every return. The fragment is passed first because its register can be reused before the return.
 *
 * @param creating Static extension method `(Ljava/lang/Object;)V`.
 * @param created Static extension method `(Landroid/view/View;)V`. The view can be null.
 */
fun addBrowseViewHook(creating: ExtMethod, created: ExtMethod) {
    BrowseFragmentOnCreateViewFingerprint.before { call(creating, thisObject) }
    BrowseFragmentOnCreateViewFingerprint.after { call(created, result) }
}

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

// region Subscriptions rail

/**
 * Calls [hook] with the rail of the parent pane and the browse id of the page that owns it. This happens right
 * after the browse fragment creates the rail and right before each call that binds the rail, so the rail has the
 * page of its fragment before it is bound and sized, even when the fragment keeps the rail and shows another page
 * with it. The rail is passed as it is, so every rail has its own page.
 *
 * @param railType Type of the rail class, which is created and bound by the browse fragment in a single method.
 * @param hook Static extension method `(Ljava/lang/Object;Ljava/lang/String;)V`. The id can be null.
 * @return false if the rail is not created in exactly one method of the browse fragment, which is not changed.
 */
fun PatchRuntime.addBrowseRailOwnerHook(railType: String, hook: ExtMethod): Boolean {
    val createRail = methods("Browse fragment rail creation") {
        inClass(klass(BrowseFragmentOnCreateViewFingerprint.owner))
        custom {
            !AccessFlags.STATIC.isSet(info.accessFlags.toInt()) &&
                    instructions.any { it.opcode == Opcode.NEW_INSTANCE && it.typeRef == railType }
        }
    }.all.singleOrNull() ?: return false
    val construct = createRail.points {
        invokeDirect { owner(railType); name("<init>") }
    }.all.singleOrNull() ?: return false
    val binds = createRail.points { invokeVirtual { owner(railType) } }.all

    construct.captureArgumentAs("rail", 0).after {
        call(hook, capture("rail"), call(browseIdMethod, thisObject.field(browseEndpointField)))
    }
    binds.forEach { bind ->
        bind.captureArgumentAs("rail", 0).before {
            call(hook, capture("rail"), call(browseIdMethod, thisObject.field(browseEndpointField)))
        }
    }
    return true
}

/**
 * The read of the stock rail width where the browse fragment takes the rail off the width of its container to size
 * its feed, which is found by [planBrowseRailSeedHook].
 */
class BrowseRailSeedPlan internal constructor(internal val width: PointTarget)

/**
 * Finds the read of the dimen in the browse fragment, which is the only one in the class: the resources read the
 * dimen, and the result is taken off the width of the container. Nothing is changed.
 *
 * The method that gives the rail its width reads the same dimen, but in the rail class. This read is the one that
 * sizes the feed of the fragment before the feed has a width of its own, so it needs the width of the rail too.
 *
 * @param dimenName Name of the dimen of the stock rail width.
 * @return null if the read is not found in exactly the shape above.
 */
fun PatchRuntime.planBrowseRailSeedHook(dimenName: String): BrowseRailSeedPlan? {
    val dimenId = getResourceId(ResourceType.DIMEN, dimenName)
    if (dimenId < 0) return null

    val read = methods("Browse fragment rail width read") {
        inClass(klass(BrowseFragmentOnCreateViewFingerprint.owner))
        literals(dimenId)
        custom { !AccessFlags.STATIC.isSet(info.accessFlags.toInt()) }
    }.all.singleOrNull() ?: return null
    val code = read.method.instructions
    val dimenIndex = code.indices.singleOrNull {
        code[it].opcode == Opcode.CONST && code[it].literal == dimenId
    } ?: return null

    // The dimen is read as pixels from the resources, and the result is taken off the container width.
    code.getOrNull(dimenIndex + 1)?.takeIf {
        it.opcode == Opcode.INVOKE_VIRTUAL && it.methodRef?.let { method ->
            method.definingClass == "Landroid/content/res/Resources;" && method.name == "getDimensionPixelSize"
        } == true
    } ?: return null
    val move = code.getOrNull(dimenIndex + 2)?.takeIf { it.opcode == Opcode.MOVE_RESULT } ?: return null
    code.getOrNull(dimenIndex + 3)?.takeIf {
        it.opcode == Opcode.SUB_INT_2ADDR && it.regB == move.regA
    } ?: return null

    val width = read.points { opcode(Opcode.MOVE_RESULT) }.all.singleOrNull { it.index == dimenIndex + 2 }
        ?: return null
    return BrowseRailSeedPlan(width)
}

/**
 * Gives the stock rail width that the browse fragment takes off its container width to [hook], with the browse
 * id of the fragment, and takes the width that the hook returns instead.
 *
 * @param plan The read found by [planBrowseRailSeedHook].
 * @param hook Static extension method `(ILjava/lang/String;)I`. The id can be null.
 */
fun addBrowseRailSeedHook(plan: BrowseRailSeedPlan, hook: ExtMethod) =
    plan.width.captureAs("width", "I").after {
        val browseId = call(browseIdMethod, thisObject.field(browseEndpointField))
        capture("width").assign(call(hook, capture("width"), browseId))
    }

// endregion

internal val browseIdHookPatch = patch {
    dependsOn(sharedExtensionPatch, morpheOrderPatch)

    execute {
        listOf(browseIdMethod, browseEndpointSetter, SearchResultsFragmentOnCreateViewFingerprint).forEach { it.method }
        browseEndpointStore.index
    }
}
