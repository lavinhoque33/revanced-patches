/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3341
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.misc.androidauto

import app.morphe.extension.music.patches.androidauto.bindings.AndroidAutoPatch as Auto
import app.morphe.extension.music.patches.androidauto.bindings.AndroidAutoPlaylistAccount
import app.morphe.patches.music.utils.queue.classOf
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.paramsLike
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.ref
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.points

private const val PREFERENCES = "Landroid/content/SharedPreferences;"
private const val RELOAD = "${AUTO}\$FolderReload;"

/** These preferences select the account; unrelated Account constructors do not own the selection. */
internal fun PatchRuntime.preparePlaylistAccount(): () -> Unit {
    val stores = methods("Android Auto selected identity stores") {
        strings("user_account", "user_identity_id", "datasync_id", "IS_INCOGNITO_SESSION_IDENTITY")
    }.all.map { it.owner }.distinct()
    check(stores.size == 2) { "Android Auto: expected both selected identity stores, found $stores" }
    val constructors = stores.map { store ->
        val clazz = klass(store)
        check(clazz.classDef.instanceFields.any { it.fieldType == PREFERENCES })
        val superType = requireNotNull(clazz.classDef.superclass)
        clazz.method("<init>") { paramCount(7); param(0, PREFERENCES) }.points {
            invokeDirect { owner(superType); name("<init>") }
        }.single()
    }
    log.info("Android Auto anchor: selected account ${constructors.joinToString { it.method.descriptor }}")
    return {
        constructors.forEach { initialized ->
            initialized.after { AndroidAutoPlaylistAccount.capture(param(0)) }
        }
    }
}

