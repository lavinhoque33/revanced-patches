/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/1881
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 *
 * Modified by lavinhoque33, 2026-10-21.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.DownloadSettingsActions
import app.morphe.extension.music.patches.downloads.bindings.LocalDownloadManager
import app.morphe.extension.music.patches.downloads.bindings.NativeDownloads
import app.morphe.extension.music.patches.downloads.bindings.NativePlaylistStore
import app.morphe.extension.music.patches.downloads.bindings.OfflineReplayHooks
import app.morphe.extension.music.patches.downloads.bindings.PlaybackSourceInspectorDialog
import app.morphe.extension.music.patches.downloads.bindings.PlaylistSync
import app.morphe.extension.music.patches.downloads.bindings.StreamSwap
import app.morphe.extension.music.settings.MiscellaneousSettings
import app.morphe.extension.music.settings.PlayerSettings
import app.morphe.patches.music.actionbar.components.actionBarComponentsPatch
import app.morphe.patches.music.flyoutmenu.components.flyoutMenuComponentsPatch
import app.morphe.patches.music.utils.fix.streamingdata.spoofStreamingDataPatch
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.mainactivity.mainActivityResolvePatch
import app.morphe.patches.music.utils.patch.PatchList.DOWNLOADS
import app.morphe.patches.music.utils.playservice.is_7_25_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.bundledResource
import app.morphe.patches.shared.mainactivity.injectOnCreateMethodCall
import app.morphe.patches.shared.misc.portableexport.portableExportResources
import app.morphe.patches.shared.misc.fix.proto.fixProtoLibraryPatch
import app.morphe.patches.shared.misc.media.MediaSessionSetMetadataFingerprintMatch0
import app.morphe.patches.shared.misc.media.hookMediaSessionArgument
import app.morphe.patches.shared.misc.request.authHeadersPatch
import app.morphe.patches.shared.morpheOrderPatch
import app.morphe.patches.shared.settings.addValues
import app.reseam.patch.Type
import app.reseam.patch.addMethod
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methodTarget
import app.reseam.patch.patch
import app.reseam.patch.points
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onEnabled
import app.reseam.patch.settings.onSummary
import app.reseam.patch.types.Instruction

private const val NATIVE_COMMAND = $$"$${DOWNLOADS_PACKAGE}NativeDownloads$Command;"
private const val PLAYLIST_DATABASE = $$"$${DOWNLOADS_PACKAGE}NativePlaylistStore$Database;"
private const val OFFLINE_DISPATCHER = $$"$${DOWNLOADS_PACKAGE}OfflineReplay$Dispatcher;"
private const val FUTURE = "Ljava/util/concurrent/Future;"
private const val NATIVE_FUTURE = "Lcom/google/common/util/concurrent/ListenableFuture;"

private val NARROW_LITERALS = setOf(Opcode.CONST_4, Opcode.CONST_16, Opcode.CONST, Opcode.CONST_HIGH16)

private fun Method.hasString(value: String) = indexOfFirstString(value) != null

/** Whether the fourth argument of the call at [callIndex] is the literal zero. */
private fun List<Instruction>.hasZeroDiscriminator(callIndex: Int): Boolean {
    val register = this[callIndex].invokeRegisters?.takeIf { it.size == 4 }?.get(3) ?: return false
    for (index in callIndex - 1 downTo 0) {
        val producer = this[index]
        if (producer.invokeRegisters != null || producer.regB != null || producer.regA != register) continue
        return producer.opcode in NARROW_LITERALS && producer.literal == 0L
    }
    return false
}

private val rows = SettingsRows()

