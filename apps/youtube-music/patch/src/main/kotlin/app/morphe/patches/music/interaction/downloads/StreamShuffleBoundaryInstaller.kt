/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.StreamShuffleBoundary
import app.reseam.patch.ClassTarget
import app.reseam.patch.CodeScope
import app.reseam.patch.MethodLocal
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.ValueRef
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.points
import app.reseam.patch.redirectTo
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef
import app.reseam.patch.types.NewField

private const val BOUNDARY = "${DOWNLOADS_PACKAGE}StreamShuffleBoundary"
private const val OPTIONAL = "Lj\$/util/Optional;"
private const val EMPTY = "$OPTIONAL->empty()$OPTIONAL"
private const val OBJECT_EQUALS = "Ljava/lang/Object;->equals(Ljava/lang/Object;)Z"
private const val LIST_CONTAINS = "Ljava/util/List;->contains(Ljava/lang/Object;)Z"
private const val LIST_GET = "Ljava/util/List;->get(I)Ljava/lang/Object;"
private const val LIST_SIZE = "Ljava/util/List;->size()I"
private const val LIST_IS_EMPTY = "Ljava/util/List;->isEmpty()Z"
private const val COMMIT_PLAYLIST = "rvxCommitShufflePlaylist"
private const val CLEAR_PLAYLIST = "rvxClearShufflePlaylist"

private data class BoundaryAbi(
    val selector: String, val modeOwner: String, val restoreOwner: String, val explicitRadio: String,
)

private val boundaryAbis = mapOf(
    "9.50.51" to BoundaryAbi("Liaz;", "Ljsf;", "Lidg;", "M"),
    "9.45.51" to BoundaryAbi("Lhzm;", "Ljor;", "Libp;", "L"),
    "9.40.51" to BoundaryAbi("Liag;", "Liyp;", "Lich;", "L"),
    "9.15.51" to BoundaryAbi("Lnxf;", "Loar;", "Lofq;", "F"),
    "8.30.54" to BoundaryAbi("Lnjc;", "Lnmn;", "Lnrs;", "C"),
    "8.28.54" to BoundaryAbi("Lnhv;", "Lnlg;", "Lnqk;", "B"),
    "8.12.54" to BoundaryAbi("Lnaz;", "Lnei;", "Lnix;", "A"),
)

/** The saved shuffle facts the boundary reuses: the native queue, its lane accessors and the applied panel. */
internal class ShuffleBoundarySite(
    val queue: ClassTarget,
    val base: String,
    val apply: MethodTarget,
    val modernCommit: MethodTarget?,
    val shuffle: MethodTarget,
    val baseline: FieldRef,
    val cursor: MethodTarget,
    val primarySize: MethodTarget,
    val row: MethodRef,
    val panelExtractor: MethodRef,
    val panelId: FieldRef,
    val proto: String,
)

/** [recordCommit] records the panel a legacy apply has just committed; modern commits record themselves. */
internal class ShuffleBoundary(
    val recordCommit: CodeScope.(queue: ValueRef, panel: ValueRef) -> Unit,
    val install: () -> Unit,
)

private fun MethodTarget.pointAt(index: Int): PointTarget =
    points { opcode(checkNotNull(method.instructions[index].opcode)) }.all.single { it.index == index }

private fun MethodTarget.receiver(): Int = method.registersSize - method.insSize

private fun PatchRuntime.enumConstant(type: String, label: String): FieldRef {
    val code = klass(type).classDef.methods.single { it.name == "<clinit>" }.instructions
    val name = code.indexOfFirst { it.stringValue == label }
    check(name >= 0) { "missing enum constant $label in $type" }
    return checkNotNull(code.drop(name + 1).first { it.opcode == Opcode.SPUT_OBJECT }.fieldRef).also {
        check(it.definingClass == type && it.fieldType == type) { "unrecognized enum constant $label" }
    }
}

private fun ClassTarget.addPublicField(name: String, type: String): FieldRef {
    classDef.addField(NewField(name, type, AccessFlags.PUBLIC.toUInt()))
    return FieldRef(descriptor, name, type)
}

private fun PatchRuntime.warnBoundary(part: String, failure: Exception) =
    log.warn("Downloads: $part not hooked on Music ${manifest.versionName}: ${failure.message}")