/** Reload folders through the same compat service that owns the car connection. */
internal fun PatchRuntime.prepareRefresh(requestType: String): () -> Unit {
    val browser = classOf(BROWSER)
    val parent = requireNotNull(classOf(requireNotNull(browser.superclass)).superclass)
    val owner = klass(parent)
    val reload = method("Android Auto compat reload callback") {
        inClass(owner)
        returns("V")
        paramsLike(STRING, "L", BUNDLE)
        strings("onLoadChildren must call detach() or sendResult() before returning for package=")
    }
    val connectionType = reload.parameterTypes[1]
    val folderResult = reload.method.instructions.mapNotNull { it.methodRef }.distinct()
        .single { it.name == "<init>" && connectionType in it.parameterTypes }.definingClass
    val resultClass = classOf(folderResult)
    val resultConnection = resultClass.instanceFields.single { it.fieldType == connectionType }.ref
    val request = klass(requestType)
    val requestResult = request.classDef.instanceFields.single { it.fieldType == resultClass.superclass }.ref

    // The native result checks this exact connection map before delivering to Gearhead.
    val (connections, lookup) = resultClass.methods.flatMap { callback ->
        val code = callback.instructions
        code.indices.mapNotNull { index ->
            val invoke = code[index]
            val get = invoke.methodRef?.takeIf { it.name == "get" && it.proto == "($OBJECT)$OBJECT" }
                ?: return@mapNotNull null
            val receiver = invoke.invokeRegisters?.firstOrNull() ?: return@mapNotNull null
            val read = code.subList(0, index).lastOrNull { it.regA == receiver }
            val map = read?.fieldRef?.takeIf { read.opcode == Opcode.IGET_OBJECT && it.definingClass == parent }
                ?: return@mapNotNull null
            map to get
        }
    }.distinct().single()
    // Compat removes connections on explicit disconnect, binder death and replacement. Observe all three.
    val disconnects = methods("Android Auto native connection removal") {
        accesses { owner(parent); name(connections.name); type(connections.fieldType) }
        calls { owner(lookup.definingClass); name("remove"); params(OBJECT); returns(OBJECT) }
    }.all.flatMap { target ->
        val code = target.method.instructions
        target.points { invokeVirtual { owner(lookup.definingClass); name("remove"); params(OBJECT); returns(OBJECT) } }
            .all.filter { site ->
                val receiver = site.instruction.invokeRegisters!!.first()
                val read = code.subList(0, site.index).lastOrNull { it.regA == receiver }
                read?.opcode == Opcode.IGET_OBJECT && read.fieldRef == connections
            }
    }
    check(disconnects.size >= 2) { "Android Auto: missing native connection removal paths" }

    val create = method("Music library change request constructor") { name("<init>"); strings("playlist/create") }
    val requestBase = requireNotNull(classOf(create.owner).superclass)
    val endpointOwner = requireNotNull(classOf(requestBase).superclass)
    val completions = methods("Music library request success callbacks") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("V")
        params("Lcom/google/protobuf/MessageLite;")
        custom { classDef.instanceFields.any { it.fieldType == requestBase } }
    }.all.mapNotNull { candidate ->
        val code = candidate.method.instructions
        val delivery = code.indexOfFirst { it.opcode in interfaceInvokes && it.methodRef?.proto == "($OBJECT)V" }
        if (delivery < 0) return@mapNotNull null
        code.asSequence().take(delivery).firstOrNull {
            it.opcode in virtualInvokes && it.methodRef?.proto == "()V"
        }?.methodRef
    }.distinct().map { reference ->
        val completion = method("Music request body cleanup") {
            inClass(klass(reference.definingClass))
            name(reference.name)
            params()
            returns("V")
            literals(0)
            accesses { type("[B") }
            opcode(Opcode.IPUT_OBJECT)
        }
        val data = klass(completion.owner)
        val message = data.classDef.instanceFields.single { it.fieldType == requestBase }.ref
        val endpoint = data.methods("Music request builds endpoint URI") {
            calls { owner("Landroid/net/Uri\$Builder;"); name("appendEncodedPath"); params(STRING) }
            accesses { owner(endpointOwner); type(STRING) }
        }.all.flatMap { target ->
            target.method.instructions.mapNotNull { it.fieldRef }.filter {
                it.definingClass == endpointOwner && it.fieldType == STRING
            }
        }.distinct().single()
        Triple(completion, message, endpoint)
    }
    check(completions.isNotEmpty()) { "Android Auto: no Library request completion callbacks" }
    log.info("Android Auto anchor: refresh ${reload.descriptor}, completion (${completions.size}) " +
            completions.joinToString { it.first.descriptor })
    log.info("Android Auto anchor: disconnect " + disconnects.joinToString { "${it.method.descriptor}@${it.index}" })
    return {
        resultClass.setAccessFlags(resultClass.info.accessFlags.toInt().publicAccess())
        expose(resultConnection)
        request.addMethod("patch_getBrowserConnection", "()$OBJECT") {
            val delivery = thisObject.field(requestResult)
            whenInstanceOf(delivery, folderResult) { returnValue(delivery.cast(folderResult).field(resultConnection)) }
            returnNull()
        }
        owner.classDef.addInterface(RELOAD)
        owner.addMethod("patch_reloadFolder", "($STRING$OBJECT$BUNDLE)V") {
            thisObject.call(reload, param(0), param(1).cast(connectionType), param(2))
            returnVoid()
        }
        reload.before { Auto.rememberSubscription(thisObject, param(0), param(1), param(2)) }
        disconnects.forEach { site ->
            site.captureArgumentAs("aaConnectionMap", 0, lookup.definingClass)
                .captureArgumentAs("aaConnectionKey", 1, OBJECT).before {
                    Auto.onBrowserDisconnected(capture("aaConnectionMap")
                        .callVirtual(lookup.definingClass, lookup.name, lookup.proto, capture("aaConnectionKey")))
                }
        }
        completions.forEach { (target, message, endpoint) ->
            expose(endpoint)
            target.before { Auto.onRequestSucceeded(thisObject.field(message).field(endpoint)) }
        }
    }
}
