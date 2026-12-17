/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3014
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.jam

import app.morphe.patches.music.utils.queue.NativeQueueAbi
import app.morphe.patches.music.utils.queue.ProtoAbi
import app.morphe.patches.music.utils.queue.classOf
import app.morphe.patches.music.utils.queue.concreteImplementationsOf
import app.morphe.patches.music.utils.queue.interfaceClosure
import app.morphe.patches.music.utils.queue.ref
import app.morphe.patches.music.utils.queue.resolveProto
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.morphe.patches.shared.misc.media.MediaSessionSetPlaybackStateFingerprintMatch0
import app.reseam.patch.PatchRuntime
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.referencedRegisters
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.typeRef
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val OBJECT = "Ljava/lang/Object;"
private const val MAP = "Ljava/util/Map;"
private const val VIEW = "Landroid/view/View;"
private const val BITMAP = "Landroid/graphics/Bitmap;"
private const val IMAGE_VIEW = "Landroid/widget/ImageView;"
private const val PAINT = "Landroid/graphics/Paint;"
private const val SHADER_PROTO = "(Landroid/graphics/Shader;)Landroid/graphics/Shader;"
private const val CANVAS_DRAW = "(Landroid/graphics/Canvas;)V"
private const val SET_TEXT_PROTO = "(Ljava/lang/CharSequence;)V"
private const val PLAY_PAUSE_STATE_MESSAGE =
    "controls can be in the buffering state only if in PLAYING or PAUSED video state"

/** The members the Jam playback and now-playing layer hooks, found from the native relationships between them. */
internal data class JamUiAbi(
    val clock: ClockAbi,
    val palette: PaletteAbi,
    val playback: PlaybackAbi,
    val nowPlaying: NowPlayingAbi,
    val artwork: ArtworkAbi,
    val buttons: List<Method>,
    val icon: PlaybackIconAbi,
    val autoplay: AutoplayUiAbi,
)

/** A call the stock code makes, and whether it goes through an interface, for members that may be inherited. */
internal data class CallSite(val ref: MethodRef, val viaInterface: Boolean)

internal data class ClockAbi(
    val timeBarType: String,
    val setModel: Method,
    val dragging: Method,
    val modelType: String,
    val concreteModelType: String,
    val position: FieldRef,
    val duration: FieldRef,
    val trailingPosition: FieldRef,
    val overrideColors: List<FieldRef>,
    val active: FieldRef,
    val seek: Method,
)

internal data class PaletteAbi(
    val type: String,
    val entry: Method,
    val extractor: FieldRef?,
    val extract: Method,
    val extractorConstructors: List<Method>,
    val publisher: FieldRef,
    val publish: CallSite,
    val localPublish: CallSite,
)

internal data class PlaybackAbi(val command: ProtoAbi, val routers: List<PlaybackRouterAbi>)

internal data class PlaybackRouterAbi(val type: String, val dispatch: Method)

internal data class NowPlayingAbi(
    val presenter: Method,
    val textWrites: List<Method>,
    val bindings: List<QueueBindingAbi>,
    val itemType: String,
)

internal data class QueueBindingAbi(val type: String, val entry: Method, val itemLookup: MethodRef, val refresh: Method)

internal data class ArtworkAbi(val update: Method, val image: FieldRef)

internal data class PlaybackIconAbi(
    val render: Method,
    val view: FieldRef,
    val modelType: String,
    val stateType: String,
    val playing: FieldRef,
    val paused: FieldRef,
)

internal data class AutoplayUiAbi(
    val ownerType: String,
    val refresh: Method,
    val limiter: FieldRef,
    val setLimit: CallSite,
    val header: FieldRef,
    val clearHeader: CallSite,
    /** Index of the instruction that reads the header field to create it. */
    val headerStart: Int,
    /** Register holding the position the header is added at. */
    val headerIndexRegister: Int,
    /** Stock assignments the header code reads but only the stock conditions before it make. */
    val headerSetup: List<HeaderSetup>,
)

