/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3341
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.misc.androidauto

import app.morphe.extension.music.patches.androidauto.bindings.AndroidAutoPatch as Auto
import app.morphe.patches.music.utils.queue.classOf
import app.morphe.patches.music.utils.queue.implementsType
import app.morphe.patches.music.utils.queue.target
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.paramsLike
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.isReferenceType
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.types.MethodRef
import app.reseam.patch.types.NewMethod

private const val CLIENT = "${AUTO}\$PhoneBrowseClient;"
private const val RESPONSE = "${AUTO}\$PhoneBrowseResponse;"
private const val TAB = "${AUTO}\$PhoneBrowseTab;"
private const val GRID = "${AUTO}\$GridRenderer;"
private const val ITEM = "${AUTO}\$PhoneBrowseItem;"
private const val ITERABLE = "Ljava/lang/Iterable;"
private const val MESSAGE = "Lcom/google/protobuf/MessageLite;"
private const val OPTIONAL = "Lj\$/util/Optional;"
private const val URI = "Landroid/net/Uri;"
private const val MEDIA_DESCRIPTION = "Landroid/support/v4/media/MediaDescriptionCompat;"

internal data class PhoneBrowse(val encoder: MethodRef, val install: () -> Unit)

/** Reuse the phone's requester, pagination decoder and renderers, without creating a phone Activity. */
internal fun PatchRuntime.preparePhoneBrowse(): PhoneBrowse {
    val librarySearch = method("Android Auto phone browse request sequence") {
        strings("FEplaylist_filter_search")
        custom {
            val code = instructions
            val id = code.indexOfFirst { it.stringValue == "FEplaylist_filter_search" }
            id >= 2 && code[id - 2].methodRef?.let { it.parameterTypes.isEmpty() &&
                isReferenceType(it.returnType) } == true && code[id - 1].opcode == Opcode.MOVE_RESULT_OBJECT &&
                code.getOrNull(id + 1)?.methodRef?.proto == "($STRING)V" &&
                code.getOrNull(id + 2)?.methodRef?.proto == "()V"
        }
    }
    val requestCode = librarySearch.method.instructions
    val libraryId = requestCode.indexOfFirst { it.stringValue == "FEplaylist_filter_search" }
    val create = requestCode[libraryId - 2].methodRef!!
    val setId = resolve(requestCode[libraryId + 1].methodRef!!).target()
    val tracking = resolve(requestCode[libraryId + 2].methodRef!!).target()
    val send = requestCode.asSequence().drop(libraryId + 3).mapNotNull { it.methodRef }
        .first { it.proto == "(${create.returnType}$EXECUTOR)$FUTURE" && it.definingClass == create.definingClass }
    val client = klass(create.definingClass)
    val continuation = method("Phone browse request continuation field") {
        inClass(klass(create.returnType))
        params()
        returns(STRING)
        strings("browseId", "continuation")
    }.points {
        string("continuation")
        then(within = 2) { opcode(Opcode.IGET_OBJECT); field { type(STRING) } }
    }.single().field().ref
    val installCapture = prepareBrowserDependency(client.descriptor, CLIENT, Auto.setPhoneBrowseClient)

    val tabs = method("Phone browse response tabs") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL or AccessFlags.DECLARED_SYNCHRONIZED)
        params()
        literals(58_173_949)
        custom { isReferenceType(returnType) }
    }
    val response = klass(tabs.owner)
    val responseMessage = tabs.method.instructions.mapNotNull { it.fieldRef }.distinct().single {
        it.definingClass == tabs.owner && implementsType(it.fieldType, MESSAGE)
    }
    val tabReader = method("Phone browse tab reader") {
        returns("V")
        params(LIST)
        strings("swipe-to-refresh", "FEmusic_trending")
    }
    val sections = tabReader.points {
        invokeInterface { owner("Ljava/util/Iterator;"); name("next") }
        then { opcode(Opcode.MOVE_RESULT_OBJECT) }
        then { opcode(Opcode.CHECK_CAST) }
        then { invokeVirtual { params() } }
        then { opcode(Opcode.MOVE_RESULT_OBJECT) }
        then { opcode(Opcode.IF_EQZ) }
        then { invokeVirtual { params() } }
    }.single()
    val sectionReader = sections.previous { invokeVirtual { params() } }.instruction.methodRef!!
    val sectionItems = sections.instruction.methodRef!!
    val tab = klass(sectionReader.definingClass)

    val reload = method("Phone Library refresh owner") {
        name("handleMusicReloadShelfEvent")
        exactFlags(AccessFlags.PUBLIC)
        paramsLike("L")
        returns("V")
    }
    val gridItems = method("Phone Library grid items") {
        inClass(klass(reload.owner))
        exactFlags(AccessFlags.PRIVATE or AccessFlags.STATIC)
        paramsLike("L")
        returns(LIST)
        literals(0x40000)
    }
    val itemField = gridItems.points {
        literal(0x40000)
        then(within = 3) { opcode(Opcode.IGET_OBJECT) }
    }.single().field().ref
    val grid = klass(gridItems.parameterTypes.single())
    val gridPagination = method("Phone Library grid pagination") {
        inClass(klass(reload.owner))
        exactFlags(AccessFlags.PRIVATE or AccessFlags.STATIC)
        params(grid.descriptor)
        returns(LIST)
        literals(1, 2)
        custom { name != gridItems.name }
    }
    val commandTypes = gridPagination.method.instructions.mapNotNull { it.methodRef?.returnType }.toSet()
    val paginationRequest = client.classDef.methods.single {
        it.returnType == create.returnType && it.parameterTypes.singleOrNull() in commandTypes
    }.target()

    val decoder = method("Phone Library pagination response decoder") {
        inClass(klass(reload.owner))
        exactFlags(AccessFlags.PROTECTED or AccessFlags.FINAL or AccessFlags.BRIDGE or AccessFlags.SYNTHETIC)
        paramsLike("L")
        returns(OBJECT)
    }.method
    val responseProto = method("Phone Library pagination response proto") {
        inClass(response)
        returns(decoder.parameterTypes.single())
        params()
        custom { !isStatic }
    }
    val item = klass(itemField.fieldType)
    val thumbnailFields = methods("Phone browse item artwork") {
        paramsLike("L", item.descriptor, "I")
        returns("V")
        strings("thumbnailOverlayColor")
    }.all.flatMap { renderer ->
        val details = renderer.points {
            opcode(Opcode.IGET_OBJECT); field { owner(item.descriptor) }
            then(within = 4) { invokeStatic { returns(OPTIONAL); paramCount(2) } }
            then(within = 40) { invokeVirtual { owner(OPTIONAL); name("get") } }
            then { opcode(Opcode.MOVE_RESULT_OBJECT) }
            then { opcode(Opcode.CHECK_CAST) }
            then { opcode(Opcode.IGET_OBJECT) }
        }.all
        details.map { detail ->
            val container = detail.previous { opcode(Opcode.IGET_OBJECT); field { owner(item.descriptor) } }
            container.field().ref to detail.field().ref
        }
    }.distinct().single()
    val (container, thumbnail) = thumbnailFields
    val title = item.classDef.instanceFields.single { it.name == "g" }.ref
    val subtitle = item.classDef.instanceFields.single { it.name == "h" && it.fieldType == title.fieldType }.ref
    check(container.fieldType != title.fieldType)
    val formatter = method("Phone browse text formatter") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
        params(title.fieldType, STRING)
        returns("Landroid/text/Spanned;")
    }
    val artworkDecoder = method("Phone browse thumbnail decode") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
        params(container.fieldType)
        returns(MESSAGE)
        calls { owner("Lcom/google/protobuf/ExtensionRegistryLite;"); name("getGeneratedRegistry") }
    }
    val browseId = method("Phone BrowseEndpoint ID reader") {
        strings("FEmusic_home")
        paramsLike("L")
        custom { returnType != OBJECT && isReferenceType(returnType) &&
            indexOfFirstString("FEmusic_home")?.let { index ->
                instructions.getOrNull(index - 1)?.let { it.opcode == Opcode.IGET_OBJECT &&
                        it.fieldRef?.fieldType == STRING } == true
            } == true }
    }.points {
        opcode(Opcode.IGET_OBJECT); field { type(STRING) }
        then { string("FEmusic_home") }
    }.single().previous { opcode(Opcode.IGET_OBJECT) }.field().ref
    val description = method("Android Auto phone item media ID and artwork") {
        paramsLike("L")
        calls { owner(MEDIA_DESCRIPTION); name("<init>") }
        calls { params(thumbnail.fieldType); returns(URI) }
    }
    val artworkSite = description.points {
        invokeStatic { params(thumbnail.fieldType); returns(URI) }
    }.single()
    val artwork = artworkSite.callee()
    val encoder = artworkSite.previous {
        where { opcode in staticInvokes && methodRef?.let {
            it.returnType == STRING && it.parameterTypes.singleOrNull()?.startsWith("L") == true
        } == true }
    }.instruction.methodRef!!
    val commandType = encoder.parameterTypes.single()
    val commands = item.classDef.instanceFields.filter { it.fieldType == commandType }.map { it.ref }
    check(commands.size == 2) { "Android Auto needs both phone item commands" }
    val browseEndpoint = method("BrowseEndpoint extraction from command") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
        params(commandType)
        returns(browseId.definingClass)
    }

    log.info("Android Auto anchor: phone page ${librarySearch.descriptor}, " +
            "${send.definingClass}->${send.name}${send.proto}")
    log.info("Android Auto anchor: phone response ${tabs.descriptor}, grid ${gridItems.descriptor}, " +
            "pagination ${gridPagination.descriptor}")
    return PhoneBrowse(encoder) {
        val createRequest = resolve(create).target()
        val sendRequest = resolve(send).target()
        client.classDef.addInterface(CLIENT)
        expose(continuation)
        client.addMethod("patch_requestBrowse", "($STRING$EXECUTOR)$FUTURE") {
            val request = thisObject.call(createRequest)
            request.call(setId, param(0))
            request.call(tracking)
            returnValue(thisObject.call(sendRequest, request, param(1)))
        }
        client.addMethod("patch_requestBrowseContinuation", "($STRING$EXECUTOR)$FUTURE") {
            val request = thisObject.call(createRequest)
            request.set(continuation, param(0))
            request.call(tracking)
            returnValue(thisObject.call(sendRequest, request, param(1)))
        }
        client.addMethod("patch_requestLibraryPagination", "($OBJECT$EXECUTOR)$FUTURE") {
            val request = thisObject.call(paginationRequest, param(0).cast(paginationRequest.parameterTypes.single()))
            returnValue(thisObject.call(sendRequest, request, param(1)))
        }
        installCapture()

        // Preserve both register positions: the old receiver was unused, the response stays in the second slot.
        val decoderClass = klass(decoder.owner)
        val staticDecoder = decoderClass.classDef.addMethod(NewMethod("rvxDecodeAutoLibraryGrid",
            "(${decoder.owner}${decoder.parameterTypes.single()})$OBJECT",
            (AccessFlags.PUBLIC or AccessFlags.STATIC).toUInt(), decoder.registersSize.toUShort(),
            decoder.insSize.toUShort(), decoder.outsSize.toUShort(), decoder.instructions, emptyList(), emptyList()))
            .target()
        response.classDef.addInterface(RESPONSE)
        response.addMethod("patch_responseBytes", "()[B") {
            returnValue(thisObject.field(responseMessage).callVirtual(responseMessage.fieldType, "toByteArray", "()[B"))
        }
        response.addMethod("patch_getTabs", "()$ITERABLE") { returnValue(thisObject.call(tabs).cast(ITERABLE)) }
        response.addMethod("patch_getPaginatedLibraryGrid", "()$GRID") {
            returnValue(call(staticDecoder, nullObject, thisObject.call(responseProto)).cast(GRID))
        }
        tab.classDef.addInterface(TAB)
        val readSection = resolve(sectionReader).target()
        val readItems = resolve(sectionItems).target()
        tab.addMethod("patch_getSectionContents", "()$ITERABLE") {
            val section = thisObject.call(readSection)
            whenNull(section) { returnNull() }
            returnValue(section.call(readItems).cast(ITERABLE))
        }
        grid.classDef.addInterface(GRID)
        for ((name, target) in listOf("patch_getItems" to gridItems, "patch_getPaginationCommands" to gridPagination)) {
            target.method.setAccessFlags(target.method.info.accessFlags.toInt().publicAccess())
            grid.addMethod(name, "()$ITERABLE") { returnValue(call(target, thisObject)) }
        }

        expose(browseId)
        item.classDef.addInterface(ITEM)
        val browseIdOf = item.addMethod("rvxAutoBrowseId", "($commandType)$STRING") {
            whenNull(param(0)) { returnNull() }
            returnValue(call(browseEndpoint, param(0)).field(browseId))
        }
        item.addMethod("patch_getPlaylistBrowseId", "()$STRING") {
            val first = thisObject.call(browseIdOf, thisObject.field(commands[0]))
            val second = thisObject.call(browseIdOf, thisObject.field(commands[1]))
            returnValue(Auto.resolvePlaylistBrowseId(first, second))
        }
        for ((name, text) in listOf("patch_getTitle" to title, "patch_getSubtitle" to subtitle)) {
            item.addMethod(name, "()Ljava/lang/CharSequence;") {
                returnValue(call(formatter, thisObject.field(text), nullObject))
            }
        }
        expose(thumbnail)
        item.addMethod("patch_getArtworkUri", "()$URI") {
            val image = call(artworkDecoder, thisObject.field(container))
            whenNull(image) { returnNull() }
            returnValue(call(artwork, image.cast(thumbnail.definingClass).field(thumbnail)))
        }
    }
}
