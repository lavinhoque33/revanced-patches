/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3341
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.misc.androidauto

import app.morphe.extension.music.patches.androidauto.bindings.AndroidAutoPatch as Auto
import app.morphe.extension.music.patches.downloads.bindings.DownloadSettingsActions
import app.morphe.extension.music.settings.MiscellaneousSettings
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.fix.androidauto.bypassCertificateCheck
import app.morphe.patches.music.utils.patch.PatchList.DOWNLOADS
import app.morphe.patches.music.utils.playservice.is_9_15_or_greater
import app.morphe.patches.music.utils.playservice.is_9_20_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.queue.classOf
import app.morphe.patches.music.utils.queue.decode
import app.morphe.patches.music.utils.queue.resolveProto
import app.morphe.patches.music.utils.queue.target
import app.morphe.patches.music.utils.settings.MusicSettingsPages
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.shared.bundledResource
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.paramsLike
import app.morphe.patches.shared.settings.addValues
import app.reseam.patch.ExtMethod
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.isReferenceType
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.points
import app.reseam.patch.settings.onChange
import app.reseam.patch.settings.onEnabled
import app.reseam.patch.settings.section
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef

internal const val AUTO = "Lapp/morphe/extension/music/patches/androidauto/AndroidAutoPatch"
internal const val BROWSER = "Lcom/google/android/apps/youtube/music/mediabrowser/MusicBrowserService;"
internal const val STRING = "Ljava/lang/String;"
internal const val OBJECT = "Ljava/lang/Object;"
internal const val BUNDLE = "Landroid/os/Bundle;"
internal const val LIST = "Ljava/util/List;"
internal const val EXECUTOR = "Ljava/util/concurrent/Executor;"
internal const val FUTURE = "Lcom/google/common/util/concurrent/ListenableFuture;"
private const val DESCRIPTION = "Landroid/support/v4/media/MediaDescriptionCompat;"
private const val CHARSEQUENCE = "Ljava/lang/CharSequence;"
private const val BROWSE_REQUEST = "${AUTO}\$BrowseRequest;"
private const val BROWSE_CACHE = "${AUTO}\$BrowseCache;"
private const val MAP = "Ljava/util/Map;"

