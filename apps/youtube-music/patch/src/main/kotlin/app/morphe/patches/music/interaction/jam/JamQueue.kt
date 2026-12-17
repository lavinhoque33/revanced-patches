/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3014
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.jam

import app.morphe.extension.music.patches.jam.bindings.JamCompletion
import app.morphe.extension.music.patches.jam.bindings.JamMenu
import app.morphe.extension.music.patches.jam.bindings.JamMirror
import app.morphe.extension.music.patches.jam.bindings.JamPlayback
import app.morphe.patches.music.utils.queue.LIST
import app.morphe.patches.music.utils.queue.NativeQueueAbi
import app.morphe.patches.music.utils.queue.OBJECT
import app.morphe.patches.music.utils.queue.ProtoAbi
import app.morphe.patches.music.utils.queue.QueueDisplayAbi
import app.morphe.patches.music.utils.queue.QueueStorageAbi
import app.morphe.patches.music.utils.queue.STRING
import app.morphe.patches.music.utils.queue.classOf
import app.morphe.patches.music.utils.queue.decode
import app.morphe.patches.music.utils.queue.interfaceClosure
import app.morphe.patches.music.utils.queue.resolveProto
import app.morphe.patches.music.utils.queue.target
import app.morphe.patches.music.utils.queue.ref
import app.morphe.patches.music.utils.queue.typeReferences
import app.reseam.patch.ClassTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val ITEM_ACCESS = $$"Lapp/morphe/extension/music/patches/jam/YouTubeMusicBridge$ItemAccess;"
private const val ARTWORK_ACCESS = $$"Lapp/morphe/extension/music/patches/jam/YouTubeMusicBridge$ArtworkAccess;"
private const val THUMBNAIL_ACCESS = $$"Lapp/morphe/extension/music/patches/jam/YouTubeMusicBridge$ThumbnailAccess;"
private const val QUEUE_ACCESS = $$"Lapp/morphe/extension/music/patches/jam/YouTubeMusicBridge$QueueAccess;"
private const val MENU_ROW = $$"Lapp/morphe/extension/music/patches/jam/JamMenu$Row;"
private const val NATIVE_LIST = "Lapp/morphe/extension/music/patches/jam/NativeQueueList;"
private const val VIEW = "Landroid/view/View;"
private const val OBJECT_ARRAY = "[Ljava/lang/Object;"
private const val MIRROR_PASS_THROUGH = -2

/** What Jam needs of the native queue beyond the shared bridge: creating items, ordering and artwork. */
internal data class JamQueueAbi(
    val itemProto: ProtoAbi,
    val factory: FieldRef,
    val createItem: Method,
    val selection: Method,
    val notifierType: String,
    val notifyMove: Method,
    val provider: FieldRef,
    val providerMethod: MethodRef,
    val artwork: Method,
    val artworkList: FieldRef,
    val thumbnailType: String,
    val thumbnailUrl: FieldRef,
)

private fun PatchRuntime.declaredMethod(ref: MethodRef): Method =
    classOf(ref.definingClass).methods.single { it.name == ref.name && it.proto == ref.proto }

private fun PatchRuntime.isList(type: String) = type == LIST || LIST in interfaceClosure(type)

/** Resolves the Jam-only queue members from the shared [queue]. Fails before anything is changed. */
internal fun PatchRuntime.resolveJamQueue(queue: NativeQueueAbi): JamQueueAbi {
    val factoryTypes = queue.manager.fields.map { it.fieldType }.toSet()
    val creators = queue.item.implementations.flatMap { classOf(it).methods }.filter {
        it.name == "<init>" && it.parameterTypes.size == 3 && it.parameterTypes[0] == "J" &&
            it.parameterTypes[1].startsWith("L") && it.parameterTypes[2].startsWith("L") &&
            it.parameterTypes[2] in factoryTypes
    }
    val createItem = creators.singleOrNull() ?: error("Missing or ambiguous queue item constructor: " +
        "${creators.map { it.ref() }} among ${queue.item.implementations} (manager ${queue.manager.descriptor})")
    val factory = queue.manager.fields.singleOrNull { it.fieldType == createItem.parameterTypes[2] }?.ref
        ?: error("Missing or ambiguous queue item factory")
    val selection = resolveSelection(queue)
    val (notifierType, provider, providerMethod) = resolveMoveProvider(queue)
    val notifyMove = classOf(notifierType).methods.singleOrNull { method ->
        method.returnType == "V" && method.parameterTypes.size == 2 &&
            method.parameterTypes[0] == method.parameterTypes[1] &&
            queue.primary.commitMove.instructions.any { it.methodRef == method.ref() }
    } ?: error("Missing or ambiguous queue move notifier")
    val artwork = resolveArtwork(queue)

    return JamQueueAbi(
        itemProto = resolveProto(createItem.parameterTypes[1], "queue item"),
        factory = factory,
        createItem = createItem,
        selection = selection,
        notifierType = notifierType,
        notifyMove = notifyMove,
        provider = provider,
        providerMethod = providerMethod,
        artwork = artwork.accessor,
        artworkList = artwork.list,
        thumbnailType = artwork.thumbnailType,
        thumbnailUrl = artwork.thumbnailUrl,
    )
}

