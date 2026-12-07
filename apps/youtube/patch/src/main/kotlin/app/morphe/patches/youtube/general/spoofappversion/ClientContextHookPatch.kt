/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.general.spoofappversion

import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.messageLiteBuilderGetter
import app.morphe.patches.shared.spoof.guide.BuildClientContextBodyFingerprintMatch1
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.reseam.patch.CodeScope
import app.reseam.patch.ExtMethod
import app.reseam.patch.FieldTarget
import app.reseam.patch.MethodTarget
import app.reseam.patch.MethodsTarget
import app.reseam.patch.RunList
import app.reseam.patch.ValueRef
import app.reseam.patch.after
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.methods
import app.reseam.patch.patch

internal enum class Endpoint(
    vararg val parentFingerprints: MethodsTarget,
) {
    GET_WATCH(
        GetWatchEndpointConstructorPrimaryFingerprint,
        GetWatchEndpointConstructorSecondaryFingerprint,
    ),
    NEXT(NextEndpointParentFingerprint),
    REEL(
        ReelCreateItemsEndpointConstructorFingerprint,
        ReelItemWatchEndpointConstructorFingerprint,
        ReelWatchSequenceEndpointConstructorFingerprint,
    ),

    /**
     * Shorts feed requests only. Unlike [REEL] it leaves out "reel/create_reel_items",
     * which is the Shorts upload request and not part of the feed.
     */
    REEL_FEED(
        ReelItemWatchEndpointConstructorFingerprint,
        ReelWatchSequenceEndpointConstructorFingerprint,
    ),
}

/** Changes the [context] of a request, whose [clientInfo] is not null. */
internal typealias ClientContextEdit = CodeScope.(context: ValueRef, clientInfo: ValueRef) -> Unit

internal class ClientContextHook(val endpoint: Endpoint, val edit: ClientContextEdit)

private val clientContextHooks = RunList<ClientContextHook>()

private val clientInfoField = BuildDummyClientContextBodyFingerprintMatch3.field("clientInfoField")
private val clientVersionField = BuildDummyClientContextBodyFingerprintMatch2.field("clientVersionField")
private val messageLiteBuilderField = BuildDummyClientContextBodyFingerprintMatch0.field("messageLiteBuilderField")
private val messageLiteBuilderMethod =
    messageLiteBuilderGetter("messageLiteBuilderMethod", BuildDummyClientContextBodyFingerprintMatch0.field())
private val osNameField = BuildClientContextBodyFingerprintMatch1.field("osNameField")

/**
 * The hooks of every request body, in the order of [Endpoint.entries] and then of their registration.
 *
 * Endpoints share request body classes, and a request body gets one hook with the edits of all its endpoints,
 * because hooking a method twice would only stack the same code twice. An edit of a later endpoint reads
 * what the earlier ones wrote, such as the OS name that the Shorts incognito hook puts back.
 */
internal fun requestBodyHooks(hooks: Collection<ClientContextHook>): Map<MethodsTarget, List<ClientContextHook>> {
    val hooksByParent = LinkedHashMap<MethodsTarget, MutableList<ClientContextHook>>()

    Endpoint.entries.forEach { endpoint ->
        val endpointHooks = hooks.filter { it.endpoint == endpoint }
        if (endpointHooks.isEmpty()) return@forEach

        endpoint.parentFingerprints.forEach { parentFingerprint ->
            hooksByParent.getOrPut(parentFingerprint) { mutableListOf() }.addAll(endpointHooks)
        }
    }

    return hooksByParent
}

/** The request body method of the endpoint class that [parent], a constructor of it, belongs to. */
private fun requestBodyMethods(parent: MethodTarget) =
    classTarget("$parent class") { parent.method.classDef }.methods("$parent request body") {
        exactFlags(AccessFlags.PROTECTED or AccessFlags.FINAL)
        returns("V")
        params()
    }

/**
 * Provides endpoint-specific hooks for fields shared by InnerTube request bodies.
 *
 * Shorts use their own OS-name hook so a whitelisted regular channel cannot enable Shorts feed ads.
 * The version hook also selects the modern Shorts overlay on YouTube 21.05 and newer.
 */
internal val clientContextHookPatch = patch {
    dependsOn(sharedExtensionPatch, versionCheckPatch)

    afterDependents {
        requestBodyHooks(clientContextHooks.values).forEach { (parentFingerprint, hooks) ->
            // YouTube 21.39 removed the "reel/create_reel_items"
            // endpoint class, so a parent that no longer matches is skipped instead of failing.
            // The app no longer sends that request, and the remaining Shorts endpoints are still hooked.
            parentFingerprint.all.forEach { parent ->
                requestBodyMethods(parent).single().after {
                    val context = thisObject.call(messageLiteBuilderMethod)
                        .field(messageLiteBuilderField)
                        .cast(clientInfoField.owner)
                    val clientInfo = context.field(clientInfoField)
                    whenNotNull(clientInfo) {
                        hooks.forEach { it.edit(this, context, clientInfo) }
                    }
                }
            }
        }
    }
}

