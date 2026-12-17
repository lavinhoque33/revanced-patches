/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.LibraryLanding
import app.reseam.patch.ClassTarget
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef

private const val VIEW_GROUP = "Landroid/view/ViewGroup;"
private const val NO_CONNECTION = "no_connection_error_continuation"
private const val LOADING_CHIP = "loading_state_chip_downloads"
private data class HeaderSlots(
    val container: String, val loader: String, val adapter: String, val section: String, val header: String,
    val elements: String,
)

internal fun PatchRuntime.prepareLibraryHeader(
    host: ClassTarget, holder: ClassTarget, section: FieldRef, model: String,
): (() -> Unit)? {
    val slots = when (manifest.versionName) {
        "9.50.51" -> HeaderSlots("ap", "Ldya;", "Ljbq;", "j", "Laqhj;", "Lalih;")
        "9.45.51" -> HeaderSlots("am", "Lect;", "Liyt;", "j", "Lapvw;", "Lakya;")
        "9.40.51" -> HeaderSlots("aj", "Leev;", "Liyx;", "h", "Lapjp;", "Lakmy;")
        "9.15.51" -> HeaderSlots("as", "Ljpe;", "Lqhb;", "h", "Lbzli;", "Lbpvt;")
        else -> return null // Legacy clients render their stock filter toolbar outside of the section.
    }
    val container = host.watchField(slots.container, VIEW_GROUP)
    val header = klass(section.fieldType).watchField(slots.section, slots.header)
    val headerType = klass(slots.header)
    val kind = headerType.watchField("b", "I")
    val payload = headerType.watchField("c", DOWNLOAD_OBJECT)
    val headerBytes = downloadSerializer(slots.header)
    val elementsBytes = downloadSerializer(slots.elements)
    // Up to 9.45 the fragment builds the loading chip row itself; since 9.50 a helper class builds it.
    val loading = host.classDef.methods.singleOrNull {
        it.parameterTypes == listOf(model) && it.indexOfFirstString(LOADING_CHIP) != null
    }?.downloadTarget() ?: method("Music Library loading chip row") { strings(LOADING_CHIP) }
    val loadingStarts = if (loading.owner == host.descriptor) listOf(loading) else host.classDef.methods.filter {
        !it.isStatic && it.instructions.any { step -> step.methodRef == loading.method.ref() }
    }.map { it.downloadTarget() }
    check(loadingStarts.isNotEmpty()) { "Nothing in ${host.descriptor} starts the Library loading chip row" }
    val count = loading.points {
        where { methodRef?.let { it.definingClass == VIEW_GROUP && it.name == "getChildCount" } == true }
    }.all.single()
    val countResult = count.next { opcode(Opcode.MOVE_RESULT) }.captureAs("libraryHeaderCount", "I")
    check(loading.method.instructions[countResult.index + 1].opcode == Opcode.IF_GTZ)
    val loader = klass(slots.loader).classDef.methods.single { m ->
        m.instructions.any { it.methodRef?.name == "isAttachedToWindow" }
    }.downloadTarget()
    val built = loader.points { opcode(Opcode.CHECK_CAST); where { typeRef == slots.elements } }.all.single()
    val attach = loader.points { where { methodRef?.name == "isAttachedToWindow" } }.all.single()
    val group = attach.instruction.invokeRegisters!!.first()
    val from = loader.points {
        where { regA == group && (opcode == Opcode.IGET_OBJECT || opcode == Opcode.CHECK_CAST) }
    }.all.last { it.index < built.index }.captureAs("libraryLoadingContainer", VIEW_GROUP)
    val skip = attach.next { opcode(Opcode.SGET_OBJECT) }
    check(skip.index == attach.index + 3 && loader.method.instructions[skip.index + 1].opcode == Opcode.RETURN_OBJECT)
    val adapter = klass(slots.adapter)
    val bind = adapter.classDef.methods.single { m ->
        m.proto == "(${section.fieldType})V" && m.instructions.any { it.fieldRef == header }
    }.instructions
    val call = bind.indices.single {
        bind[it].opcode == Opcode.INVOKE_INTERFACE && bind[it].methodRef?.parameterTypes == listOf(slots.elements)
    }
    val convert = bind[call].methodRef!!
    val converter = bind[call - 1].fieldRef!!
    val renderCall = bind[call + 2]
    val render = checkNotNull(renderCall.methodRef)
    val passesContext = when (renderCall.opcode) {
        Opcode.INVOKE_DIRECT -> {
            check(render.definingClass == adapter.descriptor && render.parameterTypes.size == 2 &&
                render.parameterTypes[1].startsWith('L')) { "Unexpected Music chip renderer context: $render" }
            true
        }
        Opcode.INVOKE_VIRTUAL -> {
            check(render.parameterTypes == listOf(DOWNLOAD_OBJECT)) { "Unexpected Music chip renderer: $render" }
            false
        }
        else -> error("Unexpected Music chip renderer invocation: $renderCall")
    }
    val renderMethod = klass(render.definingClass).watchMethod(render.name, render.proto)
    return {
        host.classDef.addInterface("${DOWNLOADS_PACKAGE}LibraryLanding\$ChipHost;")
        host.addMethod("rvxLandingHeaderContainer", "()$VIEW_GROUP") { returnValue(thisObject.field(container)) }
        host.addMethod("rvxLandingReadHeader", "($DOWNLOAD_OBJECT)$DOWNLOAD_OBJECT") {
            val value = param(0).cast(holder.descriptor).field(section).field(header)
            whenNotNull(value) {
                whenEqual(value.field(kind), int(0x9267492)) { returnValue(value.field(payload)) }
            }
            returnNull()
        }
        host.addMethod("rvxLandingHeaderWire", "($DOWNLOAD_OBJECT)[B") {
            val value = param(0).cast(holder.descriptor).field(section).field(header)
            whenNull(value) { returnNull() }
            returnValue(value.callVirtual(headerBytes.definingClass, headerBytes.name, headerBytes.proto))
        }
        host.addMethod("rvxLandingElementsWire", "($DOWNLOAD_OBJECT)[B") {
            returnValue(param(0).cast(slots.elements)
                .callVirtual(elementsBytes.definingClass, elementsBytes.name, elementsBytes.proto))
        }
        val loadingGroup = loading.reserveLocal("rvxLibraryHeaderGroup", VIEW_GROUP)
        loadingStarts.forEach { start -> start.before { LibraryLanding.loadingHeaderStarted(thisObject) } }
        count.captureArgumentAs("libraryLoadingGroup", 0, VIEW_GROUP).before {
            local(loadingGroup).assign(capture("libraryLoadingGroup"))
        }
        countResult.after {
            val stock = capture("libraryHeaderCount")
            stock.assign(LibraryLanding.loadingHeaderChildCount(local(loadingGroup), stock))
        }
        val loaderGroup = loader.reserveLocal("rvxLibraryLoadingGroup", VIEW_GROUP)
        from.after { local(loaderGroup).assign(capture("libraryLoadingContainer")) }
        built.captureAs("libraryLoadingElements", slots.elements).after {
            whenFalse(LibraryLanding.loadingHeaderBuilt(local(loaderGroup), capture("libraryLoadingElements"))) {
                jumpTo(skip)
            }
        }
        adapter.classDef.addInterface("${DOWNLOADS_PACKAGE}LibraryLanding\$ChipAdapter;")
        adapter.addMethod("rvxLandingBindHeader", "($DOWNLOAD_OBJECT)V") {
            val header = thisObject.field(converter).callInterface(convert.definingClass, convert.name, convert.proto,
                param(0).cast(slots.elements))
            // The native standalone header has no row context.
            if (passesContext) thisObject.call(renderMethod, header, nullObject)
            else thisObject.call(renderMethod, header)
            returnVoid()
        }
    }
}

