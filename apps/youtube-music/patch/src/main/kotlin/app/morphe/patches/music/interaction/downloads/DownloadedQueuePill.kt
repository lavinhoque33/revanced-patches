/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.QueueItems
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.types.MethodRef

private const val OPTIONAL = "Lj\$/util/Optional;"
private const val PAIR = "Landroid/util/Pair;"
private const val TOGGLE_VIEW =
    "Lcom/google/android/apps/youtube/music/player/audiovideoswitcher/ui/AudioVideoSwitcherToggleView;"

/** How the current queue item is read: `queue.item(flags.flag())`, both held in fields of one class. */
private class CurrentItemRead(val queue: MethodRef, val flag: MethodRef)

/** The `queue.item(flag)` read right before the view's item listener call (up to 9.45). */
private fun Method.listenerCurrentItem(listener: MethodRef): CurrentItemRead? {
    val code = instructions
    val call = code.indexOfFirst { it.methodRef == listener }
    if (call < 5) return null
    val queue = code[call - 3].methodRef ?: return null
    val flag = code[call - 5].methodRef ?: return null
    return CurrentItemRead(queue, flag).takeIf { it.readsItem() }
}

/** 9.50: the owner answers `queue.item(flag) instanceof ...` in a `()Z` method: flag, item, result, type test. */
private fun Method.ownerCurrentItem(): CurrentItemRead? {
    if (isStatic || proto != "()Z") return null
    val code = instructions
    return (4 until code.size).firstNotNullOfOrNull { index ->
        if (code[index].opcode != Opcode.INSTANCE_OF || code[index - 1].opcode != Opcode.MOVE_RESULT_OBJECT) {
            return@firstNotNullOfOrNull null
        }
        val queue = code[index - 2].methodRef ?: return@firstNotNullOfOrNull null
        val flag = code[index - 4].methodRef ?: return@firstNotNullOfOrNull null
        CurrentItemRead(queue, flag).takeIf { it.readsItem() }
    }
}

private fun CurrentItemRead.readsItem() =
    queue.parameterTypes == listOf("Z") && queue.returnType.startsWith('L') && flag.proto == "()Z"

private fun MethodRef.queueResult() = name == "<init>" && parameterTypes in listOf(
    listOf(DOWNLOAD_LIST, OPTIONAL, "I"), listOf(DOWNLOAD_OBJECT, DOWNLOAD_OBJECT, "I"),
)