/**
 * Keeps a shuffled saved stream playlist in its own lane: automatic radio stays out of the primary lane, the
 * complete loaded playlist shuffles locally, and Undo restores the original order. Every stock hook is prepared
 * before any method changes, so an unfamiliar ABI keeps stock behavior.
 */
internal fun PatchRuntime.prepareStreamShuffleBoundary(site: ShuffleBoundarySite): ShuffleBoundary? = try {
    val abi = checkNotNull(boundaryAbis[manifest.versionName]) { "unknown local queue ABI" }
    val queue = site.queue
    val installSelector = prepareRadioAdmission(abi.selector, site)
    val installMode = prepareShuffleMode(site, abi.modeOwner)
    val retireIdentity = prepareShuffleIdentityRetirement(site, abi.explicitRadio)
    val installLocalShuffle = prepareCompleteLocalShuffle(site)
    val installRestore = prepareRestoredShufflePlaylist(site, abi.restoreOwner)
    val installModernRecord = site.modernCommit?.let { prepareModernCommitRecord(site, it) }
    val panelType = site.panelExtractor.returnType

    ShuffleBoundary({ owner, panel -> owner.callVirtual(queue.descriptor, COMMIT_PLAYLIST, "($panelType)V", panel) }) {
        queue.classDef.addInterface("$BOUNDARY\$Model;")
        val playlist = queue.addPublicField("rvxShufflePlaylist", DOWNLOAD_STRING)
        val localOverride = installLocalShuffle?.invoke()
        queue.addMethod(CLEAR_PLAYLIST, "()V") {
            thisObject.set(playlist, nullObject)
            if (localOverride != null) whenTrue(thisObject.field(localOverride)) {
                thisObject.set(localOverride, bool(false))
                thisObject.set(site.baseline, nullObject)
            }
            returnVoid()
        }
        queue.addMethod("rvxCommitShufflePlaylistId", "($DOWNLOAD_STRING)V") {
            thisObject.set(playlist, param(0))
            if (localOverride != null) thisObject.set(localOverride, bool(false))
            returnVoid()
        }
        val commitId = "($DOWNLOAD_STRING)V"
        queue.addMethod(COMMIT_PLAYLIST, "($panelType)V") {
            val panel = param(0)
            whenNull(panel) {
                thisObject.callVirtual(queue.descriptor, "rvxCommitShufflePlaylistId", commitId, nullObject)
                returnVoid()
            }
            thisObject.callVirtual(queue.descriptor, "rvxCommitShufflePlaylistId", commitId, panel.field(site.panelId))
            returnVoid()
        }
        queue.addMethod("rvxShuffleCommittedPlaylistId", "()$DOWNLOAD_STRING") {
            returnValue(thisObject.field(playlist))
        }
        queue.addMethod("rvxShufflePlaylistId", "()$DOWNLOAD_STRING") {
            val playlistId = thisObject.field(playlist)
            whenNull(playlistId) { returnNull() }
            val cursor = thisObject.call(site.cursor)
            whenEqual(callStatic("Ljava/lang/Integer;", "compareUnsigned", "(II)I", cursor,
                thisObject.call(site.primarySize, int(0))), int(-1)) { returnValue(playlistId) }
            returnNull()
        }
        retireIdentity()
        installMode()
        installSelector()
        installModernRecord?.invoke()
        installRestore?.invoke()
        log.info("Downloads: native stream shuffle boundary on Music ${manifest.versionName}.")
    }
} catch (failure: Exception) {
    warnBoundary("automatic shuffle boundary", failure)
    null
}

/** The modern commit's empty-list edge only updates metadata; past it, the accepted panel owns the queue. */
private fun prepareModernCommitRecord(site: ShuffleBoundarySite, stock: MethodTarget): () -> Unit {
    val code = stock.method.instructions
    check(stock.parameterTypes.first() == site.panelExtractor.returnType &&
        code[1].methodRef?.descriptor == LIST_IS_EMPTY && code[2].opcode == Opcode.MOVE_RESULT &&
        code[4].opcode == Opcode.IF_NEZ && code[4].regA == code[2].regA) { "unrecognized accepted native commit edge" }
    val accepted = stock.pointAt(5)
    val panelType = site.panelExtractor.returnType

    // A replay continuation calls the retained clone instead, and that never changes the source.
    return {
        accepted.before {
            thisObject.callVirtual(site.queue.descriptor, COMMIT_PLAYLIST, "($panelType)V", param(0))
        }
    }
}