/** One copied stock assignment: `iget-object register, source, field`, or `const/4 register, literal`. */
internal data class HeaderSetup(val register: Int, val source: Int?, val field: FieldRef?, val literal: Int?)

/** Opcodes whose first register is only read; every other non-invoke opcode assigns its first register. */
private val READS_FIRST = listOf(
    "IPUT", "SPUT", "APUT", "IF_", "GOTO", "RETURN", "PACKED_SWITCH", "SPARSE_SWITCH", "THROW", "MONITOR",
    "FILL_ARRAY", "NOP",
)

/** The registers [this] reads and writes; the reads happen before the write. */
private fun Instruction.accesses(): Pair<List<Int>, List<Int>> {
    val registers = referencedRegisters
    val name = opcode?.name ?: return registers to emptyList()
    if (opcode?.isInvoke == true || registers.isEmpty() || READS_FIRST.any(name::startsWith)) {
        return registers to emptyList()
    }
    val first = registers.first()
    // A cast and the two-address arithmetic read their first register before they replace it.
    val readsFirst = name == "CHECK_CAST" || name.endsWith("_2ADDR")
    return (if (readsFirst) registers else registers.drop(1)) to listOf(first)
}

/**
 * The registers the autoplay header code reads before it assigns them, other than the header index and the
 * parameters, as the stock assignments that set them. The stock conditions make these assignments, and the jump to
 * the header skips them: YouTube Music 9.50 reads the radio owner and its optional state at the header. The header
 * block runs straight to its add, so it is scanned in order. Only a field read from `this` (or from another such
 * register) and a constant can be copied.
 */
private fun resolveHeaderSetup(method: Method, headerStart: Int, headerIndexRegister: Int): List<HeaderSetup> {
    val code = method.instructions.toList()
    val p0 = method.registersSize - method.insSize
    val needed = linkedSetOf<Int>()
    val written = mutableSetOf(headerIndexRegister)
    for (instruction in code.drop(headerStart)) {
        val (reads, writes) = instruction.accesses()
        reads.filter { it < p0 && it !in written }.forEach(needed::add)
        written += writes
        if (instruction.opcode == Opcode.GOTO || instruction.opcode?.isReturn == true) break
    }

    val setup = linkedMapOf<Int, HeaderSetup>()
    fun define(register: Int) {
        if (register in setup || register >= p0) return
        val index = (headerStart - 1 downTo 0).firstOrNull { register in code[it].accesses().second }
            ?: error("Jam autoplay header register v$register has no stock assignment")
        val assignment = code[index]
        setup[register] = when (assignment.opcode) {
            Opcode.IGET_OBJECT -> {
                val source = checkNotNull(assignment.regB)
                define(source)
                HeaderSetup(register, source, assignment.fieldRef, null)
            }
            Opcode.CONST_4 -> HeaderSetup(register, null, null, checkNotNull(assignment.literal).toInt())
            else -> error("Jam autoplay header register v$register is assigned by ${assignment.opcode}")
        }
    }
    needed.forEach(::define)
    return setup.values.toList()
}

private val playbackTimeBarFingerprint = method("JamPlaybackTimeBarFingerprint") {
    name("onInitializeAccessibilityNodeInfo")
    params("Landroid/view/accessibility/AccessibilityNodeInfo;")
    returns("V")
    strings("([0-9]+:)?([0-5]?[0-9]):[0-5][0-9]")
}

private val paletteEntityFingerprint = method("JamPaletteEntityFingerprint") {
    returns("V")
    paramCount(1)
    strings("YTM_PLAYER_COLOR_SAMPLE_PALETTE_ENTITY_KEY")
}

private val accountScopedCommandRouterFingerprint = method("JamAccountScopedCommandRouterFingerprint") {
    paramCount(1)
    strings(
        "com.google.android.apps.youtube.app.endpoint.routers.AccountScopeCommandRouterFragment",
        "Expected delegate to be AccountScopedCommandRouterImpl, but was ",
    )
    custom { returnType.startsWith("L") && parameterTypes[0].startsWith("L") }
}

