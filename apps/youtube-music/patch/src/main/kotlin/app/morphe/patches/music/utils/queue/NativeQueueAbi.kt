/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3014
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.utils.queue

import app.morphe.patches.music.utils.queue.QueueStorageAbi
import app.reseam.patch.PatchRuntime
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.typeRef
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

internal const val STRING = "Ljava/lang/String;"
internal const val EXECUTOR = "Ljava/util/concurrent/Executor;"
internal const val HANDLER = "Landroid/os/Handler;"
internal const val OPTIONAL = "Lj\$/util/Optional;"
internal const val VIEW = "Landroid/view/View;"

private const val SUCCESS_LOG = "MusicQueueCallback onSuccess, numItems"
private const val QUEUE_TARGET_LANES = 2

/** The watch page saves its background-playback state, which names the class that owns the current item. */
internal val WatchPageStateFingerprint = method("JamWatchPageStateFingerprint") {
    name("onSaveInstanceState")
    params("Landroid/os/Bundle;")
    returns("V")
    strings("background_failed", "background_start_time")
}

/** One display controller of the native queue: the primary lane or the autoplay lane. */
internal data class QueueDisplayAbi(
    val managerField: FieldRef,
    val type: String,
    val list: FieldRef,
    val handler: FieldRef,
    val refresh: Method,
    val currentIndex: Method,
    val commitMove: Method,
    val pendingMove: FieldRef,
)

/** The native callback that completes one enqueue. */
internal data class QueueCallbackAbi(
    val type: String,
    val constructor: Method,
    val manager: FieldRef,
    val success: Method,
    val failure: Method,
    val responseType: String,
    val responseItems: FieldRef,
)

/** The native queue item, called an occurrence: one row of the queue, with its own persistent id. */
internal data class QueueItemAbi(
    val type: String,
    val implementations: List<String>,
    val videoId: Method,
    val persistentId: Method,
    val metadataType: String,
    val title: Method,
    val artist: Method,
)

/** The native lookup that resolves one song's menu without queueing it. */
internal data class QueueMenuAbi(
    val dispatcher: FieldRef,
    val dispatch: Method,
    val responseType: String,
    val responseItems: FieldRef,
)

/** The watch page's current-item source, which the now-playing menu reads. */
internal data class CurrentItemAbi(val type: String, val accessor: Method)

/**
 * The row that shows one queue occurrence. The occurrence is the third parameter of [bind], and the
 * row view is the result of [rootView] on the row once [bind] has run.
 */
internal data class QueueRowAbi(
    val type: String,
    val item: FieldRef,
    val rootView: Method,
    val bind: Method,
    val click: Method,
    val menuAccessor: Method,
    val menuPresenter: FieldRef,
    val menuContext: FieldRef,
    val menuPayload: String,
    val menuDispatch: MethodRef,
)

/**
 * Every native member of the queue that Jam and Smart Shuffle share, resolved from stable relationships
 * outward from the queue operations manager. Nothing here names a host member.
 */
internal data class NativeQueueAbi(
    val manager: DexClass,
    val constructor: Method,
    val enqueue: Method,
    val command: ProtoAbi,
    val executor: FieldRef,
    val storage: QueueStorageAbi,
    val primary: QueueDisplayAbi,
    val autoplay: QueueDisplayAbi,
    val callback: QueueCallbackAbi,
    val item: QueueItemAbi,
    val remove: Method,
    val menu: QueueMenuAbi,
    val watchPage: DexClass,
    val currentItem: CurrentItemAbi,
    val row: QueueRowAbi,
)

/** Playback and queue mutation ABI; independent of handset row and watch-page binders. */
internal data class NativeQueueOwnerAbi(
    val manager: DexClass,
    val constructor: Method,
    val enqueue: Method,
    val command: ProtoAbi,
    val executor: FieldRef,
    val storage: QueueStorageAbi,
    val primary: QueueDisplayAbi,
    val autoplay: QueueDisplayAbi,
    val callback: QueueCallbackAbi,
    val remove: Method,
    val menu: QueueMenuAbi,
)

