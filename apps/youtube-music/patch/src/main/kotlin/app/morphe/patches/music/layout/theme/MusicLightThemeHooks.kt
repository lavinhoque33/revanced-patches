/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.layout.theme

import app.morphe.extension.music.patches.bindings.MusicGlassMiniplayer
import app.morphe.extension.music.patches.bindings.MusicGlassNavigationBar
import app.morphe.extension.music.patches.utils.bindings.MusicLightTheme
import app.morphe.extension.music.patches.utils.bindings.MusicLightWordmark
import app.morphe.extension.music.patches.utils.bindings.MusicLightShareGlyphs
import app.morphe.patches.music.navigation.components.tabLayoutFingerprint
import app.morphe.patches.music.utils.playservice.is_8_51_or_greater
import app.morphe.patches.music.utils.resourceid.colorGrey
import app.morphe.patches.music.utils.playservice.is_9_39_or_greater
import app.reseam.patch.PatchRuntime
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.method
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.ref
import app.reseam.patch.klass
import app.reseam.patch.point
import app.reseam.patch.methodTarget
import app.reseam.patch.methods
import app.reseam.patch.points

private const val VIEW = "Landroid/view/View;"
private const val TEXT = "Ljava/lang/CharSequence;"
private const val DRAWABLE = "Landroid/graphics/drawable/Drawable;"
private const val TEXT_VIEW = "Landroid/widget/TextView;"
private const val PATH = "Ljava/lang/StringBuilder;"
private const val TOOLBAR = "Landroid/support/v7/widget/Toolbar;"
private const val STORE = "Lcom/google/android/libraries/elements/interfaces/ThemeStore;"
private const val CLIENT = $$"Lcom/google/protos/youtube/api/innertube/InnertubeContext$ClientInfo;"
private const val MUSIC = "Lcom/google/android/apps/youtube/music"
private const val WATCH = "$MUSIC/watchpage"
private const val SETTINGS = "$MUSIC/settings/SettingsCompatActivity;"
private const val CONTEXT = "Landroid/content/Context;"

private val themeStoreFactory = methods("Music default Elements theme") {
    flags(AccessFlags.PUBLIC or AccessFlags.STATIC)
    returns(STORE)
    paramCount(2)
    calls { returns(CLIENT) }
    calls { owner(STORE); name("create"); returns(STORE) }
}.points { opcode(Opcode.INT_TO_LONG) }

private val elementsText = methods("Elements styled text") {
    flags(AccessFlags.STATIC)
    stringsStartingWith("Failed to set PB Style Run Extension in TextComponentSpec.")
    calls { owner("Landroid/text/SpannableString;"); name("valueOf") }
    returns(TEXT)
}

private val conversionContext = methods("Elements conversion context") {
    name("toString")
    params()
    stringsContaining("ConversionContext{container", ", identifierProperty=")
}

internal fun PatchRuntime.installMusicLightThemeHooks() {
    val theme = themeStoreFactory.all.singleOrNull()
    if (theme == null) {
        log.warn("Music light theme: default Elements theme hook is unavailable.")
    } else {
        theme.captureArgumentAs("theme", 0, "I").before {
            capture("theme").assign(MusicLightTheme.selectElementsTheme(capture("theme")))
        }
    }
    installScopedLightText()
    installLightBarHooks()
    installWordmarkHook()
    installNativeChrome()
    installExploreAndSort()
    installShareGlyphs()
    installHomeBackdrop()
}

private fun PatchRuntime.installScopedLightText() {
    val text = elementsText.all.singleOrNull()
    val context = conversionContext.all.singleOrNull()?.method?.classDef
    val path = context?.fields?.singleOrNull { it.fieldType == PATH && it.accessFlags.toInt() and AccessFlags.PUBLIC != 0 }
    if (text == null || context == null || path == null) {
        log.warn("Music light theme: scoped Elements text coloring is unavailable.")
        return
    }
    val baseType = text.parameterTypes.first()
    val presenter = bytecode.findClass(baseType)?.virtualMethods?.singleOrNull {
        it.proto == "()$VIEW" && it.info.accessFlags.toInt() and AccessFlags.PUBLIC != 0
    }
    installElementsFill(baseType, path.ref, presenter?.name)
    installElementsGlyphs(context.descriptor, baseType, path.ref)
    text.after {
        whenTrue(MusicLightTheme.isEnabled()) {
            whenInstanceOf(param(0), context.descriptor) {
                val conversion = param(0).cast(context.descriptor)
                val view = if (presenter != null) {
                    conversion.cast(baseType).callVirtual(baseType, presenter.name, presenter.proto)
                } else nullObject
                result.assign(MusicLightTheme.styleElementsText(conversion.field(path.ref), view, result))
            }
        }
    }
}

