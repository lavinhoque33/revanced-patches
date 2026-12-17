/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3579
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Ported to RVX by lavinhoque33, 2026-10-15.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.layout.font

import app.morphe.extension.youtube.patches.bindings.ForceSystemFontPatch
import app.morphe.extension.youtube.settings.GeneralSettings
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.litho.context.conversionContextPatch
import app.morphe.patches.shared.textcomponent.hookTextComponent
import app.morphe.patches.shared.textcomponent.textComponentPatch
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_21_32_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_45_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.PatchRuntime
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.jumps
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.referencedRegisters
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.settings.section
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private val GOTO_OPCODES = setOf(Opcode.GOTO, Opcode.GOTO_16, Opcode.GOTO_32)

@Suppress("unused")
val forceSystemFontPatch = patch(YouTubePatchStrings.forceSystemFont) {
    description(YouTubePatchStrings.forceSystemFontDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch, versionCheckPatch, conversionContextPatch, textComponentPatch)
    settings(youtubeSettings, section(YouTubeSettingsPages.general,
        YouTubeSettingsStrings.sectionRevancedPreferenceScreenGeneralTitle, GeneralSettings.forceSystemFont))

    execute {
        // Typeface registry does not exist before 21.32.
        if (is_21_32_or_greater) {
            hookTypefaceRegistry()
        }

        // The Marquee heading and formatted-run paths are present in 21.45.90 and 21.49.128.
        if (is_21_45_or_greater) {
            hookMarqueeTypography()
            hookElementsMarqueeFontProvider()
            hookTextComponent(ForceSystemFontPatch.restoreElementsHeadingWeight)
        }

        hookFontResourceLoader()
        FontEnumTypefaceFingerprint.before {
            val typeface = ForceSystemFontPatch.enumTypeface(thisObject, param(1))
            whenNotNull(typeface) { returnValue(typeface) }
        }
    }
}

private fun PatchRuntime.hookFontResourceLoader() {
    val callbackType = FontResourceLoaderFingerprint.method.parameterTypes[4]
    val callback = method("ResourcesCompat font delivered callback") {
        inClass(klass(callbackType))
        returns("V")
        params(TYPEFACE)
        custom { !AccessFlags.ABSTRACT.isSet(info.accessFlags) }
    }.method
    FontResourceLoaderFingerprint.before {
        val typeface = ForceSystemFontPatch.resourceTypeface(param(0), param(1), param(3))
        whenNotNull(typeface) {
            whenNotNull(param(4)) { param(4).callVirtual(callbackType, callback.name, "($TYPEFACE)V", typeface) }
            returnValue(typeface)
        }
    }
}

private fun PatchRuntime.hookElementsMarqueeFontProvider() {
    val provider = ElementsMarqueeFontProviderFingerprint.all.singleOrNull()
    if (provider == null) {
        log.warn("Force system font: Elements formatted font provider not supported; keeping its requested weights.")
        return
    }

    provider.before {
        val typeface = call(ForceSystemFontPatch.getElementsMarqueeHeadlineTypeface,
            param(1), param(2), param(3), param(4))
        whenNotNull(typeface) { returnValue(typeface) }
    }
}

private fun PatchRuntime.hookTypefaceRegistry() {
    val registry = TypefaceRegistryFingerprint.all.singleOrNull()
    val familyName = registry?.method?.registryFamilyName()
    if (registry == null || familyName == null) {
        log.warn("Force system font: typeface registry not supported; keeping its original fonts.")
        return
    }

    registry.before {
        val family = callStatic(familyName.definingClass, familyName.name, familyName.proto, param(1))
        val typeface = call(ForceSystemFontPatch.getRegistryTypeface, family, param(2), param(3), param(4))
        whenNotNull(typeface) { returnValue(typeface) }
    }

    val ready = methods("Typeface registry readiness") {
        inClass(classTarget("TypefaceRegistryFingerprint class") { registry.method.classDef })
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("Z")
        params(CONTEXT, "I")
    }.all.singleOrNull()

    // The family parameter dies at the first stock reset of its register.
    val familyRegister = ready?.method?.let { it.registersSize - 1 } ?: -1
    if (ready == null || ready.method.instructions.none { it.isZeroReset(familyRegister) }) {
        if (is_21_45_or_greater) {
            log.warn("Force system font: typeface readiness hook not found; keeping stock font load timing.")
        }
        return
    }

    // Formatted text queries readiness before choosing between an immediate span and an asynchronous font load.
    ready.point { where { isZeroReset(familyRegister) } }.before {
        val family = callStatic(familyName.definingClass, familyName.name, familyName.proto, param(1))
        whenTrue(call(ForceSystemFontPatch.isRegistryTypefaceAvailable, family)) { returnTrue() }
    }
}

