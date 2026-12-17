/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.feed.components

import app.morphe.extension.youtube.patches.components.bindings.LegacyGridReflow
import app.morphe.patches.youtube.utils.extension.Constants.COMPONENTS_PATH
import app.morphe.patches.youtube.utils.proto.elementProtoParserMessageMethod
import app.morphe.patches.youtube.utils.proto.hookElement
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.points

private const val ELEMENT_SOURCE_INTERFACE = "$COMPONENTS_PATH/LegacyGridReflow\$ElementSource;"

/**
 * Reads all the elements of a list before the app converts them, so that the rows of the grid of the channel
 * Videos tab are known together, as in the app versions that have the decode hook (YouTube 20.22+).
 * <p>
 * The app versions before YouTube 20.22 convert the items of a list in a loop, one element at a time, each element
 * passing through the hooks of the elements. A hook cannot plan a page from one row, so the list is read once
 * before the loop: the objects that convert the items get a method that reads the element of an item, and the
 * method that builds the conversion of a list calls the extension with the items and these objects first.
 *
 * Nothing is changed unless everything that is needed is found.
 *
 * @return If the rows are hooked.
 */
internal fun PatchRuntime.addLegacyGridPrefetch(): Boolean {
    val list = legacyElementList() ?: return false
    val converter = legacyElementConverter() ?: return false
    val readElement = elementProtoParserMessageMethod() ?: return false

    // The cast of the objects that convert the items. The items are the parameter of the method.
    val sourcesCast = list.method.instructions.firstOrNull { it.opcode == Opcode.CHECK_CAST } ?: return false
    val sourcesType = sourcesCast.typeRef ?: return false
    val itemToMessage = converter.method.instructions.first().methodRef ?: return false
    val sourcesRead = list.points { opcode(Opcode.CHECK_CAST) }.all.firstOrNull() ?: return false

    // Everything was found, the changes start.
    klass(converter.owner).apply {
        classDef.addInterface(ELEMENT_SOURCE_INTERFACE)
        addMethod("patch_prefetchElement", "(Ljava/lang/Object;)[B") {
            val message = thisObject.callVirtual(
                itemToMessage.definingClass,
                itemToMessage.name,
                itemToMessage.proto,
                param(0),
            )
            whenNull(message) { returnNull() }
            returnValue(callStatic(readElement.definingClass, readElement.name, readElement.proto, message))
        }
    }

    sourcesRead.captureAs("sources", sourcesType).after {
        LegacyGridReflow.prefetch(param(0), capture("sources").cast("Ljava/util/List;"))
    }

    hookElement(LegacyGridReflow.onElement)
    return true
}