private data class ArtworkParts(
    val accessor: Method,
    val list: FieldRef,
    val thumbnailType: String,
    val thumbnailUrl: FieldRef,
)

private fun PatchRuntime.resolveSelection(queue: NativeQueueAbi): Method {
    val itemType = queue.item.type
    val persistentId = queue.item.persistentId
    val candidates = methods("JamQueueSelection") {
        returns("Z")
        params(itemType, "Z")
        custom {
            instructions.any {
                it.opcode == Opcode.IGET_OBJECT && it.fieldRef?.definingClass == owner &&
                    it.fieldRef?.fieldType == itemType
            } && instructions.any { calls(it, itemType, persistentId) }
        }
    }.all.map { it.method }

    return candidates.singleOrNull() ?: error("Missing or ambiguous queue selection comparator")
}

/** True if [instruction] calls [target] through [receiverType], which may declare it in a super type. */
private fun calls(instruction: Instruction, receiverType: String, target: Method): Boolean {
    val call = instruction.methodRef ?: return false

    return call.definingClass == receiverType && call.name == target.name && call.proto == target.proto
}

/** The notifier the stock removal tells about a moved item, and how the manager reaches it. */
private fun PatchRuntime.resolveMoveProvider(queue: NativeQueueAbi): Triple<String, FieldRef, MethodRef> {
    val closure = interfaceClosure(queue.item.type) + queue.item.type
    val notifier = queue.remove.instructions.mapNotNull { it.methodRef }.filter { call ->
        call.returnType == "V" && call.parameterTypes.size == 2 && call.parameterTypes[1] == "Z" &&
            call.parameterTypes[0] in closure
    }.map { it.definingClass }.distinct().singleOrNull() ?: error("Missing or ambiguous queue removal notifier")
    val code = queue.remove.instructions
    val cast = code.indexOfFirst { it.opcode == Opcode.CHECK_CAST && it.typeRef == notifier }
    check(cast >= 3) { "Missing queue notifier cast" }
    check(code[cast - 1].opcode == Opcode.MOVE_RESULT_OBJECT) { "Unexpected queue notifier provider" }
    val provider = checkNotNull(code[cast - 2].methodRef) { "Missing queue notifier provider call" }
    check(provider.parameterTypes.isEmpty() && provider.returnType == OBJECT) { "Unexpected queue notifier provider" }
    val field = code[cast - 3].fieldRef
    check(
        code[cast - 3].opcode == Opcode.IGET_OBJECT && field != null &&
            field.definingClass == queue.manager.descriptor && field.fieldType == provider.definingClass,
    ) { "Unexpected queue notifier provider field" }

    return Triple(notifier, field, provider)
}

private fun PatchRuntime.resolveArtwork(queue: NativeQueueAbi): ArtworkParts {
    val candidates = classOf(queue.item.metadataType).methods
        .filter { it.parameterTypes.isEmpty() && it.returnType.startsWith("L") }
        .flatMap { accessor ->
            val artworkClass = bytecode.findClass(accessor.returnType) ?: return@flatMap emptyList()
            val lists = artworkClass.fields.filter { isList(it.fieldType) }
            if (lists.size != 1) return@flatMap emptyList()

            val list = lists.single().ref
            val thumbnail = resolveThumbnailType(list) ?: return@flatMap emptyList()
            val url = classOf(thumbnail).instanceFields.singleOrNull { it.fieldType == STRING }?.ref
                ?: error("Missing or ambiguous queue thumbnail URL")

            listOf(ArtworkParts(accessor, list, thumbnail, url))
        }

    return candidates.singleOrNull() ?: error("Missing or ambiguous queue artwork accessor (${candidates.size})")
}

