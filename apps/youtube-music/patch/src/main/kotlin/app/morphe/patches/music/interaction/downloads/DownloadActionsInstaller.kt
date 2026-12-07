/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.DownloadKeepAlive
import app.morphe.extension.music.patches.downloads.bindings.DownloadedMarkers
import app.morphe.extension.music.patches.downloads.bindings.OfflineReplayHooks
import app.morphe.extension.music.patches.downloads.bindings.PlaylistSync
import app.morphe.extension.music.patches.flyout.bindings.FlyoutPatch
import app.morphe.patches.music.layout.theme.ElementsContainerFingerprint
import app.morphe.patches.music.utils.playservice.is_8_51_or_greater
import app.morphe.patches.music.video.information.ModernVideoEndFingerprint
import app.morphe.patches.music.video.information.videoEndFingerprint
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.types.MethodRef

private const val VIEW = "Landroid/view/View;"
private const val VIEW_GROUP = "Landroid/view/ViewGroup;"
private const val URI = "Landroid/net/Uri;"
private const val SERVICE = "Landroid/app/Service;"
private const val KEEP_ALIVE = "Lcom/google/android/libraries/youtube/offline/transfer/service/OfflineKeepAliveService;"
private const val INTENT = "Landroid/content/Intent;"

internal val downloadMenuFactory = methods("Music menu sheet factory") {
    strings("MUSIC_MENU_BOTTOM_SHEET_FRAGMENT_TAG")
}

internal fun PatchRuntime.prepareDownloadMenuItem(): () -> Unit {
    val factory = downloadMenuFactory.all.map { it.owner }.distinct().single()
    val candidates = klass(factory).classDef.methods.flatMap { m ->
        m.instructions.filter { it.opcode == Opcode.NEW_INSTANCE }.mapNotNull { it.typeRef }
    }.distinct()
    val (provider, iterator, itemType) = candidates.firstNotNullOf { type ->
        bytecode.findClass(type)?.methods?.firstNotNullOfOrNull { m ->
            if (m.parameterTypes.isNotEmpty() || m.isStatic || !m.returnType.startsWith('L')) return@firstNotNullOfOrNull null
            val code = m.instructions
            val loop = code.indexOfFirst { it.methodRef?.descriptor == "Ljava/util/List;->iterator()Ljava/util/Iterator;" }
            if (loop < 0) return@firstNotNullOfOrNull null
            val next = (loop + 1 until code.size).firstOrNull {
                code[it].methodRef?.descriptor == "Ljava/util/Iterator;->next()$DOWNLOAD_OBJECT"
            } ?: return@firstNotNullOfOrNull null
            val cast = (next + 1 until code.size).firstOrNull { code[it].opcode == Opcode.CHECK_CAST }
                ?: return@firstNotNullOfOrNull null
            if (code.drop(cast + 1).none { it.opcode == Opcode.INVOKE_VIRTUAL && it.methodRef?.name == "add" }) {
                return@firstNotNullOfOrNull null
            }
            Triple(m, loop, checkNotNull(code[cast].typeRef))
        }
    }
    val item = klass(itemType)
    val default = downloadProtoDefault(itemType)
    val items = provider.downloadTarget().points {
        where { methodRef?.descriptor == "Ljava/util/List;->iterator()Ljava/util/Iterator;" }
    }.all.single { it.index == iterator }.captureArgumentAs("downloadMenuItems", 0, DOWNLOAD_LIST)
    return {
        item.classDef.addInterface("Lapp/morphe/extension/music/patches/flyout/FlyoutPatch\$ItemFactory;")
        item.addMethod("rvxWithBytes", "([B)$DOWNLOAD_OBJECT") { returnValue(parseDownloadProto(default, param(0))) }
        items.before {
            val original = capture("downloadMenuItems")
            original.assign(FlyoutPatch.withDownloadItem(original))
        }
    }
}