/** Preserve the one native occurrence when changing its renderer, position or playback mode. */
internal fun PatchRuntime.prepareDownloadedQueuePill(command: String): () -> Unit {
    val wrapper = method("Music queue mode counterpart") { strings("Counterpart renderer absent in response. ") }.owner
    val renderer = klass(wrapper).classDef.instanceFields.groupingBy { it.fieldType }.eachCount()
        .entries.single { it.value >= 4 }.key
    val initial = method("Music single-renderer queue item") {
        name("<init>")
        paramCount(3)
        param(1, renderer)
        param(2, "Z")
        custom { parameterTypes[0] in listOf("J", "Ljava/lang/Long;") && classDef.fields.size == 3 &&
            classDef.instanceFields.count { it.fieldType == renderer } == 1 }
    }
    val item = klass(initial.owner)
    val field = item.classDef.instanceFields.single { it.fieldType == renderer }.ref
    val replace = item.classDef.methods.single { !it.isStatic && it.proto == "($renderer)V" }.downloadTarget()
    val default = downloadProtoDefault(renderer)
    // Up to 9.45 the toggle's view listens to the queue items itself; 9.50 moved that to its press owner.
    val pillListener = methods("Music queue counterpart pill binding") {
        returns("V")
        paramCount(1)
        custom { instructions.take(3).map { it.opcode } == listOf(Opcode.INSTANCE_OF, Opcode.XOR_INT_LIT8,
            Opcode.IPUT_BOOLEAN) && instructions[0].typeRef == item.descriptor }
    }.all.singleOrNull()
    val press = downloadedPillPress
    val owner = klass(press.owner)
    val view = klass(pillListener?.owner ?: method("Music queue counterpart pill view") {
        name("<init>")
        custom { classDef.instanceFields.count { it.fieldType == owner.descriptor } == 1 &&
            classDef.instanceFields.count { it.fieldType == TOGGLE_VIEW } == 1 }
    }.owner)
    val ownerOnView = view.classDef.instanceFields.single { it.fieldType == owner.descriptor }.ref
    val possibleEndpoints = owner.classDef.methods.flatMap { m -> m.instructions.filter { it.opcode == Opcode.INVOKE_INTERFACE }
        .mapNotNull { it.methodRef }.filter { it.returnType == "V" && it.parameterTypes.size == 1 }
        .map { it.parameterTypes.single() } }.toSet()
    val hashed = item.watchMethod("hashCode", "()I").method.instructions.mapNotNull { it.methodRef }
        .filter { it.definingClass == item.descriptor && it.parameterTypes.isEmpty() }.map { it.name }.toSet()
    val (reference, endpoint) = item.classDef.methods.filter { it.name in hashed }.mapNotNull { m ->
        val endpoint = bytecode.findClass(m.returnType)?.instanceFields?.singleOrNull { it.fieldType in possibleEndpoints }
        endpoint?.let { m.downloadTarget() to it.ref }
    }.single()
    val navigation = press.method.instructions.filter { it.opcode == Opcode.INVOKE_INTERFACE }.mapNotNull { it.methodRef }
        .filter { it.returnType == "V" }.distinct().let { calls ->
            calls.singleOrNull { it.parameterTypes == listOf(endpoint.fieldType) } ?: calls.single {
                it.parameterTypes.size == 3 && it.parameterTypes.first() == DOWNLOAD_OBJECT && it.parameterTypes.last() == PAIR
            }
        }
    val navigator = owner.classDef.instanceFields.single { it.fieldType == navigation.definingClass }.ref
    val context = if (navigation.parameterTypes.size == 1) null else
        owner.classDef.instanceFields.single { it.fieldType == navigation.parameterTypes[1] }.ref
    // The queue and the flag sit in the view (up to 9.45) or privately in the owner (9.50).
    val holder = if (pillListener != null) view else owner
    val read = if (pillListener != null) {
        val listener = pillListener.method.ref()
        view.classDef.methods.firstNotNullOf { it.listenerCurrentItem(listener) }
    } else {
        owner.classDef.methods.firstNotNullOf { it.ownerCurrentItem() }
    }
    val queueField = holder.classDef.instanceFields.single { it.fieldType == read.queue.definingClass }.ref
    val flagField = holder.classDef.instanceFields.single { it.fieldType == read.flag.definingClass }.ref
    val currentItem = klass(read.queue.definingClass).watchMethod(read.queue.name, read.queue.proto)
    val flagRead = klass(read.flag.definingClass).watchMethod(read.flag.name, read.flag.proto)
    val click = method("Music downloaded pill click") {
        name("onClick")
        params("Landroid/view/View;")
        returns("V")
        calls { owner(press.owner); name(press.name); params(); returns("V") }
        custom { "Landroid/view/View\$OnClickListener;" in classDef.interfaces }
    }
    val clickView = click.points { opcode(Opcode.IGET_OBJECT); where { fieldRef == ownerOnView } }.all.first().writer(0)
        .captureAs("downloadedModePill", view.descriptor)
    val start = method("Music queue start choice") {
        custom {
            val calls = instructions.mapNotNull { it.methodRef }
            calls.any { it.name == "<init>" && it.parameterTypes == listOf(DOWNLOAD_LIST, OPTIONAL, "I") } ||
                calls.any { it.queueResult() } && calls.any { it.returnType == item.descriptor } &&
                calls.any { it.definingClass == OPTIONAL && it.name == "empty" }
        }
    }
    val index = start.points { where { methodRef?.queueResult() == true } }.all.first()
        .captureArgumentAs("downloadedQueueStartItems", 1, DOWNLOAD_LIST).captureArgumentAs("downloadedQueueStart", 3, "I")
    val positions = methods("Music native Song Video playback offset") { strings("avSwitchPlaybackStartTime") }.all
        .flatMap { target -> target.method.instructions.windowed(3).mapNotNull { (call, result, store) ->
            store.fieldRef?.takeIf { store.opcode == Opcode.IPUT_WIDE && result.opcode == Opcode.MOVE_RESULT_WIDE &&
                call.methodRef?.let { it.definingClass == "Ljava/lang/Long;" && it.name == "longValue" } == true }
        } }.distinct().single()
    val requestBuilder = klass(positions.definingClass)
    val requestCommand = requestBuilder.classDef.instanceFields.single { it.fieldType == command }.ref
    val build = requestBuilder.classDef.methods.single {
        !it.isStatic && it.parameterTypes.isEmpty() && it.returnType.startsWith('L') && !it.returnType.startsWith("Ljava/")
    }.downloadTarget()
    return {
        val proto = klass(renderer)
        proto.classDef.addInterface("${DOWNLOADS_PACKAGE}QueueItems\$Renderer;")
        proto.addMethod("rvxWithBytes", "([B)$DOWNLOAD_OBJECT") { returnValue(parseDownloadProto(default, param(0))) }
        item.classDef.addInterface("${DOWNLOADS_PACKAGE}QueueItems\$Item;")
        item.addMethod("rvxRenderer", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(field)) }
        item.addMethod("rvxReplace", "($DOWNLOAD_OBJECT)V") {
            thisObject.set(field, param(0).cast(renderer))
            returnVoid()
        }
        initial.after { QueueItems.onQueueItem(thisObject) }
        replace.after { QueueItems.onQueueItem(thisObject) }
        owner.classDef.addInterface("${DOWNLOADS_PACKAGE}QueueItems\$PillOwner;")
        owner.classDef.methods.singleOrNull { it.name == "<init>" }?.downloadTarget()?.after {
            QueueItems.onPillOwner(thisObject)
        }
        owner.addMethod("rvxNavigate", "($DOWNLOAD_OBJECT)V") {
            val target = param(0).cast(item.descriptor).call(reference)
            whenNull(target) { returnVoid() }
            val service = thisObject.field(navigator)
            val edge = target.field(endpoint)
            if (context == null) service.callInterface(navigation.definingClass, navigation.name, navigation.proto, edge)
            else service.callInterface(navigation.definingClass, navigation.name, navigation.proto,
                edge, thisObject.field(context), nullObject)
            returnVoid()
        }
        view.classDef.addInterface("${DOWNLOADS_PACKAGE}QueueItems\$PillView;")
        view.addMethod("rvxOwner", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(ownerOnView)) }
        holder.addMethod("rvxCurrentItem", "()$DOWNLOAD_OBJECT") {
            returnValue(thisObject.field(queueField).call(currentItem, thisObject.field(flagField).call(flagRead)))
        }
        if (holder != view) {
            view.addMethod("rvxCurrentItem", "()$DOWNLOAD_OBJECT") {
                returnValue(thisObject.field(ownerOnView).callVirtual(owner.descriptor, "rvxCurrentItem",
                    "()$DOWNLOAD_OBJECT"))
            }
        }
        clickView.after { whenTrue(QueueItems.onPillClick(capture("downloadedModePill"))) { returnVoid() } }
        index.before {
            val start = capture("downloadedQueueStart")
            start.assign(QueueItems.startIndex(capture("downloadedQueueStartItems"), start))
        }
        build.before {
            thisObject.set(positions, QueueItems.startPosition(thisObject.field(requestCommand), thisObject.field(positions)))
        }
    }
}