private val playbackControlViewsFingerprint = method("JamPlaybackControlViewsFingerprint") {
    name("onFinishInflate")
    paramCount(0)
    returns("V")
    literals(
        getResourceId(ResourceType.ID, "player_control_play_pause_replay_button"),
        getResourceId(ResourceType.ID, "player_control_previous_button"),
        getResourceId(ResourceType.ID, "player_control_next_button"),
    )
}

private val playerMetadataViewsFingerprint = method("JamPlayerMetadataViewsFingerprint") {
    name("<init>")
    literals(
        getResourceId(ResourceType.ID, "player_page"),
        getResourceId(ResourceType.ID, "mini_player_title"),
        getResourceId(ResourceType.ID, "mini_player_subtitle"),
    )
}

private val artworkCropFingerprint = method("JamArtworkCropFingerprint") {
    name("setImageBitmap")
    params(BITMAP)
    returns("V")
    custom {
        indexesInOrder(
            { it.callsMethod(BITMAP, "getHeight", "()I") },
            { it.callsMethod(BITMAP, "getWidth", "()I") },
            { it.callsMethod(BITMAP, "getPixels", "([IIIIIII)V") },
        ) != null
    }
}

/**
 * Resolves every Jam playback and now-playing hook from relationships between native members, never from
 * obfuscated names. Fails before anything is changed when one of them cannot be found.
 */
internal fun PatchRuntime.resolveJamUi(queue: NativeQueueAbi): JamUiAbi {
    check(runCatching { MediaSessionSetPlaybackStateFingerprintMatch0.index }.isSuccess) {
        "Missing MediaSession playback state call"
    }

    return JamUiAbi(
        clock = resolveClock(),
        palette = resolvePalette(),
        playback = resolvePlayback(),
        nowPlaying = resolveNowPlaying(queue),
        artwork = resolveArtwork(),
        buttons = resolveButtons(),
        icon = resolvePlaybackIcon(),
        autoplay = resolveAutoplayUi(queue),
    )
}

private fun Instruction.callsMethod(owner: String, name: String, proto: String) =
    methodRef?.let { it.definingClass == owner && it.name == name && it.proto == proto } == true

private fun Instruction.callSite() = CallSite(
    checkNotNull(methodRef),
    opcode == Opcode.INVOKE_INTERFACE || opcode == Opcode.INVOKE_INTERFACE_RANGE,
)

private fun Method.calls(predicate: (MethodRef) -> Boolean) = instructions.any { it.methodRef?.let(predicate) == true }

/** Indexes of the instructions matching [steps], one after another in this order, or null if one is missing. */
private fun Method.indexesInOrder(vararg steps: (Instruction) -> Boolean): List<Int>? {
    val found = ArrayList<Int>(steps.size)
    instructions.forEachIndexed { index, instruction ->
        if (found.size < steps.size && steps[found.size](instruction)) found.add(index)
    }

    return found.takeIf { it.size == steps.size }
}

private fun PatchRuntime.concreteTypesOf(type: String): List<DexClass> {
    val flags = classOf(type).info.accessFlags
    val self = classOf(type).takeIf { !AccessFlags.ABSTRACT.isSet(flags) && !AccessFlags.INTERFACE.isSet(flags) }

    return (listOfNotNull(self) + concreteImplementationsOf(type)).distinctBy { it.descriptor }
}