private fun Instruction.isZeroReset(register: Int) = opcode == Opcode.CONST_4 && regA == register && literal == 0L

private fun PatchRuntime.hookMarqueeTypography() {
    val registry = TypefaceRegistryFingerprint.all.singleOrNull()?.ref
    val role = TypographyRoleFingerprint.all.singleOrNull()?.method
    val legacyWeight = role?.roleField(", fontWeight=")
    val marqueeWeight = role?.roleField(", marqueeWeight=")
    if (registry == null || legacyWeight == null || marqueeWeight == null) {
        log.warn("Force system font: Marquee typography roles not found; keeping the requested font weights.")
        return
    }

    val native = NativeMarqueeTypographyFingerprint.all.singleOrNull()
    if (native == null || !native.method.hookNativeMarqueeTypography(registry, legacyWeight, marqueeWeight)) {
        log.warn("Force system font: native Marquee resolver not supported; keeping its requested font weights.")
    }

    val elements = ElementsMarqueeTypographyFingerprint.all.singleOrNull()
    if (elements == null || !elements.method.hookElementsMarqueeTypography(registry, legacyWeight, marqueeWeight)) {
        log.warn("Force system font: Elements Marquee resolver not supported; keeping its requested font weights.")
    }
}

/** The toString appends the marker, then reads the associated field. */
private fun Method.roleField(marker: String): FieldRef? {
    val index = instructions.indexOfFirst { it.opcode == Opcode.CONST_STRING && it.stringValue == marker }
    if (index < 0) return null

    return instructions.getOrNull(index + 2)?.takeIf { it.opcode == Opcode.IGET }?.fieldRef
        ?.takeIf { it.definingClass == owner && it.fieldType == "I" }
}

private val marqueeRoleHook = ForceSystemFontPatch.getMarqueeRoleTypeface.ref

private fun Method.hookNativeMarqueeTypography(
    registry: MethodRef,
    legacyWeight: FieldRef,
    marqueeWeight: FieldRef,
): Boolean {
    val code = instructions
    val lookupIndex = code.marqueeLookup(registry, familyOffset = 1) ?: return false
    val callRegisters = code[lookupIndex].invokeRegisters.orEmpty()

    val tokenRead = code.subList(0, lookupIndex).lastOrNull { it.fieldRef == marqueeWeight } ?: return false
    val result = code.getOrNull(lookupIndex + 1)?.takeIf { it.opcode == Opcode.MOVE_RESULT_OBJECT } ?: return false
    val returnValue = code.getOrNull(lookupIndex + 2)?.takeIf { it.opcode == Opcode.RETURN_OBJECT } ?: return false
    val scratch = result.regA ?: return false
    val token = tokenRead.regB ?: return false
    if (tokenRead.opcode != Opcode.IGET || tokenRead.regA != callRegisters[3] ||
        scratch != returnValue.regA || scratch in callRegisters || scratch !in 0..15 || scratch == token
    ) {
        return false
    }

    // Branch offsets are in code units: skip to the stock lookup when the hook returns null.
    insertInstructions(lookupIndex, buildInstructions {
        iget(scratch, token, legacyWeight)
        invokeStatic(marqueeRoleHook.definingClass, marqueeRoleHook.name, marqueeRoleHook.proto, scratch)
        moveResult(scratch, TYPEFACE)
        ifEqz(scratch, 3)
        returnObject(scratch)
    })
    return true
}

