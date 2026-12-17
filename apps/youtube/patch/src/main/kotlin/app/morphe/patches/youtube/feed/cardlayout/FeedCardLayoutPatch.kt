/*
 * Copyright 2026 Morphe.
 * See NOTICE for the GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.patches.youtube.feed.cardlayout

import app.morphe.extension.youtube.patches.feed.bindings.FeedCardLayoutPatch
import app.morphe.patches.shared.drawable.drawableColorOwner
import app.morphe.patches.shared.drawable.addDrawableColorHook
import app.morphe.patches.shared.drawable.addDrawableColorObserver
import app.morphe.patches.shared.drawable.drawableColorHookPatch
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.paramsLike
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.commandrouter.parseProto
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_21_14_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.proto.elementProtoParserHookPatch
import app.morphe.patches.youtube.utils.proto.hookElement
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.ExtMethod
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.reserveLocal

private const val RECYCLER = "Landroid/support/v7/widget/RecyclerView;"
private const val HOST = "Lcom/facebook/litho/ComponentHost;"
private const val DRAWABLE = "Landroid/graphics/drawable/Drawable;"
private const val CANVAS = "Landroid/graphics/Canvas;"
private const val VIEW = "Landroid/view/View;"
private const val RECT = "Landroid/graphics/Rect;"
private const val MAP = "Ljava/util/Map;"
private const val WEAK_REFERENCE = "Ljava/lang/ref/WeakReference;"
private const val FLOW_MANAGER = "Lcom/google/android/libraries/elements/converters/layout/FlowLayoutManager;"
private const val ELEMENT_ITEM =
    "Lapp/morphe/extension/youtube/patches/feed/FeedCardLayoutPatch\$ElementItemInterface;"

private val rows = SettingsRows()

@Suppress("unused")
val feedCardLayoutPatch = patch(YouTubePatchStrings.feedCardLayout) {
    description(YouTubePatchStrings.feedCardLayoutDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch, versionCheckPatch, elementProtoParserHookPatch, drawableColorHookPatch)
    settings(youtubeSettings) { rows.sections() }

    execute {
        hookElement(FeedCardLayoutPatch.setFeedCardLayout)
        addDrawableColorHook(FeedCardLayoutPatch.getCardColor, passDrawable = true)
        // The theme patch draws the cards of the layout of the app in its own color, which the blurred image
        // behind the metadata of the cards does not have. The color is observed after every patch changed it.
        addDrawableColorObserver(FeedCardLayoutPatch.onCardColorDrawn)
        hookRecyclerView("onViewAdded", VIEW, FeedCardLayoutPatch.onChildAdded)
        hookRecyclerView("onDraw", CANVAS, FeedCardLayoutPatch.onListDraw)
        hookMountedBackgrounds()
        hookDividerSpacing()
        if (is_21_14_or_greater) hookSectionRowGap()
        hookComments()
        rows.addPreference(arrayOf("SETTINGS: FEED_CARD_LAYOUT"))
    }
}

private fun PatchRuntime.hookRecyclerView(name: String, type: String, callback: ExtMethod) {
    val recycler = klass(RECYCLER)
    val original = methods("RecyclerView $name") {
        inClass(recycler)
        name(name)
        params(type)
        returns("V")
    }.all.singleOrNull()
    if (original != null) {
        original.before { call(callback, thisObject, param(0)) }
    } else {
        val parent = checkNotNull(recycler.classDef.info.superclass)
        recycler.addMethod(name, "($type)V", AccessFlags.PUBLIC) {
            thisObject.callSuper(parent, name, "($type)V", param(0))
            call(callback, thisObject, param(0))
            returnVoid()
        }
    }
}

private fun PatchRuntime.hookMountedBackgrounds() {
    val shape = klass(drawableColorOwner())
    methods("Native card shape draw") {
        inClass(shape)
        name("draw")
        params(CANVAS)
        returns("V")
    }.all.singleOrNull()?.before { FeedCardLayoutPatch.onCardShapeDraw(thisObject) }

    val hostDraw = methods("ComponentHost dispatchDraw") {
        inClass(klass(HOST))
        name("dispatchDraw")
        params(CANVAS)
        returns("V")
    }.all.singleOrNull()
    val helper = hostDraw?.method?.instructions?.firstNotNullOfOrNull { instruction ->
        val field = instruction.fieldRef?.takeIf { it.definingClass == HOST } ?: return@firstNotNullOfOrNull null
        bytecode.findClass(field.fieldType)?.takeIf { candidate ->
            candidate.fields.any { it.fieldType == CANVAS } && candidate.fields.any { it.fieldType == HOST }
        }
    }
    if (helper == null) {
        log.warn("Feed card layout: mounted background helper not found; keeping the native paint path.")
        return
    }
    for (type in listOf(HOST, helper.info.descriptor)) {
        methods("$type mounted background draws") {
            inClass(klass(type))
            calls { owner(DRAWABLE); name("draw"); params(CANVAS) }
        }.points {
            invokeVirtual { owner(DRAWABLE); name("draw"); params(CANVAS); returns("V") }
        }.forEach {
            captureArgumentAs("drawable", 0).before { FeedCardLayoutPatch.onCardDrawableDraw(capture("drawable")) }
        }
    }
}

private fun PatchRuntime.hookDividerSpacing() {
    val divider = methods("DividerInfo descriptor") {
        name("toString")
        strings("DividerInfo(topPadding=")
    }.all.singleOrNull() ?: return // Introduced after YouTube 20.29.
    val lookup = methods("DividerInfo lookup") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        params("Ljava/lang/Object;")
        returns(divider.owner)
        calls { owner("Ljava/util/HashMap;"); name("get") }
    }.all.singleOrNull() ?: return warnSpacing()
    val offsets = methods("Feed item decoration offsets") {
        returns("V")
        paramsLike(RECT, VIEW, RECYCLER, "L")
        calls(lookup)
    }.all.singleOrNull() ?: return warnSpacing()
    val adapterPosition = offsets.points {
        invokeVirtual { owner(RECYCLER); params(VIEW); returns("I") }
    }.all.firstOrNull()?.callee() ?: return warnSpacing()
    val constructor = methods("Element item constructor") {
        name("<init>")
        flags(AccessFlags.PUBLIC or AccessFlags.CONSTRUCTOR)
        paramsLike("L")
        calls { returns("[B") }
        opcodeSequence(Opcode.IPUT_OBJECT, Opcode.CONST_4, Opcode.IPUT_OBJECT, Opcode.RETURN_VOID)
    }.all.singleOrNull { method ->
        method.method.instructions.any { it.opcode == Opcode.IPUT_OBJECT && it.fieldRef?.fieldType == "[B" }
    } ?: return warnSpacing()
    val encodedElement = constructor.point { opcode(Opcode.IPUT_OBJECT); field { type("[B") } }.field()
    klass(constructor.owner).apply {
        classDef.addInterface(ELEMENT_ITEM)
        addMethod("patch_getElementBytes", "()[B") { returnValue(thisObject.field(encodedElement)) }
    }
    klass(RECYCLER).addMethod(
        "patch_getChildAdapterPosition", "($RECYCLER$VIEW)I", AccessFlags.PUBLIC or AccessFlags.STATIC,
    ) { returnValue(param(0).call(adapterPosition, param(1))) }
    offsets.before {
        FeedCardLayoutPatch.markFeedSpacingAvailable()
        FeedCardLayoutPatch.setDividerItemView(param(0), param(1))
    }
    offsets.point { calls(lookup) }.captureArgumentAs("item", 1).before {
        val item = capture("item")
        FeedCardLayoutPatch.setDividerItem(item)
        item.assign(FeedCardLayoutPatch.getDividerItem(item))
    }
}

private fun PatchRuntime.warnSpacing() {
    log.warn("Feed card layout: feed item spacing lookup not found; keeping stock divider offsets.")
}

private fun PatchRuntime.hookSectionRowGap() {
    fun warn() = log.warn("Feed card layout: section row gap lookup not found; keeping stock row gaps.")
    val layout = methods("Section layout descriptor") {
        name("toString")
        strings("SectionLayoutDescriptor(columnCount=", ", rowGapDp=")
    }.all.singleOrNull() ?: return warn()
    val columnCount = layout.point { string("SectionLayoutDescriptor(columnCount=") }
        .next { opcode(Opcode.IGET); field { type("I") } }.field()
    val rowGap = layout.point { string(", rowGapDp=") }
        .next { opcode(Opcode.IGET); field { type("F") } }.field()
    val provider = methods("Flow layout section row provider") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("I")
        params("I")
        accesses { owner(rowGap.owner); name(rowGap.name); type("F") }
        opcodeSequence(Opcode.IGET, Opcode.FLOAT_TO_INT)
    }.all.singleOrNull() ?: return warn()
    val providerType = klass(provider.owner)
    val manager = providerType.classDef.fields.singleOrNull { it.fieldType == WEAK_REFERENCE }
        ?.let { field(provider.owner, it.name, it.fieldType) } ?: return warn()
    val managerBase = bytecode.findClass(FLOW_MANAGER)?.info?.superclass ?: return warn()
    val list = bytecode.findClass(managerBase)?.fields?.singleOrNull {
        it.fieldType == RECYCLER && AccessFlags.PUBLIC.isSet(it.accessFlags.toInt()) &&
            !AccessFlags.STATIC.isSet(it.accessFlags.toInt())
    }?.let { field(managerBase, it.name, it.fieldType) } ?: return warn()
    val gapReaders = methods("Flow layout gap readers") {
        inClass(providerType)
        returns("I")
        accesses { owner(rowGap.owner); name(rowGap.name); type("F") }
    }.all
    if (gapReaders.size != 2) return warn()
    for (reader in gapReaders) {
        val owner = reader.reserveLocal("cardGapProvider", provider.owner)
        val columns = reader.reserveLocal("cardGapColumns", "I")
        reader.before { local(owner).assign(thisObject) }
        val read = reader.point { opcode(Opcode.IGET); field { owner(rowGap.owner); name(rowGap.name) } }
        read.captureArgumentAs("layout", 0).before {
            local(columns).assign(capture("layout").field(columnCount))
        }
        read.captureAs("gap", "F").after {
            val flow = local(owner).field(manager).callVirtual(WEAK_REFERENCE, "get", "()Ljava/lang/Object;")
            whenNotNull(flow) {
                val gap = capture("gap")
                gap.assign(FeedCardLayoutPatch.getSectionRowGap(flow.cast(FLOW_MANAGER).field(list), local(columns), gap))
            }
        }
    }
}

private fun PatchRuntime.hookComments() {
    val watch = methods("Open video from an element command") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        paramsLike("L", MAP)
        returns("V")
        strings("PLAYBACK_START_DESCRIPTOR_MUTATOR", "force_fullscreen",
            "VideoPresenterConstants.VIDEO_THUMBNAIL_BITMAP_KEY")
    }.all.singleOrNull()
    val uiReady = methods("Send watch-next UI-ready command") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        paramsLike("L", MAP, "L")
        returns("V")
        strings("triggered_on_ui_ready")
        calls { owner(MAP); name("put") }
        calls { owner("Ljava/util/Iterator;"); name("hasNext") }
    }.all.singleOrNull()
    if (watch == null || uiReady == null) return warnComments()
    val watchNext = methods("Watch-next response UI-ready dispatcher") {
        returns("V")
        paramsLike("L")
        strings("com.google.android.libraries.youtube.innertube.endpoint.tag", "sectionListController")
        calls(uiReady)
    }.all.singleOrNull() ?: return warnComments()
    val response = watchNext.point { opcode(Opcode.IGET_OBJECT); field { type(uiReady.parameterTypes[2]) } }.field()
    val holder = watchNext.point { calls(uiReady) }.previous {
        opcode(Opcode.IGET_OBJECT); field { type(uiReady.owner) }
    }.field()
    val invoke = uiReady.points { opcode(Opcode.INVOKE_INTERFACE, Opcode.INVOKE_INTERFACE_RANGE) }.all.lastOrNull()
        ?: return warnComments()
    val execute = invoke.instruction.methodRef ?: return warnComments()
    val executor = invoke.previous { opcode(Opcode.IGET_OBJECT) }.field()
    watch.before { FeedCardLayoutPatch.onWatchCommand(param(0), param(1)) }
    watchNext.before {
        whenNotNull(param(0)) {
            val bytes = FeedCardLayoutPatch.getCommentsCommand(param(0).field(response))
            whenNotNull(bytes) {
                val type = uiReady.parameterTypes[0]
                val command = parseProto(type, bytes).cast(type)
                thisObject.field(holder).field(executor).cast(execute.definingClass).callInterface(
                    execute.definingClass, execute.name, execute.proto, command, newInstance("Ljava/util/HashMap;"),
                )
            }
        }
    }
}

private fun PatchRuntime.warnComments() {
    log.warn("Feed card layout: watch-page command dispatcher not found; keeping native comment navigation.")
}
