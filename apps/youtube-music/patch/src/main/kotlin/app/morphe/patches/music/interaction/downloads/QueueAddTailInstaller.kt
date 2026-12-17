/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.QueueAddTail
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.ClassTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.klass
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.Instruction

private const val MODEL = "${DOWNLOADS_PACKAGE}QueueAddTail\$Model;"
private const val COLLECTION = "Ljava/util/Collection;"
private const val ENUM = "Ljava/lang/Enum;"
private val continuationArms = setOf("NEXT", "NEXT_RADIO", "PREVIOUS")

private data class TailSlots(
    val model: String, val base: String, val page: String, val shuffle: String,
    val shuffleListener: String, val unshuffleListener: String,
)

private val tailSlots = mapOf(
    "8.12.54" to TailSlots("Lncl;", "Latkd;", "Lncn;", "w", "Lncj;", "Lnck;"),
    "8.28.54" to TailSlots("Lnjh;", "Lavmd;", "Lnjj;", "x", "Lnjf;", "Lnjg;"),
    "8.30.54" to TailSlots("Lnko;", "Lavuo;", "Lnkq;", "y", "Lnkm;", "Lnkn;"),
    "9.15.51" to TailSlots("Lnyb;", "Lazav;", "Lnyd;", "A", "Lnxz;", "Lnya;"),
    "9.40.51" to TailSlots("Liar;", "Labfd;", "Lgri;", "x", "Liap;", "Liaq;"),
    "9.45.51" to TailSlots("Lhzx;", "Labld;", "Lgpo;", "x", "Lhzv;", "Lhzw;"),
    "9.50.51" to TailSlots("Libj;", "Labsn;", "Lgnw;", "w", "Libh;", "Libi;"),
)

internal class QueueAddTailPlan(val model: ClassTarget, val base: ClassTarget, val install: () -> Unit)