internal fun Method.ref() = MethodRef(owner, name, proto)

/** The type names this method casts to, constructs or tests. */
internal fun Method.typeReferences(): List<String> = instructions
    .filter { it.opcode == Opcode.CHECK_CAST || it.opcode == Opcode.NEW_INSTANCE || it.opcode == Opcode.INSTANCE_OF }
    .mapNotNull { it.typeRef }
    .distinct()

/** True if the method has instructions matching [steps], one after another in this order. */
internal fun Method.containsInOrder(vararg steps: (Instruction) -> Boolean): Boolean {
    var next = 0
    for (instruction in instructions) {
        if (next < steps.size && steps[next](instruction)) next++
    }
    return next == steps.size
}

internal fun PatchRuntime.classOf(type: String): DexClass =
    checkNotNull(bytecode.findClass(type)) { "Missing class $type" }

internal fun PatchRuntime.implementsType(type: String, parent: String) = parent in interfaceClosure(type)

private fun PatchRuntime.isList(type: String) = type == LIST || implementsType(type, LIST)

/** The classes of [type]'s implementations that can be instantiated. */
internal fun PatchRuntime.concreteImplementationsOf(type: String): List<DexClass> =
    bytecode.classesImplementing(type).filter { candidate ->
        val flags = candidate.info.accessFlags
        !AccessFlags.ABSTRACT.isSet(flags) && !AccessFlags.INTERFACE.isSet(flags)
    }.distinctBy { it.descriptor }

/**
 * Resolves the native queue once, from the queue operation outward. Every candidate is constrained by an
 * observed relationship and fails with a message naming the subsystem instead of picking a host member.
 */
internal fun PatchRuntime.resolveNativeQueue(): NativeQueueAbi {
    val owner = resolveNativeQueueOwner()
    val watchPage = WatchPageStateFingerprint.method.classDef
    val item = resolveItem(owner.remove, owner.command, watchPage)
    val currentItem = resolveCurrentItem(watchPage)
    return NativeQueueAbi(owner.manager, owner.constructor, owner.enqueue, owner.command, owner.executor,
        owner.storage, owner.primary, owner.autoplay, owner.callback, item, owner.remove, owner.menu, watchPage,
        currentItem, resolveQueueRow(item, watchPage, currentItem))
}

internal fun PatchRuntime.resolveNativeQueueOwner(): NativeQueueOwnerAbi {
    val enqueue = QueueEnqueueFingerprint.method
    val manager = enqueue.classDef
    val command = resolveProto(enqueue.parameterTypes.single(), "queue command")
    val constructor = manager.methods.single { it.name == "<init>" }
    val executor = manager.fields.singleOrNull { it.fieldType == EXECUTOR }?.ref
        ?: error("Missing or ambiguous native queue executor")
    val storage = resolveStorage(manager, enqueue)
    val (primary, autoplay) = resolveDisplays(manager, constructor, storage)
    val remove = resolveRemove(manager, primary, autoplay)

    return NativeQueueOwnerAbi(manager, constructor, enqueue, command, executor, storage, primary, autoplay,
        resolveCallback(enqueue, manager.descriptor), remove, resolveMenu(manager, enqueue, command))
}

private fun PatchRuntime.resolveDisplays(
    manager: DexClass,
    constructor: Method,
    storage: QueueStorageAbi,
): Pair<QueueDisplayAbi, QueueDisplayAbi> {
    val fields = manager.fields.filter { field ->
        val members = bytecode.findClass(field.fieldType)?.fields ?: return@filter false
        members.any { it.fieldType == storage.type } && members.any { it.fieldType == HANDLER } &&
            members.any { it.fieldType == storage.laneType }
    }
    check(fields.size == QUEUE_TARGET_LANES) {
        "Native queue displays: expected the primary and the autoplay one, found ${fields.size}"
    }
    val lanes = fields.associateWith { displayLane(constructor, it.ref) }
    val primary = fields.single { lanes.getValue(it) == 0 }
    val autoplay = fields.single { lanes.getValue(it) == 1 }

    return resolveDisplay(primary.ref, storage) to resolveDisplay(autoplay.ref, storage)
}