internal fun PatchRuntime.prepareLibraryReload(
    host: ClassTarget, adapter: ClassTarget, holder: ClassTarget, command: String, commit: MethodTarget,
    retainsHeader: Boolean,
): () -> Unit {
    val observe = host.classDef.methods.single {
        it.parameterTypes.size == 2 && it.parameterTypes[1] == command && it.returnType == "V" &&
            it.indexOfFirstString(NO_CONNECTION) != null
    }.downloadTarget()
    val token = observe.parameterTypes.first()
    val kind = observe.method.instructions.first().methodRef!!
    val reload = observe.method.instructions[2].fieldRef!!
    check(kind.definingClass == token && kind.returnType == reload.fieldType)
    val value = observe.method.instructions.mapNotNull { it.methodRef }.distinct().single {
        it.definingClass == token && it.proto == "()$DOWNLOAD_STRING"
    }
    val (owner, name) = when (manifest.versionName) {
        "9.50.51" -> "Laeim;" to "j"
        "9.45.51" -> "Laeaj;" to "f"
        "9.40.51" -> "Ladpc;" to "h"
        "9.15.51" -> "Lbduj;" to "h"
        "8.30.54" -> "Lbacb;" to "e"
        "8.28.54" -> "Lazpm;" to "e"
        "8.12.54" -> "Laxiv;" to "g"
        else -> error("Unknown Music Library reload ABI")
    }
    check(adapter.classDef.superclassChain.any { it.descriptor == owner })
    val dispatcher = klass(owner)
    val dispatch = dispatcher.classDef.methods.single { it.name == name && it.parameterTypes.isNotEmpty() }.downloadTarget()
    val load = if (dispatch.parameterTypes.first() == token) null else dispatch.points {
        opcode(Opcode.IGET_OBJECT); where { fieldRef?.fieldType == token }
    }.all.first { it.index in 0..4 }.captureAs("libraryReloadToken", token)
    val apply = if (!retainsHeader) null else adapter.classDef.methods.single {
        it.proto == "(${holder.descriptor}Z)Z" && it.instructions.any { step -> step.methodRef == commit.method.ref() }
    }
    val accepted = if (apply == null) null else adapter.classDef.methods.single {
        it.proto == "(${holder.descriptor}$token)V" && it.instructions.any { step -> step.fieldRef == reload }
    }.downloadTarget()
    val acceptedCall = accepted?.points {
        opcode(Opcode.INVOKE_VIRTUAL)
        where { methodRef == apply!!.ref() }
    }?.all?.single()
    val serialize = if (retainsHeader) downloadSerializer(command) else null
    return {
        val request = dispatcher.addMethod("rvxLandingReloadRequested", "($token)V") {
            val event = param(0)
            whenNotNull(event) {
                val current = event.callInterface(token, kind.name, kind.proto)
                whenEqual(current, staticField(reload)) {
                    val text = event.callInterface(token, value.name, value.proto)
                    val isError = string(NO_CONNECTION).callVirtual(DOWNLOAD_STRING, "equals", "($DOWNLOAD_OBJECT)Z", text)
                    whenFalse(isError) { LibraryLanding.reloadRequested(thisObject) }
                }
            }
            returnVoid()
        }
        if (load == null) dispatch.before { thisObject.call(request, param(0)) }
        else load.after { thisObject.call(request, capture("libraryReloadToken")) }
        if (serialize != null && accepted != null && acceptedCall != null) {
            host.addMethod("rvxLandingObservedCommandWire", "($DOWNLOAD_OBJECT)[B") {
                returnValue(param(0).cast(command).callVirtual(serialize.definingClass, serialize.name, serialize.proto))
            }
            observe.before {
                val event = param(0)
                whenEqual(event.callInterface(token, kind.name, kind.proto), staticField(reload)) {
                    LibraryLanding.reloadObserved(thisObject, event.callInterface(token, value.name, value.proto), param(1))
                }
            }
            val receiver = accepted.reserveLocal("rvxLandingReloadAdapter", adapter.descriptor)
            val payload = accepted.reserveLocal("rvxLandingReloadHolder", holder.descriptor)
            accepted.before {
                local(receiver).assign(thisObject)
                local(payload).assign(param(0))
            }
            acceptedCall.after { LibraryLanding.reloadContentAccepted(local(receiver), local(payload)) }
        }
    }
}