/** Keep the same native row objects past the next page and across a server Shuffle/Unshuffle replacement. */
internal fun PatchRuntime.prepareQueueAddTail(): QueueAddTailPlan {
    val abi = tailSlots.getValue(manifest.versionName.orEmpty())
    val model = klass(abi.model)
    val base = klass(abi.base)
    check(model.classDef.superclass == base.descriptor) { "Music: the tail model does not extend the native lane" }
    val insert = base.laneMethod("insert") { it.proto == "(II$COLLECTION)V" }
    val move = base.laneMethod("move") { it.proto == "(IIII)V" }
    val remove = base.laneMethod("remove") { it.proto == "(III)V" }
    val size = base.laneMethod("size") { it.proto == "(I)I" }
    val current = base.laneMethod("cursor") { it.proto == "()I" }
    val item = base.laneMethod("row") {
        it.parameterTypes == listOf("I", "I") && it.returnType.startsWith('L')
    }
    val moveCalls = move.instructions.mapNotNull { it.methodRef }
    check(moveCalls.any { it.definingClass == DOWNLOAD_LIST && it.name == "remove" &&
        it.proto == "(I)$DOWNLOAD_OBJECT" } && moveCalls.any { it.definingClass == DOWNLOAD_LIST &&
        it.name == "add" && it.proto == "(I$DOWNLOAD_OBJECT)V" }) { "Music: tail move does not move a native row" }
    check(remove.instructions.any { it.methodRef?.let { ref ->
        ref.definingClass == DOWNLOAD_LIST && ref.name == "clear" && ref.proto == "()V"
    } == true }) { "Music: tail removal does not clear the native row range" }
    val edits = listOf(move, remove)
    check(model.classDef.methods.none { candidate -> edits.any { it.name == candidate.name &&
        it.proto == candidate.proto } }) { "Music: the tail model overrides a lane edit" }

    val override = model.watchMethod(insert.name, insert.proto)
    val insertion = override.method.instructions
    check(insertion.any { it.opcode == Opcode.INVOKE_SUPER && it.methodRef == insert.ref() })
    val baseline = insertion.filter { it.opcode == Opcode.IGET_OBJECT }.mapNotNull { it.fieldRef }.distinct()
        .single { it.definingClass == model.descriptor && it.fieldType == DOWNLOAD_LIST }

    val shuffle = model.classDef.methods.single {
        it.name == abi.shuffle && !it.isStatic && it.parameterTypes.size == 1 && it.returnType == "V"
    }
    val shuffleCode = shuffle.instructions
    // 9.50 guards an optional listener call with a forward branch; the only exit is still the final return.
    check(shuffleCode.size <= 12 && shuffleCode.last().opcode == Opcode.RETURN_VOID &&
        shuffleCode.dropLast(1).none { it.opcode == Opcode.RETURN_VOID } &&
        shuffleCode.none { it is Instruction.Branch2 || it is Instruction.Branch0 } &&
        shuffleCode.filterIsInstance<Instruction.Branch>().all {
            it.opcode == Opcode.IF_EQZ && it.field0.offset > 0
        } &&
        shuffleCode.count { it.methodRef?.proto == remove.proto } == 1 &&
        shuffleCode.count { it.methodRef?.let { ref -> ref.name == size.name && ref.proto == size.proto } == true } == 1
    ) { "Music: expected the stock server Shuffle lane reset" }
    listOf(abi.shuffleListener to "\$ShuffleUpdateListener", abi.unshuffleListener to "\$UnshuffleUpdateListener")
        .forEach { (owner, tag) ->
            val methods = klass(owner).classDef.methods
            check(methods.count { it.instructions.any { step -> step.methodRef == shuffle.ref() } } == 1 &&
                methods.any { it.instructions.any { step -> step.stringValue?.endsWith(tag) == true } }) {
                "Music: the native server listener $owner does not call ${shuffle.name}"
            }
        }
    val shuffleTarget = shuffle.downloadTarget()
    val shuffleReturn = shuffleTarget.points { opcode(Opcode.RETURN_VOID) }.all.single()

    val page = klass(abi.page).classDef.methods.single { candidate ->
        candidate.instructions.count { it.methodRef == insert.ref() } == 2
    }.downloadTarget()
    val inserts = page.points { where { methodRef == insert.ref() } }.all
    val append = inserts.last()
    val save = page.points {
        opcode(Opcode.INVOKE_VIRTUAL)
        where { methodRef?.let { ref -> ref.definingClass == model.descriptor && ref.returnType == "V" &&
            ref.parameterTypes.size == 2 } == true }
    }.all.single { point ->
        point.index in inserts.first().index + 1 until append.index &&
            isContinuationArm(checkNotNull(point.instruction.methodRef).parameterTypes.last())
    }
    val saveRef = checkNotNull(save.instruction.methodRef)
    val routeRadio = prepareAutomaticRadioLane(page, save, append, saveRef.parameterTypes.last())
    val arm = save.captureArgumentAs("tailPageModel", 0, model.descriptor)
        .captureArgumentAs("tailPageArm", 2, saveRef.parameterTypes.last())
    val appended = append.captureArgumentAs("tailPageLane", 1, "I").captureArgumentAs("tailPageIndex", 2, "I")
        .captureArgumentAs("tailPageRows", 3, COLLECTION)
    val moveTarget = move.downloadTarget()
    val removeTarget = remove.downloadTarget()
    val sizeTarget = size.downloadTarget()
    val currentTarget = current.downloadTarget()
    val itemTarget = item.downloadTarget()

    return QueueAddTailPlan(model, base) {
        model.addMethod("rvxTailSize", "(I)I") { returnValue(thisObject.call(sizeTarget, param(0))) }
        model.addMethod("rvxTailItem", "(II)$DOWNLOAD_OBJECT") {
            returnValue(thisObject.call(itemTarget, param(0), param(1)))
        }
        model.addMethod("rvxTailCurrent", "()I") { returnValue(thisObject.call(currentTarget)) }
        model.addMethod("rvxTailMove", "(II)V") {
            thisObject.call(moveTarget, int(0), param(0), int(0), param(1))
            returnVoid()
        }
        model.addMethod("rvxTailAppend", "($DOWNLOAD_LIST)V") {
            val lane = int(0)
            thisObject.call(override, lane, thisObject.call(sizeTarget, lane), param(0).cast(COLLECTION))
            returnVoid()
        }
        model.addMethod("rvxTailBaseline", "()$DOWNLOAD_LIST") { returnValue(thisObject.field(baseline)) }
        moveTarget.before { QueueAddTail.moving(thisObject, param(0), param(1), param(2), param(3)) }
        removeTarget.before { QueueAddTail.removing(thisObject, param(0), param(1), param(2)) }
        shuffleTarget.before { QueueAddTail.shuffleBegin(thisObject) }
        shuffleReturn.before { QueueAddTail.shuffleEnd(thisObject) }
        val pageModel = page.reserveLocal("rvxTailPageModel", model.descriptor)
        val pageArm = page.reserveLocal("rvxTailPageArm", saveRef.parameterTypes.last())
        arm.before {
            val owner = capture("tailPageModel")
            local(pageModel).assign(owner)
            local(pageArm).assign(capture("tailPageArm"))
            QueueAddTail.pageArm(owner, capture("tailPageArm"))
        }
        routeRadio?.invoke(pageModel, pageArm)
        appended.after {
            QueueAddTail.pageAppended(local(pageModel), capture("tailPageLane"),
                capture("tailPageIndex"), capture("tailPageRows"))
        }
        model.classDef.addInterface(MODEL)
        log.info("QueueAddTail: connected native page and Shuffle placement on ${manifest.versionName}.")
    }
}

private fun ClassTarget.laneMethod(operation: String, matches: (Method) -> Boolean): Method =
    checkNotNull(classDef.methods.singleOrNull {
        !it.isStatic && AccessFlags.PUBLIC.isSet(it.info.accessFlags) && matches(it)
    }) { "Music: missing or ambiguous native queue lane $operation" }

private fun PatchRuntime.isContinuationArm(type: String): Boolean {
    val candidate = bytecode.findClass(type) ?: return false
    return candidate.superclass == ENUM && candidate.methods.single { it.name == "<clinit>" }.instructions
        .mapNotNull { it.stringValue }.containsAll(continuationArms)
}
