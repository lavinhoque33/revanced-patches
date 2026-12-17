/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.OfflineWatchMetadata
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef
import app.reseam.patch.types.NewMethod

private const val TAB_VIEW = "Lcom/google/android/apps/youtube/music/ui/tabs/TabbedView;"
private const val TOGGLE = "sharedToggleMenuItemMutations"
private data class WatchTabSlots(
    val view: String, val binder: String, val viewReg: Int, val replyReg: Int,
    val controller: String, val controllerField: String, val panel: String, val panelField: String, val setter: String,
    val tab: String, val field: String, val type: String, val renderer: String,
    val classifier: String, val classify: String, val page: String,
    val first: Int, val last: Int, val count: String,
)

/** Only append the corresponding stock tab renderer. The selected tab, cursor, and queue remain stock-owned. */
internal fun PatchRuntime.prepareSavedWatchTabs(abi: SavedWatchAbi, command: String): () -> Unit {
    val slots = when (manifest.versionName) {
        "9.50.51" -> WatchTabSlots("Ljqi;", "Ljqa;", 3, 2, "Ljpw;", "h", "Ladyy;", "A", "l",
            "Lxtk;", "a", DOWNLOAD_OBJECT, "Larck;", "Lhlp;", "Q", "I", 0x0230, 0x02bd, "c")
        "9.45.51" -> WatchTabSlots("Ljmv;", "Ljml;", 4, 2, "Ljmh;", "k", "Ladox;", "F", "l",
            "Lafzz;", "b", DOWNLOAD_OBJECT, "Laqqu;", "Lhko;", "aw", "I", 0x027b, 0x0308, "c")
        "9.40.51" -> WatchTabSlots("Ljna;", "Ljmr;", 4, 2, "Ljmm;", "k", "Ladhj;", "F", "l",
            "Lafof;", "a", DOWNLOAD_OBJECT, "Laqej;", "Lhll;", "Q", "I", 0x027d, 0x030c, "c")
        "9.15.51" -> WatchTabSlots("Lrpb;", "Lrnk;", 3, 1, "Lrmz;", "o", "Lbdlx;", "L", "n",
            "Laoyi;", "a", "Lcbaj;", "Lcbaj;", "Lkwt;", "a", "I", 0x026c, 0x0304, "d")
        "8.30.54" -> WatchTabSlots("Lrap;", "Lqzv;", 5, 2, "Lqyk;", "o", "Lazvq;", "M", "n",
            "Lamrm;", "a", "Lbuvi;", "Lbuvi;", "Lqyk;", "g", "Laoem;", 0x01bf, 0x022c, "c")
        "8.28.54" -> WatchTabSlots("Lqzh;", "Lqyn;", 5, 2, "Lqxc;", "o", "Lazja;", "M", "n",
            "Lamld;", "a", "Lbucj;", "Lbucj;", "Lqxc;", "g", "Lanxw;", 0x01bf, 0x022c, "c")
        "8.12.54" -> WatchTabSlots("Lqqa;", "Lqpf;", 5, 2, "Lqns;", "p", "Laxcn;", "M", "m",
            "Lakpa;", "a", "Lbrov;", "Lbrov;", "Lqns;", "f", "Laman;", 0x01c7, 0x0234, "c")
        else -> error("Unknown Music Watch tab ABI ${manifest.versionName}")
    }
    val controller = klass(slots.controller)
    val setter = controller.watchMethod(slots.setter, "(${slots.panel}$DOWNLOAD_LIST)V").method
    val code = setter.instructions
    var address = 0
    val addresses = IntArray(code.size) { index ->
        val start = address
        address += code[index].musicCodeUnits()
        start
    }
    val first = addresses.indexOf(slots.first)
    val end = addresses.indexOf(slots.last)
    check(first > 0 && end > first && code[first].opcode == Opcode.IGET_OBJECT && code[end].opcode == Opcode.ADD_INT_LIT8)
    check((first until end).all { index -> code[index].musicBranchOffset()?.let { offset ->
        addresses[index] + offset in slots.first..slots.last
    } ?: true }) { "Music Watch tabs: the insertion body jumps outside its stock factory" }
    val controls = code.firstNotNullOf { step -> step.fieldRef?.takeIf { field ->
        step.opcode == Opcode.IGET_OBJECT && field.definingClass == slots.controller && field.fieldType != TAB_VIEW
    } }
    val count = klass(controls.fieldType).watchMethod(slots.count, "()I").method.ref()
    val toggle = setter.indexOfFirstString(TOGGLE)!!
    val lookup = code[toggle + 1].methodRef!!
    val toggleType = code[toggle + 3].typeRef!!
    val view = klass(slots.view)
    val panel = view.watchField(slots.panelField, slots.panel)
    val control = view.watchField(slots.controllerField, slots.controller)
    val renderType = klass(slots.tab)
    val render = renderType.watchField(slots.field, slots.type)
    val renderCommand = klass(slots.renderer).watchField("d", command)
    val classifier = klass(slots.classifier)
    val classify = classifier.watchMethod(slots.classify, "($command)${slots.page}").method
    val binder = klass(slots.binder).watchMethod("a", "($DOWNLOAD_OBJECT)V")
    val bind = binder.points { where { methodRef == setter.ref() } }.all.single()
    val bindCode = binder.method.instructions
    fun argumentRegister(reg: Int, type: String, name: String) = binder.points {
        where { regA == reg && (opcode == Opcode.CHECK_CAST && typeRef == type || opcode == Opcode.IGET_OBJECT) }
    }.all.last { it.index < bind.index && bindCode[it.index].let { insn ->
        insn.typeRef == type || insn.fieldRef?.fieldType == type
    } }.captureAs(name, type)
    val viewValue = argumentRegister(slots.viewReg, slots.view, "watchTabView")
    val replyValue = argumentRegister(slots.replyReg, abi.reply, "watchTabReply")
    val legacy = slots.page != "I"
    val nativeParam = setter.registersSize - setter.insSize
    val appendCode = buildInstructions {
        move(0, nativeParam, slots.controller)
        move(1, nativeParam + 1, slots.panel)
        move(if (legacy) 13 else 5, nativeParam + 2, slots.tab)
        val c = if (legacy) 3 else 4
        val mutations = if (legacy) 6 else 3
        iget(c, 0, controls)
        invokeVirtual(count.definingClass, count.name, count.proto, c)
        moveResult(9, "I")
        constString(mutations, TOGGLE)
        invokeVirtual(lookup.definingClass, lookup.name, lookup.proto, 1, mutations)
        moveResult(mutations, DOWNLOAD_OBJECT)
        checkCast(mutations, toggleType)
        constInt(if (legacy) 12 else 7, 0)
    } + code.subList(first, end) + buildInstructions { returnVoid() }
    val classifyRef = if (!legacy) classify.ref() else MethodRef(slots.classifier, "rvxMetadataPageType", "($command)I")
    return {
        if (legacy) {
            val body = classify.instructions.toMutableList()
            val convert = body.indices.filter {
                body[it].methodRef?.let { call -> call.parameterTypes == listOf("I") && call.returnType == slots.page } == true
            }
            check(convert.size == 3)
            // Every replacement preserves its original code-unit width; existing branches remain valid.
            convert.asReversed().forEach { i ->
                val reg = body[i].invokeRegisters!!.single()
                check(body[i + 1].opcode == Opcode.MOVE_RESULT_OBJECT && body[i + 2].opcode == Opcode.RETURN_OBJECT &&
                    body[i + 1].regA == body[i + 2].regA)
                val used = body[i].musicCodeUnits()
                repeat(used - 1) { pad -> body.add(i + pad, buildInstructions { nop() }.single()) }
                val at = i + used - 1
                body[at] = buildInstructions { nop() }.single()
                body[at + 1] = buildInstructions { nop() }.single()
                body[at + 2] = buildInstructions { returnValue(reg) }.single()
            }
            classifier.classDef.addMethod(NewMethod(classifyRef.name, classifyRef.proto,
                (AccessFlags.PUBLIC or AccessFlags.STATIC).toUInt(), classify.registersSize.toUShort(),
                classify.insSize.toUShort(), classify.outsSize.toUShort(), body, emptyList(), emptyList()))
        }
        val append = controller.classDef.addMethod(NewMethod("rvxAppendWatchMetadataTab", "(${slots.panel}${slots.tab})V",
            AccessFlags.PUBLIC.toUInt(), setter.registersSize.toUShort(), setter.insSize.toUShort(),
            setter.outsSize.toUShort(), appendCode, emptyList(), emptyList())).downloadTarget()
        view.classDef.addInterface("${DOWNLOADS_PACKAGE}OfflineWatchMetadata\$View;")
        view.addMethod("rvxAppendWatchTab", "($DOWNLOAD_OBJECT)V") {
            thisObject.field(control).call(append, thisObject.field(panel), param(0).cast(slots.tab))
            returnVoid()
        }
        renderType.classDef.addInterface("${DOWNLOADS_PACKAGE}OfflineWatchMetadata\$Tab;")
        renderType.addMethod("rvxMetadataTabType", "()I") {
            val native = thisObject.field(render)
            whenInstanceOf(native, slots.renderer) {
                val endpoint = native.cast(slots.renderer).field(renderCommand)
                whenNotNull(endpoint) { returnValue(callStatic(classifyRef.definingClass, classifyRef.name, classifyRef.proto, endpoint)) }
            }
            returnValue(int(0))
        }
        val activeView = binder.reserveLocal("rvxVisibleWatchTabView", slots.view)
        val activeReply = binder.reserveLocal("rvxVisibleWatchTabReply", abi.reply)
        viewValue.after { local(activeView).assign(capture("watchTabView")) }
        replyValue.after { local(activeReply).assign(capture("watchTabReply")) }
        bind.captureArgumentAs("visibleWatchTabs", 2, DOWNLOAD_LIST).before {
            val tabs = capture("visibleWatchTabs")
            tabs.assign(OfflineWatchMetadata.visibleTabs(tabs, local(activeView), local(activeReply)))
        }
    }
}