@Suppress("unused")
val androidAutoPatch = patch(MusicPatchStrings.androidAuto) {
    description(MusicPatchStrings.androidAutoDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(sharedExtensionPatch, versionCheckPatch, musicSettings)
    val stockBuilder = boolOption("useStockDownloadedPlaylistBuilder",
        title = MusicPatchStrings.androidAutoUseStockDownloadedPlaylistBuilder,
        description = MusicPatchStrings.androidAutoUseStockDownloadedPlaylistBuilderDescription,
        default = false,
        required = true)

    execute {
        if (!is_9_15_or_greater) {
            log.warn("Android Auto requires YouTube Music 9.15 or newer. Skipping full Android Auto.")
            return@execute
        }
        bypassCertificateCheck()
        val installBrowser = prepareBrowser()
        val phone = preparePhoneBrowse()
        val installSearch = prepareSearch()
        val installRefresh = prepareRefresh(installBrowser.requestType)
        val installCommands = prepareMediaCommands(phone.encoder)
        val installAccount = preparePlaylistAccount()
        val installSettings = prepareSettingsTab()

        val installPlayback = prepareLocalPlayback(
            installBrowser.requestType, phone.encoder, options[stockBuilder])
        val installCovers = prepareCoverProvider()
        addValues(bundledResource("androidauto", "values/strings.xml").inputStream())
        installBrowser.install()
        phone.install()
        installSearch()
        installRefresh()
        installCommands()
        installAccount()
        installSettings()
        installPlayback()
        installCovers?.invoke()
    }

    afterDependents {
        if (!is_9_15_or_greater || !DOWNLOADS.included) return@afterDependents
        prepareAutoQueue().invoke()
        installDownloadsSetting()
    }
}

private fun PatchRuntime.installDownloadsSetting() {
    val setting = MiscellaneousSettings.androidAutoDownloadedPlaylists
    // Downloads may run after Auto. Register only once both integrations have been installed.
    musicSettings.register(androidAutoPatch, listOf(section(MusicSettingsPages.misc, setting)))
    onEnabled(setting) { returnValue(DownloadSettingsActions.keepsDownloads()) }
    onChange(setting) { Auto.onPlaylistsChanged() }
}

/** Resolve the provider actually read from the browser's generated component, not any provider of the type. */
internal fun PatchRuntime.prepareBrowserDependency(type: String, contract: String, setter: ExtMethod,
        reader: String? = null): () -> Unit {
    val browser = method("MusicBrowserService generated injection") {
        name("onCreate")
        params()
        returns("V")
        calls { name("generatedComponent"); params(); returns(OBJECT) }
        custom { instructions.any { it.opcode == Opcode.IPUT_OBJECT && it.fieldRef?.definingClass == BROWSER } }
    }
    val candidates = methods("Android Auto provider for $type") {
        if (reader != null) inClass(klass(reader))
        opcode(Opcode.CHECK_CAST)
        custom { instructions.any { it.opcode == Opcode.CHECK_CAST && it.typeRef == type } }
    }.all.flatMap { target ->
        val code = target.method.instructions
        code.indices.mapNotNull { index ->
            if (index < 3 || code[index].opcode != Opcode.CHECK_CAST || code[index].typeRef != type ||
                code[index - 1].opcode != Opcode.MOVE_RESULT_OBJECT || code[index - 3].opcode != Opcode.IGET_OBJECT) {
                return@mapNotNull null
            }
            val call = code[index - 2]
            val getter = call.methodRef ?: return@mapNotNull null
            if (call.opcode !in interfaceInvokes || getter.proto != "()$OBJECT") return@mapNotNull null
            code[index - 3].fieldRef!! to getter
        }
    }.distinct()
    val (site, provider, getter) = candidates.flatMap { (provider, getter) ->
        browser.points {
            invokeVirtual { name("generatedComponent"); params(); returns(OBJECT) }
            then(within = browser.method.instructions.size) {
                opcode(Opcode.IGET_OBJECT); field { type(provider.definingClass) }
            }
        }.all.map { Triple(it, provider, getter) }
    }.single()
    val slot = "aaProvider$type"
    log.info("Android Auto anchor: ${setter.name} ${browser.descriptor}@${site.index}, provider $provider")
    return {
        site.captureAs(slot, provider.definingClass).after {
            val dependency = capture(slot).field(provider)
                .callInterface(getter.definingClass, getter.name, getter.proto)
            call(setter, dependency.cast(contract))
        }
    }
}

private data class BrowserHooks(val requestType: String, val install: () -> Unit)

private fun PatchRuntime.prepareBrowser(): BrowserHooks {
    val remote = method("Google certificates remote verifier") {
        params(STRING)
        strings("Failed to get Google certificates from remote")
        custom { isReferenceType(returnType) }
    }
    val googleSigned = method("Google-signed caller predicate") {
        inClass(klass(remote.owner))
        params(STRING)
        returns("Z")
    }
    val assistant = method("Assistant browse UI mode") {
        strings("android.media.browse.ASSISTANT_DRIVING_MODE")
        paramsLike("L", BUNDLE)
        custom { isReferenceType(returnType) }
    }.points {
        invokeVirtual { owner("Landroid/app/UiModeManager;"); name("getCurrentModeType") }
        then { opcode(Opcode.MOVE_RESULT) }
    }.single().captureAs("aaAssistantMode", "I")

    val mediaItems = method("Android Auto native media item builder") {
        returns("Lj\$/util/Optional;")
        paramsLike("L", "Ljava/util/Set;", "L")
        calls { owner(DESCRIPTION); name("<init>") }
        custom { instructions.count { it.methodRef?.isMediaDescriptionConstructor() == true } == 3 }
    }
    val titleCaptures = mediaItems.points {
        where { methodRef?.isMediaDescriptionConstructor() == true }
    }.all.also { check(it.size == 3) }

    val empty = method("Android Auto invalid media ID delivery") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC or AccessFlags.FINAL)
        returns("V")
        paramsLike("L", "Z")
        strings("Invalid media id: ")
    }
    val request = empty.parameterTypes.first()
    val requestClass = klass(request)
    val fields = empty.method.instructions.mapNotNull { it.fieldRef }.distinct()
    val mediaIdHolder = fields.single { it.definingClass == request }
    val mediaId = fields.single { it.definingClass == mediaIdHolder.fieldType && it.fieldType == STRING }
    val decodeMediaId = method("Decode stock Android Auto media ID") {
        inClass(klass(mediaId.definingClass))
        params()
        opcodeSequence(Opcode.CHECK_CAST, Opcode.RETURN_OBJECT)
        custom { isReferenceType(returnType) }
    }
    val delivery = method("Android Auto child delivery") {
        inClass(requestClass)
        returns("V")
        paramsLike(LIST, "L")
    }
    val handler = method("Android Auto root request handler") {
        inClass(klass(empty.owner))
        returns("V")
        params(request)
        strings("MBS: Fetching MBFE root for mediaId: `%s`")
    }
    val rootBranch = handler.points {
        invokeVirtual { owner("Lj\$/util/concurrent/ConcurrentHashMap;"); name("containsKey"); params(OBJECT) }
        then { opcode(Opcode.MOVE_RESULT) }
        then { opcode(Opcode.IF_NEZ) }
        then(within = 8) { string("MBS: Fetching MBFE root for mediaId: `%s`") }
    }.single().previous { opcode(Opcode.IF_NEZ) }
    val pendingFetch = rootBranch.previous {
        invokeVirtual { owner("Lj\$/util/concurrent/ConcurrentHashMap;"); name("containsKey"); params(OBJECT) }
    }.captureArgumentAs("aaRootFetches", 0, MAP).captureArgumentAs("aaRootClient", 1, OBJECT)
    val cached = method("Android Auto cached root delivery") {
        inClass(klass(handler.owner))
        returns("Z")
        params(request)
    }
    val rootLoaded = method("Android Auto root fetch completion") { strings("MBS: MBFE Root loaded for client '%s'") }
    val rootFinished = rootLoaded.points {
        string("MBS: MBFE Root loaded for client '%s'")
        then(within = rootLoaded.method.instructions.size) {
            invokeDirect { owner(rootLoaded.owner); params(); returns("V") }
        }
    }.single().callee()

    val item = klass("Landroid/support/v4/media/MediaBrowserCompat\$MediaItem;")
    val description = klass(DESCRIPTION)
    val descriptionField = item.classDef.instanceFields.single { it.fieldType == DESCRIPTION }.ref
    val extrasField = description.classDef.instanceFields.single { it.fieldType == BUNDLE }.ref

    log.info("Android Auto anchor: root ${handler.descriptor}@${pendingFetch.index}, " +
            "completion ${rootFinished.descriptor}")
    log.info("Android Auto anchor: child ${delivery.descriptor}, item ${mediaItems.descriptor} (${titleCaptures.size})")
    return BrowserHooks(request) {
        googleSigned.alwaysReturn(false)
        assistant.after { capture("aaAssistantMode").assign(Auto.getAssistantBrowseUiMode(capture("aaAssistantMode"))) }
        titleCaptures.forEach { site ->
            site.captureArgumentAs("aaItemId", 1, STRING).captureArgumentAs("aaItemTitle", 2, CHARSEQUENCE).before {
                Auto.rememberPlaylistsTitleMatch(capture("aaItemId"), capture("aaItemTitle"))
            }
        }

        val extras = description.addMethod("rvxAutoExtras", "()$BUNDLE") { returnValue(thisObject.field(extrasField)) }
        item.classDef.addInterface("${AUTO}\$MediaItemExtras;")
        item.addMethod("patch_getExtras", "()$BUNDLE") { returnValue(thisObject.field(descriptionField).call(extras)) }

        requestClass.classDef.addInterface(BROWSE_REQUEST)
        requestClass.addMethod("patch_getRequestedMediaId", "()$STRING") {
            returnValue(thisObject.field(mediaIdHolder).field(mediaId))
        }
        requestClass.addMethod("patch_deliverBrowseItems", "($LIST)V") {
            thisObject.call(delivery, param(0), nullObject)
            returnVoid()
        }
        // Custom IDs are interpreted by our browser, not decoded as stock protobuf commands.
        decodeMediaId.before { whenTrue(Auto.isCustomMediaId(thisObject.field(mediaId))) { returnNull() } }
        klass(handler.owner).let { owner ->
            owner.classDef.addInterface(BROWSE_CACHE)
            owner.addMethod("patch_sendCachedRoot", "($BROWSE_REQUEST)Z") {
                returnValue(thisObject.call(cached, param(0).cast(request)))
            }
        }
        pendingFetch.before {
            val status = Auto.checkRootFetch(capture("aaRootFetches"), capture("aaRootClient"), param(0), thisObject)
            whenEqual(status, int(-1)) { returnVoid() }
        }
        handler.before { whenTrue(Auto.handleBrowseRequest(param(0))) { returnVoid() } }
        rootFinished.after { Auto.finishRootFetch(thisObject) }
        delivery.before {
            param(0).assign(Auto.handleBrowseResult(thisObject, param(0)))
            whenTrue(Auto.loadOfflineRoot(thisObject, param(0))) { returnVoid() }
            whenTrue(Auto.loadHome(thisObject, param(0))) { returnVoid() }
            if (!is_9_20_or_greater) param(0).assign(Auto.limitBrowseItems(param(0)))
        }
    }
}

