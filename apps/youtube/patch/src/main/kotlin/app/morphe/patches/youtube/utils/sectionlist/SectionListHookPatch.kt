/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3942
 * https://github.com/MorpheApp/morphe-patches/pull/5697
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-11: shared by the comments search and the unwatched videos toggle, and
 * a hook that is not found only turns these features off, it does not fail the patch that depends on it.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.sectionlist

import app.morphe.extension.youtube.shared.bindings.SectionList
import app.morphe.extension.youtube.shared.bindings.SectionListAccess
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_20_05_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.reseam.patch.PatchRuntime
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.field
import app.reseam.patch.patch
import app.reseam.patch.points
import app.reseam.patch.types.Instruction

/**
 * If the controllers of the section lists are hooked, which the features that reload and refresh
 * the lists depend on. Set when the patch is executed.
 */
internal var isSectionListHooked = false
    private set

val sectionListHookPatch = patch {
    dependsOn(
        sharedExtensionPatch,
        versionCheckPatch,
    )

    execute {
        isSectionListHooked = hookSectionLists()
        if (!isSectionListHooked) {
            log.warn(
                "Section lists were not found. The unwatched videos toolbar toggle and chip, " +
                        "and the comments search, are not available."
            )
        }
    }
}

private fun PatchRuntime.hookSectionLists(): Boolean {
    val sectionListClass = sectionListController()?.owner ?: return false
    val refresh = sectionListRefresh(sectionListClass) ?: return false
    val constructor = (if (is_20_05_or_greater) sectionListControllerConstructor(sectionListClass)
    else sectionListLegacyConstructor(sectionListClass)) ?: return false
    val legacyListView = if (is_20_05_or_greater) null else sectionListView(sectionListClass) ?: return false

    // Everything is found before the first change, so a list that is not found leaves the app as it is.
    val listViewField = if (legacyListView == null) {
        constructor.points {
            opcode(Opcode.IPUT_OBJECT)
            field { type("Landroid/view/View;") }
        }.all.firstOrNull()?.field() ?: return false
    } else {
        null
    }

    // The comments are reloaded after a search, as when the sort order is changed.
    val refreshCode = refresh.method.instructions
    val readIndex = refreshCode.indexOfFirst { it.opcode == Opcode.SGET_OBJECT }
    val reloadContinuationType = refreshCode.getOrNull(readIndex)?.fieldRef ?: return false
    val checkIndex = refreshCode.indexAfter(readIndex) { it.checksContinuation() } ?: return false
    val hasContinuation = refreshCode[checkIndex].methodRef ?: return false
    val resultIndex = refreshCode.indexAfter(checkIndex) { it.opcode == Opcode.MOVE_RESULT } ?: return false
    val branchIndex = refreshCode.indexAfter(resultIndex) { it.opcode == Opcode.IF_EQZ } ?: return false
    val reloadIndex = refreshCode.indexAfter(branchIndex) { it.reloads() } ?: return false
    val reload = refreshCode[reloadIndex].methodRef ?: return false
    val constructorReturn = constructor.points { opcode(Opcode.RETURN_VOID) }.all.lastOrNull() ?: return false

    when {
        legacyListView != null -> SectionListAccess.listView.implement {
            returnValue(param(0).cast(sectionListClass).call(legacyListView))
        }
        listViewField != null -> SectionListAccess.listView.implement {
            returnValue(param(0).cast(sectionListClass).field(listViewField))
        }
    }

    SectionListAccess.reload.implement {
        val sectionList = param(0).cast(sectionListClass)
        whenTrue(
            sectionList.callVirtual(
                hasContinuation.definingClass,
                hasContinuation.name,
                hasContinuation.proto,
                staticField(reloadContinuationType),
            )
        ) {
            sectionList.callVirtual(reload.definingClass, reload.name, reload.proto)
            returnTrue()
        }
        returnFalse()
    }

    SectionListAccess.refresh.implement {
        param(0).cast(sectionListClass).call(refresh)
        returnVoid()
    }

    // Morphe hooks the last return of the constructor.
    constructorReturn.before {
        SectionList.onCreated(thisObject)
    }

    return true
}

/** The index of the first instruction after [index] that matches [predicate], or null if there is none. */
private fun List<Instruction>.indexAfter(index: Int, predicate: (Instruction) -> Boolean): Int? {
    if (index < 0) return null
    return (index + 1 until size).firstOrNull { predicate(this[it]) }
}
