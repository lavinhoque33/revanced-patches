// Modified by lavinhoque33, 2026-12-04.

package app.morphe.patches.youtube.utils.castbutton

import app.morphe.extension.youtube.patches.utils.bindings.CastButtonPatch
import app.morphe.extension.youtube.patches.utils.bindings.PatchStatus
import app.morphe.patches.shared.overrideResult
import app.morphe.patches.youtube.utils.playservice.is_21_04_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_13_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_30_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_39_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.resourceid.sharedResourceIdPatch
import app.reseam.patch.method
import app.reseam.patch.reserveLocal
import app.reseam.patch.dex.writers
import app.reseam.patch.dex.jumps
import app.reseam.patch.dex.opcode
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.regA
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.replace
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef
import app.reseam.patch.types.NewField

private const val MEDIA_ROUTE = "Landroidx/mediarouter/app/MediaRouteButton;"
private const val MDX_ROUTE = "Lcom/google/android/libraries/youtube/mdx/mediaroute/MdxMediaRouteButton;"
private const val CAST_VIEW = "Lapp/morphe/extension/youtube/patches/utils/CastButtonPatch\$ToolbarCastView;"
private const val CAST_CONTROLLER = "Lapp/morphe/extension/youtube/patches/utils/CastButtonPatch\$ToolbarCastController;"
internal const val CAST_ENTRY_POINT = 45690090L
private const val CAST_AWARENESS = 45759129L
private const val CAST_AWARENESS_ALTERNATE = 45758238L
private const val CAST_CLICK = 45673420L
private const val CAST_CLICK_ALTERNATE = 45823676L
private const val CAST_OMISSION = 45761303L

private val route = klass(MEDIA_ROUTE)
private val routeClick = klass(MDX_ROUTE).method("performClick")

val castButtonPatch = patch {
    dependsOn(sharedResourceIdPatch, versionCheckPatch)

    execute {
        route.method("setVisibility").before {
            param(0).assign(CastButtonPatch.toolbarCastViewVisibility(thisObject, param(0)))
        }
    }
}

internal fun PatchRuntime.hookToolBarCastButton(): Boolean {
    val setShowAsAction = MenuItemInitializeFingerprint.point { invoke { name("setShowAsAction") } }
    val restored = is_21_13_or_greater && restoreToolbarCast()
    if (is_21_13_or_greater && !restored) log.warn("Native toolbar Cast restoration hooks were not found.")
    if (is_21_04_or_greater) {
        setShowAsAction.captureArgumentAs("menuItem", 0).before {
            if (restored) CastButtonPatch.initializeToolbarCastButton(capture("menuItem"))
            else CastButtonPatch.hideToolbarCastMenuItem(capture("menuItem"))
        }
        ModernMenuItemVisibilityFingerprint.point { invoke { name("setVisible") } }
            .captureArgumentAs("visible", 1).before {
                val visible = capture("visible")
                visible.assign(if (restored) CastButtonPatch.showToolbarCastButton()
                    else CastButtonPatch.hideToolbarCastVisibility(visible))
            }
    } else {
        setShowAsAction.after { CastButtonPatch.hideToolbarCastMenuItem(param(0).cast("Landroid/view/MenuItem;")) }
        MenuItemVisibilityFingerprint.before { param(0).assign(CastButtonPatch.hideToolbarCastVisibility(param(0))) }
    }
    PatchStatus.ToolBarComponents.target.alwaysReturn(true)

    return restored && is_21_39_or_greater && installCompanion()
}

private fun accessor(flag: Long): MethodRef? = methods("Toolbar Cast accessor $flag") {
    returns("Z")
    params()
    literals(flag)
}.all.singleOrNull()?.let { MethodRef(it.owner, it.name, it.proto) }

private fun flagResults(target: MethodTarget, flag: Long, accessor: MethodRef?) = target.points {
    if (accessor != null) {
        where { methodRef == accessor }
    } else {
        literal(flag)
        then(within = 4) { invoke { hasParam("J"); returns("Z") } }
    }
    then { opcode(Opcode.MOVE_RESULT) }
}.all

