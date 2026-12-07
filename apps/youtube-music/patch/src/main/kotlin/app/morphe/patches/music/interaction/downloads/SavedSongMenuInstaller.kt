/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.flyout.bindings.SongMenus
import app.morphe.patches.music.utils.queue.resolveIsolatedMenuLookup
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.points

private const val MENUS = "Lapp/morphe/extension/music/patches/flyout/SongMenus"
private const val HOST = "$MENUS\$Host;"
private const val ITEM = "$MENUS\$Item;"
private const val VIEW = "Landroid/view/View;"
private const val EXECUTOR = "Ljava/util/concurrent/Executor;"
private const val FUTURE = "Ljava/util/concurrent/Future;"
private const val REQUESTER = "com/google/android/apps/youtube/music/player/queue/requester/OnlineQueueItemRequester"

/** Save the complete native renderer; it re-evaluates menu conditions when opened after an offline restart. */
internal fun PatchRuntime.prepareSavedSongMenus(command: String): () -> Unit {
    val request = method("Music get-queue request") { name("<init>"); strings("music/get_queue") }.owner
    val lookup = method("Music isolated song menu query") {
        params(command, EXECUTOR)
        custom { !isStatic && returnType.startsWith('L') && instructions.any {
            it.typeRef == request || it.methodRef?.let { ref ->
                ref.definingClass == request || ref.returnType == request
            } == true
        } }
    }
    val client = klass(lookup.owner)
    val isolate = resolveIsolatedMenuLookup(lookup.method)
    val foundRequester = method("Music online queue item requester") { strings(REQUESTER) }.owner
    val code = lookup.method.instructions
    val fields = code.filter { it.opcode == Opcode.IGET_OBJECT }.mapNotNull { it.fieldRef }
        .distinct().filter { it.definingClass == client.descriptor }
    val requester = fields.singleOrNull { it.fieldType == foundRequester } ?: code.indices.mapNotNull { cast ->
        if (code[cast].opcode != Opcode.CHECK_CAST || code[cast].typeRef != foundRequester) return@mapNotNull null
        var register = code[cast].regA
        for (index in cast - 1 downTo 0) {
            val load = code[index]
            if (load.regA != register) continue
            when (load.opcode) {
                Opcode.MOVE_OBJECT, Opcode.MOVE_OBJECT_FROM16, Opcode.MOVE_OBJECT_16 -> register = load.regB
                Opcode.IGET_OBJECT -> return@mapNotNull load.fieldRef?.takeIf {
                    it.definingClass == client.descriptor && it.fieldType == DOWNLOAD_OBJECT
                }
                else -> return@mapNotNull null
            }
        }
        null
    }.distinct().single()
    val constructors = client.classDef.methods.filter { m ->
        m.name == "<init>" && m.instructions.any { it.opcode == Opcode.IPUT_OBJECT && it.fieldRef == requester }
    }.map { it.downloadTarget() }
    check(constructors.isNotEmpty())
    val menuFactory = downloadMenuFactory.all.map { it.owner }.distinct().single()
    val menuType = klass(menuFactory).classDef.methods.asSequence().filter {
        it.returnType == "V" && it.parameterTypes.size == 4
    }.map { it.parameterTypes.first() }.distinct().single { type ->
        bytecode.findClass(type)?.staticFields?.any { it.fieldType == type } == true
    }
    val rendererWrapper = method("Music queue counterpart renderer") { strings("Counterpart renderer absent in response. ") }
    val renderer = klass(rendererWrapper.owner).classDef.instanceFields.groupingBy { it.fieldType }.eachCount()
        .entries.single { it.value >= 4 }.key
    val metadata = bytecode.classes.asSequence().filter { it.instanceFields.any { f -> f.fieldType == renderer } }
        .mapNotNull { owner ->
            val menu = owner.methods.singleOrNull { !it.isStatic && it.proto == "()$menuType" }
                ?: return@mapNotNull null
            val field = menu.instructions.filter { it.opcode == Opcode.IGET_OBJECT }.mapNotNull { it.fieldRef }
                .distinct().single { it.definingClass == owner.descriptor && it.fieldType == renderer }
            Triple(owner, menu.downloadTarget(), field)
        }.toList()
    check(metadata.isNotEmpty())
    fun interfaces(type: String): Set<String> {
        val cls = bytecode.findClass(type) ?: return emptySet()
        return cls.interfaces.flatMapTo(mutableSetOf()) { listOf(it) + interfaces(it) } +
            cls.superclass?.let { interfaces(it) }.orEmpty()
    }
    val common = metadata.map { interfaces(it.first.descriptor) }.reduce(Set<String>::intersect)
    val idMethods = common.mapNotNull(bytecode::findClass).map { owner ->
        owner.methods.filter { it.proto == "()$DOWNLOAD_STRING" }
    }.single { it.size == 1 }
    val videoId = idMethods.single().ref()
    val (factoryField, factory) = klass(foundRequester).classDef.instanceFields.flatMap { field ->
        bytecode.findClass(field.fieldType)?.methods.orEmpty().filter { m ->
            !m.isStatic && m.parameterTypes == listOf(renderer) && metadata.any { it.first.descriptor == m.returnType }
        }.map { field.ref to it.downloadTarget() }
    }.single()
    val defaultCommand = downloadProtoDefault(command)
    val defaultRenderer = downloadProtoDefault(renderer)
    val mappers = lookup.method.instructions.mapNotNull { it.typeRef }.distinct().mapNotNull(bytecode::findClass)
        .filter { cls -> cls.methods.any { it.proto == "($DOWNLOAD_OBJECT)$DOWNLOAD_OBJECT" } }
    val returns = mappers.flatMap { cls -> cls.methods.filter { it.proto == "($DOWNLOAD_OBJECT)$DOWNLOAD_OBJECT" } }
        .flatMap { m -> m.instructions.mapNotNull { it.typeRef } }.distinct().mapNotNull(bytecode::findClass)
    val envelope = returns.singleOrNull { cls ->
        cls.instanceFields.count { it.fieldType == DOWNLOAD_LIST || DOWNLOAD_LIST in interfaces(it.fieldType) } == 1 &&
            cls.methods.any { m -> m.name == "<init>" && m.parameterTypes.any {
                it == DOWNLOAD_LIST || DOWNLOAD_LIST in interfaces(it)
            } }
    }
    val items = envelope?.instanceFields?.single { it.fieldType == DOWNLOAD_LIST || DOWNLOAD_LIST in interfaces(it.fieldType) }?.ref
    val present = prepareSavedSongMenuPresentation(command, menuType)
    return {
        isolate()
        client.classDef.addInterface("$MENUS\$Client;")
        client.addMethod("rvxCanRequestMenu", "()Z") {
            whenInstanceOf(thisObject.field(requester), foundRequester) { returnTrue() }
            returnFalse()
        }
        client.addMethod("rvxRequestMenu", "([B$EXECUTOR)$FUTURE") {
            returnValue(thisObject.call(lookup, parseDownloadProto(defaultCommand, param(0)), param(1)).cast(FUTURE))
        }
        client.addMethod("rvxRestoreSong", "([B)$DOWNLOAD_OBJECT") {
            val stock = thisObject.field(requester).cast(foundRequester).field(factoryField)
            returnValue(stock.call(factory, parseDownloadProto(defaultRenderer, param(0))))
        }
        constructors.forEach { it.after { SongMenus.onClient(thisObject) } }
        if (envelope != null && items != null) {
            val wrapper = klass(envelope.descriptor)
            wrapper.classDef.addInterface("$MENUS\$Response;")
            wrapper.addMethod("rvxMenuItems", "()$DOWNLOAD_LIST") {
                returnValue(thisObject.field(items).cast(DOWNLOAD_LIST))
            }
        }
        metadata.forEach { (owner, menu, field) ->
            val wrapper = klass(owner.descriptor)
            wrapper.classDef.addInterface(ITEM)
            wrapper.addMethod("rvxSongMenu", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.call(menu)) }
            wrapper.addMethod("rvxSongRenderer", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(field)) }
            wrapper.addMethod("rvxSongId", "()$DOWNLOAD_STRING") {
                returnValue(thisObject.callInterface(videoId.definingClass, videoId.name, videoId.proto))
            }
        }
        present()
    }
}