private fun PatchRuntime.installLightBarHooks() {
    val pivot = tabLayoutFingerprint.point { literal(colorGrey) }
        .next { invokeVirtual { name("setBackgroundColor"); params("I") } }
        .captureArgumentAs("bar", 0).captureArgumentAs("color", 1)
    pivot.before { capture("color").assign(MusicLightTheme.navigationBarColor(capture("color"))) }
    pivot.after { MusicGlassNavigationBar.onLightPivotBarPainted(capture("bar").cast(VIEW)) }
    val watch = if (is_8_51_or_greater) "$WATCH/ui/WatchWhileLayout;" else "$WATCH/mpp/MppWatchWhileLayout;"
    bytecode.findClass(watch)?.virtualMethods?.singleOrNull { it.name == "onFinishInflate" && it.proto == "()V" }
        ?.let { klass(watch).method(it.name) { params() }.before { MusicGlassMiniplayer.onLightWatchLayoutInflated(thisObject) } }

    val title = "Lcom/google/android/libraries/youtube/common/ui/YouTubeTextView;"
    val signature = "($TEXT" + "Landroid/widget/TextView\$BufferType;)V"
    if (bytecode.findClass(title)?.virtualMethods?.any { it.name == "setText" && it.proto == signature } == true) {
        klass(title).method("setText") { params(TEXT, $$"Landroid/widget/TextView$BufferType;") }.before {
            param(0).assign(MusicGlassMiniplayer.useLightMiniplayerTitleColor(thisObject, param(0)))
        }
    }
}

private fun PatchRuntime.installWordmarkHook() {
    val logo = resources.id("drawable", "action_bar_logo_ringo2")?.toLong() ?: return
    val setter = methods("Music toolbar wordmark selector") {
        inClass(klass(TOOLBAR))
        params()
        returns("V")
        literals(logo)
    }.points { invoke { owner(TOOLBAR); params(DRAWABLE); returns("V") } }.all.singleOrNull()
        ?.instruction?.methodRef ?: return
    klass(TOOLBAR).method(setter.name) { params(DRAWABLE) }.before {
        param(0).assign(MusicLightWordmark.apply(thisObject, param(0)))
    }
}

private fun PatchRuntime.installNativeChrome() {
    val activeIcon = resources.id("color", "ytm_icon_color_active")?.toLong()
    if (activeIcon != null) {
        methods("Music settings back button color") {
            inClass(klass(SETTINGS))
            name("onCreate")
            literals(activeIcon)
        }.points {
            literal(activeIcon)
            then { invoke { name("getColor"); params("I"); returns("I") } }
        }.forEach {
            captureArgumentAs("color", 1).before {
                capture("color").assign(MusicLightTheme.settingsBackColor(capture("color")))
            }
        }
    }
    for (layout in listOf("music_two_column_item", "music_two_row_item", "music_carousel_shelf_basic_header")) {
        val layoutId = resources.id("layout", layout)?.toLong() ?: continue
        val secondary = resources.id("color", "yt_white1_opacity70")?.toLong() ?: continue
        methods("Light $layout secondary text") { name("<init>"); literals(layoutId, secondary) }
            .points { literal(secondary) }.forEach {
                captureAs("color", "I").after {
                    capture("color").assign(MusicLightTheme.listRowSecondaryResource(capture("color")))
                }
            }
    }
    val active = resources.id("color", "ytm_icon_color_active")?.toLong()
    val idle = resources.id("color", "ytm_icon_color_idle")?.toLong()
    if (active != null && idle != null) {
        methods("Music flyout icon tint") {
            literals(active, idle)
            calls { owner(CONTEXT); name("getColor"); params("I") }
            calls { owner("Landroid/widget/ImageView;"); name("setColorFilter") }
        }.points {
            where { literal == active || literal == idle }
            then { invokeVirtual { owner(CONTEXT); name("getColor"); params("I") } }
        }.forEach {
            captureArgumentAs("color", 1).before {
                capture("color").assign(MusicLightTheme.flyoutIconResource(capture("color")))
            }
        }
    }
    val queueLayout = resources.id("layout", "playlist_panel_video_item")?.toLong()
    val queueAppearance = resources.id("style", "TextAppearance.YouTubeMusic.ListItemTitle")?.toLong()
    if (queueLayout != null && queueAppearance != null) {
        val row = methods("Music Up Next row") { name("<init>"); literals(queueLayout) }
        for (owner in row.all.distinctBy { it.owner }) {
            methods("Music Up Next title style") {
                inClass(klass(owner.owner))
                literals(queueAppearance)
            }.points {
                literal(queueAppearance)
                then { invokeVirtual { owner(TEXT_VIEW); name("setTextAppearance"); params("I") } }
            }.forEach {
                captureArgumentAs("title", 0).after { MusicLightTheme.styleQueueTitle(capture("title")) }
            }
        }
    }
}