private fun PatchRuntime.resolveClock(): ClockAbi {
    val timeBar = playbackTimeBarFingerprint.method.classDef
    val timeBarType = timeBar.descriptor
    val timeBarClosure = interfaceClosure(timeBarType)

    val setModel = methods("JamClockModelSetter") {
        returns("V")
        custom {
            parameterTypes.size == 1 && parameterTypes[0].startsWith("L") && owner in timeBarClosure &&
                classDef.fields.any { it.fieldType == parameterTypes[0] }
        }
    }.all.map { it.method }.filter { timestampAccessorCount(it.parameterTypes[0]) >= 3 }
        .singleOrNull() ?: error("Missing or ambiguous Jam clock model setter")

    val modelType = setModel.parameterTypes[0]
    val timeBase = setModel.classDef.descriptor
    val (activeAccessor, draggingRef) = timeBar.methods.filter { it.name == "draw" && it.proto == CANVAS_DRAW }
        .firstNotNullOfOrNull { labelGate(it, modelType, timeBase) } ?: error("Missing Jam clock label gate")
    val dragging = classOf(timeBase).methods.single { it.name == draggingRef.name && it.proto == draggingRef.proto }

    val (concrete, setter) = concreteTypesOf(modelType)
        .mapNotNull { type -> type.methods.singleOrNull { it.proto == "(JJJJ)V" }?.let { type to it } }
        .singleOrNull() ?: error("Missing or ambiguous Jam clock mutable model")
    val concreteType = concrete.descriptor
    check(concrete.methods.any { it.name == "<init>" && it.proto == "()V" }) {
        "Jam clock model needs an empty constructor"
    }

    // The four longs are the setter's p1 to p8; the last one is written directly, which anchors the others.
    val writes = setter.instructions.filter {
        it.opcode == Opcode.IPUT_WIDE && it.fieldRef?.definingClass == concreteType
    }
    val lastLong = writes.maxOf { checkNotNull(it.regA) { "Missing Jam clock timestamp register" } }

    fun timestamp(register: Int): FieldRef = writes.singleOrNull { it.regA == register }?.fieldRef
        ?: error("Missing or ambiguous Jam clock timestamp at register $register")

    fun modelField(accessor: MethodRef): FieldRef = concrete.methods
        .single { it.name == accessor.name && it.proto == accessor.proto }.instructions
        .firstNotNullOf {
            it.fieldRef?.takeIf { f -> f.definingClass == concreteType && f.fieldType == accessor.returnType }
        }

    val colors = timeBar.methods.firstNotNullOfOrNull { overrideColorAccessors(it, modelType) }
        ?: error("Missing Jam clock override colors")
    val overrideColors = colors.map(::modelField)
    check(overrideColors.distinct().size == 2) { "Jam clock override colors must be distinct fields" }

    return ClockAbi(
        timeBarType = timeBarType,
        setModel = setModel,
        dragging = dragging,
        modelType = modelType,
        concreteModelType = concreteType,
        position = timestamp(lastLong - 6),
        duration = timestamp(lastLong - 4),
        trailingPosition = timestamp(lastLong),
        overrideColors = overrideColors,
        active = modelField(activeAccessor),
        seek = resolveSeek(timeBarType),
    )
}

private fun PatchRuntime.timestampAccessorCount(modelType: String) =
    bytecode.findClass(modelType)?.methods?.count { it.parameterTypes.isEmpty() && it.returnType == "J" } ?: 0

/** The draw code that asks the model whether to show the label, then whether the bar is being dragged. */
private fun labelGate(draw: Method, modelType: String, timeBase: String): Pair<MethodRef, MethodRef>? {
    val list = draw.instructions.toList()
    for (index in 0..list.size - 4) {
        val gate = list[index].methodRef ?: continue
        val dragging = list[index + 3].methodRef ?: continue
        val matches = gate.definingClass == modelType && gate.proto == "()Z" &&
            list[index + 1].opcode == Opcode.MOVE_RESULT && list[index + 2].opcode == Opcode.IF_EQZ &&
            dragging.definingClass == timeBase && dragging.proto == "()Z"
        if (matches) return gate to dragging
    }

    return null
}

