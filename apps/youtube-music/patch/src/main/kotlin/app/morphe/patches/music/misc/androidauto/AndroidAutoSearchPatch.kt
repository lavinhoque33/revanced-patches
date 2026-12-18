/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3852
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.misc.androidauto

import app.morphe.extension.music.patches.androidauto.bindings.AndroidAutoSearchPatch as Search
import app.morphe.patches.music.utils.queue.classOf
import app.morphe.patches.music.utils.queue.implementsType
import app.morphe.patches.music.utils.queue.target
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.points

private const val PREFIX = "Lapp/morphe/extension/music/patches/androidauto/AndroidAutoSearchPatch"
private const val CLIENT = "${PREFIX}\$PhoneSearchClient;"
private const val RESPONSE = "${PREFIX}\$PhoneSearchResponse;"
private const val REQUEST = "${PREFIX}\$SearchRequest;"
private const val MESSAGE = "Lcom/google/protobuf/MessageLite;"

/**
 * Send catalog and uploaded searches along the phone's network route; preserve the native local Library path.
 * The result hook sees the delivered list, so a search without matches or a failed one can fall back to the songs
 * downloaded to the device.
 */
internal fun PatchRuntime.prepareSearch(): () -> Unit {
    val describe = method("Phone search request fields") {
        returns(STRING)
        params()
        strings("query", "params", "musicSearchRequestType")
    }
    val query = describe.points {
        string("query")
        then(within = 2) { opcode(Opcode.IGET_OBJECT); field { type(STRING) } }
    }.single().field().ref
    val params = describe.points {
        string("params")
        then(within = 2) { opcode(Opcode.IGET_OBJECT); field { type(STRING) } }
    }.single().field().ref
    val submission = method("Phone search submit") {
        returns("V")
        strings("executeInnerTubeSearch", "Could not parse searchbox stats")
    }
    val requestType = describe.owner
    val calls = submission.method.instructions.mapNotNull { it.methodRef }.distinct()
    val create = calls.single { it.returnType == requestType && it.parameterTypes.isEmpty() }
    val client = klass(create.definingClass)
    val submit = calls.single { call ->
        call.returnType == "V" && call.parameterTypes.size == 3 &&
            implementsType(requestType, call.parameterTypes.first()) && client.classDef.methods.any {
                it.parameterTypes.isEmpty() && it.returnType == call.parameterTypes.last()
            }
    }
    val policyType = submit.parameterTypes.last()
    val policy = client.classDef.methods.single { it.parameterTypes.isEmpty() && it.returnType == policyType }.target()
    val sender = client.classDef.instanceFields.single { implementsType(it.fieldType, submit.definingClass) }.ref
    val senderClass = classOf(submit.definingClass)
    val converter = resolve(submit).instructions.single { it.opcode == Opcode.SGET_OBJECT }.fieldRef!!
    val submitFuture = senderClass.methods.single {
        it.returnType == FUTURE && it.parameterTypes == listOf(submit.parameterTypes.first(),
            converter.fieldType, EXECUTOR, policyType)
    }.target()

    val types = method("Phone search request enum") {
        name("<clinit>")
        strings("MUSIC_SEARCH_REQUEST_TYPE_CATALOG", "MUSIC_SEARCH_REQUEST_TYPE_UPLOADED")
    }
    val requestKind = classOf(requestType).instanceFields.single { it.fieldType == types.owner }.ref
    val catalog = types.points {
        string("MUSIC_SEARCH_REQUEST_TYPE_CATALOG")
        then(within = 12) { opcode(Opcode.SPUT_OBJECT); field { owner(types.owner) } }
    }.single().field().ref
    val uploaded = types.points {
        string("MUSIC_SEARCH_REQUEST_TYPE_UPLOADED")
        then(within = 12) { opcode(Opcode.SPUT_OBJECT); field { owner(types.owner) } }
    }.single().field().ref

    val responseDecoder = classOf(sender.fieldType).methods.single {
        it.parameterTypes == listOf(MESSAGE) && it.returnType == OBJECT
    }
    val responseType = responseDecoder.instructions.single { it.opcode == Opcode.NEW_INSTANCE }.typeRef!!
    val response = klass(responseType)
    val responseMessage = responseDecoder.instructions.mapNotNull { it.methodRef }
        .single { it.definingClass == responseType && it.name == "<init>" }.parameterTypes.single()
    val payload = response.classDef.instanceFields.single { it.fieldType == responseMessage }.ref
    val installCapture = prepareBrowserDependency(client.descriptor, CLIENT, Search.setPhoneSearchClient)

    val delivery = method("Android Auto search result delivery") {
        returns("V")
        params(LIST)
        strings("MBS: SearchResult.sendResult() called multiple times.")
    }
    val carRequest = klass(delivery.owner)
    val carQuery = carRequest.classDef.instanceFields.single { it.fieldType == STRING }.ref
    val supplier = method("Android Auto content supplier") {
        name("<clinit>")
        strings("com/google/android/apps/youtube/music/mediabrowser/content/ContentSupplier")
    }
    val handle = method("Android Auto search request handler") {
        inClass(klass(supplier.owner))
        returns("V")
        params(delivery.owner)
    }
    val network = handle.points {
        opcode(Opcode.IGET_OBJECT)
        where { fieldRef?.let { it.definingClass == delivery.owner && it.fieldType != STRING } == true }
        then(within = 80) { opcode(Opcode.IGET_OBJECT); field { owner(delivery.owner) } }
    }.all.minBy { it.index }

    log.info("Android Auto anchor: phone search ${submission.descriptor}, future ${submitFuture.descriptor}; " +
            "car search ${handle.descriptor}@${network.index}, delivery ${delivery.descriptor}")
    return {
        for (field in listOf(query, params, requestKind, uploaded, catalog, converter)) expose(field)
        val newRequest = resolve(create).target()
        client.classDef.addInterface(CLIENT)
        client.addMethod("patch_search", "(${STRING}Z$STRING$EXECUTOR)$FUTURE") {
            val request = thisObject.call(newRequest)
            request.set(query, param(0))
            request.set(params, param(2))
            whenTrue(param(1)) { request.set(requestKind, staticField(uploaded)) } otherwise {
                request.set(requestKind, staticField(catalog))
            }
            val requestPolicy = thisObject.call(policy)
            returnValue(thisObject.field(sender).call(submitFuture, request, staticField(converter), param(3),
                requestPolicy))
        }
        response.classDef.addInterface(RESPONSE)
        response.addMethod("patch_responseBytes", "()[B") {
            returnValue(thisObject.field(payload).callVirtual(responseMessage, "toByteArray", "()[B"))
        }
        installCapture()

        carRequest.classDef.addInterface(REQUEST)
        carRequest.addMethod("patch_query", "()$STRING") { returnValue(thisObject.field(carQuery)) }
        carRequest.addMethod("patch_deliverSearchResults", "($LIST)V") {
            thisObject.call(delivery, param(0))
            returnVoid()
        }
        handle.before { Search.onSearchRequest(param(0)) }
        network.before { whenTrue(Search.handleSearch(param(0))) { returnVoid() } }
        delivery.before { whenFalse(Search.onSearchResult(thisObject, param(0))) { returnVoid() } }
    }
}