/** Finds the native boolean read whose wide argument is this experiment ID. */
internal fun MethodTarget.nativeBooleanDecision(flag: Long): PointTarget? = points {
    literal(flag)
    then(within = 3) {
        invoke(Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE) { hasParam("J"); returns("Z") }
    }
    then { opcode(Opcode.MOVE_RESULT) }
}.all.singleOrNull { result ->
    val appMethod = method
    val callIndex = result.index - 1
    val call = appMethod.instructions[callIndex]
    val argument = when (call.methodRef?.proto) {
        "(JZ)Z" -> 1
        "(IJZ)Z" -> 2
        else -> return@singleOrNull false
    }
    val register = call.invokeRegisters?.getOrNull(argument) ?: return@singleOrNull false
    val writer = appMethod.writers(callIndex, register)?.indices?.singleOrNull() ?: return@singleOrNull false
    val source = appMethod.instructions[writer]
    source.opcode == Opcode.CONST_WIDE_32 && source.literal == flag
}

private fun flagResult(target: MethodTarget, flag: Long): PointTarget? {
    val accessor = if (is_21_30_or_greater) null else accessor(flag) ?: return null
    return flagResults(target, flag, accessor).singleOrNull()
}

private fun restoreToolbarCast(): Boolean {
    val entry = runCatching { toolbarCastEntryPoint.method }.getOrNull() ?: return false
    val entryRef = MethodRef(entry.owner, entry.name, entry.proto)
    val viewFlag = flagResult(MenuItemInitializeFingerprint, CAST_ENTRY_POINT) ?: return false
    val connectionAccessor = if (is_21_30_or_greater) null else accessor(CAST_ENTRY_POINT) ?: return false
    val connections = methods("Cast connection setup") { calls(entryRef) }.points {
        if (connectionAccessor != null) {
            where { methodRef == connectionAccessor }
        } else {
            literal(CAST_ENTRY_POINT)
            then(within = 4) { invoke { hasParam("J"); returns("Z") } }
        }
        then { opcode(Opcode.MOVE_RESULT) }
    }.all
    if (connections.isEmpty()) return false

    val controller = MenuItemInitializeFingerprint.method.classDef
    val awareness = listOf(CAST_AWARENESS, CAST_AWARENESS_ALTERNATE).map { flag ->
        val access = if (is_21_30_or_greater) null else accessor(flag) ?: return false
        methods("Cast awareness $flag") {
            inClass(klass(controller.descriptor))
            if (access != null) calls(access) else literals(flag)
        }.points {
            if (access != null) {
                where { methodRef == access }
            } else {
                literal(flag)
                then(within = 4) { invoke { hasParam("J"); returns("Z") } }
            }
            then { opcode(Opcode.MOVE_RESULT) }
        }.all.singleOrNull() ?: return false
    }
    val click = flagResult(routeClick, CAST_CLICK) ?: return false
    val clickFlags = if (is_21_39_or_greater) {
        listOf(click, flagResult(routeClick, CAST_CLICK_ALTERNATE) ?: return false)
    } else listOf(click)
    val routeClass = route.classDef
    if (routeClass.methods.any { it.name == "setEnabled" }) return false
    val superType = requireNotNull(routeClass.superclass)
    val mark = FieldRef(routeClass.descriptor, "patch_toolbarCast", "Z")

    (listOf(viewFlag) + connections + awareness).forEach { result ->
        result.overrideResult { CastButtonPatch.useStockToolbarCastExperiment(it) }
    }
    clickFlags.forEach { it.overrideResult { original -> CastButtonPatch.useCastCompanionOnClick(thisObject, original) } }
    routeClass.addInterface(CAST_VIEW)
    routeClass.addField(NewField(mark.name, "Z", AccessFlags.PRIVATE.toUInt(), null))
    route.addMethod("patch_markToolbarCast", "()V") { thisObject.set(mark, bool(true)); returnVoid() }
    route.addMethod("patch_isToolbarCast", "()Z") { returnValue(thisObject.field(mark)) }
    route.addMethod("setEnabled", "(Z)V", AccessFlags.PUBLIC) {
        thisObject.callSuper(superType, "setEnabled", "(Z)V", CastButtonPatch.toolbarCastViewEnabled(thisObject, param(0)))
        returnVoid()
    }
    restoreCollection(controller.interfaces.singleOrNull())
    return true
}

