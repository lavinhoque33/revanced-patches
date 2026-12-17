/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.patches.youtube.player.seekbar

import app.morphe.extension.youtube.patches.player.bindings.BufferedSeekbarPatch
import app.morphe.extension.youtube.patches.player.bindings.SeekbarColorPatch
import app.reseam.patch.PatchRuntime
import app.reseam.patch.ValueRef
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.jumps
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.klass
import app.reseam.patch.methodTarget
import app.reseam.patch.points
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val CANVAS = "Landroid/graphics/Canvas;"
private const val PAINT = "Landroid/graphics/Paint;"
private const val RECT = "Landroid/graphics/Rect;"
private const val VIEW = "Landroid/view/View;"
private const val ANIMATOR = "Landroid/animation/ValueAnimator;"

// The field roles differ between the audited builds. Each native painter is checked before changing it.
private data class PainterLayout(
    val view: String, val chapter: String, val flat: String, val paints: String,
    val fade: String, val fadeOwner: String, val scrub: String, val modelField: String,
    val model: String, val live: String, val playedChapter: String, val playedReads: Int,
    val drawStateRegister: Int = 13, val old: Boolean = false, val sharedFade: Boolean = false,
)

internal fun PatchRuntime.installBufferedSeekbar() {
    val layout = when (manifest.versionName) {
        "20.05.46" -> PainterLayout("hcw", "hdc", "hdc", "hcx", "hdz", "hcs", "ft", "L", "ahwk", "p", "hdd", 1, old = true)
        "21.13.164" -> PainterLayout("ion", "iot", "iov", "ioo", "ips", "ioj", "fP", "L", "anqf", "p", "iou", 3, 0)
        "21.39.525" -> PainterLayout("jol", "jor", "jot", "jom", "jpp", "joh", "gY", "P", "arco", "q", "jos", 2, sharedFade = true)
        "21.45.90" -> PainterLayout("jta", "jtg", "jti", "jtb", "jue", "jsw", "hY", "Q", "asdt", "r", "jth", 2, sharedFade = true)
        "21.49.128" -> PainterLayout(
            "jsi", "jso", "jsq", "jsj", "jtm", "jse", "iv", "Q", "atej", "s", "jsp", 2, sharedFade = true,
        )
        else -> return
    }
    if (!installPortraitBuffer(layout)) {
        log.warn("Persistent portrait seekbar buffer and gradient: native painter not found.")
    }
    if (layout.old && !installLegacyMiniplayerBuffer()) {
        log.warn("Legacy miniplayer buffer: native geometry or painter gate not found.")
    }
}

