/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.layout.widesearchbar

import app.morphe.extension.youtube.patches.bindings.WideSearchBarPatch
import app.morphe.patches.youtube.utils.playservice.is_20_31_or_greater
import app.reseam.patch.CodeScope
import app.reseam.patch.PatchRuntime
import app.reseam.patch.ValueRef
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.methodTarget
import app.reseam.patch.types.MethodRef

private const val TOOLBAR_TYPE = "Landroid/support/v7/widget/Toolbar;"
private const val STRING = "Ljava/lang/String;"

/**
 * Reports whether the stock app bar shows the You pane each time it binds or refreshes a pane,
 * so the wide search bar can keep the You tab's own account controls.
 */
internal fun PatchRuntime.hookNativeYouToolbar() {
    val controller = NativeYouToolbarBindFingerprint.method.classDef
    val toolbar = controller.fields.single { it.fieldType == TOOLBAR_TYPE }.ref
    val library = resolveLibraryEndpoint()

    val paneGetterOpcode = if (is_20_31_or_greater) Opcode.INVOKE_INTERFACE else Opcode.INVOKE_VIRTUAL
    val paneType = library.paneEndpoint.definingClass
    val refresh = controller.methods.single { method ->
        method.parameterTypes.isEmpty() && method.returnType == "V" &&
            method.calls(paneGetterOpcode).any { it.readsPane(paneType) } &&
            (!is_20_31_or_greater || library.paneEndpoint in method.calls(Opcode.INVOKE_VIRTUAL))
    }
    val currentPane = refresh.calls(paneGetterOpcode).first { it.readsPane(paneType) }
    val navigator = controller.fields.single { it.fieldType == currentPane.definingClass }.ref

    val notify = classTarget("native You toolbar controller") { controller }
        .addMethod("patch_notifyNativeYouToolbar", "()V", AccessFlags.PRIVATE) {
            val toolbarView = thisObject.field(toolbar)
            val pane = thisObject.field(navigator).let {
                if (is_20_31_or_greater) it.callInterface(currentPane) else it.callVirtual(currentPane)
            }
            whenNull(pane) {
                call(WideSearchBarPatch.onYouToolbarBound, toolbarView, bool(false))
                returnVoid()
            }

            val endpoint = pane.callVirtual(library.paneEndpoint)
            whenNull(endpoint) {
                call(WideSearchBarPatch.onYouToolbarBound, toolbarView, bool(false))
                returnVoid()
            }

            call(WideSearchBarPatch.onYouToolbarBound, toolbarView, library.isYou(this, endpoint))
            returnVoid()
        }

    // A model bind can reuse an unchanged model, and pane refresh can run without binding one at all.
    // Read the active pane at both exits rather than caching the last selected navigation button.
    NativeYouToolbarBindFingerprint.after { thisObject.call(notify) }
    methodTarget("native You toolbar refresh") { refresh }.after { thisObject.call(notify) }
}

private class LibraryEndpoint(
    val paneEndpoint: MethodRef,
    val isYou: CodeScope.(endpoint: ValueRef) -> ValueRef,
)

private fun PatchRuntime.resolveLibraryEndpoint(): LibraryEndpoint {
    if (!is_20_31_or_greater) {
        val endpoint = LegacyPaneEndpointFingerprint.ref
        val isLibrary = legacyLibraryPredicateFingerprint(endpoint.returnType).ref

        return LibraryEndpoint(endpoint) { callStatic(isLibrary.definingClass, isLibrary.name, isLibrary.proto, it) }
    }

    val stockGate = LibraryBrowseIdReaderFingerprint.method
    val paneType = stockGate.parameterTypes.single()
    val endpoint = stockGate.calls(Opcode.INVOKE_VIRTUAL).first {
        it.definingClass == paneType && it.parameterTypes.isEmpty() && it.returnType.startsWith('L')
    }
    val browseId = stockGate.calls(Opcode.INVOKE_STATIC).first {
        it.parameterTypes.singleOrNull() == endpoint.returnType && it.returnType == STRING
    }

    return LibraryEndpoint(endpoint) {
        val id = callStatic(browseId.definingClass, browseId.name, browseId.proto, it)
        string(YOU_BROWSE_ID).callVirtual(STRING, "equals", "(Ljava/lang/Object;)Z", id)
    }
}

private fun MethodRef.readsPane(paneType: String) = parameterTypes.isEmpty() && returnType == paneType

private fun Method.calls(opcode: Opcode): List<MethodRef> =
    instructions.filter { it.opcode == opcode }.mapNotNull { it.methodRef }.distinct()

private fun ValueRef.callVirtual(ref: MethodRef) = callVirtual(ref.definingClass, ref.name, ref.proto)

private fun ValueRef.callInterface(ref: MethodRef) = callInterface(ref.definingClass, ref.name, ref.proto)