/**
 * Whether every parent class of the endpoint exists and has the request body method that gets the hook.
 * Lets a patch skip its hook with a warning, instead of failing the whole patching run when the hooks are added.
 */
internal fun canHookRequestBodies(endpoint: Endpoint) = endpoint.parentFingerprints.all { parentFingerprint ->
    val parents = parentFingerprint.all

    parents.isNotEmpty() && parents.all { requestBodyMethods(it).all.size == 1 }
}

/** The incognito flag of the user info of the context, and the context field that holds the user info. */
internal class UserIncognitoFields(val incognito: FieldTarget, val userInfo: FieldTarget)

/**
 * Finds the fields that [addUserIncognitoHook] reads and writes.
 *
 * @return null when the app code that builds the user info is not found exactly once.
 */
internal fun resolveUserIncognitoFields(): UserIncognitoFields? = runCatching {
    val userInfoWrite = userInfoWrites(clientInfoField.owner).singleOrNull() ?: return@runCatching null
    val incognitoWrite = userInfoWrite.method.incognitoFlagWrite()
    check(incognitoWrite.index < userInfoWrite.index) { "The incognito flag is written after the user info" }

    UserIncognitoFields(
        incognito = incognitoWrite.field("incognito flag"),
        userInfo = userInfoWrite.field("user info"),
    ).also {
        // Resolve the fields here, so that a failure is caught here.
        it.incognito.type
        it.userInfo.type
    }
}.getOrNull()

internal fun addClientVersionHook(endpoint: Endpoint, hook: ExtMethod) =
    clientContextHooks.add(ClientContextHook(endpoint) { _, clientInfo ->
        clientInfo.set(clientVersionField, call(hook, clientInfo.field(clientVersionField)))
    })

internal fun addOSNameHook(endpoint: Endpoint, hook: ExtMethod) =
    clientContextHooks.add(ClientContextHook(endpoint) { _, clientInfo ->
        clientInfo.set(osNameField, call(hook, clientInfo.field(osNameField)))
    })

/**
 * A copy of [message] that [edit] changed. The app shares its message objects between requests,
 * so a message is never changed in place.
 *
 * @param type The type of the message, which [edit] gets it as.
 */
private fun CodeScope.editedCopy(message: ValueRef, type: String, edit: (ValueRef) -> Unit): ValueRef {
    val builderClass = messageLiteBuilderField.owner
    val messageLiteClass = messageLiteBuilderField.type

    val builder = message.callVirtual(messageLiteClass, "toBuilder", "()$builderClass")
    builder.callVirtual(builderClass, "copyOnWrite", "()V")
    edit(builder.field(messageLiteBuilderField).cast(type))

    return builder.callVirtual(builderClass, "build", "()$messageLiteClass").cast(type)
}

/**
 * Sends the OS name that [hook] returns, on a copy of the client info, and only when it is another string
 * than the current one.
 */
private fun CodeScope.restoreOsName(context: ValueRef, clientInfo: ValueRef, hook: ExtMethod) {
    val osName = clientInfo.field(osNameField)
    val restoredOsName = call(hook, osName)

    whenNotEqual(osName, restoredOsName) {
        val restoredClientInfo = editedCopy(clientInfo, clientInfoField.type) { it.set(osNameField, restoredOsName) }
        context.set(clientInfoField, restoredClientInfo)
    }
}

/**
 * Overrides the incognito flag of the user info of the context, and restores the OS name of its client info
 * when the flag is changed. Requests that keep their flag keep their client info.
 *
 * The user info is copied before the flag changes, because the app reuses the same user info object
 * for requests of other endpoints.
 *
 * @param incognito Method that takes the incognito flag and returns the flag to send.
 * @param restoreOsName Method that takes the OS name and returns the OS name to send.
 *                      It must return the same string it gets when the OS name stays.
 */
internal fun addUserIncognitoHook(fields: UserIncognitoFields, incognito: ExtMethod, restoreOsName: ExtMethod) {
    clientContextHooks.add(ClientContextHook(Endpoint.REEL_FEED) { context, clientInfo ->
        val userInfo = context.field(fields.userInfo)

        whenNotNull(userInfo) {
            val flag = userInfo.field(fields.incognito)
            val sentFlag = call(incognito, flag)

            whenNotEqual(flag, sentFlag) {
                val sentUserInfo = editedCopy(userInfo, fields.userInfo.type) { it.set(fields.incognito, sentFlag) }
                context.set(fields.userInfo, sentUserInfo)

                restoreOsName(context, clientInfo, restoreOsName)
            }
        }
    })
}
