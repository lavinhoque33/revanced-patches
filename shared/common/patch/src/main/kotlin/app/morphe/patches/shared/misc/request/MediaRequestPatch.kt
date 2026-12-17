/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/4316
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.shared.misc.request

import app.morphe.extension.shared.patches.bindings.MediaHttpHeader
import app.morphe.extension.shared.patches.bindings.MediaHttpRequest
import app.morphe.extension.shared.patches.bindings.PatchStatus
import app.morphe.extension.shared.patches.bindings.WebMediaRequest
import app.reseam.patch.ClassTarget
import app.reseam.patch.ExtMethod
import app.reseam.patch.FieldTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.fieldOfType
import app.reseam.patch.klass
import app.reseam.patch.patch

private const val ARRAY_LIST = "Ljava/util/ArrayList;"

private fun ClassTarget.addGetter(methodName: String, field: FieldTarget) =
    addMethod(methodName, "()${field.type}") { returnValue(thisObject.field(field)) }

private fun ClassTarget.addRequestCopy(
    methodName: String,
    parameters: String,
    replacementTypes: List<String>,
) = addMethod(methodName, "($parameters)${MediaHttpRequest.descriptor}") {
    val constructor = HttpRequestConstructorFingerprint
    val arguments = constructor.parameterTypes.map { type ->
        val parameter = replacementTypes.indexOf(type)
        if (parameter >= 0) param(parameter) else thisObject.field(fieldOfType(type))
    }
    returnValue(newInstance(descriptor, constructor.proto, *arguments.toTypedArray()))
}

/**
 * Since 21.46 a config of the server can make the media requests with a native implementation,
 * whose requests never reach the hooks of the app's own implementation.
 * The factory of the native one then gives none, so the app uses its own one,
 * as it does without the config. Older versions and YouTube Music do not have it.
 */
private fun useOwnMediaRequestImplementation() {
    NativeNetFetchFingerprint.all.forEach { factoryResult ->
        factoryResult.captureAs("nativeNetFetch").after { capture("nativeNetFetch").assign(nullObject) }
    }
}

/**
 * Lets the extension read the media requests that native code starts, and replace them.
 */
val mediaRequestPatch = patch {
    execute {
        useOwnMediaRequestImplementation()

        klass(HTTP_REQUEST_CLASS_TYPE).apply {
            classDef.addInterface(MediaHttpRequest.descriptor)

            addGetter("patch_getUrl", fieldOfType("Ljava/lang/String;"))
            addGetter("patch_getBody", fieldOfType("[B"))
            addRequestCopy("patch_withBody", "[B", listOf("[B"))

            if (!hasNativeMediaHeaderBridge()) return@apply
            classDef.addInterface(WebMediaRequest.descriptor)
            addGetter("patch_getHeaders", fieldOfType(ARRAY_LIST))
            addRequestCopy("patch_withBodyAndHeaders", "[B$ARRAY_LIST", listOf("[B", ARRAY_LIST))

            klass(HTTP_HEADER_CLASS_TYPE).apply {
                classDef.addInterface(MediaHttpHeader.descriptor)
                addGetter("patch_getName", HttpHeaderConstructorFingerprintMatch0.field())
            }
        }
    }
}

/** A body-only request override remains available on versions without the headers bridge. */
fun hasNativeMediaRequestHook() = runCatching { NetFetchStartFetchTaskFingerprint.method }.isSuccess

fun PatchRuntime.hasNativeMediaHeaderBridge() =
    bytecode.findClass(HTTP_HEADER_CLASS_TYPE) != null &&
        HttpHeaderConstructorFingerprints.all.size == 1 &&
        ARRAY_LIST in HttpRequestConstructorFingerprint.parameterTypes &&
        klass(HTTP_REQUEST_CLASS_TYPE).classDef.fields.count { it.fieldType == ARRAY_LIST } == 1

internal fun PatchRuntime.enableMobileWebMediaBridge() {
    if (hasNativeMediaHeaderBridge()) PatchStatus.MobileWebMediaRequest.target.alwaysReturn(true)
}

/**
 * Calls the extension when native code starts a media request.
 *
 * @param hook Static method that takes the request and the callbacks of the request.
 * @param replacesRequest If the method returns the request to start instead,
 *                        which can be a copy made by the extension.
 */
fun hookMediaRequest(hook: ExtMethod, replacesRequest: Boolean = false) =
    NetFetchStartFetchTaskFingerprint.before {
        if (replacesRequest) {
            param(0).assign(call(hook, param(0), param(1)).cast(HTTP_REQUEST_CLASS_TYPE))
        } else {
            call(hook, param(0), param(1))
        }
    }

/**
 * Calls the extension with each chunk of a media response, before native code reads it.
 *
 * @param hook Static method that takes the callbacks of the request and the chunk.
 */
internal fun hookMediaResponseChunk(hook: ExtMethod) =
    NetFetchResponseChunkFingerprint.before { call(hook, thisObject, param(0)) }
