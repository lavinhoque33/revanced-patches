/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.music.navigation.components

import app.morphe.extension.music.patches.navigation.bindings.NavigationPatch
import app.morphe.extension.music.patches.navigation.bindings.ToolbarSamplesButton
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.morphe.patches.shared.mapping.hasResourceId
import app.morphe.patches.shared.misc.fix.proto.ProtobufClassParseByteArrayWithRegistryFingerprint
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method as ReseamMethod
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.typeRef
import app.reseam.patch.method
import app.reseam.patch.point
import app.reseam.patch.types.FieldRef

private const val PIVOT_TAB = "Lapp/morphe/extension/music/patches/navigation/NavigationPatch\$PivotTab;"
private const val PIVOT_TAB_FACTORY =
    "Lapp/morphe/extension/music/patches/navigation/SamplesTab\$PivotTabFactory;"
private const val LIST = "Ljava/util/List;"
private const val STRING = "Ljava/lang/String;"
private const val REGISTRY = "Lcom/google/protobuf/ExtensionRegistryLite;"
private const val OPTIONAL = "Lj\$/util/Optional;"
private const val LIST_ITERATOR = "$LIST->iterator()Ljava/util/Iterator;"
private const val ITERATOR_NEXT = "Ljava/util/Iterator;->next()Ljava/lang/Object;"
private const val MAP_PUT = "Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"
private const val STRING_EQUALS = "$STRING->equals(Ljava/lang/Object;)Z"
private const val TOP_BAR_BUTTON_IMAGE_VIEW = "top_bar_menu_item_image_view"

/**
 * Music versions whose app opens the Samples feed from a seedless reel command and tells the feed of the tab apart
 * from the preview of a song, album or playlist by the tab the command names. The 8.x builds share the pivot item,
 * the reel command and the tab handling of 9.15 apart from their obfuscated names. Music 6.20 has no Samples feed
 * at all, so it never gets a restored Samples tab.
 */
private val SAMPLES_TAB_VERSIONS =
    setOf("8.12.54", "8.28.54", "8.30.54", "9.15.51", "9.40.51", "9.45.51", "9.50.51")

/** Whether the app of this version has the Samples feed the restored Samples tab opens. */
internal fun PatchRuntime.supportsSamplesTab(): Boolean {
    val version = manifest.versionName
    if (version in SAMPLES_TAB_VERSIONS) return true

    log.info(
        "Restore Samples button: skipped, it is available on ${SAMPLES_TAB_VERSIONS.joinToString()}, not on $version."
    )
    return false
}

/** The stock pivot list of the renderer, and the pivot item class it holds. */
private class PivotShape(
    val storeIndex: Int,
    val listRegister: Int,
    val ownerRegister: Int,
    val tabList: FieldRef,
    val item: DexClass,
    val browseId: FieldRef,
)

/**
 * Hooks the store of the pivot list so the extension can filter and extend the tabs before the app uses them, and
 * lets the extension read the browse ID of a tab. Returns the pivot item class the list holds, or null when this
 * version is not supported or one of the expected shapes is missing.
 */
internal fun PatchRuntime.installSearchTabFilter(renderer: ReseamMethod): DexClass? {
    // The older pivot model uses a different destination from 9.15+. Only the destination the
    // stock pivot controller recognizes for this target may be removed.
    val legacy = when (manifest.versionName) {
        "6.20.51", "8.12.54", "8.28.54", "8.30.54" -> true
        "9.15.51", "9.40.51", "9.45.51", "9.50.51" -> false
        else -> return null
    }
    val searchId = if (legacy) "FEmusic_search" else "FEsearch"
    val filter = if (legacy) NavigationPatch.filterLegacySearchTab else NavigationPatch.filterSearchTab
    val shape = findPivotShape(renderer, searchId) ?: return null

    // Replace the store in place: on modern targets the nonempty input branch jumps directly here.
    // Both tab indexing and the stock toolbar-presence check use the same installed list.
    classTarget("pivot item class") { shape.item }
        .addMethod("rvxPivotBrowseId", "()$STRING") { returnValue(thisObject.field(shape.browseId)) }
    shape.item.addInterface(PIVOT_TAB)

    val value = shape.listRegister
    renderer.ensureOutsSize(1)
    renderer.replaceInstruction(shape.storeIndex, buildInstructions { checkCast(value, LIST) }.single())
    renderer.insertInstructions(shape.storeIndex + 1, buildInstructions {
        invokeRange(Opcode.INVOKE_STATIC_RANGE, filter.ref, value, 1)
        moveResult(value, LIST)
        iput(value, shape.ownerRegister, shape.tabList)
    })
    return shape.item
}

