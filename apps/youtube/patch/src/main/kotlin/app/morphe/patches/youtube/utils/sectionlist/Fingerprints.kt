/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3942
 * https://github.com/MorpheApp/morphe-patches/pull/5697
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.sectionlist

import app.morphe.patches.shared.exactFlags
import app.reseam.patch.PatchRuntime
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.types.Instruction

/*
 * The section lists are optional: a target that is not found turns off the features that use them,
 * so these are candidate sets rather than strict targets.
 */

/**
 * A method of the controller of a section list, such as the list of the comments panel.
 */
internal fun PatchRuntime.sectionListController() = methods("SectionListControllerFingerprint") {
    strings("Number of sectionList models must be equal to the number of section states")
}.all.singleOrNull()

/**
 * Creates the controller of a section list. It writes the list view.
 */
internal fun PatchRuntime.sectionListControllerConstructor(owner: String) =
    methods("SectionListControllerConstructorFingerprint") {
        inClass(klass(owner))
        name("<init>")
        accesses { type("Landroid/view/View;") }
        opcode(Opcode.IPUT_OBJECT, Opcode.RETURN_VOID)
    }.all.singleOrNull()

/** The older controller has no View field in its constructor. */
internal fun PatchRuntime.sectionListLegacyConstructor(owner: String) =
    methods("SectionListLegacyConstructorFingerprint") {
        inClass(klass(owner))
        name("<init>")
        opcode(Opcode.RETURN_VOID)
    }.all.singleOrNull()

/** Older section-list controllers expose the list through an abstract getter. */
internal fun PatchRuntime.sectionListView(owner: String) = methods("SectionListViewFingerprint") {
    inClass(klass(owner))
    exactFlags(AccessFlags.PUBLIC or AccessFlags.ABSTRACT)
    returns("Landroid/view/View;")
    params()
}.all.singleOrNull()

internal fun Instruction.checksContinuation() = opcode == Opcode.INVOKE_VIRTUAL && methodRef?.let {
    it.returnType == "Z" && it.parameterTypes.size == 1 && it.parameterTypes[0].startsWith("L")
} == true

internal fun Instruction.reloads() = opcode == Opcode.INVOKE_VIRTUAL && methodRef?.let {
    it.returnType == "V" && it.parameterTypes.isEmpty()
} == true

/**
 * Refreshes a section list. If the list has a reload continuation, as the comments have
 * for their sort order, the list is reloaded with it.
 * The first instruction reads the reload continuation type, the second checks that the list has
 * a continuation of the type, and the fifth reloads the list with it.
 */
internal fun PatchRuntime.sectionListRefresh(owner: String) = methods("SectionListRefreshFingerprint") {
    inClass(klass(owner))
    exactFlags(AccessFlags.PUBLIC)
    returns("V")
    params()
    custom {
        instructions.size > 4 &&
                instructions[0].opcode == Opcode.SGET_OBJECT &&
                instructions[1].checksContinuation() &&
                instructions[2].opcode == Opcode.MOVE_RESULT &&
                instructions[3].opcode == Opcode.IF_EQZ &&
                instructions[4].reloads()
    }
}.all.singleOrNull()