private fun PatchRuntime.prepareShuffleIdentityRetirement(site: ShuffleBoundarySite, radioName: String): () -> Unit {
    val queue = site.queue
    val baseline = site.baseline
    // The small native baseline reset is also called during panel updates. Hook only the full queue reset.
    val clearBaseline = queue.classDef.methods.single { method ->
        val steps = method.instructions
        method.parameterTypes.isEmpty() && method.returnType == "V" && steps.size > 2 &&
            steps[0].opcode == Opcode.MONITOR_ENTER && steps[1].opcode == Opcode.CONST_4 &&
            steps[2].opcode == Opcode.IPUT_OBJECT && steps[2].fieldRef == baseline
    }
    val reset = queue.classDef.methods.single { method ->
        val steps = method.instructions
        method.parameterTypes.isEmpty() && method.returnType == "V" && steps.isNotEmpty() &&
            steps.first().opcode == Opcode.MONITOR_ENTER &&
            steps.any { it.methodRef?.let { call -> call.name == clearBaseline.name &&
                call.definingClass == queue.descriptor && call.proto == "()V" } == true } &&
            steps.any { step ->
                step.opcode == Opcode.INVOKE_SUPER && step.methodRef?.let { call ->
                    call.definingClass == site.base && call.name == method.name && call.proto == "()V"
                } == true
            }
    }.downloadTarget()
    val radio = queue.classDef.methods.single {
        it.name == radioName && it.returnType == "V" && it.parameterTypes.size == 2 &&
            it.parameterTypes.first() == site.panelExtractor.returnType
    }.downloadTarget()
    val steps = radio.method.instructions
    val remove = steps.indices.single { index ->
        steps[index].methodRef?.let { it.definingClass == site.base && it.proto == "(III)V" } == true
    }
    val insertsRadio = steps.drop(remove + 2).any { step ->
        step.methodRef?.let {
            it.returnType == "V" && (it.definingClass == queue.descriptor &&
                it.parameterTypes == listOf("I", "I", DOWNLOAD_LIST) ||
                it.definingClass == site.base && it.parameterTypes == listOf("I", "I", "Ljava/util/Collection;"))
        } == true
    }
    check(steps[remove].opcode == Opcode.INVOKE_VIRTUAL &&
        steps[remove].invokeRegisters?.firstOrNull() == radio.receiver() &&
        steps[remove + 1].opcode == Opcode.IGET_OBJECT && insertsRadio &&
        steps.take(remove).count { it.opcode == Opcode.IF_LEZ } == 2) { "unrecognized explicit radio replacement" }
    val resetEntry = reset.pointAt(1)
    val radioRemove = radio.pointAt(remove)

    return {
        val clear = "()V"
        resetEntry.before { thisObject.callVirtual(queue.descriptor, CLEAR_PLAYLIST, clear) }
        radioRemove.before { thisObject.callVirtual(queue.descriptor, CLEAR_PLAYLIST, clear) }
    }
}

