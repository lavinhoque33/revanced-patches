/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5153
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.misc.androidauto

import app.morphe.extension.music.patches.androidauto.bindings.AndroidAutoSettingsTab as SettingsTab
import app.morphe.patches.music.utils.queue.classOf
import app.morphe.patches.shared.exactFlags
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.isReferenceType
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.points
import app.reseam.patch.skipWhen
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.NewMethod

private const val SETTINGS = "Lapp/morphe/extension/music/patches/androidauto/AndroidAutoSettingsTab"
private const val TEMPLATE_SOURCE = "${SETTINGS}\$SettingsTemplateSource;"
private const val STOCK_TOGGLE = "${SETTINGS}\$StockToggle;"
private const val STOCK_TOGGLE_DELEGATE = "${SETTINGS}\$StockToggleDelegate;"
private const val CAR_SERVICE =
    "Lcom/google/android/apps/youtube/music/mediabrowser/androidautoprojected/AndroidAutoCarAppServices;"
private const val MODEL = "Landroidx/car/app/model/"
private const val TEMPLATE = "${MODEL}ListTemplate;"
private const val CONTEXT = "Landroid/content/Context;"
private const val CONTROL = "androidx.media.BrowserRoot.Extras.APPLICATION_PREFERENCES_USING_CAR_APP_LIBRARY_INTENT"

internal fun PatchRuntime.prepareSettingsTab(): () -> Unit {
    val intent = method("Android Auto stock Preferences intent") {
        strings(CONTROL)
        calls { owner(BUNDLE); name("putParcelable"); params(STRING, "Landroid/os/Parcelable;") }
    }.points {
        string(CONTROL)
        then(within = 5) { invokeVirtual { owner(BUNDLE); name("putParcelable") } }
    }.single()
    val screen = method("Android Auto stock Settings screen template") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        params()
        strings(",  ")
        calls { owner("${MODEL}Toggle;"); name("<init>") }
        calls { owner(TEMPLATE); name("<init>") }
        custom { isReferenceType(returnType) }
    }
    // YouTube Music 9.50 puts four unrelated instructions between the Context read and its getString call; older
    // versions read the Context right before it, from a field that may be declared by a super class.
    val contextOwnRead = screen.points {
        opcode(Opcode.IGET_OBJECT); field { owner(screen.owner) }
        then(within = 6) { invokeVirtual { name("getString"); params("I"); returns(STRING) } }
        then(within = 5) { opcode(Opcode.IGET_OBJECT); field { owner(screen.owner) } }
    }.all.firstOrNull()
    val controllerRead = contextOwnRead ?: screen.points {
        opcode(Opcode.IGET_OBJECT)
        then(within = 3) { invokeVirtual { name("getString"); params("I"); returns(STRING) } }
        then(within = 5) { opcode(Opcode.IGET_OBJECT); field { owner(screen.owner) } }
    }.all.first()
    val controllerField = controllerRead.field().ref
    val getString = controllerRead.previous { invokeVirtual { name("getString"); params("I"); returns(STRING) } }
    val contextField = if (contextOwnRead != null) {
        getString.previous { opcode(Opcode.IGET_OBJECT); field { owner(screen.owner) } }.field().ref
    } else {
        getString.previous { opcode(Opcode.IGET_OBJECT) }.field().ref
    }
    val controller = klass(controllerField.fieldType)
    val capture = prepareBrowserDependency(controller.descriptor, TEMPLATE_SOURCE, SettingsTab.setSettingsSource,
        requireNotNull(classOf(CAR_SERVICE).superclass))

    val toggle = klass("${MODEL}Toggle;")
    val delegate = klass("${MODEL}OnCheckedChangeDelegateImpl;")
    val toggleField = toggle.classDef.instanceFields.single { it.name == "mOnCheckedChangeDelegate" }.ref
    val listenerField = delegate.classDef.instanceFields.single { it.name == "mStub" }.ref

    // Appending Context keeps the old receiver's physical register in place, now holding the controller.
    // Preserve instruction widths so all the template's branch and switch offsets keep their meaning.
    val original = screen.method
    check(original.insSize == 1)
    val contextRegister = original.registersSize
    val receiverRegister = contextRegister - 1
    var contextReads = 0
    var controllerReads = 0
    val code = original.instructions.map { instruction ->
        val field = instruction.fieldRef
        val call = instruction.methodRef
        when {
            instruction.opcode == Opcode.IGET_OBJECT && (field == contextField || field == controllerField) -> {
                val source = if (field == contextField) {
                    contextReads++
                    contextRegister
                } else {
                    controllerReads++
                    receiverRegister
                }
                buildInstructions { reg2(Opcode.MOVE_OBJECT_FROM16, instruction.regA!!, source) }.single()
            }
            call?.definingClass == contextField.fieldType -> {
                check(call.name == "getString" || call.name == "getResources") { "Unexpected car context call: $call" }
                val inherited = call.copy(definingClass = CONTEXT)
                when (instruction) {
                    is Instruction.Invoke -> Instruction.Invoke(instruction.field0.copy(method = inherited))
                    is Instruction.InvokeRange -> Instruction.InvokeRange(instruction.field0.copy(method = inherited))
                    else -> error("Unexpected Settings instruction for $call")
                }
            }
            else -> {
                check(field?.definingClass != screen.owner && call?.definingClass != screen.owner) {
                    "Settings template still accesses its screen receiver"
                }
                instruction
            }
        }
    }
    check(contextReads > 0 && controllerReads > 0)
    log.info("Android Auto anchor: Settings ${screen.descriptor} → ${controller.descriptor}($CONTEXT)$TEMPLATE, " +
            "intent ${intent.method.descriptor}@${intent.index}")
    return {
        intent.skipWhen { bool(true) }
        controller.classDef.addInterface(TEMPLATE_SOURCE)
        controller.classDef.addMethod(NewMethod("patch_getSettingsTemplate", "($CONTEXT)$TEMPLATE",
            (AccessFlags.PUBLIC or AccessFlags.FINAL).toUInt(), (contextRegister + 1).toUShort(),
            2u, original.outsSize.toUShort(), code, emptyList(), emptyList()))
        capture()

        toggle.classDef.addInterface(STOCK_TOGGLE)
        toggle.addMethod("patch_getDelegate", "()$STOCK_TOGGLE_DELEGATE") {
            returnValue(thisObject.field(toggleField).cast(STOCK_TOGGLE_DELEGATE))
        }
        delegate.classDef.addInterface(STOCK_TOGGLE_DELEGATE)
        delegate.addMethod("patch_getListener", "()${MODEL}IOnCheckedChangeListener;") {
            returnValue(thisObject.field(listenerField))
        }
    }
}