/** The two model getters that draw the progress and remaining colors after the shader is removed. */
private fun overrideColorAccessors(method: Method, modelType: String): List<MethodRef>? {
    if (method.proto != "()V") return null

    val isShader = { i: Instruction -> i.callsMethod(PAINT, "setShader", SHADER_PROTO) }
    val isColor = { i: Instruction -> i.callsMethod(PAINT, "setColor", "(I)V") }
    val isModelColor = { i: Instruction ->
        i.methodRef?.let { it.definingClass == modelType && it.proto == "()I" } == true
    }
    val indexes = method.indexesInOrder(isShader, isModelColor, isColor, isModelColor, isColor) ?: return null

    val list = method.instructions.toList()
    return listOf(indexes[1], indexes[3]).map { checkNotNull(list[it].methodRef) }
}

/** The callback that forwards a time bar position, found through the listener interfaces of the bar's owners. */
private fun PatchRuntime.resolveSeek(timeBarType: String): Method {
    val owners = bytecode.classes.filter { owner -> owner.fields.any { it.fieldType == timeBarType } }
    val controlInterfaces = owners.flatMap { interfaceClosure(it.descriptor) }
        .filter { bytecode.findClass(it)?.isInterface == true }.toSet()
    check(controlInterfaces.isNotEmpty()) { "Unable to resolve Jam playback-control listener interfaces" }

    return methods("JamSeekForwarder") {
        returns("V")
        custom {
            parameterTypes.size == 2 && parameterTypes[0] == "J" && parameterTypes[1].startsWith("L") &&
                calls { it.parameterTypes == parameterTypes && it.returnType == "V" } &&
                (classDef.fields.any { it.fieldType in controlInterfaces } ||
                    classDef.methods.any { m ->
                        m.name == "<init>" && m.parameterTypes.any { it in controlInterfaces }
                    })
        }
    }.all.map { it.method }.singleOrNull() ?: error("Missing or ambiguous Jam seek forwarder")
}

private fun PatchRuntime.resolvePalette(): PaletteAbi {
    val source = paletteEntityFingerprint.method.classDef
    val sourceType = source.descriptor

    val isPublish = { i: Instruction ->
        i.methodRef?.let { it.parameterTypes == listOf(OBJECT) && it.returnType == "V" } == true
    }
    val isLocal = { i: Instruction ->
        i.methodRef?.let {
            it.definingClass == sourceType && it.parameterTypes.size == 1 &&
                it.parameterTypes[0].startsWith("L") && it.returnType == "V"
        } == true
    }
    val (entry, publish, local) = source.methods.filter { it.proto == "()V" }.firstNotNullOfOrNull { method ->
        val steps = method.indexesInOrder(isPublish, isLocal) ?: return@firstNotNullOfOrNull null
        val list = method.instructions.toList()
        Triple(method, list[steps[0]].callSite(), list[steps[1]].callSite())
    } ?: error("Missing Jam palette publication")

    val extract = methods("JamPaletteExtractor") {
        returns(local.ref.parameterTypes[0])
        params(BITMAP)
    }.all.map { it.method }.singleOrNull() ?: error("Missing or ambiguous Jam palette extractor")

    val extractorFields = source.fields.filter { it.fieldType == extract.owner }
    check(extractorFields.size <= 1) { "Ambiguous Jam palette extractor field" }

    // Newer sources consume palette streams without retaining the extractor, so it is captured at construction.
    val constructors = if (extractorFields.isEmpty()) {
        classOf(extract.owner).methods.filter { it.name == "<init>" }.also {
            check(it.isNotEmpty()) { "Missing Jam palette extractor constructor" }
        }
    } else {
        emptyList()
    }
    val publisher = source.fields.singleOrNull { it.fieldType == publish.ref.definingClass }?.ref
        ?: error("Missing or ambiguous Jam palette publisher field")

    return PaletteAbi(
        type = sourceType,
        entry = entry,
        extractor = extractorFields.singleOrNull()?.ref,
        extract = extract,
        extractorConstructors = constructors,
        publisher = publisher,
        publish = publish,
        localPublish = local,
    )
}

