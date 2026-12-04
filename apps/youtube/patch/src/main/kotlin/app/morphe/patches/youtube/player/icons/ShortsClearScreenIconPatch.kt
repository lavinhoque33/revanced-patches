/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04
 */
package app.morphe.patches.youtube.player.icons

import app.morphe.extension.youtube.videoplayer.bindings.AppPlayerIconDrawable
import app.morphe.patches.youtube.utils.playservice.is_21_39_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.reseam.patch.PatchRuntime
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.regA
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef
import app.reseam.patch.types.NewMethod

private const val DRAWABLE = "Landroid/graphics/drawable/Drawable;"
private const val CLEAR_SCREEN_COMMAND = 2011L
private const val STOCK_GLYPH = "quantum_ic_fullscreen_white_24"
private const val SHORTS_GLYPH = "morphe_shorts_clear_screen"

/** Capture the original bitmap before other patches replace the shared fullscreen resources. */
internal val shortsClearScreenIconResourcePatch = patch {
    dependsOn(versionCheckPatch)
    execute {
        if (!is_21_39_or_greater) return@execute
        for (component in resources.components()) {
            val scope = resources.component(component)
            if (!scope.exists("drawable", STOCK_GLYPH)) continue
            for (file in scope.files("drawable", STOCK_GLYPH)) {
                val suffix = file.path.substringAfterLast('.', "png")
                val directory = if (file.qualifiers.isEmpty()) "drawable" else "drawable-${file.qualifiers}"
                val path = "res/$directory/$SHORTS_GLYPH.$suffix"
                val bytes = files.component(component).read(file.path) ?: continue
                resources.addFile("drawable", SHORTS_GLYPH, path, bytes, file.qualifiers)
            }
        }
    }
}

internal fun PatchRuntime.isolateShortsClearScreen() {
    if (is_21_39_or_greater && !installClearScreenHook()) {
        log.warn("Player icon style: the Shorts Clear Screen menu icon could not be isolated.")
    }
}

private fun Instruction.isModernIconLoader(): Boolean {
    val method = methodRef ?: return false
    val params = method.parameterTypes
    return opcode == Opcode.INVOKE_STATIC && method.returnType == DRAWABLE && params.size == 5 &&
        params[0] == "Landroid/content/Context;" && params[2] == "Ljava/lang/Integer;" && params[4] == "Z"
}