private fun PatchRuntime.installElementsFill(base: String, path: FieldRef, presenter: String?) {
    val direct = methods("Elements class fill binder") {
        strings("Failed to get activeThemeKey from conversionContext.")
        returns("V")
        param(1, base)
    }.all.singleOrNull()
    val component = methods("Elements component fill binder") {
        strings("deprecated_option_force_clip_bounds")
        returns("V")
        param(1, base)
        param(3, "Ljava/lang/Object;")
    }.all.singleOrNull()
    val field = direct?.method?.instructions?.zipWithNext()?.singleOrNull { (write, bind) ->
        write.opcode == Opcode.IPUT && bind.opcode == Opcode.INVOKE_VIRTUAL &&
            bind.methodRef?.parameterTypes == listOf(DRAWABLE) && write.regB == bind.invokeRegisters?.getOrNull(1)
    }?.first?.fieldRef
    if (direct == null || component == null || field == null) {
        log.warn("Music light theme: scoped Elements fill coloring is unavailable.")
        return
    }
    for (binder in listOf(direct, component)) {
        binder.point { opcode(Opcode.IPUT); field { owner(field.definingClass); name(field.name) } }
            .captureArgumentAs("fill", 1, "I").before {
                whenTrue(MusicLightTheme.isEnabled()) {
                    val context = param(1)
                    val fill = capture("fill")
                    whenInstanceOf(context, path.definingClass) {
                        fill.assign(MusicLightTheme.styleElementsFill(context.cast(path.definingClass).field(path), fill))
                    }
                    if (presenter != null && is_9_39_or_greater) {
                        fill.assign(MusicLightTheme.styleCommentComposerFill(context.callVirtual(base, presenter, "()$VIEW"), fill))
                    }
                }
            }
    }
    if (is_9_39_or_greater && presenter != null) installCommentComposer()
}

