/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-10.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.DownloadsPage
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.types.FieldRef

private const val PAGE_HOST = "${DOWNLOADS_PACKAGE}DownloadsPage\$PageHost;"

/**
 * The controller of a Downloads page: the class that puts itself in a field of the page service when it is made, is
 * given the page fragment when the fragment starts (the one method that takes the fragment and stores it first), is
 * told when the fragment stops (the one method that ends with a call of a method of the service that takes
 * nothing), and whose fragment has the method a pull to refresh runs (no parameter, it calls its own method that
 * takes a boolean with true).
 */
private class PageController(
    val type: String,
    val hostField: FieldRef,
    val attach: Method,
    val stop: Method,
    val refreshOwner: String,
    val refreshName: String,
)

/**
 * Lets the extension refresh the Downloads page that is on screen, as a pull to refresh does, when the stream copies
 * changed: right away when the page is shown, or when the page starts again after another page was on top of it.
 * Found by shape in every version. Optional: where the shape is not found the page keeps the copies it was given
 * until it is opened again.
 *
 * @return the patch step to run, or null when the shape was not found.
 */
internal fun PatchRuntime.prepareDownloadsPageRefresh(serviceType: String): (() -> Unit)? {
    val controller = try {
        findPageController(serviceType)
    } catch (failure: IllegalStateException) {
        log.warn("OfflineReplay: the Downloads page cannot be refreshed, it keeps its copies: ${failure.message}")
        return null
    }

    val host = klass(controller.hostField.fieldType)
    val attach = controller.attach.downloadTarget()
    val stop = controller.stop.downloadTarget()
    return {
        host.classDef.addInterface(PAGE_HOST)
        host.addMethod("rvxRefreshPage", "()V") {
            thisObject.callVirtual(controller.refreshOwner, controller.refreshName, "()V")
            returnVoid()
        }
        attach.before { DownloadsPage.onPageStarted(thisObject, param(0)) }
        stop.before { DownloadsPage.onPageStopped(thisObject) }
    }
}

private fun PatchRuntime.findPageController(serviceType: String): PageController {
    val found = bytecode.classes.mapNotNull { cls ->
        if (!cls.storesItselfIn(serviceType)) return@mapNotNull null

        val (attach, hostField) = cls.attachMethod() ?: return@mapNotNull null
        val stop = cls.stopMethod(serviceType) ?: return@mapNotNull null
        val (refreshOwner, refreshName) = refreshActionOf(hostField.fieldType) ?: return@mapNotNull null
        PageController(cls.descriptor, hostField, attach, stop, refreshOwner, refreshName)
    }
    check(found.size == 1) { "page refresh: found ${found.map { it.type }} controllers" }
    return found.single()
}

/** The register of `this` in a method that is not static. */
private fun Method.thisRegister() = registersSize - insSize

/** Whether the class stores itself in a field of the service (in any of its methods). */
private fun DexClass.storesItselfIn(serviceType: String): Boolean = methods.any { method ->
    if (method.isStatic) return@any false

    val self = method.thisRegister()
    method.instructions.any { step ->
        val field = step.fieldRef
        step.opcode == Opcode.IPUT_OBJECT && field != null && field.definingClass == serviceType &&
            step.regA == self && (field.fieldType == descriptor || field.fieldType == superclass ||
            field.fieldType in interfaces)
    }
}

/** The method that takes the fragment and stores it first, with the field it stores it in, or null. */
private fun DexClass.attachMethod(): Pair<Method, FieldRef>? = methods.mapNotNull { method ->
    val first = method.instructions.firstOrNull() ?: return@mapNotNull null
    if (method.returnType != "V" || method.parameterTypes.size != 1 || method.isStatic) return@mapNotNull null

    val field = first.fieldRef ?: return@mapNotNull null
    val self = method.thisRegister()
    val stores = first.opcode == Opcode.IPUT_OBJECT && first.regA == self + 1 && first.regB == self
    if (stores && field.definingClass == descriptor && field.fieldType == method.parameterTypes[0]) {
        method to field
    } else {
        null
    }
}.singleOrNull()

/** The method that tells the service the page stopped: no parameter, it ends with a no parameter call of it. */
private fun DexClass.stopMethod(serviceType: String): Method? = methods.singleOrNull { method ->
    val steps = method.instructions
    val call = steps.getOrNull(steps.size - 2)?.methodRef
    method.returnType == "V" && method.parameterTypes.isEmpty() && !method.isStatic &&
        steps.lastOrNull()?.opcode == Opcode.RETURN_VOID && call != null && call.definingClass == serviceType &&
        call.parameterTypes.isEmpty() && call.returnType == "V"
}

/** The owner and name of the method a pull to refresh runs, in the fragment class or its bases. */
private fun PatchRuntime.refreshActionOf(hostType: String): Pair<String, String>? {
    val found = mutableListOf<Pair<String, String>>()
    var current = bytecode.findClass(hostType)
    while (current != null) {
        val owner = current
        owner.methods.filter { it.isRefreshAction() }.forEach { found.add(owner.descriptor to it.name) }
        current = owner.superclass?.let { bytecode.findClass(it) }
    }
    return found.singleOrNull()
}

/** `const/4 v, 0x1; invoke-virtual {this, v}, <own method that takes a boolean>; return-void`. */
private fun Method.isRefreshAction(): Boolean {
    if (returnType != "V" || parameterTypes.isNotEmpty() || isStatic) return false

    val steps = instructions
    if (steps.size != 3 || steps[2].opcode != Opcode.RETURN_VOID) return false

    val flag = steps[0]
    val call = steps[1]
    val target = call.methodRef ?: return false
    return flag.opcode == Opcode.CONST_4 && flag.literal == 1L && call.opcode == Opcode.INVOKE_VIRTUAL &&
        call.invokeRegisters == listOf(thisRegister(), flag.regA) &&
        target.parameterTypes == listOf("Z") && target.returnType == "V"
}