private fun installPortraitBuffer(layout: PainterLayout): Boolean {
    fun type(name: String) = "L$name;"
    val viewType = type(layout.view)
    val painterType = type(layout.paints)
    val fadeType = type(layout.fade)
    val fadeOwner = type(layout.fadeOwner)
    val nativeModel = type(layout.model)
    val timebar = klass(viewType).classDef
    val animator = klass(fadeType)
    val owner = klass(fadeOwner).classDef
    val chapterClass = klass(type(layout.chapter)).classDef
    val chapter = chapterClass.methods.singleOrNull { it.proto == "($CANVAS)V" } ?: return false
    val flat = if (layout.old) chapter else klass(type(layout.flat)).classDef.methods.singleOrNull {
        it.proto == "($CANVAS)V"
    } ?: return false
    if (owner.superclass != fadeType) return false
    val onDraw = timebar.method("onDraw", "($CANVAS)V") ?: return false
    val scrub = onDraw.instructions.mapNotNull { it.methodRef }
        .filter { it.name == layout.scrub && it.proto == "()Z" }.distinct().singleOrNull() ?: return false
    val model = klass(nativeModel).classDef
    val modelField = klass(scrub.definingClass).classDef.fields.singleOrNull {
        it.name == layout.modelField && it.fieldType in model.interfaces && AccessFlags.PUBLIC.isSet(it.accessFlags)
    }?.ref ?: return false
    val live = model.method(layout.live, "()Z") ?: return false
    val ownerView = owner.fields.singleOrNull { it.fieldType == viewType && AccessFlags.PUBLIC.isSet(it.accessFlags) }
        ?.ref ?: return false
    val animation = animator.classDef.fields.singleOrNull { it.fieldType == ANIMATOR }?.ref ?: return false
    val fade = animator.classDef.method("c", "()F") ?: return false
    if (fade.instructions.none { it.calls("$ANIMATOR->isRunning()Z") }) return false

    val chapterCode = chapter.instructions
    val flatCode = flat.instructions
    val chapterRange = chapter.packedCase(if (layout.old) 3 else 2) ?: return false
    val flatRange = (if (layout.old) flat.packedCase(2) else flat.flatBufferCase()) ?: return false
    if (!chapterCode.isBufferedRange(chapterRange, painterType) || !flatCode.isBufferedRange(flatRange, painterType)) {
        return false
    }
    val chapterReads = chapterRange.filter { chapterCode[it].calls(fade.descriptor) }
    val flatReads = flatRange.filter { flatCode[it].calls(fade.descriptor) }
    if (chapterReads.size != 3 || chapterCode.getOrNull(chapterReads[1] + 2)?.literal != 255f.toRawBits().toLong() ||
        flatReads.size != (if (layout.sharedFade) 1 else 3)
    ) return false
    val flatBufferReads = if (layout.sharedFade) flatReads else flatReads.drop(1)
    val zero = chapterClass.method("a", "()Z") ?: return false
    val zeroCode = zero.instructions
    val zeroRead = zeroCode.indices.singleOrNull { zeroCode[it].calls(fade.descriptor) } ?: return false
    val zeroCalls = chapterCode.indices.filter { chapterCode[it].calls(zero.descriptor) }
    if (zeroCalls.size != 3 || zeroCalls.any { it !in chapterRange } ||
        zeroCalls.any { !chapterCode[it].isOneArgCall(Opcode.INVOKE_DIRECT) } ||
        chapterReads.any { !chapterCode[it].isOneArgCall(Opcode.INVOKE_VIRTUAL) } ||
        flatBufferReads.any { !flatCode[it].isOneArgCall(Opcode.INVOKE_VIRTUAL) } ||
        !zeroCode[zeroRead].isOneArgCall(Opcode.INVOKE_VIRTUAL) || zeroCode[zeroRead + 2].literal != 0L ||
        zeroCode[zeroRead + 3].opcode != Opcode.CMPL_FLOAT
    ) return false

    val hideView = animator.addMethod("patch_hiddenPortraitSeekbar", "($fadeType)$VIEW", AccessFlags.PUBLIC or AccessFlags.STATIC) {
        val fadeObject = param(0)
        whenInstanceOf(fadeObject, fadeOwner) {
            val view = fadeObject.cast(fadeOwner).field(ownerView)
            whenFalse(fadeObject.field(animation).callVirtual(ANIMATOR, "isRunning", "()Z")) {
                val modelValue = view.field(modelField)
                whenInstanceOf(modelValue, nativeModel) {
                    whenFalse(modelValue.cast(nativeModel).callVirtual(live.ref)) {
                        whenFalse(view.callVirtual(scrub)) { returnValue(view) }
                    }
                }
            }
        }
        returnNull()
    }
    val bridge = animator.addMethod("patch_hiddenPortraitBufferFade", "($fadeType)F", AccessFlags.PUBLIC or AccessFlags.STATIC) {
        val stock = param(0).callVirtual(fade.ref)
        whenEqual(stock, float(0f)) {
            val view = call(hideView, param(0))
            whenNotNull(view) { returnValue(BufferedSeekbarPatch.restoreBufferedFade(view, stock, bool(false))) }
        }
        returnValue(stock)
    }
    val bufferedZero = zero.clone("patch_hiddenPortraitChapterBufferZero")
    bufferedZero.replaceInvoke(zeroRead, bridge.ref, Opcode.INVOKE_STATIC)
    for (index in listOf(chapterReads.first(), chapterReads.last())) chapter.replaceInvoke(index, bridge.ref, Opcode.INVOKE_STATIC)
    for (index in listOf(zeroCalls.first(), zeroCalls.last())) chapter.replaceInvoke(index, bufferedZero.ref, Opcode.INVOKE_DIRECT)
    for (index in flatBufferReads) flat.replaceInvoke(index, bridge.ref, Opcode.INVOKE_STATIC)

    installPlayedGradient(layout, flat, fade.ref, hideView)
    return true
}

