/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.manualqueue

import app.morphe.extension.music.patches.manualqueue.bindings.ManualQueue
import app.morphe.extension.music.settings.PlayerSettings
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.flyoutmenu.components.flyoutMenuComponentsPatch
import app.morphe.patches.music.flyoutmenu.components.splitMenuItemBinder
import app.morphe.patches.music.flyoutmenu.components.splitMenuItemIconEnum
import app.morphe.patches.music.interaction.playlisttracktap.QueueAddEndpointCommandFingerprint
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.queue.QueueEnqueueFingerprint
import app.morphe.patches.music.utils.queue.target
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.reseam.patch.PatchRuntime
import app.reseam.patch.before
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.reserveLocal

internal const val ACCESS = $$"Lapp/morphe/extension/music/patches/manualqueue/ManualQueue$Access;"
internal const val QUEUE = $$"Lapp/morphe/extension/music/patches/manualqueue/ManualQueue$Queue;"
internal const val LANE = $$"Lapp/morphe/extension/music/patches/manualqueue/ManualQueue$Lane;"
internal const val STATE = $$"Lapp/morphe/extension/music/patches/manualqueue/ManualQueue$State;"
private const val DISPATCH = $$"Lapp/morphe/extension/music/patches/manualqueue/ManualQueue$Dispatch;"
internal const val MAP = "Ljava/util/Map;"
internal const val OBJECT = "Ljava/lang/Object;"
internal const val STRING = "Ljava/lang/String;"
internal const val EXECUTOR = "Ljava/util/concurrent/Executor;"
internal const val COLLECTION = "Ljava/util/Collection;"
private val rows = SettingsRows()

private fun supportsFifoQueue(version: String?) = version in setOf("9.15.51", "9.40.51", "9.45.51", "9.50.51")