/** A fully loaded saved playlist can use the stock whole-lane permutation and its paired local Undo. */
private fun PatchRuntime.prepareCompleteLocalShuffle(site: ShuffleBoundarySite): (() -> FieldRef)? = try {
    val queue = site.queue
    val shuffle = site.shuffle
    val code = shuffle.method.instructions
    val local = branchTarget(code, 1)
    check(code[0].opcode == Opcode.MONITOR_ENTER && code[1].opcode == Opcode.IF_NEZ &&
        code[local].opcode == Opcode.IGET_OBJECT && code[local + 1].opcode == Opcode.SGET_OBJECT &&
        code[local + 3].opcode == Opcode.NEW_INSTANCE && code[local + 5].opcode == Opcode.IPUT_OBJECT &&
        code[local + 5].fieldRef == site.baseline) { "unrecognized stock local Shuffle On branch" }
    val ordinary = shuffle.pointAt(2)
    val localShuffle = shuffle.pointAt(local)

    val undo = queue.classDef.methods.single { method ->
        method.parameterTypes.isEmpty() && method.returnType == "V" &&
            method.instructions.any { it.stringValue == "requestServerUnshuffle" }
    }.downloadTarget()
    val undoCode = undo.method.instructions
    val restore = branchTarget(undoCode, 5)
    val clearIndex = (restore + 1 until restore + 5).single {
        undoCode[it].opcode == Opcode.IPUT_OBJECT && undoCode[it].fieldRef == site.baseline
    }
    val contains = (restore + 1 until undoCode.size).first { undoCode[it].methodRef?.descriptor == LIST_CONTAINS }
    val equality = (contains + 1 until undoCode.size).first { undoCode[it].methodRef?.descriptor == OBJECT_EQUALS }
    val match = (equality + 1 until undoCode.size).first { undoCode[it].opcode == Opcode.IF_EQ }
    check(undoCode[0].opcode == Opcode.MONITOR_ENTER && undoCode[5].opcode == Opcode.IF_NEZ &&
        undoCode[restore].opcode == Opcode.IGET_OBJECT && undoCode[restore].fieldRef == site.baseline &&
        undoCode[contains].invokeRegisters?.firstOrNull() == undoCode[restore].regA &&
        undoCode[equality].opcode == Opcode.INVOKE_VIRTUAL) { "unrecognized stock local Shuffle Off branch" }
    val choice = undo.pointAt(5)
    val restorePoint = undo.pointAt(restore).captureAs("rvxUndoBaseline", DOWNLOAD_LIST)
    val clearPoint = undo.pointAt(clearIndex)
    val containsPoint = undo.pointAt(contains).captureArgumentAs("rvxUndoRow", 1, DOWNLOAD_OBJECT)
    val equalityPoint = undo.pointAt(equality)
    val matchPoint = undo.pointAt(match)

    val install: () -> FieldRef = {
        val localOverride = queue.addPublicField("rvxCompleteLocalShuffle", "Z")
        // The original force flag still wins. The ordinary branch asks whether the whole playlist is loaded.
        ordinary.before {
            val complete = StreamShuffleBoundary.shouldShuffleLocally(thisObject)
            thisObject.set(localOverride, complete)
            whenTrue(complete) { jumpTo(localShuffle) }
        }

        val localUndo = undo.reserveLocal("rvxLocalShuffleUndo", "Z")
        val undoBaseline = undo.reserveLocal("rvxLocalShuffleBaseline", DOWNLOAD_LIST)
        undo.before { local(localUndo).assign(bool(false)) }
        choice.before {
            whenTrue(thisObject.field(localOverride)) {
                thisObject.set(localOverride, bool(false))
                local(localUndo).assign(bool(true))
                whenNotNull(thisObject.field(site.baseline)) { jumpTo(restorePoint) }
            }
        }
        restorePoint.after { local(undoBaseline).assign(capture("rvxUndoBaseline")) }

        // Native inserts update the baseline, but removes do not. Reconcile the detached list before Undo
        // makes any structural changes, without touching the live queue or other shuffle paths.
        clearPoint.after {
            whenTrue(local(localUndo)) {
                StreamShuffleBoundary.reconcileLocalShuffleUndo(thisObject, local(undoBaseline))
            }
        }

        // The baseline stores the original row objects. Prefer identity so equal duplicates stay distinct.
        containsPoint.before {
            StreamShuffleBoundary.beginUndoMatch(local(localUndo), local(undoBaseline), capture("rvxUndoRow"))
        }
        equalityPoint.redirectTo(StreamShuffleBoundary.undoRowEquals)
        matchPoint.before { StreamShuffleBoundary.endUndoMatch() }
        localOverride
    }
    install
} catch (failure: Exception) {
    warnBoundary("complete stream Shuffle and Undo", failure)
    null
}