private fun installPlayedGradient(
    layout: PainterLayout, flat: Method, fade: MethodRef, hideView: app.reseam.patch.MethodTarget,
) {
    val paints = "L${layout.paints};"
    val chapterPaint = klass("L${layout.playedChapter};").classDef.methods.singleOrNull { it.proto == "(Z)$PAINT" }
        ?: return
    val flatCode = flat.instructions
    val chapterCode = chapterPaint.instructions
    val paintField = "$paints->i:$PAINT"
    val flatRange = if (layout.old) flat.packedCase(4) ?: return else flatCode.indices
    val flatReads = flatRange.filter { at ->
        val read = flatCode[at]
        read.loads(paintField) && flatCode.getOrNull(at + 1)?.let { it.drawsWithPaint(read.regA) } == true
    }
    if (flatReads.size != layout.playedReads) return
    val chapterRead = chapterCode.indices.singleOrNull { chapterCode[it].loads(paintField) } ?: return
    val ownerRead = chapterCode.getOrNull(chapterRead - 1) ?: return
    val paintOwner = ownerRead.fieldRef ?: return
    if (paintOwner.name != "c" || paintOwner.fieldType != paints || ownerRead.opcode != Opcode.IGET_OBJECT) return
    val drawState = klass(paintOwner.definingClass)
    val bounds = drawState.classDef.fields.singleOrNull {
        it.name == (if (layout.old) "h" else "f") && it.fieldType == RECT
    }?.ref ?: return
    val timeline = drawState.classDef.field("b") ?: return
    val fadeField = chapterCode.firstNotNullOfOrNull { instruction ->
        instruction.fieldRef?.takeIf { it.definingClass == timeline.fieldType && it.fieldType == fade.definingClass }
    } ?: return
    val paint = chapterCode[chapterRead].fieldRef ?: return
    fun chainedRead(code: List<Instruction>, index: Int): Boolean {
        val read = code[index]
        val owner = code.getOrNull(index - 1) ?: return false
        return owner.loads(paintOwner.descriptor) && owner.regA == read.regB && owner.regA == read.regA
    }
    if (!chainedRead(chapterCode, chapterRead) ||
        (layout.old && !chainedRead(flatCode, flatReads.single())) ||
        (!layout.old && flatCode.none { it.loads(bounds.descriptor) && it.regB == layout.drawStateRegister })
    ) return
    if (chapterPaint.isBranchTarget(chapterRead) || (layout.old && flat.isBranchTarget(flatReads.single()))) return

    val resolver = drawState.addMethod(
        "patch_hiddenPortraitPlayedPaint", "(${drawState.descriptor})$PAINT", AccessFlags.PUBLIC or AccessFlags.STATIC,
    ) {
        val state = param(0)
        val stock = state.field(paintOwner).field(paint)
        val fadeObject = state.field(timeline).field(fadeField)
        whenNotNull(fadeObject) {
            whenEqual(fadeObject.callVirtual(fade), float(0f)) {
                val view = call(hideView, fadeObject)
                whenNotNull(view) { returnValue(SeekbarColorPatch.getHiddenPlayedPaint(stock, state.field(bounds), view)) }
            }
        }
        returnValue(stock)
    }
    chapterPaint.replaceChainedRead(chapterRead - 1, paintField, resolver.ref)
    if (layout.old) flat.replaceChainedRead(flatReads.single() - 1, paintField, resolver.ref) else {
        // The last read is replaced first, so the indices of the earlier ones don't move. The result goes right
        // after the call, before a nop the engine may add there to keep a switch payload aligned.
        for (index in flatReads.asReversed()) {
            flat.replaceInstruction(index, buildInstructions {
                invoke(Opcode.INVOKE_STATIC, resolver.ref, listOf(layout.drawStateRegister))
            }.single())
            flat.insertInstructions(index + 1, buildInstructions {
                moveResult(checkNotNull(flatCode[index].regA), PAINT)
            })
        }
    }
}