/** Keep the stock service and inherited lifecycle. Non-download starts take the original stock route. */
internal fun PatchRuntime.prepareDownloadKeepAlive(): (() -> Unit)? {
    val stock = bytecode.findClass(KEEP_ALIVE) ?: return null.also {
        log.warn("Downloads: stock keep-alive service is unavailable on ${manifest.versionName}.")
    }
    check(stock.superclass == SERVICE)
    val owner = klass(KEEP_ALIVE)
    val create = checkNotNull(stock.method("onCreate", "()V")).downloadTarget()
    val foreground = create.points {
        opcode(Opcode.INVOKE_DIRECT)
        where { methodRef?.let { it.name != "<init>" && it.definingClass == KEEP_ALIVE && it.proto == "()V" } == true }
    }.all.single()
    check(create.method.instructions[foreground.index - 1].methodRef?.name == "onCreate")
    val foregroundRef = checkNotNull(foreground.instruction.methodRef)
    val foregroundMethod = checkNotNull(stock.method(foregroundRef.name, foregroundRef.proto)).downloadTarget()
    val start = checkNotNull(stock.method("onStartCommand", "(${INTENT}II)I")).downloadTarget()
    val bind = checkNotNull(stock.method("onBind", "($INTENT)Landroid/os/IBinder;")).downloadTarget()
    val destroy = stock.method("onDestroy", "()V")?.downloadTarget()
    val timeout = stock.method("onTimeout", "(II)V")?.downloadTarget()
    return {
        foreground.before { whenTrue(DownloadKeepAlive.onCreate(thisObject)) { returnVoid() } }
        bind.before {
            whenTrue(DownloadKeepAlive.onBind(thisObject)) {
                thisObject.call(foregroundMethod)
                returnNull()
            }
        }
        start.before {
            whenTrue(DownloadKeepAlive.onStart(thisObject, param(0), param(2))) { returnValue(int(2)) }
        }
        if (destroy == null) {
            owner.addMethod("onDestroy", "()V", AccessFlags.PUBLIC) {
                DownloadKeepAlive.onDestroy(thisObject)
                thisObject.callSuper(SERVICE, "onDestroy", "()V")
                returnVoid()
            }
        } else {
            destroy.before {
                whenTrue(DownloadKeepAlive.onDestroy(thisObject)) {
                    thisObject.callSuper(SERVICE, "onDestroy", "()V")
                    returnVoid()
                }
            }
        }
        if (timeout == null) {
            owner.addMethod("onTimeout", "(II)V", AccessFlags.PUBLIC) {
                whenFalse(DownloadKeepAlive.onTimeout(thisObject)) {
                    thisObject.callSuper(SERVICE, "onTimeout", "(II)V", param(0), param(1))
                }
                returnVoid()
            }
        } else {
            timeout.before { whenTrue(DownloadKeepAlive.onTimeout(thisObject)) { returnVoid() } }
        }
        DownloadKeepAlive.supported.target.alwaysReturn(true)
    }
}