private fun PatchRuntime.installCommentComposer() {
    val viewGroup = "Landroid/view/ViewGroup;"
    val panel = methods("Inline Music Comments panel") {
        strings("music-comment-panel")
        returns("V")
        params()
        custom { classDef.fields.any { it.fieldType == "Landroid/widget/FrameLayout;" } }
    }.all.singleOrNull()
    if (panel != null) {
        val code = panel.method.instructions
        val idIndex = panel.method.indexOfFirstString("music-comment-panel") ?: -1
        val read = code.getOrNull(idIndex - 2)?.methodRef
        val panelType = read?.parameterTypes?.singleOrNull()
        val panelData = code.firstNotNullOfOrNull { insn ->
            insn.fieldRef?.takeIf { insn.opcode == Opcode.IGET_OBJECT && it.fieldType == panelType }
        }
        val footer = panel.method.classDef.methods.asSequence().filter {
            it.returnType == "V" && it.parameterTypes.lastOrNull() == "I"
        }.flatMap { method ->
            method.instructions.asSequence().filter { it.opcode == Opcode.INVOKE_INTERFACE }.mapNotNull { insn ->
                val ref = insn.methodRef ?: return@mapNotNull null
                if (ref.returnType != "V" || ref.parameterTypes.size != 3 ||
                    ref.parameterTypes.first() != "Ljava/lang/Object;"
                ) return@mapNotNull null
                val wrapper = bytecode.findClass(ref.definingClass)?.methods?.singleOrNull { it.proto == "()$viewGroup" }
                    ?: return@mapNotNull null
                Triple(method.descriptor, ref, wrapper.name)
            }
        }.singleOrNull()
        if (read != null && read.returnType == "Ljava/lang/String;" && panelData != null && footer != null) {
            val (direct, bind, wrapper) = footer
            for (method in panel.method.classDef.methods.filter {
                it.descriptor == direct || it.parameterTypes.firstOrNull() == panelType
            }) {
                methodTarget("Music Comments footer bind") { method }.points {
                    invokeInterface { owner(bind.definingClass); name(bind.name); params(*bind.parameterTypes.toTypedArray()) }
                }.forEach {
                    captureArgumentAs("footer", 0).before {
                        whenTrue(MusicLightTheme.isEnabled()) {
                            val source = if (method.descriptor == direct) thisObject.field(panelData) else param(0)
                            val view = capture("footer").callInterface(bind.definingClass, wrapper, "()$viewGroup")
                            whenNotNull(source) {
                                val id = callStatic(read.definingClass, read.name, read.proto, source)
                                MusicLightTheme.markCommentComposer(view, id)
                            } otherwise { MusicLightTheme.markCommentComposer(view, nullObject) }
                        }
                    }
                }
            }
        } else log.warn("Music light theme: inline Comments footer styling is unavailable.")
    }
    methods("Expanded Music Comments composer") {
        name("onCreateView")
        returns(VIEW)
        params("Landroid/view/LayoutInflater;", viewGroup, "Landroid/os/Bundle;")
        strings("Failed to merge HintRenderer proto", "enableTransparentBackground")
    }.points {
        invoke { name("toByteArray"); returns("[B") }
        then { opcode(Opcode.MOVE_RESULT_OBJECT) }
        then { invokeVirtual { paramCount(2); hasParam("[B"); returns("V") } }
    }.forEach {
        val owner = instruction.methodRef?.definingClass
        if (owner != null && bytecode.findClass(owner)?.superclass == "Landroid/widget/FrameLayout;") {
            captureArgumentAs("composer", 0).before { MusicLightTheme.markExpandedCommentComposer(capture("composer")) }
        }
    }
}

private fun PatchRuntime.installExploreAndSort() {
    val header = resources.id("layout", "music_two_line_header")?.toLong()
    val black = resources.id("color", "ytm_color_black")?.toLong()
    if (header != null && black != null) {
        methods("Music Explore title holder") { name("<init>"); literals(header, black) }
            .points { literal(black) }.forEach {
                captureAs("color", "I").after {
                    capture("color").assign(MusicLightTheme.exploreHeaderColorResource(capture("color")))
                }
            }
    }
    val layout = resources.id("layout", "music_sort_filter_button")?.toLong() ?: return
    val style = resources.id("style", "YtmTitle02")?.toLong() ?: return
    val colors = listOf("ytm_icon_color_active", "yt_white1_opacity70")
        .mapNotNull { resources.id("color", it)?.toLong() }
    for (owner in methods("Music sort and filter pill") { name("<init>"); literals(layout) }.all.map { it.owner }.distinct()) {
        val styles = klass(owner).methods("Music sort and filter title") { literals(style); returns("V") }
            .points {
                literal(style)
                then { invokeVirtual { owner(TEXT_VIEW); name("setTextAppearance"); params("I") } }
            }
        val title = styles.all.singleOrNull() ?: continue
        title.captureArgumentAs("title", 0).after { MusicLightTheme.styleSortFilterTitle(capture("title")) }
        title.method.points {
            where { literal in colors }
            then { invokeVirtual { name("getColor"); params("I"); returns("I") } }
            then { opcode(Opcode.MOVE_RESULT) }
        }.forEach {
            previous { invokeVirtual { name("getColor"); params("I"); returns("I") } }
                .captureArgumentAs("color", 1).before {
                    capture("color").assign(MusicLightTheme.sortFilterColor(capture("color")))
                }
        }
    }
}

