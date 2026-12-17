/*
 * Copyright 2026 Morphe and lavinhoque33.
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.misc.androidauto

import app.morphe.extension.music.patches.androidauto.bindings.AndroidAutoDownloadsArtwork as Artwork
import app.morphe.extension.music.patches.androidauto.bindings.AndroidAutoPatch as Auto
import app.morphe.patches.music.utils.queue.target
import app.morphe.patches.shared.exactFlags
import app.reseam.patch.PatchRuntime
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.resourceRef
import app.reseam.patch.types.MethodRef

private const val CALLBACK = "${AUTO}\$PlaybackCallback;"
private const val PROVIDER = "com.google.android.apps.youtube.music.util.MusicFileProviderCompat"
private const val PATHS = "file_provider_paths"
private const val CACHE_ROOT = "image_share_files"
private const val URI = "Landroid/net/Uri;"

internal fun PatchRuntime.prepareLocalPlayback(requestType: String, encoder: MethodRef,
        useStockBuilder: Boolean): () -> Unit {
    val callback = method("Android Auto session media ID callback") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("V")
        params(STRING, BUNDLE)
        strings("MSC: onPlayFromMediaId(). appPkg: '%s' mediaId: '%s'")
    }
    val signedOutBrowse = method("Android Auto signed-out browse gate") {
        returns("V")
        params(requestType)
        strings("MBS: onLoadChildren() called for recent playback (presumably from system.ui)")
    }
    val signedOut = signedOutBrowse.points {
        invokeInterface { params(); returns("Z") }
        then { opcode(Opcode.MOVE_RESULT) }
        then { opcode(Opcode.IF_NEZ) }
    }.all.first()
    val deviceArtwork = methods("Music device-file artwork URI builder") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
        returns(URI)
        params(STRING)
        strings("albumart")
        accesses { owner("Landroid/provider/MediaStore\$Audio\$Media;"); name("EXTERNAL_CONTENT_URI"); type(URI) }
        calls { owner("Landroid/net/Uri\$Builder;"); name("appendPath") }
    }.all.singleOrNull()
    val stockBuilder = if (useStockBuilder) methods("Stock sideloaded playlist command builder") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
        returns(encoder.parameterTypes.single())
        params(STRING, STRING, "I", "Z")
    }.all.singleOrNull() else null
    if (useStockBuilder && stockBuilder == null) {
        log.warn("Android Auto: stock device-file command builder not found; using verified command bytes.")
    }

    log.info("Android Auto anchor: media callback ${callback.descriptor}, " +
            "signed-out ${signedOut.method.descriptor}@${signedOut.index}")
    return {
        klass(callback.owner).classDef.addInterface(CALLBACK)
        // Copy before hooking it: asynchronous dispatch must not come back through the interception.
        callback.method.clone("rvxPlayFromMediaId").setAccessFlags(AccessFlags.PUBLIC)
        callback.before {
            val mediaId = Auto.onPlayFromMediaId(thisObject, param(0), param(1))
            whenNull(mediaId) { returnVoid() }
            param(0).assign(mediaId)
        }
        // 9.50 reuses the request's parameter register before the gate, so the request is kept from the start.
        val request = signedOutBrowse.reserveLocal("rvxAutoBrowseRequest", requestType)
        signedOutBrowse.before { local(request).assign(param(0)) }
        signedOut.after { whenTrue(Auto.handleSignedOutBrowse(local(request))) { returnVoid() } }
        deviceArtwork?.before { whenNull(param(0)) { returnNull() } }
        Auto.downloadedPlaylistsSupported.target.alwaysReturn(true)
        if (stockBuilder != null) {
            val encode = resolve(encoder).target()
            Auto.createDownloadedPlaylistMediaId.implement {
                returnValue(call(encode, call(stockBuilder, string(""), param(0), param(1), bool(false))))
            }
            Auto.useStockDownloadedPlaylistBuilder.target.alwaysReturn(true)
        }
    }
}

/** Probe the existing FileProvider using the compiled resource table. Never edit the manifest or add a provider. */
internal fun PatchRuntime.prepareCoverProvider(): (() -> Unit)? {
    val paths = resources.id("xml", PATHS)
    val packageName = manifest.packageName
    val validProvider = paths != null && manifest.document().use { xml ->
        xml.findByTag("provider").any { provider ->
            provider["android:name"] == PROVIDER &&
                provider["android:authorities"] == "$packageName.fileprovider" &&
                provider["android:exported"] == "false" && provider["android:grantUriPermissions"] == "true" &&
                provider.children.any { metadata ->
                    metadata.tag == "meta-data" && metadata["android:name"] == "android.support.FILE_PROVIDER_PATHS" &&
                        resourceRef(metadata["android:resource"].orEmpty()) == paths
                }
        }
    }
    val path = if (validProvider) resources.path(checkNotNull(paths)) else null
    val coverRoot = path != null && files.xml(path).use { xml ->
        xml.findByTag("cache-path").any { it["name"] == CACHE_ROOT && it["path"]?.trimEnd('/') == "image_share" }
    }
    val open = if (coverRoot) methods("Android Auto stock FileProvider file open") {
        name("openFile")
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("Landroid/os/ParcelFileDescriptor;")
        params(URI, STRING)
        strings("Invalid mode: ")
        calls { owner("Landroid/os/ParcelFileDescriptor;"); name("open"); params("Ljava/io/File;", "I") }
    }.all.singleOrNull() else null
    if (open == null) {
        log.warn("Android Auto: stock artwork provider or openFile hook unavailable; using text-only rows.")
        return null
    }
    log.info("Android Auto anchor: artwork ${open.descriptor}, stock provider path $path")
    return {
        open.before { Artwork.onOpenFile(thisObject, param(0), param(1)) }
        Artwork.providerRoot.target.alwaysReturn(CACHE_ROOT)
    }
}