/** The thumbnail entry type the code that reads [artworkList] works with, if there is exactly one. */
private fun PatchRuntime.resolveThumbnailType(artworkList: FieldRef): String? {
    val users = methods("JamQueueArtworkUsage") {
        custom { instructions.any { it.fieldRef == artworkList } }
    }.all.map { it.method }
    val candidates = users.flatMap { it.typeReferences() }.distinct().filter(::isThumbnailEntry)
    check(candidates.size <= 1) { "Ambiguous queue thumbnail entry: $candidates" }

    return candidates.singleOrNull()
}

/** A thumbnail entry holds one URL and at least two sizes, and nothing else. */
private fun PatchRuntime.isThumbnailEntry(type: String): Boolean {
    val fields = bytecode.findClass(type)?.instanceFields ?: return false

    return fields.count { it.fieldType == STRING } == 1 && fields.count { it.fieldType == "I" } >= 2 &&
        fields.all { it.fieldType == STRING || it.fieldType == "I" }
}

/** Installs the Jam-only queue hooks and accessors. [resolveJamQueue] has already found every member. */
internal fun PatchRuntime.installJamQueue(queue: NativeQueueAbi, jam: JamQueueAbi) {
    val manager = queue.manager.target()
    val storage = queue.storage

    installDisplayAccess(manager, storage, queue.primary, "DisplayedList")
    installDisplayAccess(manager, storage, queue.autoplay, "DisplayedAutoplay")
    listOf(queue.primary, queue.autoplay).distinctBy { it.type }.forEach(::installDisplayInterception)

    manager.addMethod("patch_jamCreateItem", "([BJ)$OBJECT") {
        val proto = decode(jam.itemProto, param(0))
        val factory = thisObject.field(jam.factory)
        returnValue(newInstance(jam.createItem.owner, jam.createItem.proto, param(1), proto, factory))
    }
    manager.addMethod("patch_jamMoveLane", "(III)V") {
        val lane = thisObject.field(storage.field).call(storage.lane.target(), param(0))
        lane.call(storage.laneMove.target(), param(1), param(2))
        returnVoid()
    }
    val providerTarget = declaredMethod(jam.providerMethod).target()
    manager.addMethod("patch_jamNotifyMove", "($OBJECT$OBJECT)V") {
        val type = jam.notifyMove.parameterTypes[0]
        val provider = thisObject.field(jam.provider).call(providerTarget)
        provider.cast(jam.notifierType).call(jam.notifyMove.target(), param(0).cast(type), param(1).cast(type))
        returnVoid()
    }

    jam.selection.target().before {
        val selected = JamMirror.selection(param(0))
        whenEqual(selected, int(1)) { returnTrue() }
        whenEqual(selected, int(0)) { returnFalse() }
    }

    installCompletion(queue)
    installNativeQueueList(queue)
    installItemAccess(queue, jam)
}

private fun installDisplayAccess(
    manager: ClassTarget,
    storage: QueueStorageAbi,
    display: QueueDisplayAbi,
    property: String,
) {
    manager.addMethod("patch_jam$property", "()$OBJECT") {
        returnValue(thisObject.field(display.managerField).field(display.list))
    }
    manager.addMethod("patch_jam$property", "($OBJECT)V") {
        val controller = thisObject.field(display.managerField)
        val previous = controller.field(display.list)
        whenNotNull(previous) { previous.call(storage.detachListener.target(), controller) }

        val lane = param(0).cast(storage.laneType)
        controller.set(display.list, lane)
        lane.call(storage.attachListener.target(), controller)
        controller.call(display.refresh.target())
        returnVoid()
    }
}

