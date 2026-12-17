/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.OfflinePlayerActions
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef
import app.reseam.patch.types.NewField
import app.reseam.patch.types.NewMethod

private const val OPTIONAL = "Lj\$/util/Optional;"
private const val VIEW = "Landroid/view/View;"

private data class PlayerMenuSlots(
    val listeners: List<String>, val facade: String, val item: String, val menu: String, val title: String,
    val idOwner: String, val id: String, val merger: String, val merge: String,
    val presenter: String, val mergesOccurrence: Boolean, val presentMethod: String = "k",
)

private data class PlayerMenuClick(
    val method: Method, val current: Int, val getters: List<Int>, val merge: Int, val sheet: MethodRef,
)

/** Only the full player's listener supplies the current occurrence to the ordinary stock menu. */
internal fun PatchRuntime.prepareOfflinePlayerActions(): () -> Unit {
    val abi = when (manifest.versionName) {
        "9.50.51" -> PlayerMenuSlots(listOf("Lhwj;", "Lhve;"), "Laijk;", "Lhxx;", "c", "h", "Labto;", "t",
            "Lch;", "N", "Ljal;", true, presentMethod = "m")
        "9.45.51" -> PlayerMenuSlots(listOf("Lhut;", "Lhtn;"), "Lahzu;", "Lhwj;", "c", "h", "Labmf;", "t",
            "Lch;", "L", "Lixp;", true)
        "9.40.51" -> PlayerMenuSlots(listOf("Lhvs;", "Lhuo;"), "Lawzr;", "Lhxg;", "c", "h", "Labgf;", "t",
            "Lhed;", "v", "Lixv;", true)
        "9.15.51" -> PlayerMenuSlots(listOf("Lrnw;"), "Lnop;", "Lnog;", "c", "h", "Lazcf;", "t",
            "Lnne;", "a", "Lqfg;", true)
        "8.30.54" -> PlayerMenuSlots(listOf("Lqzg;"), "Lnam;", "Lnah;", "c", "h", "Lavvx;", "s",
            "Lmzi;", "a", "Lppq;", false)
        "8.28.54" -> PlayerMenuSlots(listOf("Lqxy;"), "Lmzc;", "Lmyx;", "c", "h", "Lavnm;", "s",
            "Lmxy;", "a", "Lpoi;", false)
        "8.12.54" -> PlayerMenuSlots(listOf("Lqpq;"), "Lmsr;", "Lmsm;", "b", "g", "Latlm;", "r",
            "Lmrl;", "a", "Lpfe;", false)
        else -> error("No Music player menu ABI for ${manifest.versionName}")
    }
    val item = klass(abi.item)
    val getter = item.classDef.methods.single { it.name == abi.menu && it.parameterTypes.isEmpty() }.downloadTarget()
    val title = item.watchMethod(abi.title, "()$DOWNLOAD_STRING")
    val videoId = klass(abi.idOwner).watchMethod(abi.id, "()$DOWNLOAD_STRING")
    val menu = getter.returnType
    val menuClass = klass(menu)
    val default = downloadProtoDefault(menu)
    val merger = klass(abi.merger)
    val merge = merger.watchMethod(abi.merge, "(${if (abi.mergesOccurrence) abi.item else menu})$menu")
    val clicks = abi.listeners.map { owner ->
        val click = klass(owner).classDef.methods.single { m ->
            m.name in setOf("onClick", "patch_jamLocalClick") && m.proto == "($VIEW)V" &&
                m.instructions.any { it.methodRef == getter.ref }
        }
        resolvePlayerMenuClick(click, abi, getter.ref, merge.ref)
    }
    val current = clicks.map { it.method.instructions[it.current].methodRef!! }.distinct().single()
    val facade = klass(abi.facade)
    val (body, lookup) = facade.classDef.methods.asSequence()
        .filter { it.name in setOf(current.name, "patch_jamLocalItem") && it.proto == "()$OPTIONAL" }
        .flatMap { m -> m.instructions.withIndex().asSequence().filter { (_, instruction) ->
            instruction.opcode == Opcode.INVOKE_VIRTUAL && instruction.methodRef?.proto == "(Z)${abi.idOwner}"
        }.map { m to it.index } }.single()
    val bodyCode = body.instructions
    val receiver = bodyCode[lookup].invokeRegisters!!.first()
    val load = bodyCode.subList(0, lookup).last {
        it.opcode == Opcode.IGET_OBJECT && it.regA == receiver
    }
    val storage = load.fieldRef!!
    check(storage.definingClass == abi.facade && load.regB == body.registersSize - 1 &&
        facade.classDef.instanceFields.any { it.ref == storage && AccessFlags.FINAL.isSet(it.accessFlags) })
    val route = clicks.map { it.sheet }.distinct().single()
    val sheet = klass(route.definingClass).watchMethod(route.name, route.proto)
    val marker = FieldRef(menu, "rvxOfflinePlayerMenu", "Z")

    return {
        menuClass.classDef.addField(NewField(marker.name, marker.fieldType, AccessFlags.PUBLIC.toUInt()))
        val readStorage = facade.addMethod("rvxOfflineQueueStorage", "()$DOWNLOAD_OBJECT") {
            returnValue(thisObject.field(storage))
        }
        val staticBridge = AccessFlags.PUBLIC or AccessFlags.STATIC
        val probe = menuClass.addMethod("rvxOfflinePlayerMenuProbe", "(${abi.item})$menu", staticBridge) {
            val occurrence = param(0)
            whenInstanceOf(occurrence, abi.idOwner) {
                val id = occurrence.cast(abi.idOwner).call(videoId)
                whenNotNull(OfflinePlayerActions.copyForMenu(id)) { returnValue(staticField(default)) }
            }
            returnValue(occurrence.call(getter))
        }
        val build = menuClass.addMethod("rvxOfflinePlayerMenu", "(${abi.item}${abi.facade})$menu", staticBridge) {
            val occurrence = param(0)
            whenInstanceOf(occurrence, abi.idOwner) {
                val id = occurrence.cast(abi.idOwner).call(videoId)
                val copy = OfflinePlayerActions.copyForMenu(id)
                whenNotNull(copy) {
                    val bytes = OfflinePlayerActions.menu(param(1).call(readStorage), occurrence, id,
                        occurrence.call(title), copy)
                    whenNotNull(bytes) {
                        val local = parseDownloadProto(default, bytes)
                        local.set(marker, bool(true))
                        returnValue(local)
                    }
                }
            }
            returnValue(occurrence.call(getter))
        }
        val localMerge = if (abi.mergesOccurrence) {
            // The appended facade leaves the original receiver and item in their original registers.
            val m = merge.method
            val registers = m.registersSize
            val code = m.instructions.toMutableList()
            val access = code.indices.single { code[it].methodRef == getter.ref }
            check(registers < 16 && code[access].invokeRegisters == listOf(registers - 1) &&
                code[access + 1].opcode == Opcode.MOVE_RESULT_OBJECT)
            code[access] = buildInstructions {
                invokeStatic(menu, build.name, build.proto, registers - 1, registers)
            }.single()
            val clone = merger.classDef.addMethod(NewMethod("rvxOfflinePlayerMerge", "(${abi.item}${abi.facade})$menu",
                m.info.accessFlags, (registers + 1).toUShort(), (m.insSize + 1).toUShort(), m.outsSize.toUShort(),
                code, emptyList(), emptyList())).downloadTarget()
            val selected = clone.reserveLocal("rvxPlayerOccurrenceMenu", menu)
            clone.points { where { methodRef == build.ref } }.all.single()
                .next { opcode(Opcode.MOVE_RESULT_OBJECT) }.captureAs("occurrenceMenu", menu).after {
                    local(selected).assign(capture("occurrenceMenu"))
                }
            clone.points { opcode(Opcode.RETURN_OBJECT) }.all.single().captureAs("mergedPlayerMenu", menu).before {
                val input = local(selected)
                val output = capture("mergedPlayerMenu")
                whenNotNull(input) { whenNotNull(output) { output.set(marker, input.field(marker)) } }
            }
            clone
        } else merger.addMethod("rvxOfflinePlayerMerge", merge.proto) {
            val input = param(0)
            val output = thisObject.call(merge, input)
            whenNotNull(input) { whenNotNull(output) { output.set(marker, input.field(marker)) } }
            returnValue(output)
        }
        sheet.before {
            val input = param(0)
            whenNotNull(input) { whenTrue(input.field(marker)) { returnFalse() } }
        }
        clicks.forEach { click ->
            val stock = click.method
            val temp = stock.registersSize
            val code = stock.instructions.toMutableList()
            val facadeReg = code[click.current].invokeRegisters!!.single()
            click.getters.forEachIndexed { index, at ->
                val occurrence = code[at].invokeRegisters!!.single()
                code[at] = buildInstructions {
                    if (index == 0) invokeStatic(menu, probe.name, probe.proto, occurrence)
                    else invokeStatic(menu, build.name, build.proto, occurrence, temp)
                }.single()
            }
            val args = code[click.merge].invokeRegisters!!
            code[click.merge] = buildInstructions {
                invoke(Opcode.INVOKE_VIRTUAL, localMerge.ref, if (abi.mergesOccurrence) args + temp else args)
            }.single()
            stock.replaceBody(temp + 1, stock.outsSize, code)
            stock.insertInstructions(click.current, buildInstructions { move(temp, facadeReg, abi.facade) })
            stock.insertInstructions(0, buildInstructions {
                move(temp - 2, temp - 1, stock.owner)
                move(temp - 1, temp, VIEW)
            })
        }
    }
}