/** The lane number the constructor passes to the factory that builds the display stored in [field]. */
private fun displayLane(constructor: Method, field: FieldRef): Int {
    val code = constructor.instructions
    val store = code.indexOfFirst { it.opcode == Opcode.IPUT_OBJECT && it.fieldRef == field }
    check(store >= 2) { "Native queue display $field is not built by the constructor" }
    check(code.count { it.opcode == Opcode.IPUT_OBJECT && it.fieldRef == field } == 1) {
        "Native queue display $field is stored more than once"
    }
    check(code[store - 1].opcode == Opcode.MOVE_RESULT_OBJECT && code[store - 1].regA == code[store].regA) {
        "Native queue display $field is not the result of a factory"
    }
    val factory = code[store - 2]
    val call = checkNotNull(factory.methodRef) { "Native queue display $field has no factory call" }
    check(call.parameterTypes == listOf("I") && call.returnType == field.fieldType) {
        "Native queue display factory $call has an unexpected signature"
    }
    val registers = checkNotNull(factory.invokeRegisters)
    val laneRegister = registers[if (factory.opcode in STATIC_INVOKES) 0 else 1]
    val literal = (store - 3 downTo 0).map { code[it] }.first { it.regA == laneRegister && it.literal != null }

    return checkNotNull(literal.literal).toInt().also {
        check(it in 0 until QUEUE_TARGET_LANES) { "Unexpected native queue display lane $it" }
    }
}

private val STATIC_INVOKES = setOf(Opcode.INVOKE_STATIC, Opcode.INVOKE_STATIC_RANGE)

private fun PatchRuntime.resolveDisplay(managerField: FieldRef, storage: QueueStorageAbi): QueueDisplayAbi {
    val display = classOf(managerField.fieldType)
    val list = display.fields.single { it.fieldType == storage.laneType }.ref
    val handler = display.fields.single { it.fieldType == HANDLER }.ref
    val currentCall = storage.currentIndex.ref()
    val current = display.methods.single { method ->
        method.parameterTypes.isEmpty() && method.returnType == "I" &&
            method.instructions.any { it.methodRef == currentCall }
    }
    val refresh = display.methods.single { method ->
        val calls = method.instructions.mapNotNull { it.methodRef }
        method.parameterTypes.isEmpty() && method.returnType == "V" &&
            calls.any { it.name == "subList" && it.proto == "(II)$LIST" } &&
            calls.any { it.definingClass == LIST && it.name == "add" && it.proto == "(ILjava/lang/Object;)V" } &&
            calls.any { it.definingClass == LIST && it.name == "remove" && it.proto == "(I)Ljava/lang/Object;" }
    }
    val moveCall = storage.laneMove.ref()
    val move = display.methods.single { method ->
        method.proto == "(II)V" && method.instructions.any { it.methodRef == moveCall }
    }
    val pending = move.instructions.filter {
        it.opcode == Opcode.IPUT_OBJECT && it.fieldRef?.definingClass == display.descriptor
    }.mapNotNull { it.fieldRef }.distinct().singleOrNull() ?: error("Missing or ambiguous pending move field")

    return QueueDisplayAbi(managerField, display.descriptor, list, handler, refresh, current, move, pending)
}

/** Removal updates both displays, unlike the lane operations. */
private fun resolveRemove(manager: DexClass, primary: QueueDisplayAbi, autoplay: QueueDisplayAbi): Method =
    manager.methods.single { method ->
        val fields = method.instructions.mapNotNull { it.fieldRef }
        method.returnType == "V" && method.parameterTypes.singleOrNull()?.startsWith("L") == true &&
            primary.managerField in fields && autoplay.managerField in fields
    }