private fun PatchRuntime.installClearScreenHook(): Boolean {
    val builders = methods("Shorts bottom-sheet menu rows") {
        strings("Text missing for BottomSheetMenuItem.")
    }.all.map { it.method }
    val modern = builders.singleOrNull { builder -> builder.instructions.any(Instruction::isModernIconLoader) }
        ?: return false
    val modernCode = modern.instructions
    val load = modernCode.indexOfFirst(Instruction::isModernIconLoader)
    val accessor = modernCode.getOrNull(load - 2)?.methodRef ?: return false
    val rowType = accessor.parameterTypes.singleOrNull() ?: return false
    val modernRow = modernCode.getOrNull(load - 2)?.invokeRegisters?.singleOrNull() ?: return false
    val modernIcon = modernCode.getOrNull(load + 1)?.takeIf { it.opcode == Opcode.MOVE_RESULT_OBJECT }?.regA
        ?: return false
    val iconField = modernCode.getOrNull(load + 3)?.takeIf { it.opcode == Opcode.IPUT_OBJECT }
        ?.fieldRef?.takeIf { it.fieldType == DRAWABLE } ?: return false
    val legacy = builders.singleOrNull { it.parameterTypes == listOf(rowType) } ?: return false
    val legacyCode = legacy.instructions
    val legacyRow = legacyCode.singleOrNull { insn ->
        insn.opcode == Opcode.INVOKE_DIRECT && insn.methodRef?.name == "<init>" &&
            insn.methodRef?.parameterTypes == listOf("Ljava/lang/String;", rowType)
    }?.invokeRegisters ?: return false
    val legacyLoad = legacyCode.indexOfFirst { insn ->
        val method = insn.methodRef
        insn.opcode == Opcode.INVOKE_DIRECT && method?.definingClass == legacy.owner &&
            method.parameterTypes.size == 2 && method.parameterTypes.first() == accessor.returnType
    }
    val legacyIcon = legacyCode.getOrNull(legacyLoad)?.invokeRegisters?.getOrNull(1) ?: return false
    if (legacyCode.getOrNull(legacyLoad + 1)?.invokeRegisters?.singleOrNull() != legacyRow[2] ||
        legacyCode.getOrNull(legacyLoad + 2)?.regA == legacyIcon ||
        legacyCode.getOrNull(legacyLoad + 3)?.let { it.opcode == Opcode.NEW_INSTANCE && it.regA == legacyIcon } != true
    ) return false

    val commandAccessor = methods("Shorts menu click command") {
        inClass(klass(accessor.definingClass))
        params(rowType)
        calls { owner(accessor.definingClass); params(rowType) }
    }.all.map { it.method }.singleOrNull { method ->
        method.returnType.startsWith("L") && method.instructions.any { it.opcode == Opcode.IF_EQZ } &&
            method.instructions.count { insn ->
                val called = insn.methodRef
                insn.opcode == Opcode.INVOKE_STATIC && called?.definingClass == accessor.definingClass &&
                    called.parameterTypes == listOf(rowType) && called.returnType == method.returnType
            } == 2
    } ?: return false
    val commandType = commandAccessor.returnType
    val extension = methods("Shorts Clear Screen command extension") {
        name("<clinit>")
        literals(CLEAR_SCREEN_COMMAND)
        calls { name("newSingularGeneratedExtension") }
    }.all.map { it.method }.flatMap { init ->
        val code = init.instructions
        code.indices.mapNotNull { index ->
            if (code[index].methodRef?.name != "newSingularGeneratedExtension") return@mapNotNull null
            val arguments = code.subList(maxOf(0, index - 10), index)
            if (arguments.none { it.literal == CLEAR_SCREEN_COMMAND } ||
                arguments.none { it.fieldRef?.fieldType == commandType }
            ) return@mapNotNull null
            code.getOrNull(index + 2)?.takeIf { it.opcode == Opcode.SPUT_OBJECT }?.fieldRef
        }
    }.distinct().singleOrNull() ?: return false
    val lookup = methods("Shorts Clear Screen command dispatch") {
        params(commandType, "Ljava/util/Map;")
        returns("V")
        calls { name("-\$\$Nest\$smcheckIsLite") }
    }.all.map { it.method }.mapNotNull { method ->
        val code = method.instructions
        val start = code.indexOfFirst { it.opcode == Opcode.SGET_OBJECT && it.fieldRef == extension }
        if (start < 0 || start + 7 > code.size) null else code.subList(start + 1, start + 7)
    }.singleOrNull() ?: return false
    val checkLite = lookup[0].methodRef ?: return false
    val checkType = lookup[2].methodRef ?: return false
    val extensions = lookup[3].fieldRef ?: return false
    val descriptor = lookup[4].fieldRef ?: return false
    val get = lookup[5].methodRef ?: return false

    val helper = MethodRef(modern.owner, "patch_shortsClearScreenIcon", "($DRAWABLE$rowType)$DRAWABLE")
    modern.classDef.addMethod(NewMethod(
        helper.name, helper.proto, 9u, 4u, 2u, 2u,
        buildInstructions {
            invoke(Opcode.INVOKE_STATIC, AppPlayerIconDrawable.isFullscreenEnterIcon.ref, listOf(2))
            moveResult(0, "Z")
            ifEqz(0, 31)
            invokeStatic(commandAccessor.owner, commandAccessor.name, commandAccessor.proto, 3)
            moveResult(3, commandType)
            ifEqz(3, 25)
            sget(0, extension)
            invoke(Opcode.INVOKE_STATIC, checkLite, listOf(0))
            moveResult(0, checkLite.returnType)
            invoke(Opcode.INVOKE_VIRTUAL, checkType, listOf(3, 0))
            iget(1, 3, extensions)
            iget(0, 0, descriptor)
            invoke(Opcode.INVOKE_VIRTUAL, get, listOf(1, 0))
            moveResult(0, get.returnType)
            ifEqz(0, 6)
            invoke(Opcode.INVOKE_STATIC, AppPlayerIconDrawable.useStockClearScreenIcon.ref, listOf(2))
            moveResult(2, DRAWABLE)
            returnObject(2)
        }, emptyList(), emptyList(),
    ))
    modern.insertInstructions(load + 2, buildInstructions {
        invoke(Opcode.INVOKE_STATIC, helper, listOf(modernIcon, modernRow))
        moveResult(modernIcon, DRAWABLE)
    })
    legacy.insertInstructions(legacyLoad + 1, buildInstructions {
        iget(legacyIcon, legacyRow[0], iconField)
        invoke(Opcode.INVOKE_STATIC, helper, listOf(legacyIcon, legacyRow[2]))
        moveResult(legacyIcon, DRAWABLE)
        iput(legacyIcon, legacyRow[0], iconField)
    })
    return true
}