private fun restoreCollection(controllerType: String?) {
    if (controllerType == null) return
    val access = if (is_21_30_or_greater) null else accessor(CAST_OMISSION) ?: return
    methods("Toolbar Cast omission gates") {
        if (access != null) calls(access) else literals(CAST_OMISSION)
    }.points {
        if (access != null) where { methodRef == access } else literal(CAST_OMISSION)
        if (access == null) then(within = 4) { invoke { hasParam("J"); returns("Z") } }
        then { opcode(Opcode.MOVE_RESULT) }
    }.all.filter { result ->
        val method = result.method.method
        val body = method.instructions
        val flag = result.index
        val branch = body.getOrNull(flag + 1)
        if (branch?.opcode != Opcode.IF_NEZ || branch.regA != result.instruction.regA) return@filter false
        val source = body.getOrNull(flag + 2) ?: return@filter false
        val field = source.fieldRef?.fieldType == controllerType && source.opcode == Opcode.IGET_OBJECT
        val appendIndex = flag + if (field) 3 else 2
        val append = body.getOrNull(appendIndex)
        val controllerReg = if (field) source.regA else {
            if (!method.isStatic) return@filter false
            val param = method.parameterTypes.indexOf(controllerType)
            if (param < 0) return@filter false
            method.registersSize - method.insSize + method.parameterTypes.take(param).sumOf {
                if (it == "J" || it == "D") 2 else 1
            }
        }
        append?.opcode == Opcode.INVOKE_VIRTUAL && append.methodRef?.proto == "(Ljava/lang/Object;)V" &&
            append.invokeRegisters?.getOrNull(1) == controllerReg && method.jumps(flag + 1)?.branch == appendIndex + 1
    }.forEach { it.overrideResult { original -> CastButtonPatch.useStockToolbarCastExperiment(original) } }
}

private fun installCompanion(): Boolean {
    val provider = runCatching { toolbarCompanionProvider.instruction.methodRef }.getOrNull() ?: return false
    val selected = runCatching { toolbarCastSelection.method }.getOrNull() ?: return false
    if (!selected.isStatic || selected.parameterTypes.firstOrNull() != provider.definingClass ||
        toolbarCompanionProvider.instruction.invokeRegisters?.firstOrNull() != selected.registersSize - selected.insSize + 1
    ) return false
    if (runCatching { toolbarCompanionButtonId.method; toolbarMenuCreate.method }.isFailure) return false

    val controller = MenuItemInitializeFingerprint.method.classDef
    val controllerTarget = klass(controller.descriptor)
    val companion = FieldRef(controller.descriptor, "patch_companionButton", "Ljava/lang/Object;")
    controller.addInterface(CAST_CONTROLLER)
    controller.addField(NewField(companion.name, companion.fieldType, AccessFlags.PRIVATE.toUInt(), null))
    controllerTarget.addMethod("patch_getCompanionButton", "()Ljava/lang/Object;") {
        returnValue(thisObject.field(companion))
    }
    controllerTarget.addMethod("patch_setCompanionButton", "(Ljava/lang/Object;)V") {
        thisObject.set(companion, param(0)); returnVoid()
    }
    val castProvider = toolbarCastSelection.reserveLocal("castProvider", provider.definingClass)
    toolbarCompanionProvider.before { local(castProvider).assign(param(0)) }
    toolbarCompanionProvider.next { opcode(Opcode.MOVE_RESULT_OBJECT) }.captureAs("companion").after {
        val cast = local(castProvider).callInterface(provider.definingClass, provider.name, provider.proto)
        val original = capture("companion")
        original.assign(CastButtonPatch.keepCompanionButton(cast, original))
    }
    toolbarMenuCreate.before { CastButtonPatch.addToolbarCompanionButton(param(3)) }
    toolbarCompanionButtonId.replace { returnValue(CastButtonPatch.toolbarCompanionButtonId()) }
    return true
}