@Suppress("unused")
val downloadsPatch = patch(DOWNLOADS.title) {
    description(DOWNLOADS.summary)
    dependsOn(
        versionCheckPatch,
        actionBarComponentsPatch,
        authHeadersPatch,
        mainActivityResolvePatch,
        portableExportResources,
        fixProtoLibraryPatch,
        flyoutMenuComponentsPatch,
        settingsPatch,
        sharedExtensionPatch,
        spoofStreamingDataPatch,
        morpheOrderPatch,
    )

    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    settings(musicSettings) { rows.sections() }

    execute {
        if (!is_7_25_or_greater) {
            log.warn("\"Downloads\" is not supported in this version. Use YouTube Music v7.25 or later.")
            return@execute
        }
        addValues(bundledResource("downloads", "values/strings.xml").inputStream())

        MediaSessionSetMetadataFingerprintMatch0.hookMediaSessionArgument(LocalDownloadManager.onSetMetadata)

        val stream = manifest.versionName in STREAM_DOWNLOAD_VERSIONS
        val settings = MiscellaneousSettings
        onAction(settings.downloadMethodSelector) { DownloadSettingsActions.selectMethod(activity) }
        onAction(settings.exportDeviceFiles) { DownloadSettingsActions.exportDeviceFiles(activity) }
        onEnabled(settings.downloadQuality) { returnValue(DownloadSettingsActions.keepsDownloads()) }
        if (stream) {
            onAction(settings.openDownloads) { DownloadSettingsActions.openDownloads(activity) }
            onAction(settings.streamDownloads) { DownloadSettingsActions.streamDownloads(activity) }
            onEnabled(settings.downloadVideoQuality) { returnValue(DownloadSettingsActions.isStream()) }
        }

        val method = settings.downloadMethod
        rows.store(
            if (stream) method else method.copy(default = "DEVICE_FILES", choices = method.choices.drop(1)),
            settings.downloadMethodMigrated,
            settings.downloadsSort,
        )
        rows.show(CategoryType.MISC, settings.downloadMethodSelector)
        rows.show(CategoryType.MISC, settings.downloadQuality)
        rows.show(CategoryType.MISC, settings.exportDeviceFiles)
        if (stream) {
            listOf(settings.downloadVideoQuality, settings.downloadedCheckmarks, settings.startDownloadedInAudio,
                settings.openDownloads, settings.streamDownloads).forEach { rows.show(CategoryType.MISC, it) }
        } else {
            log.info("Downloads: device files and YouTube Music / external app only on ${manifest.versionName}.")
        }

        val resolver = nativeDownloadsCommandResolverFingerprint
        val commandType = resolver.parameterTypes[1]
        val command = klass(commandType)
        val defaultCommand = downloadProtoDefault(commandType)
        val installLibraryChips = prepareDeviceLibraryChips()
        val installMenuItem = prepareDownloadMenuItem()
        val keepAlive = prepareDownloadKeepAlive()
        val playback = if (stream) prepareStreamSwap() else null
        val replay = playback?.let { prepareOfflineReplay(commandType, it.factory) }
        val chip = if (stream) prepareDownloadsChip() else null
        val detail = if (stream) prepareSavedDetails() else null
        val restore = if (stream) prepareLibraryRestore(commandType) else null
        val markers = if (stream) prepareDownloadedMarkers() else null
        val seek = if (stream) prepareDownloadedSeek() else null
        val songVideo = if (stream) prepareDownloadedSongVideo(commandType) else null
        val savedMenus = if (stream) prepareSavedSongMenus(commandType) else null

        command.classDef.addInterface(NATIVE_COMMAND)
        command.addMethod("rvxWithBytes", "([B)$DOWNLOAD_OBJECT", AccessFlags.PUBLIC) {
            returnValue(parseDownloadProto(defaultCommand, param(0)))
        }

        // hook the dispatcher that calls tryResolve, before it picks a resolver.
        // Signed-in resolvers are bound to the command they were selected for, so rewriting inside tryResolve is too late.
        // The context map is passed because signed-in header Download buttons carry the playlist only in its endpoint tag.
        val dispatcher = method("nativeDownloadsCommandDispatcher") {
            inClass(classTarget("nativeDownloadsCommandResolverFingerprint class") { resolver.method.classDef })
            returns("V")
            params(commandType, "Ljava/util/Map;")
            calls(resolver)
        }
        klass(dispatcher.owner).let { owner ->
            owner.classDef.addInterface(OFFLINE_DISPATCHER)
            owner.addMethod("rvxDispatch", "($DOWNLOAD_OBJECT$DOWNLOAD_MAP)V") {
                thisObject.call(dispatcher, param(0).cast(commandType), param(1))
                returnVoid()
            }
        }
        dispatcher.before {
            val rewritten = NativeDownloads.rewriteCommand(thisObject, param(0), param(1))
            whenNull(rewritten) { returnVoid() }
            param(0).assign(rewritten.cast(commandType))
        }

        // Wrap the existing async repository instead of opening Music's SQLite file independently.
        val constructor = nativePlaylistDatabaseFingerprint
        val repository = classTarget("native playlist repository") { constructor.method.classDef }
        val factoryCall = constructor.method.instructions.mapNotNull { it.methodRef }
            .single { it.parameterTypes.firstOrNull() == Type.String && it.parameterTypes.size == 2 }
        fun Method.usesPlaylistDatabase() = instructions.mapNotNull { it.methodRef }
            .any { it.definingClass == factoryCall.returnType && it.returnType == NATIVE_FUTURE }
        val repositoryMethods = repository.classDef.methods
        val create = repositoryMethods.single {
            it.parameterTypes == listOf(Type.String) && it.returnType == NATIVE_FUTURE && it.usesPlaylistDatabase()
        }
        val append = repositoryMethods.single {
            it.parameterTypes.size == 2 && it.parameterTypes[0] == Type.Long &&
                    it.parameterTypes[1].startsWith("L") && it.parameterTypes[1] != Type.String &&
                    it.returnType == NATIVE_FUTURE && it.usesPlaylistDatabase()
        }
        val immutableList = append.parameterTypes[1]
        val copy = bytecode.findClass(immutableList)!!.methods.single {
            it.isStatic && it.parameterTypes == listOf("Ljava/util/Collection;") && it.returnType == immutableList
        }
        // Newer R8 merges delete/query lambdas. Discriminator zero is the delete transaction;
        // older unmerged lambdas have just a (long) constructor. Validate the SQL selection too.
        val delete = repositoryMethods.filter {
            it.parameterTypes == listOf(Type.Long) && it.returnType == NATIVE_FUTURE && it.usesPlaylistDatabase()
        }.single { method ->
            val instructions = method.instructions
            instructions.indices.any { index ->
                val reference = instructions[index].methodRef ?: return@any false
                if (reference.name != "<init>" || reference.parameterTypes.firstOrNull() != Type.Long) return@any false
                val transaction = bytecode.findClass(reference.definingClass) ?: return@any false
                transaction.methods.any { it.hasString("music_sideloaded_playlist") && it.hasString("id = ?") } &&
                        (reference.parameterTypes == listOf(Type.Long) ||
                                (reference.parameterTypes == listOf(Type.Long, Type.Int) &&
                                        instructions.hasZeroDiscriminator(index)))
            }
        }
        val createTarget = methodTarget("rvxCreatePlaylist target") { create }
        val appendTarget = methodTarget("rvxAddPlaylistTracks target") { append }
        val copyTarget = methodTarget("rvxAddPlaylistTracks copy") { copy }
        val deleteTarget = methodTarget("rvxDeletePlaylist target") { delete }

        repository.classDef.addInterface(PLAYLIST_DATABASE)
        repository.addMethod("rvxCreatePlaylist", "(Ljava/lang/String;)$FUTURE", AccessFlags.PUBLIC) {
            returnValue(thisObject.call(createTarget, param(0)))
        }
        repository.addMethod("rvxAddPlaylistTracks", "(JLjava/util/List;)$FUTURE", AccessFlags.PUBLIC) {
            returnValue(thisObject.call(appendTarget, param(0), call(copyTarget, param(1))))
        }
        repository.addMethod("rvxDeletePlaylist", "(J)$FUTURE", AccessFlags.PUBLIC) {
            returnValue(thisObject.call(deleteTarget, param(0)))
        }
        // Music allows one open helper per database.
        // Reuse the app's own repository instance; constructing another one is rejected.
        constructor.points { opcode(Opcode.RETURN_VOID) }.all.last()
            .before { NativePlaylistStore.onDatabase(thisObject) }

        keepAlive?.invoke()
        installLibraryChips()
        installMenuItem()
        NativeDownloads.supported.target.alwaysReturn(true)
        if (playback != null) {
            checkNotNull(replay).invoke()
            checkNotNull(chip).invoke()
            checkNotNull(detail).invoke()
            restore?.invoke()
            markers?.invoke()
            songVideo?.invoke()
            savedMenus?.invoke()
            seek?.invoke()
            playback.install()
            // The stream versions all install the downloaded-clip inspector hooks, so the row is always usable here.
            rows.show(CategoryType.PLAYER, PlayerSettings.playbackSourceInspector)
            onAction(PlayerSettings.playbackSourceInspector) { PlaybackSourceInspectorDialog.show(activity) }
            onSummary(PlayerSettings.playbackSourceInspector) {
                returnValue(PlaybackSourceInspectorDialog.settingsSummary())
            }
            installPlayerMenuShortcut()
            StreamSwap.supported.target.alwaysReturn(true)
            OfflineReplayHooks.localDetailSupported.target.alwaysReturn(true)
            OfflineReplayHooks.supported.target.alwaysReturn(true)
            injectOnCreateMethodCall(OfflineReplayHooks.warmPlayback)
            injectOnCreateMethodCall(PlaylistSync.install)
            if (manifest.versionName !in setOf("8.12.54", "8.28.54")) {
                PlaylistSync.syncSupported.target.alwaysReturn(true)
            }
        }
        DOWNLOADS.markIncluded()
    }

    afterDependents {
        if (manifest.versionName !in STREAM_DOWNLOAD_VERSIONS) return@afterDependents
        // Discover the stock queue and player boundaries after Jam, Smart Shuffle and FIFO install their hooks.
        installOfflineQueueActions(nativeDownloadsCommandResolverFingerprint.parameterTypes[1])
        prepareOfflinePlayerActions().invoke()
    }
}
