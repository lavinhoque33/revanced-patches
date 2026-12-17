/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.OfflineWatchMetadata
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.points
import app.reseam.patch.types.NewMethod

private const val SET = "Ljava/util/Set;"
private const val ITERATOR = "Ljava/util/Iterator;"
private data class ReactionSlots(
    val stage: String, val owner: String, val state: String, val listener: String,
    val target: String, val status: String, val field: String? = null,
    val current: String = "e", val pending: String = "f", val listeners: String = "c",
)

/** Publish the saved response's Like state only on the still-current playback and after no user write. */
internal fun PatchRuntime.prepareSavedWatchReaction(abi: SavedWatchAbi): () -> Unit {
    val slots = when (manifest.versionName) {
        "9.50.51" -> ReactionSlots("Lhft;", "Lhfu;", "Lhfq;", "Lhfr;", "Lancy;", "Lancx;")
        "9.45.51" -> ReactionSlots("Lhet;", "Lheu;", "Lheq;", "Lher;", "Lamsa;", "Lamrz;")
        "9.40.51" -> ReactionSlots("Lhfr;", "Lhfs;", "Lhfo;", "Lhfp;", "Lamgq;", "Lamgp;")
        "9.15.51" -> ReactionSlots("Llbu;", "Llbw;", "Llbl;", "Llbm;", "Lbtlj;", "Lbtlh;", "a", "h", "i")
        "8.30.54" -> ReactionSlots("Lkqz;", "Lkrb;", "Lkqt;", "Lkqu;", "Lbojx;", "Lbojv;", "a", listeners = "a")
        "8.28.54" -> ReactionSlots("Lkps;", "Lkpu;", "Lkpm;", "Lkpn;", "Lbnuh;", "Lbnuf;", "a", listeners = "a")
        "8.12.54" -> ReactionSlots("Lkjz;", "Lkkb;", "Lkjt;", "Lkju;", "Lbljx;", "Lbljv;", "a", listeners = "a")
        else -> error("Unknown Music Watch reaction ABI ${manifest.versionName}")
    }
    val stage = klass(slots.stage)
    val event = stage.classDef.methods.single { it.name == "handleSequencerStageEvent" }.downloadTarget()
    val field = slots.field?.let { stage.watchField(it, slots.owner) }
    val owners = event.points { where {
        if (field == null) opcode == Opcode.CHECK_CAST && typeRef == slots.owner
        else opcode == Opcode.IGET_OBJECT && fieldRef == field
    } }.all
    check(owners.isNotEmpty())
    val owner = klass(slots.owner)
    val current = owner.watchField(slots.current, slots.state)
    val pending = owner.watchField(slots.pending, slots.state)
    val listeners = owner.watchField(slots.listeners, SET)
    val render = klass(abi.reactionType).watchField("c", slots.target)
    val videoId = klass(slots.target).watchField("c", DOWNLOAD_STRING)
    val receiver = klass(slots.listener).watchMethod("a", "(${slots.state})V").method.ref()
    val write = owner.classDef.methods.single {
        it.name == "a" && it.parameterTypes == listOf(slots.status, DOWNLOAD_STRING)
    }.downloadTarget()
    val update = owner.watchMethod("c", "($DOWNLOAD_STRING${slots.status})V")
    val state = klass(slots.state).watchMethod("<init>", "(${abi.reactionType})V").method.ref()
    return {
        owners.forEach { it.captureAs("downloadedReactionOwner", slots.owner).after {
            OfflineWatchMetadata.reactionOwner(capture("downloadedReactionOwner"))
        } }
        write.before { OfflineWatchMetadata.reactionChanged() }
        update.before { OfflineWatchMetadata.reactionChanged() }
        owner.classDef.addInterface("${DOWNLOADS_PACKAGE}OfflineWatchMetadata\$Reaction;")
        owner.addMethod("rvxReactionState", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(current)) }
        val notify = owner.classDef.addMethod(NewMethod("rvxNotifyWatchReaction", "(${slots.state})V",
            AccessFlags.PRIVATE.toUInt(), 4u, 2u, 2u, buildInstructions {
                iget(0, 2, listeners)
                invokeInterface(SET, "iterator", "()$ITERATOR", 0)
                moveResult(0, ITERATOR)
                invokeInterface(ITERATOR, "hasNext", "()Z", 0)
                moveResult(1, "Z")
                ifEqz(1, 12)
                invokeInterface(ITERATOR, "next", "()$DOWNLOAD_OBJECT", 0)
                moveResult(1, DOWNLOAD_OBJECT)
                checkCast(1, slots.listener)
                invokeInterface(slots.listener, receiver.name, receiver.proto, 1, 3)
                goto(-15)
                returnVoid()
            }, emptyList(), emptyList())).downloadTarget()
        owner.addMethod("rvxShowWatchReaction", "($DOWNLOAD_OBJECT$DOWNLOAD_STRING$DOWNLOAD_OBJECT)V") {
            whenNotEqual(thisObject.field(current), param(2)) { returnVoid() }
            whenNotNull(thisObject.field(pending)) { returnVoid() }
            val value = param(0).cast(abi.reactionType)
            val target = value.field(render)
            whenNull(target) { returnVoid() }
            val matches = param(1).callVirtual(DOWNLOAD_STRING, "equals", "($DOWNLOAD_OBJECT)Z", target.field(videoId))
            whenFalse(matches) { returnVoid() }
            val refreshed = newInstance(slots.state, state.proto, value)
            thisObject.set(current, refreshed)
            thisObject.call(notify, refreshed)
            returnVoid()
        }
    }
}