/** Lets a mirrored queue answer the display's current index and move before the stock code runs. */
private fun PatchRuntime.installDisplayInterception(display: QueueDisplayAbi) {
    display.currentIndex.target().before {
        val index = JamMirror.current(thisObject.field(display.list))
        whenNotEqual(index, int(MIRROR_PASS_THROUGH)) { returnValue(index) }
    }
    display.commitMove.target().before {
        whenTrue(JamMirror.move(thisObject.field(display.list), param(0), param(1))) {
            thisObject.set(display.pendingMove, nullObject)
            returnVoid()
        }
    }
}

private fun PatchRuntime.installCompletion(queue: NativeQueueAbi) {
    val callback = queue.callback

    callback.constructor.target().after { JamCompletion.attach(thisObject) }
    callback.success.target().after {
        val items = param(0).cast(callback.responseType).field(callback.responseItems)
        JamCompletion.succeeded(thisObject, items, thisObject.field(callback.manager).cast(QUEUE_ACCESS))
    }
    callback.failure.target().after { JamCompletion.failed(thisObject) }
}

/** The extension's queue list stands in for a native lane, so the displays can show a mirrored queue. */
private fun PatchRuntime.installNativeQueueList(queue: NativeQueueAbi) {
    val storage = queue.storage
    val list = klass(NATIVE_LIST)

    list.classDef.addInterface(storage.laneType)
    list.addMethod(storage.laneMove.name, "(II)V") {
        thisObject.callVirtual(NATIVE_LIST, "move", "(II)V", param(0), param(1))
        returnVoid()
    }
    list.addMethod(storage.attachListener.name, "(${storage.listenerType})V") {
        thisObject.callVirtual(NATIVE_LIST, "addListener", "($OBJECT)V", param(0))
        returnVoid()
    }
    list.addMethod(storage.detachListener.name, "(${storage.listenerType})V") {
        thisObject.callVirtual(NATIVE_LIST, "removeListener", "($OBJECT)V", param(0))
        returnVoid()
    }
}

private fun PatchRuntime.installItemAccess(queue: NativeQueueAbi, jam: JamQueueAbi) {
    val payload = queue.row.menuPayload

    queue.item.implementations.forEach { implementation ->
        val item = klass(implementation)
        item.classDef.addInterface(ITEM_ACCESS)
        item.addMethod("patch_jamArtwork", "()$OBJECT") { returnValue(thisObject.call(jam.artwork.target())) }
        item.addMethod("patch_jamMenuPayload", "()$OBJECT") { returnValue(thisObject.cast(payload)) }
    }

    val artwork = klass(jam.artwork.returnType)
    artwork.classDef.addInterface(ARTWORK_ACCESS)
    artwork.addMethod("patch_jamThumbnailEntries", "()$OBJECT_ARRAY") {
        returnValue(thisObject.field(jam.artworkList).callInterface(LIST, "toArray", "()$OBJECT_ARRAY"))
    }

    val thumbnail = klass(jam.thumbnailType)
    thumbnail.classDef.addInterface(THUMBNAIL_ACCESS)
    thumbnail.addMethod("patch_jamThumbnailUrl", "()$STRING") { returnValue(thisObject.field(jam.thumbnailUrl)) }
}

/** Gives the queue row the song menu and the Jam hooks on binding and tapping. */
internal fun PatchRuntime.installJamRow(queue: NativeQueueAbi) {
    val row = queue.row
    val target = klass(row.type)
    val dispatchTarget = declaredMethod(row.menuDispatch).target()

    target.classDef.addInterface(MENU_ROW)
    target.addMethod("patch_jamMenuItem", "()$OBJECT") { returnValue(thisObject.field(row.item)) }
    target.addMethod("patch_jamShowMenu", "($VIEW$OBJECT)V") {
        val menu = param(1).cast(queue.item.metadataType).call(row.menuAccessor.target())
        whenNotNull(menu) {
            val payload = param(1).cast(ITEM_ACCESS).callInterface(ITEM_ACCESS, "patch_jamMenuPayload", "()$OBJECT")
            val presenter = thisObject.field(row.menuPresenter)
            val context = thisObject.field(row.menuContext)
            presenter.call(dispatchTarget, menu, param(0), payload, context)
        }
        returnVoid()
    }

    row.bind.target().after {
        JamMenu.bind(thisObject.call(row.rootView.target()), thisObject.cast(MENU_ROW), param(2))
    }
    row.click.target().before {
        whenTrue(JamPlayback.queueTap(thisObject.field(row.item))) { returnTrue() }
    }
}