private fun PatchRuntime.prepareShuffleMode(site: ShuffleBoundarySite, owner: String): () -> Unit {
    val getter = klass(owner).classDef.methods.single {
        it.name == "b" && it.parameterTypes.isEmpty() && it.returnType.startsWith("L")
    }
    val shuffleAll = enumConstant(getter.returnType, "SHUFFLE_ALL")
    val code = site.apply.method.instructions
    val cast = code.indices.single { index ->
        index >= 3 && code[index].opcode == Opcode.CHECK_CAST && code[index].typeRef == owner &&
            code[index - 3].opcode == Opcode.IGET_OBJECT &&
            code[index - 3].fieldRef?.definingClass == site.queue.descriptor &&
            code[index - 2].opcode == Opcode.INVOKE_INTERFACE && code[index - 1].opcode == Opcode.MOVE_RESULT_OBJECT
    }
    val provider = checkNotNull(code[cast - 3].fieldRef)
    val get = checkNotNull(code[cast - 2].methodRef)
    check(code[cast - 3].regB == site.apply.receiver() && get.definingClass == provider.fieldType &&
        get.returnType == DOWNLOAD_OBJECT && get.parameterTypes.isEmpty() &&
        code.drop(cast).any { it.opcode == Opcode.SGET_OBJECT && it.fieldRef == shuffleAll }
    ) { "unrecognized live shuffle-state provider" }

    return {
        site.queue.addMethod("rvxShuffleEnabled", "()Z") {
            val mode = thisObject.field(provider).callInterface(get.definingClass, get.name, get.proto).cast(owner)
            whenNull(mode) { returnFalse() }
            whenEqual(mode.callVirtual(owner, getter.name, getter.proto), staticField(shuffleAll)) { returnTrue() }
            returnFalse()
        }
    }
}

private fun PatchRuntime.prepareRadioAdmission(selectorType: String, site: ShuffleBoundarySite): () -> Unit {
    val queue = site.queue
    val selector = klass(selectorType)
    val resolver = selector.classDef.methods.single { method ->
        method.returnType == OPTIONAL && method.instructions.any { it.stringValue == "autoplay_enabled" }
    }.downloadTarget()
    val command = resolver.parameterTypes.single()
    val code = resolver.method.instructions
    val kindField = checkNotNull(code.take(2).single {
        it.opcode == Opcode.IGET_OBJECT && it.fieldRef?.definingClass == command
    }.fieldRef)
    val kind = kindField.fieldType
    val autoplay = enumConstant(kind, "AUTOPLAY")
    val autonav = enumConstant(kind, "AUTONAV")
    val commandCode = klass(command).classDef.methods.single { it.name == "<clinit>" }.instructions
    val autoLoad = commandCode.indices.single { commandCode[it].fieldRef == autonav }
    val autoCommand = checkNotNull(commandCode[autoLoad + 2].fieldRef)
    check(commandCode[autoLoad + 1].methodRef?.let {
        it.definingClass == command && it.name == "<init>" && it.parameterTypes.first() == kind
    } == true && commandCode[autoLoad + 2].opcode == Opcode.SPUT_OBJECT &&
        autoCommand.definingClass == command && autoCommand.fieldType == command
    ) { "unrecognized native automatic navigation command" }

    val modelField = checkNotNull(code.take(14).single {
        it.opcode == Opcode.IGET_OBJECT && it.fieldRef?.fieldType == queue.descriptor
    }.fieldRef)
    val preferenceRead = code.indices.single { code[it].stringValue == "autoplay_enabled" }
    val radio = (preferenceRead + 1 until code.size).single { index ->
        code[index].methodRef == site.row &&
            code[index - 2].opcode == Opcode.IF_LEZ && code[index - 1].opcode == Opcode.IF_EQZ
    }
    val empty = branchTarget(code, radio - 1)
    check(branchTarget(code, radio - 2) == empty && empty > radio &&
        code[empty].methodRef?.descriptor == EMPTY) { "unrecognized native secondary lane admission" }
    val constructor = selector.classDef.methods.single {
        it.name == "<init>" && it.parameterTypes.firstOrNull() == queue.descriptor
    }
    check(constructor.instructions.any { it.opcode == Opcode.IPUT_OBJECT && it.fieldRef == modelField }) {
        "unrecognized native local selector binding"
    }
    val bind = constructor.downloadTarget()
    val secondaryRow = resolver.pointAt(radio)
    val noCandidate = resolver.pointAt(empty)

    return {
        val activeSelector = queue.addPublicField("rvxShuffleSelector", selectorType)
        bind.after {
            val model = thisObject.field(modelField)
            whenNotNull(model) { model.set(activeSelector, thisObject) }
        }
        selector.addMethod("rvxHasAutomaticCandidate", "()Z") {
            val candidate = thisObject.call(resolver, staticField(autoCommand))
            returnValue(candidate.callVirtual(OPTIONAL, "isPresent", "()Z"))
        }
        queue.addMethod("rvxShuffleHasAutomaticNext", "()Z") {
            val active = thisObject.field(activeSelector)
            whenNull(active) { returnTrue() }
            returnValue(active.callVirtual(selectorType, "rvxHasAutomaticCandidate", "()Z"))
        }

        // Stock reuses the command parameter before it considers lane 1, so remember its kind at entry.
        val origin = resolver.reserveLocal("rvxAdmissionKind", kind)
        resolver.before { local(origin).assign(param(0).field(kindField)) }
        secondaryRow.before {
            val restrict: CodeScope.() -> Unit = {
                whenTrue(StreamShuffleBoundary.restrictRadio(thisObject.field(modelField))) { jumpTo(noCandidate) }
            }
            whenEqual(local(origin), staticField(autonav), restrict)
            whenEqual(local(origin), staticField(autoplay), restrict)
        }
    }
}