private fun PatchRuntime.findPivotShape(renderer: ReseamMethod, searchId: String): PivotShape? {
    val instructions = renderer.instructions

    // Follow the model list into its iteration and the model's browse ID into the pivot tab map.
    val iteratorIndex = instructions.indexOfFirst {
        it.opcode == Opcode.INVOKE_INTERFACE && it.methodRef?.descriptor == LIST_ITERATOR
    }
    if (iteratorIndex < 1) return null

    val listLoad = instructions[iteratorIndex - 1]
    val tabList = listLoad.fieldRef ?: return null
    if (listLoad.opcode != Opcode.IGET_OBJECT || tabList.fieldType != LIST ||
        listLoad.regA != instructions[iteratorIndex].invokeRegisters?.firstOrNull()
    ) return null

    val mapIndex = (iteratorIndex + 1 until instructions.size).firstOrNull {
        instructions[it].opcode == Opcode.INVOKE_INTERFACE && instructions[it].methodRef?.descriptor == MAP_PUT
    } ?: return null
    val mapKey = instructions[mapIndex].invokeRegisters?.getOrNull(1) ?: return null

    val nextIndex = (iteratorIndex + 1 until mapIndex)
        .firstOrNull { instructions[it].methodRef?.descriptor == ITERATOR_NEXT } ?: return null
    // Iterator.next(), its result, then the cast to the pivot item type.
    val itemCast = instructions.getOrNull(nextIndex + 2) ?: return null
    val itemType = itemCast.typeRef ?: return null
    if (itemCast.opcode != Opcode.CHECK_CAST) return null
    val itemRegister = itemCast.regA ?: return null

    val browseId = (nextIndex + 3 until mapIndex).mapNotNull { index ->
        val load = instructions[index]
        load.fieldRef?.takeIf {
            load.opcode == Opcode.IGET_OBJECT && it.definingClass == itemType && it.fieldType == STRING &&
                load.regA == mapKey && load.regB == itemRegister
        }
    }.distinct().singleOrNull() ?: return null

    val controller = bytecode.findClass(tabList.definingClass) ?: return null
    if (!renderer.checksForSearchTab(tabList, browseId, searchId) &&
        controller.methods.none { it.checksForSearchTab(tabList, browseId, searchId) }
    ) return null

    val storeIndex = (0 until iteratorIndex).singleOrNull {
        instructions[it].opcode == Opcode.IPUT_OBJECT && instructions[it].fieldRef == tabList
    } ?: return null
    val item = bytecode.findClass(itemType) ?: return null
    if (item.fields.none { it.name == browseId.name && it.fieldType == STRING }) return null

    return PivotShape(
        storeIndex,
        instructions[storeIndex].regA ?: return null,
        instructions[storeIndex].regB ?: return null,
        tabList,
        item,
        browseId,
    )
}

private fun ReseamMethod.checksForSearchTab(tabList: FieldRef, browseId: FieldRef, searchId: String): Boolean {
    val instructions = instructions
    if (instructions.none { it.opcode == Opcode.IGET_OBJECT && it.fieldRef == tabList }) return false

    return instructions.windowed(3).any { (idLoad, literal, call) ->
        idLoad.opcode == Opcode.IGET_OBJECT && idLoad.fieldRef == browseId &&
            literal.stringValue == searchId &&
            call.opcode == Opcode.INVOKE_VIRTUAL && call.methodRef?.descriptor == STRING_EQUALS &&
            call.invokeRegisters?.getOrNull(0) == idLoad.regA && call.invokeRegisters?.getOrNull(1) == literal.regA
    }
}

