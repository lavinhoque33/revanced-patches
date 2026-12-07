/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3471
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.interaction.playlisttracktap

import app.morphe.extension.music.patches.bindings.PlaylistTrackTapPatch
import app.morphe.extension.music.settings.PlayerSettings
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.playservice.is_7_25_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.shared.addInMorpheOrder
import app.morphe.patches.shared.morpheOrderPatch
import app.reseam.patch.CodeScope
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.patch
import app.reseam.patch.types.FieldRef

private const val COMMAND = $$"Lapp/morphe/extension/music/patches/PlaylistTrackTapPatch$Command;"
private const val OBJECT = "Ljava/lang/Object;"
private const val STRING = "Ljava/lang/String;"
private const val LEGACY_QUEUE_ADD = $$"Lcom/google/protos/youtube/api/innertube/QueueAddEndpointOuterClass$QueueAddEndpoint;"
private val rows = SettingsRows()

val playlistTrackTapPatch = patch(MusicPatchStrings.playlistTrackTapAction) {
    description(MusicPatchStrings.playlistTrackTapActionDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(sharedExtensionPatch, versionCheckPatch, morpheOrderPatch)
    settings(musicSettings) { rows.sections() }

    execute {
        val builder = watchEndpointBuilder(is_7_25_or_greater).method
        val code = builder.instructions
        val buildStart = code.indexOfFirst { it.methodRef?.name == "createBuilder" }
        val create = checkNotNull(code[buildStart].methodRef)
        val message = create.definingClass
        val builderType = create.returnType
        val watchDefault = checkNotNull(code.take(buildStart).last { it.opcode == Opcode.SGET_OBJECT }.fieldRef)
        val watchType = watchDefault.fieldType
        val playlistWrite = code.indices.filter { index ->
            code[index].opcode == Opcode.IPUT_OBJECT && code[index].fieldRef?.let {
                it.fieldType == STRING && it.definingClass == watchType
            } == true
        }[1]
        val playlist = checkNotNull(code[playlistWrite].fieldRef)
        val start = if (is_7_25_or_greater)
            (playlistWrite + 1 until code.size).first { code[it].opcode == Opcode.IPUT_BOOLEAN }
        else playlistWrite
        val intWrites = (start + 1 until code.size).filter { index ->
            code[index].opcode == Opcode.IPUT && code[index].fieldRef?.definingClass == watchType
        }
        val bits = checkNotNull(code[intWrites[0]].fieldRef)
        val index = checkNotNull(code[intWrites[1]].fieldRef)
        val staticFields = code.drop(intWrites[1] + 1).filter { it.opcode == Opcode.SGET_OBJECT }
        val commandDefault = checkNotNull(staticFields[0].fieldRef)
        val watchExtension = checkNotNull(staticFields[1].fieldRef)
        // The generated extension field has a narrower type than the base descriptor
        // accepted by the protobuf builder's get/set methods.
        val set = code.drop(intWrites[1] + 1).asSequence().mapNotNull { it.methodRef }.single {
            it.returnType == "V" && it.parameterTypes.size == 2 &&
                it.parameterTypes[0].startsWith("L") && it.parameterTypes[1] == OBJECT
        }
        val get = klass(set.definingClass).classDef.methods.single {
            it.info.proto == "(${set.parameterTypes.first()})$OBJECT"
        }
        val instance = FieldRef(builderType, "instance", message)
        val addExtension = if (is_7_25_or_greater) {
            QueueAddEndpointCommandFingerprint.method.instructions.firstNotNullOf { insn ->
                insn.fieldRef?.takeIf { insn.opcode == Opcode.SGET_OBJECT && it.fieldType == watchExtension.fieldType }
            }
        } else {
            // Both legacy handlers read the same generated field; neither handler is needed as an anchor.
            klass(LEGACY_QUEUE_ADD).classDef.staticFields.single {
                it.name == "queueAddEndpoint" && it.fieldType == watchExtension.fieldType
            }.ref
        }
        val addDefault = klass(addExtension.definingClass).classDef.staticFields.single {
            it.fieldType == addExtension.definingClass
        }.ref
        check(CommandResolverFingerprint.parameterTypes.first() == commandDefault.fieldType)

        val command = klass(commandDefault.fieldType)
        command.classDef.addInterface(COMMAND)
        fun CodeScope.commandBuilder() = thisObject.callVirtual(message, "toBuilder", "()$builderType")
            .cast(set.definingClass)
        command.addMethod("patch_getWatchEndpoint", "()$OBJECT") {
            val watch = commandBuilder().callVirtual(set.definingClass, get.name, get.info.proto,
                staticField(watchExtension))
            whenEqual(watch, staticField(watchDefault)) { returnValue(nullObject) }
            returnValue(watch)
        }
        command.addMethod("patch_serializeWatchEndpoint", "($OBJECT)[B") {
            returnValue(param(0).cast(message).callVirtual(message, "toByteArray", "()[B"))
        }
        command.addMethod("patch_createSingleTrackCommand", "($OBJECT)$OBJECT") {
            val builder = param(0).cast(message).callVirtual(message, "toBuilder", "()$builderType")
            builder.callVirtual(builderType, "copyOnWrite", "()V")
            val watch = builder.field(instance).cast(watchType)
            watch.set(playlist, string(""))
            watch.set(index, int(0))
            watch.set(bits, PlaylistTrackTapPatch.clearPlaylistPresence(watch.field(bits)))
            val replacement = builder.callVirtual(builderType, "build", "()$message")
            val edited = commandBuilder()
            edited.callVirtual(set.definingClass, set.name, set.proto, staticField(watchExtension), replacement)
            returnValue(edited.callVirtual(builderType, "build", "()$message"))
        }
        command.addMethod("patch_createQueueAddCommand", "([B)$OBJECT") {
            val endpoint = callStatic(message, "parseFrom", "($message[B)$message",
                staticField(addDefault).cast(message), param(0))
            val edited = staticField(commandDefault).callVirtual(message, create.name, create.proto)
                .cast(set.definingClass)
            edited.callVirtual(set.definingClass, set.name, set.proto, staticField(addExtension), endpoint)
            returnValue(edited.callVirtual(builderType, "build", "()$message"))
        }
        val commandResolver = CommandResolverFingerprint
        addInMorpheOrder(commandResolver, PlaylistTrackTapPatch.overrideCommand) {
            commandResolver.before {
                param(0).assign(PlaylistTrackTapPatch.overrideCommand(param(0)).cast(commandDefault.fieldType))
            }
        }
        rows.show(CategoryType.PLAYER, PlayerSettings.playlistTrackTapAction)
    }
}