/** The first cached Watch Next panel is written with the root queue, before continuation panels are appended. */
private fun PatchRuntime.prepareRestoredShufflePlaylist(site: ShuffleBoundarySite, owner: String): (() -> Unit)? = try {
    val queue = site.queue
    val restore = klass(owner).classDef.methods.single { method ->
        method.returnType == "V" &&
            method.instructions.any { it.stringValue == "Restoration successful. Replacing queue contents. %s" }
    }.downloadTarget()
    val code = restore.method.instructions
    val state = restore.parameterTypes.first()
    val modelCast = code.indices.single { code[it].opcode == Opcode.CHECK_CAST && code[it].typeRef == queue.descriptor }
    check(code[modelCast - 4].methodRef?.let {
        it.returnType == "V" && it.parameterTypes.take(3) == listOf(DOWNLOAD_LIST, DOWNLOAD_LIST, "I")
    } == true && code[modelCast - 1].opcode == Opcode.MOVE_RESULT_OBJECT) {
        "unrecognized restored native queue replacement"
    }

    // Follow the stock loop that copies the saved raw panels to the restored model, not the current-track reply.
    val bytes = (modelCast + 4 until code.lastIndex - 1).single { index ->
        code[index].opcode == Opcode.CHECK_CAST && code[index].typeRef == "[B" &&
            code[index - 2].methodRef?.descriptor == LIST_GET &&
            code[index + 1].fieldRef?.definingClass == queue.descriptor &&
            code[index + 2].methodRef?.let { it.parameterTypes == listOf("[B") && it.returnType == "V" } == true
    }
    val listRegister = code[bytes - 2].invokeRegisters?.firstOrNull()
    val read = (bytes - 3 downTo modelCast + 1).first {
        (code[it].opcode == Opcode.IGET_OBJECT || code[it].opcode == Opcode.MOVE_RESULT_OBJECT) &&
            code[it].regA == listRegister
    }
    val loadIndex = if (code[read].opcode == Opcode.IGET_OBJECT) read else read - 1
    val rootsField = if (loadIndex == read) checkNotNull(code[read].fieldRef) else null
    val rootsGetter = if (loadIndex == read) null else checkNotNull(code[loadIndex].methodRef)
    check(rootsField?.definingClass == state || rootsGetter?.let {
        code[loadIndex].opcode == Opcode.INVOKE_VIRTUAL && it.definingClass == state && it.parameterTypes.isEmpty()
    } == true) { "invalid saved panel list" }
    // At the listener's null check, the stock root list load is next on the fallthrough.
    val guardIndex = loadIndex - 1
    val listenerLoad = code[guardIndex - 1]
    check(listenerLoad.opcode == Opcode.IGET_OBJECT && listenerLoad.regB == code[modelCast].regA &&
        listenerLoad.fieldRef == code[bytes + 1].fieldRef && code[guardIndex].opcode == Opcode.IF_EQZ &&
        code[guardIndex].regA == listenerLoad.regA && branchTarget(code, guardIndex) > bytes + 2
    ) { "unrecognized restored root panel guard" }
    val restored = restore.pointAt(modelCast).captureAs("rvxRestoredQueue", queue.descriptor)
    val guard = restore.pointAt(guardIndex)
    val protoDefault = downloadProtoDefault(site.proto)
    val extractor = site.panelExtractor

    val install: () -> Unit = {
        queue.classDef.addInterface("$BOUNDARY\$Restorable;")
        queue.addMethod("rvxRestoredPanelPlaylistId", "([B)$DOWNLOAD_STRING") {
            val proto = parseDownloadProto(protoDefault, param(0))
            val panel = callStatic(extractor.definingClass, extractor.name, extractor.proto, proto)
            whenNull(panel) { returnNull() }
            returnValue(panel.field(site.panelId))
        }
        val snapshot = restore.reserveLocal("rvxRestoredState", state)
        val model = restore.reserveLocal("rvxRestoredModel", queue.descriptor)
        restore.before { local(snapshot).assign(param(0)) }
        restored.after { local(model).assign(capture("rvxRestoredQueue")) }
        guard.before {
            val roots = rootsField?.let { local(snapshot).field(it) }
                ?: local(snapshot).callVirtual(state, rootsGetter!!.name, rootsGetter.proto)
            StreamShuffleBoundary.restored(local(model), roots)
        }
    }
    install
} catch (failure: Exception) {
    warnBoundary("restored shuffle identity", failure)
    null
}