private fun MethodRef.isMediaDescriptionConstructor() = definingClass == DESCRIPTION && name == "<init>" &&
    proto == "($STRING$CHARSEQUENCE$CHARSEQUENCE${CHARSEQUENCE}Landroid/graphics/Bitmap;Landroid/net/Uri;" +
            "$BUNDLE" + "Landroid/net/Uri;)V"

internal val interfaceInvokes = setOf(Opcode.INVOKE_INTERFACE, Opcode.INVOKE_INTERFACE_RANGE)
internal val virtualInvokes = setOf(Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE)
internal val staticInvokes = setOf(Opcode.INVOKE_STATIC, Opcode.INVOKE_STATIC_RANGE)

internal fun PatchRuntime.resolve(ref: MethodRef): Method =
    (sequenceOf(classOf(ref.definingClass)) + classOf(ref.definingClass).superclassChain.asSequence())
        .firstNotNullOf { it.method(ref.name, ref.proto) }

internal fun PatchRuntime.expose(field: FieldRef) {
    val referenceOwner = classOf(field.definingClass)
    val (owner, declaration) = (sequenceOf(referenceOwner) + referenceOwner.superclassChain.asSequence())
        .firstNotNullOf { candidate ->
            candidate.fields.singleOrNull { it.name == field.name && it.fieldType == field.fieldType }
                ?.let { candidate to it }
        }
    val flags = declaration.accessFlags.toInt()
    if (flags and AccessFlags.PUBLIC == 0) owner.setFieldAccessFlags(field.name, flags.publicAccess())
}

