/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.OfflineReplayHooks
import app.morphe.extension.music.patches.downloads.bindings.PlayerFallback
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef
import app.reseam.patch.types.NewField
import app.reseam.patch.types.NewMethod

private const val COLLECTION = "Ljava/util/Collection;"
private const val OPTIONAL = "Lj\$/util/Optional;"
private const val ITERATOR = "Ljava/util/Iterator;"
private const val RANDOM = "Ljava/util/concurrent/ThreadLocalRandom;"
private data class ShuffleSlots(val commit: String, val shuffle: String, val rowRequest: String, val playlistId: String)

internal class SavedShuffle(val marker: FieldRef, val token: FieldRef, val install: () -> Unit)

/** Only a marked saved reply may start the stock local shuffle or retain an existing shuffled cursor. */
internal fun PatchRuntime.prepareSavedShuffle(watch: SavedWatchAbi, id: MethodRef): SavedShuffle {
    val slots = when (manifest.versionName) {
        "9.50.51" -> ShuffleSlots("L", "x", "n", "u")
        "9.45.51", "9.40.51" -> ShuffleSlots("K", "y", "n", "u")
        "9.15.51" -> ShuffleSlots("z", "B", "n", "t")
        "8.30.54" -> ShuffleSlots("p", "z", "l", "t")
        "8.28.54" -> ShuffleSlots("p", "y", "l", "t")
        "8.12.54" -> ShuffleSlots("j", "x", "k", "s")
        else -> error("Unknown Music saved shuffle ABI")
    }
    val queue = klass(watch.host)
    val base = checkNotNull(queue.classDef.superclass)
    val apply = queue.classDef.methods.single {
        it.name == watch.apply && it.returnType == "V" && it.parameterTypes.firstOrNull() == watch.reply
    }.downloadTarget()
    val commit = apply.points {
        opcode(Opcode.INVOKE_VIRTUAL)
        where { methodRef?.let { it.definingClass == queue.descriptor && it.name == slots.commit && it.returnType == "V" } == true }
    }.all.single()
    check(apply.method.instructions[commit.index + 1].opcode == Opcode.RETURN_VOID)
    val stockCommit = checkNotNull(commit.instruction.methodRef)
    val stock = queue.watchMethod(stockCommit.name, stockCommit.proto)
    val modern = stock.parameterTypes.isNotEmpty()
    check(!modern || stock.parameterTypes.size == 3)
    val shuffle = queue.watchMethod(slots.shuffle, "(Z)V")
    val shuffleCode = shuffle.method.instructions
    val localIndex = branchTarget(shuffleCode, 1)
    check(shuffleCode[0].opcode == Opcode.MONITOR_ENTER && shuffleCode[1].opcode == Opcode.IF_NEZ)
    val local = shuffleCode.drop(localIndex)
    val queueType = local[1].fieldRef!!
    val baseline = local[5].fieldRef!!
    check(local[1].opcode == Opcode.SGET_OBJECT && local[5].opcode == Opcode.IPUT_OBJECT &&
        baseline.fieldType == DOWNLOAD_LIST && baseline.definingClass == queue.descriptor)
    val type = queue.watchMethod("d", "()${queueType.fieldType}")
    val cursor = local.mapNotNull { it.methodRef }.first { it.definingClass == base && it.proto == "()I" }
    val size = local.mapNotNull { it.methodRef }.first { it.definingClass == base && it.proto == "(I)I" }
    val cursorMethod = klass(base).watchMethod(cursor.name, cursor.proto)
    val sizeMethod = klass(base).watchMethod(size.name, size.proto)
    val mutation = if (modern) stock else apply
    val code = mutation.method.instructions
    val row = code.mapNotNull { it.methodRef }.distinct().single {
        it.definingClass == base && it.parameterTypes == listOf("I", "I") && it.returnType.startsWith('L')
    }
    val item = klass(row.definingClass).watchMethod(row.name, row.proto)
    val request = klass(row.returnType).watchMethod(slots.rowRequest, "()${watch.request}")
    val playlist = klass(watch.request).watchMethod(slots.playlistId, "()$DOWNLOAD_STRING")
    val idMethod = klass(id.definingClass).watchMethod(id.name, id.proto)
    val cursorCall = code.indexOfFirst { it.methodRef == cursor }
    val metadataIndex = branchTarget(code, cursorCall - 10)
    val select = cursorCall - 2
    check(code[select].methodRef?.descriptor == "Ljava/lang/Math;->max(II)I" &&
        code[cursorCall - 10].opcode == Opcode.IF_NEZ && code[metadataIndex].opcode == Opcode.IGET_OBJECT)
    val rowsIndex = (cursorCall - 14..cursorCall - 13).single { at ->
        code[at].opcode == Opcode.IGET_OBJECT && code[at + 1].methodRef?.descriptor == "$DOWNLOAD_LIST->isEmpty()Z"
    }
    val rowRegister = code[rowsIndex].regA
    val insert = code[metadataIndex - 3].methodRef!!
    check(insert.definingClass == base && insert.proto == "(II$COLLECTION)V")
    val append = queue.watchMethod(insert.name, insert.proto)
    val appendStock = append.points { opcode(Opcode.INVOKE_SUPER); where { methodRef == insert } }.all.single()
    val panelRead = apply.points {
        opcode(Opcode.INVOKE_STATIC)
        where { methodRef?.let { it.parameterTypes == listOf(watch.proto) && it.returnType.startsWith('L') } == true }
    }.all.first().next { opcode(Opcode.MOVE_RESULT_OBJECT) }
    val panelType = apply.method.instructions[panelRead.index - 1].methodRef!!.returnType
    val panelId = klass(panelType).watchField("i", DOWNLOAD_STRING)
    val marker = FieldRef(watch.reply, "rvxShuffleStart", "Z")
    val token = FieldRef(watch.reply, "rvxShuffleContinuation", DOWNLOAD_OBJECT)
    val panelExtractor = checkNotNull(apply.method.instructions[panelRead.index - 1].methodRef)
    val boundary = prepareStreamShuffleBoundary(ShuffleBoundarySite(
        queue, base, apply, stock.takeIf { modern }, shuffle, baseline, cursorMethod, sizeMethod, row,
        panelExtractor, panelId, watch.proto,
    ))
    return SavedShuffle(marker, token) {
        val retain = if (modern) {
            val method = stock.method
            val proto = "${method.proto.removeSuffix(")V")}$DOWNLOAD_OBJECT)V"
            queue.classDef.addMethod(NewMethod("rvxCommitSavedPlaylist", proto, method.info.accessFlags,
                (method.registersSize + 1).toUShort(), (method.insSize + 1).toUShort(),
                method.outsSize.toUShort(), method.instructions, emptyList(), emptyList())).downloadTarget()
        } else apply
        val selection = retain.points { where { methodRef?.descriptor == "Ljava/lang/Math;->max(II)I" } }.all
            .single { it.index == select }.captureArgumentAs("savedPlaylistPosition", 1, "I")
        val rowRead = retain.points { opcode(Opcode.IGET_OBJECT); where { regA == rowRegister } }.all
            .single { it.index == rowsIndex }.captureAs("savedPlaylistRows", DOWNLOAD_LIST)
        val metadata = retain.points { opcode(Opcode.IGET_OBJECT) }.all.single { it.index == metadataIndex }
        val reply = klass(watch.reply)
        reply.classDef.addField(NewField(marker.name, marker.fieldType, AccessFlags.PUBLIC.toUInt()))
        reply.classDef.addField(NewField(token.name, token.fieldType, AccessFlags.PUBLIC.toUInt()))
        val checkRows = queue.classDef.addMethod(NewMethod("rvxMatchesReplayRows", "($DOWNLOAD_LIST)Z",
            AccessFlags.PRIVATE.toUInt(), 7u, 2u, 3u, buildInstructions {
                constInt(0, 0)
                constInt(1, 0)
                invokeInterface(DOWNLOAD_LIST, "size", "()I", 6)
                moveResult(2, "I")
                ifGe(1, 2, 15)
                invokeVirtual(base, row.name, row.proto, 5, 0, 1)
                moveResult(3, row.returnType)
                invokeInterface(DOWNLOAD_LIST, "get", "(I)$DOWNLOAD_OBJECT", 6, 1)
                moveResult(4, DOWNLOAD_OBJECT)
                ifNe(3, 4, 7)
                literal(Opcode.ADD_INT_LIT8, 1, 1, 1)
                goto(-14)
                constInt(0, 1)
                returnValue(0)
                constInt(0, 0)
                returnValue(0)
            }, emptyList(), emptyList())).downloadTarget()
        queue.classDef.addInterface("${DOWNLOADS_PACKAGE}OfflineReplay\$LocalShuffleQueue;")
        queue.classDef.addInterface("${DOWNLOADS_PACKAGE}OfflineQueueActions\$Queue;")
        queue.classDef.addInterface("${DOWNLOADS_PACKAGE}OfflineQueueActions\$TailQueue;")
        queue.addMethod("rvxOfflineCursor", "()I") { returnValue(thisObject.call(cursorMethod)) }
        queue.addMethod("rvxOfflineSize", "()I") { returnValue(thisObject.call(sizeMethod, int(0))) }
        queue.addMethod("rvxOfflineItem", "(I)$DOWNLOAD_OBJECT") { returnValue(thisObject.call(item, int(0), param(0))) }
        queue.addMethod("rvxOfflineVideoId", "($DOWNLOAD_OBJECT)$DOWNLOAD_STRING") {
            val occurrence = param(0).cast(row.returnType).call(request)
            whenNull(occurrence) { returnNull() }
            returnValue(occurrence.call(idMethod))
        }
        queue.addMethod("rvxMatchesLocalShuffle", "(${DOWNLOAD_LIST}I)Z") {
            val expected = param(0)
            whenNull(expected) { returnFalse() }
            whenNotEqual(thisObject.call(type), staticField(queueType)) { returnFalse() }
            val saved = thisObject.field(baseline)
            whenNull(saved) { returnFalse() }
            whenNotEqual(thisObject.call(cursorMethod), param(1)) { returnFalse() }
            val count = expected.size()
            whenNotEqual(saved.size(), count) { returnFalse() }
            whenNotEqual(thisObject.call(sizeMethod, int(0)), count) { returnFalse() }
            returnValue(thisObject.call(checkRows, expected))
        }
        val tail = queue.classDef.addMethod(NewMethod("rvxInsertShuffledReplayRows", "(${DOWNLOAD_LIST}II)V",
            AccessFlags.PRIVATE.toUInt(), 11u, 4u, 4u, buildInstructions {
                constInt(0, 0)
                invokeInterface(DOWNLOAD_LIST, "iterator", "()$ITERATOR", 8)
                moveResult(1, ITERATOR)
                invokeStatic(RANDOM, "current", "()$RANDOM")
                moveResult(2, RANDOM)
                invokeInterface(ITERATOR, "hasNext", "()Z", 1)
                moveResult(3, "Z")
                ifEqz(3, 22)
                invokeInterface(ITERATOR, "next", "()$DOWNLOAD_OBJECT", 1)
                moveResult(3, DOWNLOAD_OBJECT)
                invokeStatic("Ljava/util/Collections;", "singletonList", "($DOWNLOAD_OBJECT)$DOWNLOAD_LIST", 3)
                moveResult(3, DOWNLOAD_LIST)
                literal(Opcode.ADD_INT_LIT8, 4, 1, 9)
                invokeVirtual(RANDOM, "nextInt", "(II)I", 2, 10, 4)
                moveResult(4, "I")
                invokeSuper(base, insert.name, insert.proto, 7, 0, 4, 3)
                literal(Opcode.ADD_INT_LIT8, 9, 1, 9)
                goto(-25)
                returnVoid()
            }, emptyList(), emptyList())).downloadTarget()
        queue.addMethod("rvxAppendReplayRows", "($DOWNLOAD_LIST)V") {
            val rows = param(0)
            val count = thisObject.call(sizeMethod, int(0))
            whenEqual(thisObject.call(type), staticField(queueType)) {
                val saved = thisObject.field(baseline)
                whenNotNull(saved) {
                    val current = thisObject.call(cursorMethod)
                    val order = callStatic("Ljava/lang/Integer;", "compareUnsigned", "(II)I", current, count)
                    whenEqual(order, int(-1)) {
                        saved.callInterface(DOWNLOAD_LIST, "addAll", "($COLLECTION)Z", rows)
                        thisObject.call(tail, rows, count, current + int(1))
                        returnVoid()
                    }
                }
            }
            thisObject.call(append, int(0), count, rows)
            returnVoid()
        }
        val appendQueue = append.reserveLocal("rvxSavedAppendQueue", queue.descriptor)
        val appendLane = append.reserveLocal("rvxSavedAppendLane", "I")
        val appendRows = append.reserveLocal("rvxSavedAppendRows", COLLECTION)
        append.before {
            local(appendQueue).assign(thisObject)
            local(appendLane).assign(param(0))
            local(appendRows).assign(param(2))
        }
        appendStock.after { PlayerFallback.recordOnlineRows(local(appendQueue), local(appendLane), local(appendRows)) }

        val shuffleOwner = apply.reserveLocal("rvxSavedShuffleQueue", queue.descriptor)
        val shuffleReply = apply.reserveLocal("rvxSavedShuffleReply", watch.reply)
        val activePanel = apply.reserveLocal("rvxSavedShufflePanel", panelType)
        apply.before {
            val response = param(0)
            whenNotNull(response) {
                whenTrue(response.field(marker)) {
                    whenFalse(OfflineReplayHooks.ownsLocalPlaylistShuffleReply(response)) { returnVoid() }
                }
            }
            local(shuffleOwner).assign(thisObject)
            local(shuffleReply).assign(response)
        }
        panelRead.captureAs("savedShufflePanel", panelType).after { local(activePanel).assign(capture("savedShufflePanel")) }
        commit.after {
            val response = local(shuffleReply)
            val owner = local(shuffleOwner)
            // A replay continuation keeps its source; only an accepted new panel owns the native queue.
            if (boundary != null && !modern) whenNull(response.field(token)) {
                boundary.recordCommit(this, owner, local(activePanel))
            }
            whenTrue(response.field(marker)) {
                val panelPlaylist = local(activePanel).field(panelId)
                whenNotNull(panelPlaylist) {
                    whenEqual(owner.call(cursorMethod), int(0)) {
                        whenTrue(owner.call(sizeMethod, int(0))) {
                            val row = owner.call(item, int(0), int(0))
                            whenNotNull(row) {
                                val playing = row.call(request)
                                whenNotNull(playing) {
                                    val actual = playing.call(playlist)
                                    whenTrue(panelPlaylist.callVirtual(DOWNLOAD_STRING, "equals", "($DOWNLOAD_OBJECT)Z", actual)) {
                                        whenTrue(OfflineReplayHooks.ownsLocalPlaylistShuffleReply(response)) {
                                            response.set(marker, bool(false))
                                            owner.call(shuffle, bool(true))
                                            OfflineReplayHooks.localPlaylistShuffleApplied(owner, response)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        val savedRows = retain.reserveLocal("rvxParsedSavedRows", DOWNLOAD_LIST)
        val retainQueue = if (modern) retain.reserveLocal("rvxRetainedSavedQueue", queue.descriptor) else shuffleOwner
        val continuation = if (modern) retain.reserveLocal("rvxRetainedSavedToken", DOWNLOAD_OBJECT) else null
        if (modern) retain.before {
            local(retainQueue).assign(thisObject)
            local(continuation!!).assign(param(3))
        }
        rowRead.after { local(savedRows).assign(capture("savedPlaylistRows")) }
        selection.before {
            val resume = if (continuation != null) local(continuation) else local(shuffleReply).field(token)
            whenNotNull(resume) {
                val outcome = OfflineReplayHooks.retainAndAppendQueueRows(local(retainQueue), resume,
                    capture("savedPlaylistPosition"), local(savedRows))
                whenEqual(outcome, int(1)) { jumpTo(metadata) }
                whenNotEqual(outcome, int(0)) { returnVoid() }
            }
        }
        if (modern) {
            val params = stock.parameterTypes
            val invoke = params.indices.fold(commit) { point, i -> point.captureArgumentAs("savedCommitArg$i", i + 1, params[i]) }
            invoke.before {
                val continuation = local(shuffleReply).field(token)
                whenNotNull(continuation) {
                    val args = params.indices.map { capture("savedCommitArg$it") } + continuation
                    local(shuffleOwner).call(retain, *args.toTypedArray())
                    returnVoid()
                }
            }
        }
        OfflineReplayHooks.localPlaylistShuffleSupported.target.alwaysReturn(true)
        // After the retained clone exists, so the replay continuation never records a source.
        boundary?.install?.invoke()
    }
}