private fun resolvePlayerMenuClick(
    method: Method, abi: PlayerMenuSlots, getter: MethodRef, merge: MethodRef,
): PlayerMenuClick {
    val code = method.instructions
    check(!method.isStatic && method.insSize == 2 && method.registersSize < 16)
    val access = code.indices.filter { code[it].methodRef == getter }
    val mixer = code.indices.single { code[it].methodRef == merge }
    check(access.size == if (abi.mergesOccurrence) 1 else 2)
    check(access.all { it in 3 until mixer && code[it].opcode == Opcode.INVOKE_INTERFACE })
    val current = (0 until access.first()).single { index ->
        val ref = code[index].methodRef
        ref?.definingClass == abi.facade && ref.proto == "()$OPTIONAL" &&
            code.getOrNull(index + 2)?.methodRef == MethodRef(OPTIONAL, "isPresent", "()Z")
    }
    val occurrence = code[current + 1].regA
    check(access.all { at ->
        code[at - 3].methodRef == MethodRef(OPTIONAL, "get", "()$DOWNLOAD_OBJECT") &&
            code[at - 3].invokeRegisters == listOf(occurrence) && code[at - 1].typeRef == abi.item
    })
    check(code[access.first() + 1].opcode == Opcode.MOVE_RESULT_OBJECT &&
        code[access.first() + 2].opcode == Opcode.IF_EQZ)
    val popup = code.indices.single { at ->
        code[at].methodRef?.let { call ->
            call.definingClass == abi.presenter && call.name == abi.presentMethod && call.returnType == "V" &&
                call.parameterTypes.take(3) == listOf(getter.returnType, VIEW, DOWNLOAD_OBJECT)
        } == true
    }
    val sheet = code.subList(mixer + 1, popup).mapNotNull { it.methodRef }
        .single { it.proto == "(${getter.returnType})Z" }
    return PlayerMenuClick(method, current, access, mixer, sheet)
}