private fun PatchRuntime.resolveItem(
    remove: Method,
    command: ProtoAbi,
    watchPage: DexClass,
): QueueItemAbi {
    val itemType = remove.parameterTypes.single()
    val implementations = concreteImplementationsOf(itemType)
    check(implementations.isNotEmpty()) { "Missing native queue item implementations" }
    val (videoId, persistentId) = resolveQueueOccurrenceIds(itemType, command.type)
    val shared = implementations.map { interfaceClosure(it.descriptor) }.reduce { left, right -> left intersect right }
    val metadata = shared.mapNotNull(bytecode::findClass).filter { owner ->
        owner.methods.any {
            it.parameterTypes.isEmpty() && it.returnType.startsWith("L") && hasListField(it.returnType)
        } &&
            owner.methods.count { it.parameterTypes.isEmpty() && it.returnType == STRING } == 2
    }.distinctBy { it.descriptor }.single()
    val texts = metadata.methods.filter { it.parameterTypes.isEmpty() && it.returnType == STRING }
    val binding = watchPage.methods.single { method ->
        method.parameterTypes == listOf(OPTIONAL) && method.returnType == "V" &&
            texts.all { text -> method.instructions.any { it.methodRef == text.ref() } }
    }
    val title = texts.single { text -> binding.instructions.count { it.methodRef == text.ref() } >= 2 }
    val artist = (texts - title).single()

    return QueueItemAbi(
        itemType, implementations.map { it.descriptor }, videoId, persistentId, metadata.descriptor, title, artist,
    )
}

/** Both identities belong to the native occurrence, not to the enclosing media item or a handset row. */
internal fun PatchRuntime.resolveQueueOccurrenceIds(itemType: String, commandType: String): Pair<Method, Method> {
    val closure = interfaceClosure(itemType).mapNotNull(bytecode::findClass)
    val persistentId = closure.filter { owner ->
        owner.methods.any { it.returnType == commandType && it.parameterTypes.isEmpty() }
    }.flatMap { it.methods }.single { it.returnType == "J" && it.parameterTypes.isEmpty() }
    val videoId = closure.mapNotNull { owner ->
        owner.methods.singleOrNull { it.parameterTypes.isEmpty() && it.returnType == STRING }
    }.single()
    return videoId to persistentId
}

private fun PatchRuntime.hasListField(type: String) =
    bytecode.findClass(type)?.fields?.any { isList(it.fieldType) } == true

private fun PatchRuntime.resolveCallback(enqueue: Method, managerType: String): QueueCallbackAbi {
    val constructors = enqueue.instructions.mapNotNull { it.methodRef }.filter { it.name == "<init>" }
    val constructor = constructors.mapNotNull { call ->
        bytecode.findClass(call.definingClass)?.methods?.singleOrNull { it.name == "<init>" && it.proto == call.proto }
    }.single { candidate ->
        candidate.instructions.any { it.opcode == Opcode.IPUT_OBJECT && it.fieldRef?.fieldType == managerType }
    }
    val callback = constructor.classDef
    val manager = callback.fields.single { it.fieldType == managerType }.ref
    val success = callback.methods.single { method ->
        method.instructions.any { it.stringValue?.startsWith(SUCCESS_LOG) == true }
    }
    val responseType = success.typeReferences().filter { hasListField(it) }.single()
    val responseItems = classOf(responseType).fields.single { isList(it.fieldType) }.ref
    // This is the native future failure callback, not another patch's success adapter.
    val failure = callback.methods.single {
        it.returnType == "V" && it.parameterTypes == listOf("Ljava/lang/Throwable;")
    }

    return QueueCallbackAbi(callback.descriptor, constructor, manager, success, failure, responseType, responseItems)
}