val fifoAddToQueuePatch = patch(MusicPatchStrings.fifoAddToQueue) {
    description(MusicPatchStrings.fifoAddToQueueDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(flyoutMenuComponentsPatch)
    settings(musicSettings) { rows.sections() }

    execute {
        if (!supportsFifoQueue(manifest.versionName)) {
            log.warn("Add to queue in tap order: this Music version does not have the supported native queue ABI.")
            return@execute
        }
        val install = try {
            val enqueue = QueueEnqueueFingerprint.method
            val resolver = QueueAddEndpointCommandFingerprint.method
            val native = resolveManualQueue(enqueue, resolver)
            listOf(native.install, resolvePopupQueueOrigin(enqueue.parameterTypes.single()),
                resolveQueueRoute(resolver, enqueue, native.modeType))
        } catch (ex: Exception) {
            log.warn("Add to queue in tap order: native hooks unavailable (${ex.message}). Skipping.")
            return@execute
        }
        install.forEach { it() }
        rows.show(CategoryType.PLAYER, PlayerSettings.fifoAddToQueue)
    }
}

private fun PatchRuntime.resolvePopupQueueOrigin(command: String): () -> Unit {
    val code = splitMenuItemBinder.method.instructions
    val start = splitMenuItemIconEnum.index - 5
    val row = checkNotNull(code[start].fieldRef)
    val iconModel = checkNotNull(code[start + 1].methodRef)
    val iconNumber = checkNotNull(code[start + 3].fieldRef)
    check(iconModel.parameterTypes.single() == row.fieldType && iconNumber.definingClass == iconModel.returnType)
    val click = klass(row.definingClass).method("onClick") { params("Landroid/view/View;"); returns("V") }
    val dispatches = click.points {
        where { methodRef?.let { it.parameterTypes == listOf(command, MAP) && it.returnType == "V" } == true }
    }.all
    check(dispatches.size == 2) { "Native song flyout dispatch is incomplete" }
    return {
        dispatches.forEach { site ->
            site.captureArgumentAs("extras", 2, MAP).before {
                whenTrue(ManualQueue.enabled()) {
                    val nativeRow = thisObject.field(row)
                    whenNotNull(nativeRow) {
                        val icon = callStatic(iconModel.definingClass, iconModel.name, iconModel.proto, nativeRow)
                        whenNotNull(icon) {
                            whenEqual(icon.field(iconNumber), int(520)) {
                                capture("extras").assign(ManualQueue.fromFlyout(capture("extras")))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun PatchRuntime.resolveQueueRoute(resolver: Method, enqueue: Method, mode: String): () -> Unit {
    val code = resolver.instructions
    val slow = code.indices.single { code[it].methodRef?.descriptor == enqueue.descriptor }
    val fast = code.indices.single { code[it].methodRef?.let { call ->
        call.definingClass == enqueue.classDef.descriptor && call.parameterTypes.size == 2 &&
            call.parameterTypes[1] == mode && call.returnType == "Z"
    } == true }
    check(checkNotNull(code[fast].invokeRegisters).first() ==
        checkNotNull(code[slow].invokeRegisters).first() && fast < slow)
    val positionIndex = (0 until fast).last { index -> code[index].opcode == Opcode.IGET &&
        code[index + 1].methodRef?.let { it.definingClass == mode && it.parameterTypes == listOf("I") } == true }
    val position = checkNotNull(code[positionIndex].fieldRef)
    val endpoint = position.definingClass
    val notify = code.indices.filter { index -> code[index].methodRef?.let {
        it.definingClass == resolver.classDef.descriptor && it.parameterTypes == listOf(endpoint) && it.returnType == "V"
    } == true }
    val metadata = code.indexOfFirst { it.stringValue == "com.google.android.libraries.youtube.innertube.endpoint.tag" }
    val local = notify.last { it < metadata }
    check(metadata < fast && slow < notify.last())
    val fields = code.subList(local, positionIndex).mapNotNull { it.fieldRef }.distinct()
    val target = fields.single { it.definingClass == endpoint && it.fieldType.startsWith("L") }
    val video = fields.single { it.definingClass == target.fieldType && it.fieldType == STRING }
    val playlist = klass(target.fieldType).classDef.fields.single { it.fieldType == STRING && it.ref != video }.ref
    val native = resolver.target()
    val localNotify = native.points { where { methodRef == code[local].methodRef } }.all
        .single { it.index == local }.captureArgumentAs("endpoint", 1)
    val fastMove = native.point { where { methodRef == code[fast].methodRef } }.captureArgumentAs("manager", 0)
    val slowCall = native.point { where { methodRef?.descriptor == enqueue.descriptor } }
    val afterSlow = slowCall.next { where { true } }
    val dispatch = native.reserveLocal("fifoDispatch", DISPATCH)
    val source = native.reserveLocal("fifoSource", "Z")
    return {
        native.before {
            local(dispatch).assign(nullObject)
            local(source).assign(bool(false))
        }
        localNotify.before {
            whenTrue(ManualQueue.hasOrigin(param(1))) {
                val add = capture("endpoint")
                whenEqual(add.field(position), int(2)) {
                    val song = add.field(target)
                    whenNotNull(song) {
                        whenFalse(song.field(video).callVirtual(STRING, "isEmpty", "()Z")) {
                            whenTrue(song.field(playlist).callVirtual(STRING, "isEmpty", "()Z")) {
                                local(source).assign(bool(true))
                            }
                        }
                    }
                }
            }
        }
        fastMove.before {
            whenTrue(local(source)) {
                local(dispatch).assign(ManualQueue.prepare(capture("manager").cast(ACCESS)))
                whenNotNull(local(dispatch)) { jumpTo(slowCall) }
            }
        }
        slowCall.captureArgumentAs("manager", 0).captureArgumentAs("command", 1).before {
            whenNotNull(local(dispatch)) {
                ManualQueue.dispatch(capture("manager").cast(ACCESS), capture("command"), local(dispatch))
                jumpTo(afterSlow)
            }
        }
    }
}