private fun PatchRuntime.prepareSavedSongMenuPresentation(command: String, menu: String): () -> Unit {
    val endpoint = method("Music native show menu endpoint") { name("<clinit>"); literals(98_150_882L) }.owner
    val handle = method("Music native show menu handler") {
        returns("V")
        custom { parameterTypes in listOf(listOf(command), listOf(command, DOWNLOAD_MAP)) &&
            instructions.any { it.fieldRef?.definingClass == endpoint } }
    }
    val display = handle.method.instructions.mapNotNull { it.methodRef }.single {
        it.returnType == "V" && it.parameterTypes.size == 4 && it.parameterTypes[0] == menu
    }
    val owner = klass(handle.owner)
    val presenter = owner.classDef.instanceFields.single { it.fieldType == display.definingClass }.ref
    val contextType = display.parameterTypes[3]
    val show = klass(display.definingClass).classDef.methods.single {
        it.proto == "($menu$VIEW$DOWNLOAD_OBJECT$contextType)V"
    }.downloadTarget()
    val getContext = handle.method.instructions.mapNotNull { it.methodRef }.single { it.proto == "()$contextType" }
    val getContextTarget = klass(getContext.definingClass).watchMethod(getContext.name, getContext.proto)
    val context = owner.classDef.instanceFields.single { it.fieldType == getContext.definingClass }.ref
    val pivot = handle.points { where { methodRef?.proto == "($menu)Z" } }.all.single()
        .captureArgumentAs("savedSongMenu", 1, menu)
    return {
        owner.classDef.addInterface(HOST)
        owner.addMethod("rvxShowSongMenu", "($VIEW$DOWNLOAD_OBJECT)V") {
            val context = thisObject.field(context).call(getContextTarget)
            val item = param(1).cast(ITEM).callInterface(ITEM, "rvxSongMenu", "()$DOWNLOAD_OBJECT").cast(menu)
            thisObject.field(presenter).call(show, item, param(0), param(1), context)
            returnVoid()
        }
        pivot.before {
            whenTrue(SongMenus.present(thisObject.cast(HOST), capture("savedSongMenu"))) { returnVoid() }
        }
    }
}