private fun PatchRuntime.resolvePlayback(): PlaybackAbi {
    val anchor = accountScopedCommandRouterFingerprint.method
    val outer = anchor.classDef
    val peer = classOf(anchor.returnType)

    val (outerDispatch, forwarder) = outer.methods.firstNotNullOfOrNull { method ->
        routerForwarder(method)?.let { method to it }
    } ?: error("Missing Jam account router dispatch")
    check(forwarder.parameterTypes == outerDispatch.parameterTypes) { "Jam router changes endpoint parameters" }

    val peerDispatch = peer.methods.filter { method ->
        method.returnType == "V" && method.parameterTypes == forwarder.parameterTypes &&
            method.instructions.any { it.methodRef == forwarder }
    }.singleOrNull() ?: error("Missing or ambiguous Jam peer router dispatch")

    return PlaybackAbi(
        command = resolveProto(outerDispatch.parameterTypes[0], "account command-router endpoint"),
        routers = listOf(
            PlaybackRouterAbi(outer.descriptor, outerDispatch),
            PlaybackRouterAbi(peer.descriptor, peerDispatch),
        ),
    )
}

/** The interface call a router dispatch forwards its endpoint and map to, if [method] is such a dispatch. */
private fun routerForwarder(method: Method): MethodRef? {
    if (method.returnType != "V" || method.parameterTypes.size != 2) return null
    if (!method.parameterTypes[0].startsWith("L") || method.parameterTypes[1] != MAP) return null

    val handlesEndpoint = method.calls {
        it.returnType == "Z" && it.parameterTypes.lastOrNull() == method.parameterTypes[0]
    }
    if (!handlesEndpoint) return null

    return method.instructions.firstNotNullOfOrNull { instruction ->
        val interfaceCall = instruction.opcode == Opcode.INVOKE_INTERFACE ||
            instruction.opcode == Opcode.INVOKE_INTERFACE_RANGE
        instruction.methodRef?.takeIf {
            interfaceCall && it.parameterTypes.size == 2 && it.parameterTypes[0].startsWith("L") &&
                it.parameterTypes[1] == MAP && it.returnType == "V"
        }
    }
}

private fun PatchRuntime.resolveNowPlaying(queue: NativeQueueAbi): NowPlayingAbi {
    val presenterType = playerMetadataViewsFingerprint.method.classDef.descriptor
    val accessor = queue.currentItem.accessor.ref()

    val presenter = classOf(presenterType).methods.filter { method ->
        method.returnType == "V" && method.parameterTypes.size == 1 && method.parameterTypes[0].startsWith("L") &&
            method.instructions.any { it.methodRef == accessor }
    }.singleOrNull() ?: error("Missing or ambiguous Jam now-playing presenter")

    val textWrites = classOf(presenterType).methods.filter { method ->
        method.instructions.any {
            (it.opcode == Opcode.INVOKE_VIRTUAL || it.opcode == Opcode.INVOKE_VIRTUAL_RANGE) &&
                it.methodRef?.let { ref -> ref.name == "setText" && ref.proto == SET_TEXT_PROTO } == true
        }
    }

    val itemType = queue.item.videoId.owner
    val bindings = methods("JamQueueBinding") {
        returns("V")
        custom {
            parameterTypes.size == 2 && parameterTypes[0].startsWith("L") && parameterTypes[1] == "I" &&
                calls { it.parameterTypes == listOf("I") && it.returnType == itemType }
        }
    }.all.map { it.method }.mapNotNull { entry -> resolveQueueBinding(entry, itemType) }
    check(bindings.isNotEmpty()) { "Unable to resolve Jam queue item binding presenters" }

    return NowPlayingAbi(presenter, textWrites, bindings, itemType)
}