private fun PatchRuntime.skipSettingsAndSamples(reason: String): Boolean {
    log.warn("Navigation bar Settings button and restored Samples button: skipped, $reason")
    return false
}

/**
 * Lets the extension build tabs of the pivot item class of the app: the Samples tab and the Settings button. A tab is
 * a serialized pivot item the item class parses itself, so the app sees a tab like the ones the server sends. Returns
 * false, and leaves the item class alone, when the class has no default instance or no parser the bridge can call.
 */
internal fun PatchRuntime.installPivotTabFactory(item: DexClass): Boolean {
    val default = item.fields.singleOrNull {
        it.fieldType == item.descriptor && (it.accessFlags.toInt() and AccessFlags.STATIC) != 0
    } ?: return skipSettingsAndSamples("the pivot item has no default instance.")
    val defaultInstance = FieldRef(item.descriptor, default.name, default.fieldType)

    val parser = ProtobufClassParseByteArrayWithRegistryFingerprint
    val parserParameters = runCatching { parser.parameterTypes }.getOrNull()
        ?: return skipSettingsAndSamples("the protobuf byte parser is unavailable.")

    classTarget("pivot item class for the tab factory") { item }
        .addMethod("rvxPivotTabFromBytes", "([B)Ljava/lang/Object;") {
            val registry = callStatic(REGISTRY, "getGeneratedRegistry", "()$REGISTRY")
            returnValue(call(parser, staticField(defaultInstance).cast(parserParameters[0]), param(0), registry))
        }
    item.addInterface(PIVOT_TAB_FACTORY)
    return true
}

/**
 * The one method that builds every top bar button of a page, such as the search button of an artist page. It reads the
 * image view of the button, and the button keeps the renderer the server sent for it before an optional notification
 * count key.
 */
private val TopBarMenuItemImageViewFingerprint = method("TopBarMenuItemImageViewFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("Landroid/view/View;")
    params()
    literals(getResourceId(ResourceType.ID, TOP_BAR_BUTTON_IMAGE_VIEW))
    accesses { type(OPTIONAL) }
}

/**
 * Lets the extension hide the Samples button of the toolbar of artist and album pages. The server sends the button
 * without an identifier, so the extension tells it apart by the icon of its renderer.
 *
 * Returns false, and leaves the app alone, when the app has no such toolbar button or its code has another shape.
 */
internal fun PatchRuntime.installToolbarSamplesButtonHook(): Boolean {
    // Music 6.20 predates Samples: its toolbar has no button builder of this kind.
    if (!hasResourceId(ResourceType.ID, TOP_BAR_BUTTON_IMAGE_VIEW)) {
        log.info("Hide toolbar Samples button: skipped, ${manifest.versionName} has no Samples button.")
        return false
    }

    fun skip(reason: String): Boolean {
        log.warn("Hide toolbar Samples button: skipped on ${manifest.versionName}, $reason")
        return false
    }

    val builder = runCatching { TopBarMenuItemImageViewFingerprint.method }.getOrNull()
        ?: return skip("the toolbar button builder was not found.")
    val classDef = builder.classDef

    // The renderer is the constructor parameter right before the Optional key, and the class stores it once.
    val constructor = classDef.methods.firstOrNull { it.name == "<init>" }
        ?: return skip("the toolbar button has no constructor.")
    val parameterTypes = constructor.parameterTypes
    val optionalIndex = parameterTypes.indexOf(OPTIONAL)
    if (optionalIndex < 1) return skip("the toolbar button has an unexpected constructor.")

    val rendererType = parameterTypes[optionalIndex - 1]
    val rendererField = classDef.fields.singleOrNull { it.fieldType == rendererType }
        ?: return skip("the toolbar button does not store its renderer once.")
    val renderer = FieldRef(classDef.descriptor, rendererField.name, rendererType)

    TopBarMenuItemImageViewFingerprint.point { literal(getResourceId(ResourceType.ID, TOP_BAR_BUTTON_IMAGE_VIEW)) }
        .next { opcode(Opcode.MOVE_RESULT_OBJECT) }
        .captureAs("imageView")
        .after { ToolbarSamplesButton.hide(capture("imageView"), thisObject.field(renderer)) }
    return true
}