internal fun PatchRuntime.prepareDownloadedMarkers(): () -> Unit {
    // The row presenter is shared by playlists and song shelves. Its root has the trailing slot.
    val row = bytecode.classes.asSequence().filter {
        AccessFlags.ABSTRACT.isSet(it.info.accessFlags) && it.interfaces.size == 1
    }.mapNotNull { owner ->
        val renderer = owner.methods.singleOrNull {
            AccessFlags.ABSTRACT.isSet(it.info.accessFlags) && it.proto == "($DOWNLOAD_OBJECT)[B"
        } ?: return@mapNotNull null
        owner.methods.singleOrNull { m ->
            val body = m.instructions
            val bind = body.getOrNull(body.size - 2)?.methodRef
            m.parameterTypes.size == 2 && m.parameterTypes.last() == DOWNLOAD_OBJECT &&
                m.returnType == "V" && body.firstOrNull()?.methodRef == renderer.ref() &&
                bind?.definingClass == owner.descriptor && bind.proto == m.proto &&
                body.lastOrNull()?.opcode == Opcode.RETURN_VOID && owner.methods.any {
                    it.ref() == bind && AccessFlags.ABSTRACT.isSet(it.info.accessFlags)
                }
        }?.let { owner.interfaces.single() to it.downloadTarget() }
    }.single()
    val rowView = klass(row.first).classDef.methods.single { it.proto == "()$VIEW" }.ref()
    val gridType = method("Music Downloads grid card layout") {
        name("<init>")
        literals(getResourceId(ResourceType.LAYOUT, "music_two_row_item"))
    }.owner
    val grid = klass(gridType).classDef
    val gridBind = grid.methods.single { m ->
        m.returnType == "V" && m.parameterTypes.size == 2 && m.parameterTypes.last() == DOWNLOAD_OBJECT &&
            AccessFlags.PUBLIC.isSet(m.info.accessFlags) && AccessFlags.FINAL.isSet(m.info.accessFlags) &&
            m.instructionCount > 0
    }.downloadTarget()
    val gridView = grid.methods.single { !it.isStatic && it.proto == "()$VIEW" }.downloadTarget()
    val header = klass(ElementsContainerFingerprint.owner).classDef.methods.single { m ->
        AccessFlags.PUBLIC.isSet(m.info.accessFlags) && AccessFlags.FINAL.isSet(m.info.accessFlags) &&
            !AccessFlags.SYNTHETIC.isSet(m.info.accessFlags) && m.returnType == "V" &&
            m.parameterTypes.size == 2 && m.parameterTypes[1] != DOWNLOAD_OBJECT && m.instructions.any {
                it.opcode == Opcode.INVOKE_STATIC && it.methodRef?.let { ref ->
                    ref.returnType == VIEW && ref.parameterTypes.size == 4 &&
                        ref.parameterTypes.take(2) == listOf(DOWNLOAD_OBJECT, VIEW_GROUP)
                } == true
            }
    }.downloadTarget()
    val headerAdd = header.points {
        opcode(Opcode.INVOKE_STATIC)
        where { methodRef?.let { it.returnType == VIEW && it.parameterTypes.size == 4 &&
            it.parameterTypes.take(2) == listOf(DOWNLOAD_OBJECT, VIEW_GROUP) } == true }
    }.all.first().captureArgumentAs("downloadHeader", 1, VIEW_GROUP)
    return {
        row.second.after {
            DownloadedMarkers.onRowBound(thisObject.callInterface(row.first, rowView.name, rowView.proto), param(1))
        }
        gridBind.before { DownloadedMarkers.onCardBound(thisObject.call(gridView), param(1)) }
        headerAdd.after { DownloadedMarkers.onHeaderBound(capture("downloadHeader"), param(1)) }
        PlaylistSync.autoResumeSupported.target.alwaysReturn(true)
    }
}

internal fun PatchRuntime.prepareDownloadedSeek(): () -> Unit {
    val target = (if (is_8_51_or_greater) ModernVideoEndFingerprint else videoEndFingerprint).method
    val lookupIndex = target.instructions.indices.single { index ->
        target.instructions[index].methodRef?.let { ref ->
            val types = ref.parameterTypes
            ref.returnType == "J" && types.size == 4 && types[0].startsWith('L') && types[0] == types[1] &&
                types.drop(2) == listOf("J", "Z")
        } == true
    }
    val ref = checkNotNull(target.instructions[lookupIndex].methodRef)
    check(target.instructions[lookupIndex].opcode == Opcode.INVOKE_VIRTUAL_RANGE)
    val uri = klass(ref.parameterTypes.first()).classDef.instanceFields.single { it.fieldType == URI }.ref
    val owner = klass(ref.definingClass)
    val name = "rvxSeekSnap"
    return {
        target.redirectDownloadCall(lookupIndex, MethodRef(owner.descriptor, name, ref.proto))
        owner.addMethod(name, ref.proto) {
            val first = param(0)
            val second = param(1)
            whenNotNull(first) {
                whenNotNull(second) {
                    whenTrue(OfflineReplayHooks.seeksFile(first.field(uri), second.field(uri), bool(true), bool(true))) {
                        returnValue(long(Long.MAX_VALUE))
                    }
                }
                whenNull(second) {
                    whenTrue(OfflineReplayHooks.seeksFile(first.field(uri), nullObject, bool(true), bool(false))) {
                        returnValue(long(Long.MAX_VALUE))
                    }
                }
            }
            whenNull(first) {
                whenNotNull(second) {
                    whenTrue(OfflineReplayHooks.seeksFile(nullObject, second.field(uri), bool(false), bool(true))) {
                        returnValue(long(Long.MAX_VALUE))
                    }
                }
            }
            returnValue(thisObject.callVirtual(owner.descriptor, ref.name, ref.proto, first, second, param(2), param(3)))
        }
    }
}