private fun PatchRuntime.resolveQueueBinding(entry: Method, itemType: String): QueueBindingAbi? {
    val lookup = entry.instructions.firstNotNullOf {
        it.methodRef?.takeIf { ref -> ref.parameterTypes == listOf("I") && ref.returnType == itemType }
    }
    val candidate = entry.classDef
    val inherited = interfaceClosure(candidate.descriptor).mapNotNull { bytecode.findClass(it) }.flatMap { it.methods }
    val refresh = inherited.filter { method ->
        method.parameterTypes.isEmpty() && method.returnType == "V" && method.name != "<init>" &&
            method.name != "<clinit>" && candidate.methods.any { caller -> caller.calls { it == method.ref() } }
    }.singleOrNull() ?: return null

    return QueueBindingAbi(candidate.descriptor, entry, lookup, refresh)
}

private fun PatchRuntime.resolveArtwork(): ArtworkAbi {
    val imageType = artworkCropFingerprint.method.owner

    val update = methods("JamNowPlayingArtwork") {
        returns("V")
        params(BITMAP)
        custom {
            instructions.any { it.opcode == Opcode.IGET_OBJECT && it.fieldRef?.fieldType == imageType } &&
                calls { it.definingClass == imageType && it.name == "setImageBitmap" && it.proto == "($BITMAP)V" }
        }
    }.all.map { it.method }.singleOrNull() ?: error("Missing or ambiguous Jam now-playing artwork update")

    val image = update.instructions.firstNotNullOf {
        it.fieldRef?.takeIf { field -> it.opcode == Opcode.IGET_OBJECT && field.fieldType == imageType }
    }

    return ArtworkAbi(update, image)
}

private fun PatchRuntime.resolveButtons(): List<Method> {
    val controlsType = playbackControlViewsFingerprint.method.classDef.descriptor
    val presenterType = playerMetadataViewsFingerprint.method.classDef.descriptor
    val targets = setOf(controlsType, presenterType)

    val clicks = methods("JamPlaybackButtonClick") {
        name("onClick")
        params(VIEW)
        returns("V")
        custom {
            owner == controlsType || classDef.fields.any { it.fieldType in targets } ||
                instructions.any { it.opcode == Opcode.CHECK_CAST && it.typeRef in targets }
        }
    }.all.map { it.method }.distinctBy { it.owner }
    check(clicks.isNotEmpty()) { "Missing Jam playback button handlers" }

    return clicks
}

private fun PatchRuntime.resolvePlaybackIcon(): PlaybackIconAbi {
    val controls = playbackControlViewsFingerprint.method.classDef
    val controlTypes = controls.fields.map { it.fieldType }.toSet()

    val render = methods("JamPlaybackIconRender") {
        returns("V")
        paramCount(1)
        literals(
            getResourceId(ResourceType.STRING, "accessibility_play"),
            getResourceId(ResourceType.STRING, "accessibility_pause"),
            getResourceId(ResourceType.STRING, "accessibility_replay"),
        )
        custom { owner in controlTypes && parameterTypes[0].startsWith("L") }
    }.all.map { it.method }.singleOrNull() ?: error("Missing or ambiguous Jam playback icon renderer")

    val modelType = render.parameterTypes[0]
    val constructor = classOf(modelType).methods.singleOrNull { method ->
        method.name == "<init>" && method.parameterTypes.size == 2 && method.parameterTypes[0].startsWith("L") &&
            method.parameterTypes[1] == "Z" && method.instructions.any { it.stringValue == PLAY_PAUSE_STATE_MESSAGE }
    } ?: error("Missing or ambiguous Jam playback icon model constructor")

    val stateType = constructor.parameterTypes[0]
    check(AccessFlags.ENUM.isSet(classOf(stateType).info.accessFlags)) { "Jam playback icon state must be an enum" }

    val view = classOf(render.owner).fields.singleOrNull { it.fieldType == IMAGE_VIEW }?.ref
        ?: error("Missing or ambiguous Jam playback icon view")

    return PlaybackIconAbi(
        render = render,
        view = view,
        modelType = modelType,
        stateType = stateType,
        playing = enumState(stateType, "PLAYING"),
        paused = enumState(stateType, "PAUSED"),
    )
}