private fun PatchRuntime.resolveMenu(manager: DexClass, enqueue: Method, command: ProtoAbi): QueueMenuAbi {
    val dispatcherTypes = manager.fields.map { it.fieldType }.toSet()
    val dispatchers = dispatcherTypes.mapNotNull(bytecode::findClass).flatMap { it.methods }.filter {
        it.parameterTypes == listOf(command.type, EXECUTOR) && it.returnType.startsWith("L")
    }
    // Class merging can give unrelated manager fields the same type, so follow the enqueue path.
    val reads = enqueue.instructions.filter { it.opcode == Opcode.IGET_OBJECT }.mapNotNull { it.fieldRef }
        .filter { it.definingClass == manager.descriptor }
    val dispatch = dispatchers.single { candidate -> reads.any { it.fieldType == candidate.owner } }
    val dispatcher = reads.filter { it.fieldType == dispatch.owner }.distinct().single()
    val dispatcherFieldTypes = classOf(dispatcher.fieldType).fields.map { it.fieldType }.toSet()
    val mappers = dispatch.typeReferences().mapNotNull(bytecode::findClass).filter { owner ->
        owner.methods.any { it.proto == "(Ljava/lang/Object;)Ljava/lang/Object;" } &&
            owner.methods.any { constructor ->
                constructor.name == "<init>" && constructor.parameterTypes.any { it in dispatcherFieldTypes }
            }
    }
    val responseTypes = mappers.flatMap { owner ->
        owner.methods.filter { it.proto == "(Ljava/lang/Object;)Ljava/lang/Object;" }.flatMap { it.typeReferences() }
    }.toSet()
    val response = responseTypes.mapNotNull(bytecode::findClass).filter { owner ->
        owner.fields.count { isList(it.fieldType) } == 1 &&
            owner.methods.any { it.name == "<init>" && it.parameterTypes.any(::isList) }
    }.distinctBy { it.descriptor }.single()
    val items = response.fields.single { isList(it.fieldType) }.ref

    return QueueMenuAbi(dispatcher, dispatch, response.descriptor, items)
}

private fun PatchRuntime.resolveCurrentItem(watchPage: DexClass): CurrentItemAbi {
    val start = watchPage.methods.single { it.name == "onStart" && it.proto == "()V" }
    val accessor = start.instructions.mapNotNull { it.methodRef }.first {
        it.returnType == OPTIONAL && it.parameterTypes.isEmpty()
    }
    check(start.instructions.any { it.methodRef?.isOptionalPresent() == true })
    check(watchPage.fields.any { it.fieldType == accessor.definingClass }) {
        "The current item is not owned by the watch page"
    }
    val method = classOf(accessor.definingClass).methods.single {
        it.name == accessor.name && it.proto == accessor.proto
    }

    return CurrentItemAbi(accessor.definingClass, method)
}