private fun PatchRuntime.installShareGlyphs() {
    val string = "Ljava/lang/String;"
    val uri = "Landroid/net/Uri;"
    val image = methods("Elements Glide image") { name("<init>"); strings("GlideImage") }.all.singleOrNull()
        ?.method?.classDef ?: return
    val resolve = image.methods.asSequence().flatMap { it.instructions.asSequence() }
        .filter { it.opcode == Opcode.INVOKE_STATIC || it.opcode == Opcode.INVOKE_STATIC_RANGE }
        .mapNotNull { it.methodRef }.distinct().singleOrNull { ref ->
            val params = ref.parameterTypes
            val context = params.indexOf(CONTEXT)
            val source = params.getOrNull(context + 1)
            context in 0..1 && source?.startsWith('L') == true && ref.returnType.startsWith('L') &&
                params.getOrNull(context + 2) == source && params.getOrNull(context + 3) == source &&
                params.getOrNull(context + 5) == "I" && params.getOrNull(context + 6) == "I"
        } ?: return
    val owner = bytecode.findClass(resolve.definingClass) ?: return
    val method = owner.method(resolve.name, resolve.proto) ?: return
    val parse = methodTarget("Music Share action image") { method }.points {
        invokeInterface { params(); returns(string) }
        then { opcode(Opcode.MOVE_RESULT_OBJECT) }
        then { invokeStatic { owner(resolve.definingClass); params(string); returns(uri) } }
    }.all.singleOrNull()
    if (parse != null) {
        parse.captureArgumentAs("url", 0).before {
            capture("url").assign(MusicLightShareGlyphs.selectSource(capture("url")))
        }
    } else log.warn("Music light theme: the scalable Share image source hook is unavailable.")
}

private fun PatchRuntime.installElementsGlyphs(context: String, base: String, path: FieldRef) {
    val image = methods("Elements Glide image constructor") { name("<init>"); strings("GlideImage") }
        .all.singleOrNull()?.method?.classDef ?: return
    val imageView = "Landroid/widget/ImageView;"
    val target = image.methods.asSequence().flatMap { it.instructions.asSequence() }
        .mapNotNull { it.methodRef }.filter {
            it.name == "<init>" && it.parameterTypes.getOrNull(1) == imageView &&
                it.parameterTypes.any { type -> type == context || type == base }
        }.map { it.definingClass }.distinct().singleOrNull()?.let(bytecode::findClass) ?: return
    val targetContext = target.fields.singleOrNull { it.fieldType == context || it.fieldType == base }?.ref ?: return
    val prepare = target.methods.singleOrNull {
        it.returnType == DRAWABLE && it.parameterTypes.size == 3 && it.parameterTypes.first() == DRAWABLE &&
            it.instructions.any { insn -> insn.methodRef?.let { call ->
                call.definingClass == DRAWABLE && call.name == "setAutoMirrored" && call.proto == "(Z)V"
            } == true }
    } ?: return
    val imageType = prepare.parameterTypes[1]
    val resolver = methods("Elements client glyph resolver") {
        params(CONTEXT, imageType)
        returns("Z")
        calls { owner("Landroid/content/res/Resources;"); name("getDrawable"); returns(DRAWABLE) }
    }.all.singleOrNull()?.method?.classDef ?: return
    val lookup = resolver.methods.singleOrNull { it.parameterTypes == listOf(CONTEXT, imageType) && it.returnType == "I" }
    val select = lookup?.instructions?.mapNotNull { it.methodRef }?.distinct()?.singleOrNull {
        it.definingClass == resolver.descriptor && it.parameterTypes == listOf(imageType) && it.returnType.startsWith('L')
    } ?: return
    val resolveId = resolver.methods.singleOrNull {
        it.parameterTypes == listOf(CONTEXT, select.returnType) && it.returnType == "I"
    }
    val getters = resolveId?.instructions?.filter { it.opcode == Opcode.INVOKE_INTERFACE }
        ?.mapNotNull { it.methodRef }?.distinct() ?: return
    val resource = getters.singleOrNull {
        it.definingClass == select.returnType && it.parameterTypes.isEmpty() && it.returnType.startsWith('L')
    } ?: return
    val name = getters.singleOrNull {
        it.definingClass == resource.returnType && it.parameterTypes.isEmpty() && it.returnType == "Ljava/lang/String;"
    } ?: return
    val ownerType = target.descriptor
    val loaded = klass(ownerType).methods("Elements loaded Glide glyph") {
        returns("V")
        paramCount(2)
        param(0, "Ljava/lang/Object;")
        calls { owner(ownerType); name(prepare.name); params(*prepare.parameterTypes.toTypedArray()); returns(DRAWABLE) }
    }.all.singleOrNull() ?: return
    val props = loaded.reserveLocal("lightGlyphImage", imageType)
    val role = loaded.reserveLocal("lightGlyphRole", "I")
    val site = loaded.point {
        invokeDirect { owner(ownerType); name(prepare.name); params(*prepare.parameterTypes.toTypedArray()) }
    }.captureArgumentAs("target", 0).captureArgumentAs("image", 2)
    site.before {
        whenTrue(MusicLightTheme.isEnabled()) {
            val conversion = capture("target").field(targetContext)
            whenInstanceOf(conversion, context) {
                local(role).assign(MusicLightTheme.elementsGlyphRole(conversion.cast(context).field(path)))
                local(props).assign(capture("image"))
            } otherwise { local(role).assign(int(0)) }
        }
    }
    site.next { resultOf(DRAWABLE) }.captureAs("glyph").after {
        whenTrue(local(role)) {
            val source = callStatic(select.definingClass, select.name, select.proto, local(props))
            whenNotNull(source) {
                val client = source.callInterface(resource.definingClass, resource.name, resource.proto)
                whenNotNull(client) {
                    val key = client.callInterface(name.definingClass, name.name, name.proto)
                    capture("glyph").assign(MusicLightTheme.styleElementsGlyph(local(role), key, capture("glyph")))
                }
            }
        }
    }
}