/** The static field holding the enum constant [name], found by the store that follows its name in `<clinit>`. */
private fun PatchRuntime.enumState(stateType: String, name: String): FieldRef {
    val initializer = classOf(stateType).methods.single { it.name == "<clinit>" }.instructions.toList()
    val named = initializer.indexOfFirst { it.stringValue == name }
    check(named >= 0) { "Missing Jam playback icon state $name" }

    return initializer.drop(named + 1).firstNotNullOf {
        it.fieldRef?.takeIf { field ->
            it.opcode == Opcode.SPUT_OBJECT && field.definingClass == stateType && field.fieldType == stateType
        }
    }
}

private fun PatchRuntime.resolveAutoplayUi(queue: NativeQueueAbi): AutoplayUiAbi {
    val managerType = queue.manager.descriptor
    val displayType = queue.autoplay.type

    val owner = methods("JamAutoplaySectionOwner") {
        name("<init>")
        strings("autoplay_enabled")
        custom {
            calls {
                it.definingClass == managerType && it.parameterTypes == listOf("I") && it.returnType == displayType
            }
        }
    }.all.map { it.method.classDef }.distinctBy { it.descriptor }.singleOrNull()
        ?: error("Missing or ambiguous Jam autoplay section owner")
    val ownerType = owner.descriptor

    val isEmpty = { i: Instruction -> i.methodRef?.let { it.name == "isEmpty" && it.proto == "()Z" } == true }
    val isLimit = { i: Instruction ->
        i.methodRef?.let { it.parameterTypes == listOf("I") && it.returnType == "V" } == true
    }
    val isClear = { i: Instruction -> i.methodRef?.let { it.name == "clear" && it.proto == "()V" } == true }
    val (refresh, steps) = owner.methods.filter { it.proto == "()V" }.firstNotNullOfOrNull { method ->
        method.indexesInOrder(isEmpty, isLimit, isClear)?.let { method to it }
    } ?: error("Missing Jam autoplay section refresh")

    val list = refresh.instructions.toList()
    val setLimit = list[steps[1]].callSite()
    val header = list[steps[2] - 1].takeIf { it.opcode == Opcode.IGET_OBJECT }?.fieldRef
        ?.takeIf { it.definingClass == ownerType } ?: error("Unexpected Jam autoplay header access")
    val limiter = list.filter { it.opcode == Opcode.IGET_OBJECT }.mapNotNull { it.fieldRef }
        .filter { it.definingClass == ownerType && it.fieldType == setLimit.ref.definingClass }.distinct()
        .singleOrNull() ?: error("Missing or ambiguous Jam autoplay display limiter")

    val isAddHeader = { i: Instruction ->
        i.methodRef?.let { it.name == "add" && it.proto == "(ILjava/lang/Object;)V" } == true
    }
    // Feature-flag branches may precede the block that creates the header, which is the one that reads the field
    // right before asking whether it is empty, and adds it later.
    val headerStart = list.indices.firstOrNull { at ->
        list[at].let { it.opcode == Opcode.IGET_OBJECT && it.fieldRef == header } &&
            list.getOrNull(at + 1)?.let(isEmpty) == true && list.drop(at + 2).any(isAddHeader)
    } ?: error("Missing Jam autoplay header creation")
    val addHeader = list.single(isAddHeader)
    val headerIndexRegister = addHeader.invokeRegisters!![1]
    val locals = refresh.registersSize - refresh.insSize
    check(headerIndexRegister < locals && locals > 0) { "Unexpected Jam autoplay header index register" }

    return AutoplayUiAbi(
        ownerType, refresh, limiter, setLimit, header, list[steps[2]].callSite(), headerStart, headerIndexRegister,
        resolveHeaderSetup(refresh, headerStart, headerIndexRegister),
    )
}