private fun PatchRuntime.resolveQueueRow(
    item: QueueItemAbi,
    watchPage: DexClass,
    current: CurrentItemAbi,
): QueueRowAbi {
    val currentCall = current.accessor.ref()
    val entry = resolveMenuEntry(watchPage, current, currentCall)
    val menuDispatch = checkNotNull(entry.instructions.firstNotNullOf { instruction ->
        instruction.methodRef?.takeIf(::isMenuDispatch)
    })
    val itemTypes = (listOf(item.type) + item.implementations).distinct()
    val candidates = itemTypes.flatMap { itemType -> queueRowBinders(itemType) }.mapNotNull { (row, bind, itemField) ->
        val root = row.methods.filter { it.parameterTypes.isEmpty() && it.returnType == VIEW }.singleOrNull()
            ?: return@mapNotNull null
        val click = row.methods.filter { it.proto == "($VIEW)Z" }.singleOrNull() ?: return@mapNotNull null
        val menuType = menuDispatch.parameterTypes[0]
        val menuAccessor = classOf(item.metadataType).methods.firstOrNull {
            it.parameterTypes.isEmpty() && it.returnType == menuType
        } ?: return@mapNotNull null
        val payloads = entry.instructions.mapNotNull { it.methodRef }.filter { call ->
            call.parameterTypes.isEmpty() && call.returnType == menuAccessor.returnType &&
                bytecode.findClass(call.definingClass)?.isInterface == true &&
                item.implementations.all { implementsType(it, call.definingClass) }
        }.map { it.definingClass }.distinct()
        check(payloads.size <= 1) { "Ambiguous queue menu payload: $payloads" }
        val payload = payloads.singleOrNull() ?: return@mapNotNull null
        val presenters = row.fields.filter { it.fieldType == menuDispatch.definingClass }
        check(presenters.size <= 1) { "Ambiguous queue row presenter in ${row.descriptor}" }
        val contexts = row.fields.filter { it.fieldType == menuDispatch.parameterTypes[3] }
        check(contexts.size <= 1) { "Ambiguous queue row context in ${row.descriptor}" }

        QueueRowAbi(
            type = row.descriptor,
            item = itemField,
            rootView = root,
            bind = bind,
            click = click,
            menuAccessor = menuAccessor,
            menuPresenter = (presenters.singleOrNull() ?: return@mapNotNull null).ref,
            menuContext = (contexts.singleOrNull() ?: return@mapNotNull null).ref,
            menuPayload = payload,
            menuDispatch = menuDispatch,
        )
    }.distinctBy { it.type to it.bind.descriptor }

    return candidates.singleOrNull() ?: error("Missing or ambiguous native queue row (${candidates.size} candidates)")
}

/** The method that opens the menu of the current item. It may sit in a helper class of the watch page. */
private fun PatchRuntime.resolveMenuEntry(
    watchPage: DexClass,
    current: CurrentItemAbi,
    currentCall: MethodRef,
): Method {
    val entries = methods("JamQueueMenuEntry") {
        returns("V")
        calls(currentCall)
        custom {
            containsInOrder(
                { it.methodRef?.let(::isRequireActivity) == true },
                { it.opcode == Opcode.IGET_OBJECT && it.fieldRef?.definingClass == watchPage.descriptor &&
                    it.fieldRef?.fieldType == current.type },
                { it.methodRef == currentCall },
                { it.methodRef?.isOptionalPresent() == true },
                { it.methodRef?.let(::isMenuDispatch) == true },
            )
        }
    }.all.map { it.method }

    return entries.singleOrNull() ?: error("Missing or ambiguous native queue menu entry (${entries.size} candidates)")
}

private fun isRequireActivity(call: MethodRef) = call.name == "requireActivity" && call.parameterTypes.isEmpty()

private fun MethodRef.isOptionalPresent() = definingClass == OPTIONAL && name == "isPresent"

private fun isMenuDispatch(call: MethodRef) =
    call.returnType == "V" && call.parameterTypes.size == 4 && call.parameterTypes[1] == VIEW &&
        call.parameterTypes[0].startsWith("L") && call.parameterTypes[2].startsWith("L") &&
        call.parameterTypes[3].startsWith("L")

/** Row binders for one occurrence type: `(L, L, item)V` on a class that keeps the item in a field. */
private fun PatchRuntime.queueRowBinders(itemType: String): List<Triple<DexClass, Method, FieldRef>> =
    bytecode.classes.flatMap { owner ->
        owner.methods.mapNotNull { method ->
            if (method.returnType != "V" || method.parameterTypes.size != 3) return@mapNotNull null
            if (!method.parameterTypes[0].startsWith("L") || !method.parameterTypes[1].startsWith("L")) {
                return@mapNotNull null
            }
            if (method.parameterTypes[2] != itemType) return@mapNotNull null
            val store = method.instructions.firstOrNull {
                it.opcode == Opcode.IPUT_OBJECT && it.fieldRef?.fieldType == itemType &&
                    it.fieldRef?.definingClass == owner.descriptor
            }?.fieldRef ?: return@mapNotNull null
            Triple(owner, method, store)
        }
    }