private fun Method.hookElementsMarqueeTypography(
    registry: MethodRef,
    legacyWeight: FieldRef,
    marqueeWeight: FieldRef,
): Boolean {
    if (parameterTypes[2] != legacyWeight.definingClass) return false

    val code = instructions
    val lookupIndex = code.marqueeLookup(registry, familyOffset = 2) ?: return false
    val callRegisters = code[lookupIndex].invokeRegisters.orEmpty()
    val weightIndex = code.indexOfFirst { it.opcode == Opcode.IGET && it.fieldRef == marqueeWeight }
    if (weightIndex < 2 || weightIndex >= lookupIndex) return false

    val token = code[weightIndex].regB ?: return false
    val hookIndex = weightIndex - 1
    val tokenCheck = code[hookIndex]
    val axesCheck = code[hookIndex - 1]
    if (tokenCheck.opcode != Opcode.IF_EQZ || tokenCheck.regA != token ||
        axesCheck.opcode != Opcode.IF_EQZ || axesCheck.regA != callRegisters[5]
    ) {
        return false
    }

    // On the no-token path, pass the same category and heavy flag as the stock legacy resolver.
    val fallbackIndex = jumps(hookIndex - 1)?.branch ?: return false
    val flagCopy = code.getOrNull(fallbackIndex)?.takeIf { it.opcode == Opcode.MOVE }
    val legacyTokenIndex = fallbackIndex + if (flagCopy == null) 0 else 1
    val legacyTokenCheck = code.getOrNull(legacyTokenIndex)?.takeIf { it.opcode == Opcode.IF_EQZ } ?: return false
    val legacyWeightRead = code.getOrNull(legacyTokenIndex + 1)
    if (legacyTokenCheck.regA != token ||
        legacyWeightRead?.opcode != Opcode.IGET || legacyWeightRead.fieldRef != legacyWeight
    ) {
        return false
    }

    val legacyCallIndex = jumps(legacyTokenIndex)?.branch ?: return false
    val legacyCall = code.getOrNull(legacyCallIndex)?.takeIf { it.opcode == Opcode.INVOKE_STATIC } ?: return false
    val resolver = legacyCall.methodRef ?: return false
    val legacyArguments = legacyCall.invokeRegisters.orEmpty()
    if (resolver.definingClass != owner || resolver.returnType != "I" ||
        resolver.parameterTypes != listOf("I", "Z") || legacyArguments.size != 2 ||
        (flagCopy != null && flagCopy.regA != legacyArguments[1])
    ) {
        return false
    }

    val category = legacyArguments[0]
    val heavy = flagCopy?.regB ?: legacyArguments[1]
    // v0 is dead on the verified Marquee block, including its final return, once the axes are selected.
    val scratch = 0
    val exit = code.getOrNull(lookupIndex + 2)?.takeIf { it.opcode in GOTO_OPCODES } ?: return false
    val returnValue = jumps(lookupIndex + 2)?.branch?.let { code.getOrNull(it) }
        ?.takeIf { it.opcode == Opcode.RETURN_OBJECT } ?: return false
    if (exit.opcode !in GOTO_OPCODES || scratch == category || scratch == heavy || scratch in callRegisters ||
        returnValue.regA == scratch || (hookIndex until lookupIndex).any { index ->
            scratch in code[index].referencedRegisters ||
                jumps(index)?.branch?.let { it !in hookIndex..lookupIndex } == true
        }
    ) {
        return false
    }

    // Branch offsets are in code units. The second token test is always taken: the token is null there.
    insertInstructions(hookIndex, buildInstructions {
        ifNez(token, 8)
        invokeStatic(resolver.definingClass, resolver.name, resolver.proto, category, heavy)
        moveResult(scratch, "I")
        ifEqz(token, 4)
        iget(scratch, token, legacyWeight)
        invokeStatic(marqueeRoleHook.definingClass, marqueeRoleHook.name, marqueeRoleHook.proto, scratch)
        moveResult(scratch, TYPEFACE)
        ifEqz(scratch, 3)
        returnObject(scratch)
    })
    return true
}

/** The single registry call whose family argument is the Marquee constant 4. */
private fun List<Instruction>.marqueeLookup(registry: MethodRef, familyOffset: Int): Int? =
    indices.singleOrNull { index ->
        val call = this[index]
        val family = getOrNull(index - familyOffset)
        val registers = call.invokeRegisters.orEmpty()
        call.opcode == Opcode.INVOKE_VIRTUAL_RANGE && call.methodRef == registry && registers.size == 6 &&
            family?.opcode == Opcode.CONST_4 && family.regA == registers[2] && family.literal == 4L
    }