private fun Instruction.musicBranchOffset() = when (this) {
    is Instruction.Branch0 -> field0.offset
    is Instruction.Branch -> field0.offset
    is Instruction.Branch2 -> field0.offset
    else -> null
}

/** DEX instruction widths in 16-bit code units; the stored splice coordinates are in those units. */
internal fun Instruction.musicCodeUnits(): Int = when (opcode?.value ?: -1) {
    in 0x00..0x01, 0x04, 0x07, in 0x0a..0x12, 0x1d, 0x1e, 0x21, 0x27, 0x28,
    in 0x7b..0x8f, in 0xb0..0xcf -> 1
    0x02, 0x05, 0x08, 0x13, 0x15, 0x16, 0x19, 0x1a, 0x1c, 0x1f, 0x20, 0x22, 0x23, 0x29,
    in 0x2d..0x3d, in 0x44..0x6d, in 0x90..0xaf, in 0xd0..0xe2, 0xfe, 0xff -> 2
    0x03, 0x06, 0x09, 0x14, 0x17, 0x1b, in 0x24..0x26, in 0x2a..0x2c,
    in 0x6e..0x72, in 0x74..0x78, 0xfc, 0xfd -> 3
    0xfa, 0xfb -> 4
    0x18 -> 5
    else -> when (this) {
        is Instruction.PackedSwitchData -> 4 + 2 * field0.targets.size
        is Instruction.SparseSwitchData -> 2 + 4 * field0.targets.size
        else -> error("Unknown instruction width in Music stock splice: $this")
    }
}