/**
 * Replaces the owner read at [ownerRead] and the Paint read right after it by the call of [resolver] with the draw
 * state and its result in the Paint register. Branches to the owner read arrive at the call.
 */
private fun Method.replaceChainedRead(ownerRead: Int, paintField: String, resolver: MethodRef) {
    val code = instructions
    val stateRegister = checkNotNull(code[ownerRead].regB)
    val paintRegister = checkNotNull(code[ownerRead + 1].regA)

    replaceInstruction(ownerRead, buildInstructions {
        invoke(Opcode.INVOKE_STATIC, resolver, listOf(stateRegister))
    }.single())
    removeInstructions(paintReadAfter(instructions, ownerRead, paintField), 1)
    insertInstructions(ownerRead + 1, buildInstructions { moveResult(paintRegister, PAINT) })
}

/**
 * The index of the Paint read once the owner read at [ownerRead] became a call. The call is one code unit wider, so
 * the engine adds a `nop` after it when a switch payload follows, and the Paint read moves one index further
 * (YouTube 20.05.46). Its stock index would no longer point at it.
 */
internal fun paintReadAfter(code: List<Instruction>, ownerRead: Int, paintField: String): Int {
    val paintRead = (ownerRead + 1 until code.size).first { code[it].opcode != Opcode.NOP }
    check(code[paintRead].loads(paintField)) { "The Paint read no longer follows the owner read" }

    return paintRead
}

/** Whether a branch or a switch case of this method arrives at [index], whose label a removal moves on. */
private fun Method.isBranchTarget(index: Int) =
    (0 until instructionCount).any { from ->
        val jumps = jumps(from) ?: return@any false
        jumps.branch == index || index in jumps.cases.values
    }

private fun PatchRuntime.installLegacyMiniplayerBuffer(): Boolean {
    val timebar = klass("Lhcw;")
    val painter = klass("Lhda;")
    val model = klass("Lahwk;")
    val base = klass("Lahwi;")
    val animator = klass("Lhcs;")
    val geometry = timebar.classDef.method("fr", "()V") ?: return false
    val selectPainter = painter.classDef.method("a", "(Ljava/lang/Object;)V") ?: return false
    val modelField = base.classDef.field("L")?.takeIf { it.fieldType == "Lahwp;" } ?: return false
    val live = model.classDef.method("p", "()Z") ?: return false
    val scrub = base.classDef.method("ft", "()Z") ?: return false
    val painterState = painter.classDef.fields.singleOrNull { it.fieldType == "Lhdg;" }?.ref ?: return false
    val painterStyle = klass("Lhdg;").classDef.fields.singleOrNull { it.fieldType == "Lhcz;" }?.ref ?: return false
    val painterAnimator = klass("Lhcz;").classDef.field("j")
        ?.takeIf { it.fieldType == animator.classDef.superclass } ?: return false
    val animatorView = animator.classDef.fields.singleOrNull { it.fieldType == timebar.descriptor }?.ref ?: return false
    val floatyId = resources.id("id", "floaty_bar_time_bar_view")?.toLong()?.toInt() ?: return false
    fun Instruction.bufferFlag() = opcode == Opcode.IGET_BOOLEAN && fieldRef?.descriptor == "Lahwk;->o:Z"
    val geometryCode = geometry.instructions
    val painterCode = selectPainter.instructions
    val geometryRead = geometryCode.indices.singleOrNull { geometryCode[it].bufferFlag() } ?: return false
    val painterReads = painterCode.indices.filter { painterCode[it].bufferFlag() }
    if (timebar.classDef.superclass != "Lhcm;" || klass("Lhcm;").classDef.superclass != base.descriptor ||
        painterReads.size != 3 || painterReads.any { painterCode.getOrNull(it + 1)?.opcode != Opcode.IF_EQZ } ||
        geometryCode.none { it.calls("Lahwi;->fx()J") } || geometryCode.none { it.calls("Lahwi;->fy()J") } ||
        geometryCode.getOrNull(geometryRead - 1)?.loads("Lhcw;->R:$RECT") != true ||
        geometryCode.getOrNull(geometryRead + 1)?.opcode != Opcode.IF_EQZ
    ) return false

    val viewGate = timebar.addMethod("patch_legacyMiniplayerBuffer", "(Z)Z") {
        whenTrue(param(0)) { returnTrue() }
        whenTrue(thisObject.callVirtual(scrub.ref)) { returnFalse() }
        val state = thisObject.field(modelField)
        whenInstanceOf(state, model.descriptor) {
            whenFalse(state.cast(model.descriptor).callVirtual(live.ref)) {
                returnValue(BufferedSeekbarPatch.allowLegacyMiniplayerBuffer(thisObject, int(floatyId)))
            }
        }
        returnFalse()
    }
    val painterGate = painter.addMethod("patch_legacyMiniplayerBuffer", "(Z)Z") {
        whenTrue(param(0)) { returnTrue() }
        val fade = thisObject.field(painterState).field(painterStyle).field(painterAnimator)
        whenInstanceOf(fade, animator.descriptor) {
            returnValue(fade.cast(animator.descriptor).field(animatorView).call(viewGate, param(0)))
        }
        returnFalse()
    }
    for ((method, gate) in listOf(geometry to viewGate, selectPainter to painterGate)) {
        methodTarget("legacy floaty buffer gate ${method.descriptor}") { method }.points {
            where { bufferFlag() }
        }.forEach {
            captureAs("stockBuffer", "Z").after {
                val flag = capture("stockBuffer")
                flag.assign(thisObject.call(gate, flag))
            }
        }
    }
    return true
}