/**
 * NEXT_RADIO with a null captured callback is the automatic threshold request. The explicit request has a
 * nonnull completion callback, and the other null-callback request uses the separate PREVIOUS arm.
 */
internal fun PatchRuntime.prepareAutomaticRadioLane(
    page: MethodTarget, save: PointTarget, append: PointTarget, armType: String,
): ((pageModel: MethodLocal, arm: MethodLocal) -> Unit)? = try {
    val steps = page.method.instructions
    val radio = enumConstant(armType, "NEXT_RADIO")
    val flagRead = save.index + 3
    check(steps[save.index + 1].opcode == Opcode.IGET_OBJECT &&
        steps[save.index + 2].methodRef?.descriptor == LIST_SIZE &&
        steps[flagRead].opcode == Opcode.IGET_BOOLEAN && steps[flagRead + 1].opcode == Opcode.IF_NEZ &&
        steps[flagRead + 1].regA == steps[flagRead].regA) { "unrecognized continuation lane flag" }
    val secondary = branchTarget(steps, flagRead + 1)
    check(secondary in (flagRead + 2) until append.index) { "unrecognized secondary continuation lane edge" }

    val completion = (append.index + 1 until steps.size - 2).first { index ->
        steps[index].opcode == Opcode.IGET_OBJECT && steps[index].fieldRef?.definingClass == page.owner &&
            steps[index + 1].opcode == Opcode.IF_EQZ && steps[index + 1].regA == steps[index].regA &&
            steps[index + 2].opcode == Opcode.INVOKE_INTERFACE &&
            steps[index + 2].invokeRegisters?.firstOrNull() == steps[index].regA &&
            steps[index + 2].methodRef?.parameterTypes == listOf(DOWNLOAD_OBJECT)
    }
    val callback = checkNotNull(steps[completion].fieldRef)
    val source = steps[completion].regB
    val receiver = page.receiver()
    check(source == receiver || steps[0].opcode == Opcode.MOVE_OBJECT_FROM16 && steps[0].regA == source &&
        steps[0].regB == receiver) { "the completion callback is not read from the page task" }
    val decision = page.pointAt(flagRead + 1)
    val secondaryLane = page.pointAt(secondary)

    val install: (MethodLocal, MethodLocal) -> Unit = { pageModel, arm ->
        // The payload and size read still run. Only the stock lane decision sees the additional condition.
        decision.before {
            whenEqual(local(arm), staticField(radio)) {
                whenNull(thisObject.field(callback)) {
                    whenTrue(StreamShuffleBoundary.keepAutomaticRadioInSecondaryLane(local(pageModel))) {
                        jumpTo(secondaryLane)
                    }
                }
            }
        }
        log.info("Downloads: native automatic NEXT_RADIO secondary lane on Music ${manifest.versionName}.")
    }
    install
} catch (failure: Exception) {
    warnBoundary("automatic NEXT_RADIO lane", failure)
    null
}

internal fun branchTarget(code: List<Instruction>, source: Int): Int {
    val offset = when (val instruction = code[source]) {
        is Instruction.Branch -> instruction.field0.offset
        is Instruction.Branch2 -> instruction.field0.offset
        is Instruction.Branch0 -> instruction.field0.offset
        else -> error("Music: expected a stock branch at $source")
    }
    var remaining = offset
    for (index in source until code.size) {
        if (remaining == 0) return index
        remaining -= code[index].musicCodeUnits()
    }
    error("Music: no stock branch destination at $source + $offset")
}
