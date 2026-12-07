/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-24.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.youtube.general.downloads

import app.morphe.extension.youtube.patches.general.offline.bindings.OfflineWatchSurfaceCallback
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef
import app.reseam.patch.types.NewField

private const val SURFACE = "Landroid/view/Surface;"
private const val HOLDER = "Landroid/view/SurfaceHolder;"
private const val HOLDER_CALLBACK = "Landroid/view/SurfaceHolder\$Callback;"
private const val RECT = "Landroid/graphics/Rect;"
private val addHolderCallback = MethodRef(HOLDER, "addCallback", "($HOLDER_CALLBACK)V")

/** Forward the holder already owned by the watch view to the progressive adapter's stock renderer. */
internal fun PatchRuntime.resolveOfflineStockWatchSurface(
    adapter: DexClass,
    prepare: Method,
    localUri: FieldRef,
): () -> Unit {
    val holderSetter = adapter.virtualMethods.filter { it.takes(HOLDER) }.oneStock("adapter holder setter")
    // Some adapters already take care of attached holders for every data source.
    if (holderSetter.instructions.singleOrNull()?.opcode != Opcode.RETURN_VOID) return {}

    val surfaceSetter = adapter.virtualMethods.filter { it.takes(SURFACE) }.oneStock("adapter surface setter")
    val playerField = surfaceSetter.instructions.filter { it.opcode == Opcode.IGET_OBJECT }
        .oneStock("adapter player field").fieldRef!!
    val playerType = prepare.instructions.asSequence().filter { it.opcode == Opcode.CHECK_CAST }
        .mapNotNull { it.typeRef }.distinct()
        .filter { bytecode.findClass(it)?.interfaces?.contains(playerField.fieldType) == true }
        .toList().oneStock("progressive Media3 player implementation")
    val player = stockClass(playerType)
    val setSurface = player.virtualMethods.filter { it.takes(SURFACE) }.oneStock("Media3 surface setter")
    val surfaceCalls = setSurface.instructions.mapNotNull { it.methodRef }.filter { it.definingClass == playerType }
    requireWatch(surfaceCalls.all { it.returnType == "V" } && surfaceCalls.map { it.parameterTypes } == listOf(
        emptyList(), emptyList(), listOf("Ljava/lang/Object;"), listOf("I", "I"),
    )) { "stock Media3 surface lifecycle changed" }
    val (verifyThread, clearCallbacks, setOutput, setSize) = surfaceCalls.map { ref ->
        player.methods.filter { it.name == ref.name && it.proto == ref.proto }
            .oneStock("Media3 surface method ${ref.name}${ref.proto}").stockTarget()
    }

    // R8 makes the holder callback helper private when only the stock SurfaceView setter calls it.
    val stockHolder = player.methods.filter { method ->
        method.takes(HOLDER) && method.instructions.any { it.methodRef == addHolderCallback }
    }.oneStock("Media3 SurfaceHolder callback registration").instructions
    val tracksHolder = stockHolder.filter { it.opcode == Opcode.IPUT_BOOLEAN }.oneStock("holder surface ownership flag")
        .fieldRef!!
    val holderField = stockHolder.filter { it.opcode == Opcode.IPUT_OBJECT }.oneStock("owned SurfaceHolder field")
        .fieldRef!!
    requireWatch(holderField.fieldType == HOLDER) { "stock holder field is no longer a SurfaceHolder" }
    val callback = stockHolder.asSequence().filter { it.opcode == Opcode.IGET_OBJECT }.mapNotNull { it.fieldRef }
        .distinct().filter { it.fieldType != HOLDER }.toList().oneStock("stock SurfaceHolder.Callback field")
    val localCallback = FieldRef(playerType, "patchOfflineWatchSurfaceCallback", OfflineWatchSurfaceCallback.descriptor)

    return {
        player.addField(NewField(localCallback.name, localCallback.fieldType, AccessFlags.PRIVATE.toUInt()))
        val bindHolder = klass(playerType).addMethod("patchBindOfflineWatchHolder", "($HOLDER)V") {
            thisObject.call(verifyThread)
            thisObject.call(clearCallbacks)
            val holder = param(0)
            whenNotNull(holder) {
                thisObject.set(tracksHolder, bool(true))
                thisObject.set(holderField, holder)
                val ownedCallback = newInstance(
                    OfflineWatchSurfaceCallback.descriptor, "($HOLDER$HOLDER_CALLBACK)V", holder,
                    thisObject.field(callback).cast(HOLDER_CALLBACK),
                )
                thisObject.set(localCallback, ownedCallback)
                holder.callInterface(HOLDER, "addCallback", addHolderCallback.proto, ownedCallback)
                val surface = holder.callInterface(HOLDER, "getSurface", "()$SURFACE")
                whenNotNull(surface) {
                    whenTrue(surface.callVirtual(SURFACE, "isValid", "()Z")) {
                        thisObject.call(setOutput, surface)
                        val frame = holder.callInterface(HOLDER, "getSurfaceFrame", "()$RECT")
                        thisObject.call(
                            setSize, frame.callVirtual(RECT, "width", "()I"), frame.callVirtual(RECT, "height", "()I"),
                        )
                        returnVoid()
                    }
                }
            }
            thisObject.call(setOutput, nullObject)
            thisObject.call(setSize, int(0), int(0))
            returnVoid()
        }
        clearCallbacks.before {
            val attached = thisObject.field(localCallback)
            whenNotNull(attached) {
                // Detach the output before retiring the callback; SurfaceView destruction can be waiting.
                thisObject.call(setOutput, nullObject)
                attached.call(OfflineWatchSurfaceCallback.close)
                thisObject.set(localCallback, nullObject)
                thisObject.set(holderField, nullObject)
            }
        }
        holderSetter.stockTarget().before {
            whenNotNull(thisObject.field(localUri)) {
                thisObject.field(playerField).cast(playerType).call(bindHolder, param(0))
            }
        }
    }
}

private fun Method.takes(type: String) = returnType == "V" && parameterTypes.singleOrNull() == type