private fun Method.packedCase(selector: Int): IntRange? {
    val startSwitch = findAllIndices(Opcode.PACKED_SWITCH).singleOrNull() ?: return null
    val cases = jumps(startSwitch)?.cases ?: return null
    val start = cases[selector] ?: return null
    val end = cases.values.filter { it > start }.minOrNull() ?: instructionCount
    return start until end
}

private fun Method.flatBufferCase(): IntRange? {
    val code = instructions
    val branch = (1 until minOf(6, code.size)).singleOrNull { code[it].opcode == Opcode.IF_EQ && code[it - 1].literal == 1L }
        ?: return null
    val start = jumps(branch)?.branch ?: return null
    return start..(indexOfFirst(Opcode.RETURN_VOID, start) ?: return null)
}

private fun List<Instruction>.isBufferedRange(range: IntRange, paints: String) =
    range.any { this[it].calls("$RECT->set(IIII)V") } &&
        range.any { this[it].calls("$PAINT->getAlpha()I") } && range.any { this[it].calls("$PAINT->setAlpha(I)V") } &&
        range.any { this[it].fieldRef?.descriptor == "$paints->c:$PAINT" } &&
        range.any { this[it].fieldRef?.descriptor == "$paints->d:$PAINT" }

private fun Instruction.loads(field: String) = opcode == Opcode.IGET_OBJECT && fieldRef?.descriptor == field
private fun Instruction.calls(method: String) = methodRef?.descriptor == method
private fun Instruction.isOneArgCall(expected: Opcode) = opcode == expected && invokeRegisters?.size == 1
private fun Instruction.drawsWithPaint(register: Int?) = invokeRegisters?.lastOrNull() == register &&
    (calls("$CANVAS->drawRect($RECT$PAINT)V") || calls("$CANVAS->drawRoundRect(Landroid/graphics/RectF;FF$PAINT)V"))

private fun Method.replaceInvoke(index: Int, target: MethodRef, opcode: Opcode) {
    val registers = checkNotNull(instructions[index].invokeRegisters)
    replaceInstruction(index, buildInstructions { invoke(opcode, target, registers) }.single())
}

private val Method.ref get() = MethodRef(owner, name, proto)
private val FieldRef.descriptor get() = "$definingClass->$name:$fieldType"

private fun ValueRef.callVirtual(ref: MethodRef) = callVirtual(ref.definingClass, ref.name, ref.proto)