private fun PatchRuntime.installHomeBackdrop() {
    if (!resources.exists("id", "background_elements")) return
    val layout = resources.id("layout", "top_level_browse_fragment")?.toLong() ?: return
    val element = resources.id("id", "background_image_container")?.toLong() ?: return
    val owner = methods("Music browse backdrop container") {
        name("onCreateView")
        literals(layout, element)
    }.points {
        literal(element)
        then { invokeVirtual { name("findViewById") } }
        then { opcode(Opcode.MOVE_RESULT_OBJECT) }
        then { opcode(Opcode.CHECK_CAST) }
        then { opcode(Opcode.IPUT_OBJECT) }
    }.all.singleOrNull() ?: return
    val backdrop = owner.instruction.fieldRef ?: return
    val fragment = owner.method.method.classDef
    val home = "FEmusic_home"
    val ui = fragment.methods.singleOrNull {
        it.proto == "()I" && it.indexOfFirstString(home) != null
    } ?: return
    val index = ui.indexOfFirstString(home) ?: return
    val code = ui.instructions
    val browseId = code.getOrNull(index - 2)?.methodRef ?: return
    val response = code.getOrNull(index - 4)?.fieldRef ?: return
    if (response.definingClass != fragment.descriptor || browseId.definingClass != response.fieldType ||
        browseId.proto != "()Ljava/lang/String;"
    ) return
    val render = klass(fragment.descriptor).methods("Music Home full-bleed backdrop") {
        params()
        returns("V")
        strings("ElementPresenter#LAYOUT_PARAMS")
        accesses { owner(backdrop.definingClass); name(backdrop.name) }
    }.all.singleOrNull() ?: return
    render.before {
        whenTrue(MusicLightTheme.isEnabled()) {
            val data = thisObject.field(response)
            whenNotNull(data) {
                val id = data.callVirtual(browseId.definingClass, browseId.name, browseId.proto)
                val isHome = string(home).callVirtual("Ljava/lang/String;", "equals", "(Ljava/lang/Object;)Z", id)
                whenTrue(isHome) {
                    val view = thisObject.field(backdrop)
                    whenNotNull(view) { view.callVirtual(VIEW, "setVisibility", "(I)V", int(4)) }
                }
            }
        }
    }
}