internal fun Int.publicAccess() = (this and (AccessFlags.PRIVATE or AccessFlags.PROTECTED).inv()) or AccessFlags.PUBLIC

private fun PatchRuntime.prepareMediaCommands(encoder: MethodRef): () -> Unit {
    val encode = resolve(encoder).target()
    val command = resolveProto(encoder.parameterTypes.single(), "Android Auto playback command")
    val playlistBuilder = method("Android Auto stock playlist command builder") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC or AccessFlags.FINAL)
        params(STRING, STRING, "I", "F", STRING, STRING, "Z")
        accesses { owner(command.type); type(command.type) }
        custom { isReferenceType(returnType) && instructions.any {
            it.opcode == Opcode.SGET_OBJECT && it.fieldRef?.fieldType == command.type
        } }
    }
    val build = playlistBuilder.method.instructions.mapNotNull { it.methodRef }.distinct()
        .single { it.name == "build" && it.parameterTypes.isEmpty() }
    log.info("Android Auto anchor: command ${encode.descriptor}, playlist builder ${playlistBuilder.descriptor}")
    return {
        Auto.encodeCommand.implement { returnValue(call(encode, decode(command, param(0)))) }
        Auto.createPlaylistMediaId.implement {
            val builder = call(playlistBuilder, nullObject, param(0), int(0), float(0f), nullObject,
                nullObject, bool(false))
            val payload = builder.callVirtual(build.definingClass, build.name, build.proto).cast(command.type)
            returnValue(call(encode, payload))
        }
    }
}
