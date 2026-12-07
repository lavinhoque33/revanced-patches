/*
 * Copyright (C) 2026 lavinhoque33.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.auth

import app.morphe.extension.shared.innertube.utils.bindings.AuthUtils
import app.morphe.patches.shared.fieldFromToString
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.dex.DexClass
import app.reseam.patch.types.FieldRef
import app.reseam.patch.dex.Method
import app.reseam.patch.types.MethodRef
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.methodTarget
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.dex.AccessFlags

private const val ATOMIC_REFERENCE = "Ljava/util/concurrent/atomic/AtomicReference;"
private const val OBJECT = "Ljava/lang/Object;"
private const val PUBLISH_IDENTITY = "patch_publishWatchedIdentity"
private const val PUBLISH_STATE = "patch_publishWatchedAccountState"
private const val COMMIT_STATE = "patch_commitWatchedAccountState"
private val publicStatic = AccessFlags.PUBLIC or AccessFlags.STATIC

private val signedOutChecks = methods("Active YouTube account managers") {
    returns("Z")
    params()
    strings("user_signed_out")
}

private data class CallSite(val method: Method, val index: Int, val original: MethodRef)
private sealed interface AccountSelection {
    data class Field(val writes: List<PointTarget>) : AccountSelection
    data class Atomic(
        val manager: DexClass,
        val selectedIdentity: FieldRef,
        val initializer: PointTarget,
        val update: CallSite,
    ) : AccountSelection
}

/** Observe committed selections in both account managers, not getters on arbitrary identities. */
internal fun PatchRuntime.hookWatchedAccount(page: FieldRef, incognito: FieldRef): Boolean {
    val identity = AccountIdentityToStringFingerprint.method.classDef
    val type = identity.descriptor
    val managers = signedOutChecks.all.map { it.method.classDef }.distinctBy { it.descriptor }
        .filter { manager -> manager.instanceFields.any { it.fieldType == type || it.fieldType == ATOMIC_REFERENCE } }
    if (managers.isEmpty()) return false
    val identityTypes = setOfNotNull(type, identity.superclass?.takeUnless { it == OBJECT })
    val selections = managers.map { manager ->
        val field = manager.instanceFields.singleOrNull { it.fieldType == type }
        if (field != null) selectFieldWrites(manager, field.ref) ?: return false
        else selectAtomicWrites(manager, identityTypes) ?: return false
    }
    val id = AccountIdentityToStringFingerprint.fieldFromToString("AccountIdentity{getId=").ref
    klass(type).addMethod(PUBLISH_IDENTITY, "($OBJECT)V", publicStatic) {
        val account = param(0)
        whenInstanceOf(account, type) {
            val typed = account.cast(type)
            AuthUtils.setWatchedAccount(typed.field(id), typed.field(page), typed.field(incognito))
            returnVoid()
        }
        AuthUtils.setWatchedAccount(nullObject, nullObject, bool(false))
        returnVoid()
    }
    for (selection in selections) {
        when (selection) {
            is AccountSelection.Field -> for (write in selection.writes) {
                write.captureArgumentAs("selected", 1, type).after {
                    callStatic(type, PUBLISH_IDENTITY, "($OBJECT)V", capture("selected"))
                }
            }
            is AccountSelection.Atomic -> selection.install(type)
        }
    }
    return true
}

private fun selectFieldWrites(manager: DexClass, field: FieldRef): AccountSelection.Field? {
    val writes = manager.methods.flatMap { method ->
        methodTarget("Commit active identity field") { method }.points {
            opcode(Opcode.IPUT_OBJECT)
            where { fieldRef == field }
        }.all
    }
    return writes.takeIf { it.isNotEmpty() }?.let { AccountSelection.Field(it) }
}

private fun PatchRuntime.selectAtomicWrites(
    manager: DexClass,
    identityTypes: Set<String>,
): AccountSelection.Atomic? {
    val selectedIdentity = manager.methods.asSequence()
        .filter { it.returnType == "Z" && it.parameterTypes.isEmpty() }
        .flatMap { it.instructions.asSequence() }
        .filter { it.opcode == Opcode.CHECK_CAST }
        .mapNotNull { it.typeRef }
        .distinct()
        .mapNotNull { state -> bytecode.findClass(state)?.instanceFields?.singleOrNull { it.fieldType in identityTypes } }
        .singleOrNull()?.ref ?: return null
    val initializer = manager.methods.flatMap { method ->
        methodTarget("Initialize atomic account state") { method }.points {
            invokeVirtual { owner(ATOMIC_REFERENCE); name("set"); params(OBJECT); returns("V") }
        }.all
    }.singleOrNull() ?: return null
    val update = manager.methods.flatMap { method ->
        val instructions = method.instructions
        instructions.mapIndexedNotNull { index, instruction ->
            if (instruction.opcode != Opcode.INVOKE_STATIC
                || instructions.getOrNull(index + 1)?.opcode != Opcode.MOVE_RESULT
            ) {
                return@mapIndexedNotNull null
            }
            val original = instruction.methodRef ?: return@mapIndexedNotNull null
            if (original.proto != "($ATOMIC_REFERENCE$OBJECT$OBJECT)Z") return@mapIndexedNotNull null
            CallSite(method, index, original)
        }
    }.singleOrNull() ?: return null
    return AccountSelection.Atomic(manager, selectedIdentity, initializer, update)
}

private fun AccountSelection.Atomic.install(identityType: String) {
    val owner = manager.descriptor
    val managerClass = klass(owner)
    managerClass.addMethod(PUBLISH_STATE, "($ATOMIC_REFERENCE)V", publicStatic) {
        val state = param(0).callVirtual(ATOMIC_REFERENCE, "get", "()$OBJECT")
        whenNotNull(state) {
            val selected = state.cast(selectedIdentity.definingClass).field(selectedIdentity)
            callStatic(identityType, PUBLISH_IDENTITY, "($OBJECT)V", selected)
            returnVoid()
        }
        callStatic(identityType, PUBLISH_IDENTITY, "($OBJECT)V", nullObject)
        returnVoid()
    }
    // The original result can overwrite the reference register. The bridge keeps it in its own parameter.
    val commit = managerClass.addMethod(COMMIT_STATE, update.original.proto, publicStatic) {
        val changed = callStatic(update.original.definingClass, update.original.name, update.original.proto,
            param(0), param(1), param(2))
        whenTrue(changed) { callStatic(owner, PUBLISH_STATE, "($ATOMIC_REFERENCE)V", param(0)) }
        returnValue(changed)
    }
    update.method.replaceMethodCall(update.index, commit.ref)
    initializer.captureArgumentAs("reference", 0).after {
        callStatic(owner, PUBLISH_STATE, "($ATOMIC_REFERENCE)V", capture("reference"))
    }
}
