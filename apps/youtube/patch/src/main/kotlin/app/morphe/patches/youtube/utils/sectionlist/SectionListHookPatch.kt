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
import app.reseam.patch.dex.methodRef
import app.reseam.patch.field
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points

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

    if (legacyListView == null) {
        val listViewField = constructor.point {
            opcode(Opcode.IPUT_OBJECT)
            field { type("Landroid/view/View;") }
        }.field()
        SectionListAccess.listView.implement {
            returnValue(param(0).cast(sectionListClass).field(listViewField))
        }
    } else {
        SectionListAccess.listView.implement {
            returnValue(param(0).cast(sectionListClass).call(legacyListView))
        }
    }

    // The comments are reloaded after a search, as when the sort order is changed.
    val continuationRead = refresh.point { opcode(Opcode.SGET_OBJECT) }
    val reloadContinuationType = continuationRead.field()
    val continuationCheck = continuationRead.next { where { checksContinuation() } }
    val hasContinuation = continuationCheck.instruction.methodRef!!
    val reload = continuationCheck.next {
        opcode(Opcode.MOVE_RESULT)
        then { opcode(Opcode.IF_EQZ) }
        then { where { reloads() } }
    }.instruction.methodRef!!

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
    constructor.points { opcode(Opcode.RETURN_VOID) }.all.last().before {
        SectionList.onCreated(thisObject)
    }

    return true
}
