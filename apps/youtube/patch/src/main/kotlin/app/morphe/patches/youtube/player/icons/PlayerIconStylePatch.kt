/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3287
 * https://github.com/MorpheApp/morphe-patches/pull/3451
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04
 */
package app.morphe.patches.youtube.player.icons

import app.morphe.extension.youtube.settings.PlayerIconSettings
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.extension.youtube.videoplayer.bindings.AppPlayerIconDrawable
import app.morphe.extension.youtube.videoplayer.bindings.PlayPauseIcons
import app.morphe.extension.youtube.videoplayer.bindings.PlayerButtonIcons
import app.morphe.patches.shared.bundledResourceOrNull
import app.morphe.patches.shared.descendants
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.player.miniplayer.general.MiniplayerModernCloseButtonFingerprint
import app.morphe.patches.youtube.player.miniplayer.general.MiniplayerSetIconsFingerprint
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_20_49_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_13_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.ExtMethod
import app.reseam.patch.PatchRuntime
import app.reseam.patch.before
import app.reseam.patch.dex.Method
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
import app.reseam.patch.methodTarget
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.resourceRef
import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.section

private const val DRAWABLE = "Landroid/graphics/drawable/Drawable;"
private const val IMAGE_VIEW = "Landroid/widget/ImageView;"
private const val TOUCH_IMAGE_VIEW = "Lcom/google/android/libraries/youtube/common/ui/TouchImageView;"
private const val RESOURCES = "Landroid/content/res/Resources;"
private const val CONTEXT = "Landroid/content/Context;"
private const val CAST_VIEW = "Lcom/google/android/libraries/youtube/mdx/mediaroute/entrypoint/MdxEntryPointButton;"
private const val PLAYER_ICONS = "youtube/playericons"
private const val APP_DRAWABLE = "app.morphe.extension.youtube.videoplayer.AppPlayerIconDrawable"

private val styleSuffixes = listOf(
    "fluent", "phosphor", "phosphor_light", "phosphor_fill", "phosphor_duotone", "ionicons", "sharp",
)
private val stockButtons = listOf(
    "morphe_fullscreen_enter", "morphe_fullscreen_exit", "morphe_player_play", "morphe_player_pause",
    "morphe_player_replay", "morphe_player_next", "morphe_player_previous", "morphe_player_settings",
    "morphe_player_captions_on", "morphe_player_captions_off", "morphe_player_cast", "morphe_player_close",
)

/** Resource name, style base and asset directory for controls already included in this bundle. */
private val forkButtons = buildMap {
    fun button(name: String, directory: String, style: String = name) {
        put(name, style to directory)
    }
    for (name in listOf("morphe_reload_video", "morphe_pip_button", "morphe_save_to_watch_later_button")) {
        button(name, PLAYER_ICONS)
        button("${name}_bold", PLAYER_ICONS, name)
    }
    button("revanced_playback_speed_dialog_button", PLAYER_ICONS, "morphe_player_speed")
    button("revanced_volume_muted_button", PLAYER_ICONS, "morphe_player_volume_muted")
    button("revanced_volume_unmuted_button", PLAYER_ICONS, "morphe_player_volume_unmuted")
    button("revanced_external_download_button", PLAYER_ICONS, "morphe_player_download")
    for (name in listOf("fit", "stretch", "zoom")) {
        button("revanced_fullscreen_video_scale_$name", "youtube/overlaybuttons/shared")
    }
    for (name in listOf("top", "center", "bottom")) {
        button("revanced_fullscreen_video_alignment_$name", "youtube/overlaybuttons/shared")
    }
    for (name in listOf(
        "brightness_auto", "brightness_full", "brightness_high", "brightness_low", "brightness_medium",
        "speed", "volume_high", "volume_low", "volume_mute", "volume_normal",
    )) {
        button("revanced_ic_sc_$name", "youtube/swipecontrols")
    }
}

@Suppress("unused")
val playerIconStylePatch = patch(YouTubePatchStrings.playerIconStyleTitle) {
    description(YouTubePatchStrings.playerIconStyleDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(settingsPatch, sharedExtensionPatch, versionCheckPatch, shortsClearScreenIconResourcePatch)

    val customIcons = pathOption(
        key = "customIcons",
        title = YouTubePatchStrings.playerIconStyleCustomIcons,
        description = YouTubePatchStrings.playerIconStyleCustomIconsDescription,
    )

    settings(youtubeSettings) {
        val style = PlayerIconSettings.playerIconStyle
        val row = if (options.getOrNull(customIcons) == null) style else style.copy(
            choices = style.choices + Choice("CUSTOM", YouTubeSettingsStrings.morphePlayerIconStyleEntryCustom),
        )
        listOf(section(YouTubeSettingsPages.playerButtons, row))
    }

    execute {
        copyIcons(PLAYER_ICONS, listOf("morphe_fullscreen_enter", "morphe_fullscreen_exit"))
        copyStyleVariants(PLAYER_ICONS, stockButtons)
        wrapFullscreenIcons()
        wrapSkipSelector("player_next", "SkipNext")
        wrapSkipSelector("player_prev", "SkipPrevious")
        wrapSettingsButton()
        hookPlayerIcons()
        isolateShortsClearScreen()
    }

    afterDependents {
        val custom = options.getOrNull(customIcons)?.let(::CustomIcons)
        custom?.copy(this, stockButtons.toTypedArray())
        installForkIconVariants(custom)
    }
}

private fun PatchRuntime.installForkIconVariants(custom: CustomIcons?) {
    val available = forkButtons.filterKeys { resources.exists("drawable", it) }
    available.values.distinct().groupBy({ it.second }, { it.first }).forEach { (directory, names) ->
        copyStyleVariants(directory, names)
        custom?.copy(this, names.toTypedArray())
    }
    for ((original, style) in available) {
        for (file in resources.files("drawable", original)) {
            val fallback = "${style.first}_player_style_fallback_$original"
            val directory = file.path.substringBeforeLast('/')
            val extension = file.path.substringAfterLast('.')
            val fallbackPath = "$directory/$fallback.$extension"
            val bytes = files.read(file.path) ?: continue
            files.write(fallbackPath, bytes)
            resources.addFile("drawable", fallback, fallbackPath, file.qualifiers)
            addDrawable(original, wrapper("ForkButton", "@drawable/$fallback"), file.qualifiers)
        }
    }
    custom?.warnUnused(this)
}

private fun PatchRuntime.copyIcons(directory: String, names: Iterable<String>) {
    for (name in names) {
        val icon = bundledResourceOrNull(directory, "drawable/$name.xml") ?: continue
        resources.addFile("drawable", name, "res/drawable/$name.xml", icon)
    }
}

private fun PatchRuntime.copyStyleVariants(directory: String, names: Iterable<String>) =
    copyIcons(directory, names.flatMap { name -> styleSuffixes.map { "${name}_$it" } })

private fun wrapper(clazz: String, source: String? = null): String {
    val drawable = source?.let { " android:drawable=\"$it\"" }.orEmpty()
    return """<drawable xmlns:android="http://schemas.android.com/apk/res/android"
        class="$APP_DRAWABLE${'$'}$clazz"$drawable />"""
}

private fun PatchRuntime.addDrawable(name: String, xml: String, qualifiers: String = "") {
    val directory = if (qualifiers.isEmpty()) "drawable" else "drawable-$qualifiers"
    resources.addFile("drawable", name, "res/$directory/$name.xml", xml.encodeToByteArray(), qualifiers)
}

private fun PatchRuntime.wrapFullscreenIcons() {
    val layouts = mapOf(
        "" to "FullscreenEnter", "_alt" to "FullscreenEnterAlt", "_portrait" to "FullscreenEnterPortrait",
    )
    for ((suffix, clazz) in layouts) {
        val name = "yt_outline_experimental_player_full_enter${suffix}_vd_theme_24"
        if (!resources.exists("drawable", name)) continue
        val file = resources.files("drawable", name).firstOrNull { it.qualifiers.isEmpty() } ?: continue
        val bytes = files.read(file.path) ?: continue
        val original = "morphe_yt_player_full_enter$suffix"
        val path = "res/drawable/$original.xml"
        files.write(path, bytes)
        resources.addFile("drawable", original, path)
        addDrawable(name, wrapper(clazz))

        // An anydpi wrapper beats a density-specific bitmap even if it lives in another split.
        val bitmap = "yt_outline_experimental_player_full_enter${suffix}_black_24"
        if (resources.exists("drawable", bitmap)) addDrawable(bitmap, wrapper(clazz), "anydpi")
    }
    for ((suffix, clazz) in mapOf("" to "FullscreenExit", "_alt" to "FullscreenExitAlt")) {
        val name = "yt_outline_experimental_player_full_exit${suffix}_vd_theme_24"
        if (resources.exists("drawable", name)) addDrawable("morphe_$name", wrapper(clazz))
    }
}

private fun PatchRuntime.wrapSkipSelector(name: String, clazz: String) {
    for (file in resources.files("drawable", name)) {
        if (!file.path.endsWith(".xml")) continue
        files.editXml(file.path) {
            if (root.tag != "selector") return@editXml
            for (item in root.children.filter { it.tag == "item" }) {
                val bitmap = item.children.firstOrNull { it.tag == "bitmap" }
                val source = item["android:drawable"] ?: bitmap?.get("android:src") ?: continue
                val child = createElement("drawable")
                val suffix = if (item["android:state_enabled"] == "false") "Disabled" else ""
                child["class"] = "$APP_DRAWABLE\$$clazz$suffix"
                val sourceId = resourceRef(source)
                if (sourceId == null) child["android:drawable"] = source
                else child.setResourceRef("android:drawable", sourceId)
                item.removeAttribute("android:drawable")
                bitmap?.remove()
                item.appendChild(child)
            }
        }
    }
}

private fun PatchRuntime.wrapSettingsButton() {
    val button = resources.id("id", "player_overflow_button") ?: return
    val wrappers = mutableMapOf<String, String>()
    for (layout in resources.names("layout").filter { it.contains("player") || it.contains("control") }) {
        for (path in resources.paths("layout", layout)) {
            files.editXml(path) {
                for (element in root.descendants()) {
                    if (element["android:id"]?.let(::resourceRef) != button) continue
                    val source = element["android:src"] ?: continue
                    val name = wrappers.getOrPut(source) {
                        "morphe_player_settings_app_${wrappers.size}".also {
                            addDrawable(it, wrapper("Settings", source))
                        }
                    }
                    element["android:src"] = "@drawable/$name"
                }
            }
        }
    }
}

private fun PatchRuntime.hookPlayerIcons() {
    fun resourceIds(type: String, vararg names: String): LongArray =
        names.mapNotNull { resources.id(type, it)?.toLong() }.toLongArray()

    val previousNext = resourceIds("id", "player_control_previous_button", "player_control_next_button")
    val captions = resourceIds(
        "drawable", "quantum_ic_closed_caption_white_24", "quantum_ic_closed_caption_off_white_24",
    )
    val owners = linkedSetOf(CAST_VIEW)
    if (previousNext.size == 2) {
        methods("Player overlay control icons") { literals(*previousNext) }.all.forEach { owners += it.owner }
    }
    if (captions.size == 2) {
        methods("Player caption icons") { literals(*captions) }.all.forEach { owners += it.owner }
    }
    if (is_20_49_or_greater) {
        methods("Player control icon loader") {
            returns(DRAWABLE)
            params(TOUCH_IMAGE_VIEW, "I", DRAWABLE, "I")
            calls { owner(RESOURCES); name("getDrawable") }
        }.all.forEach { owners += it.owner }
    }
    for (owner in owners) bytecode.findClass(owner)?.methods?.forEach { it.hookIconCalls() }

    val states = resourceIds("string", "accessibility_play", "accessibility_pause", "accessibility_replay")
    val replayIcon = resources.id("drawable", "player_replay")?.toLong()
    if (states.size == 3 && replayIcon != null) hookPlayPause(states, replayIcon)
    hookMiniplayer(states)

    if (is_21_13_or_greater) {
        val shadow = resourceIds("integer", "shadow_icon_size", "modern_icon_shadow_offset_x",
            "modern_icon_shadow_offset_y", "modern_icon_shadow_alpha")
        if (shadow.size == 4) {
            val loader = methods("Watch player fullscreen exit loader") { literals(*shadow) }.all.singleOrNull()?.method
            val code = loader?.instructions
            if (code != null) {
                val index = code.indices.firstOrNull { i ->
                    val call = code[i].methodRef
                    call?.definingClass == RESOURCES && call.name == "getDrawable" &&
                        code.subList(i + 1, minOf(i + 9, code.size)).any { it.methodRef?.name == "setTintMode" }
                }
                if (index != null) loader.replaceVirtual(index, AppPlayerIconDrawable.loadWatchPlayerFullscreenIcon)
            }
        }
    }
}

private fun Method.hookIconCalls() {
    val code = instructions
    for (index in code.indices.reversed()) {
        val insn = code[index]
        val call = insn.methodRef ?: continue
        val parameters = call.parameterTypes
        if (insn.opcode == Opcode.INVOKE_VIRTUAL_RANGE && call.returnType == "V" &&
            parameters == listOf(IMAGE_VIEW, "I", "I", "I", "I", "I")) {
            val args = requireNotNull(insn.invokeRegisters)
            insertInstructions(index + 1, buildInstructions {
                invokeRange(Opcode.INVOKE_STATIC_RANGE, PlayerButtonIcons.applyStyle.ref, args[1], 2)
            })
            continue
        }
        if (parameters != listOf("I")) continue
        val replacement = when {
            call.name == "setImageResource" && call.definingClass in listOf(IMAGE_VIEW, TOUCH_IMAGE_VIEW) ->
                PlayerButtonIcons.setImageResource
            call.name == "getDrawable" && call.definingClass == RESOURCES -> PlayerButtonIcons.getResourcesDrawable
            call.name == "getDrawable" && call.definingClass == CONTEXT -> PlayerButtonIcons.getContextDrawable
            else -> continue
        }
        replaceVirtual(index, replacement)
    }
}

private fun Method.replaceVirtual(index: Int, hook: ExtMethod) {
    val instruction = instructions[index]
    val args = requireNotNull(instruction.invokeRegisters)
    replaceInstruction(index, buildInstructions {
        if (instruction.opcode == Opcode.INVOKE_VIRTUAL_RANGE) {
            invokeRange(Opcode.INVOKE_STATIC_RANGE, hook.ref, args.first(), args.size)
        } else {
            invoke(Opcode.INVOKE_STATIC, hook.ref, args)
        }
    }.single())
}

private fun PatchRuntime.hookPlayPause(states: LongArray, replayIcon: Long) {
    val stateMethod = methods("Player play and pause state") {
        returns("V")
        literals(*states, replayIcon)
        calls { owner(IMAGE_VIEW); name("setImageDrawable") }
    }.all.singleOrNull()?.method ?: run {
        log.warn("Player icon style: play and pause state not found. Keeping stock playback icons.")
        return
    }
    val code = stateMethod.instructions
    for (index in code.indices.reversed()) {
        val insn = code[index]
        val call = insn.methodRef ?: continue
        if (call.definingClass != IMAGE_VIEW || call.name != "setImageDrawable") continue
        val state = (index - 1 downTo 0).firstNotNullOfOrNull { i -> code[i].literal?.takeIf { it in states } }
        val source = insn.invokeRegisters?.getOrNull(1) ?: continue
        val field = (index - 1 downTo 0).firstNotNullOfOrNull { i ->
            val previous = code[i]
            previous.fieldRef?.takeIf { previous.opcode == Opcode.IGET_OBJECT && previous.regA == source }
        }
        val animated = field != null && field.fieldType != DRAWABLE
        val hook = when (state) {
            states[0] -> if (animated) PlayPauseIcons.setPauseToPlay else PlayPauseIcons.setPlay
            states[1] -> if (animated) PlayPauseIcons.setPlayToPause else PlayPauseIcons.setPause
            states[2] -> PlayPauseIcons.setReplay
            else -> continue
        }
        stateMethod.replaceVirtual(index, hook)
    }
}

private fun PatchRuntime.hookMiniplayer(states: LongArray) {
    val setter = runCatching { MiniplayerSetIconsFingerprint.method }.getOrNull()
    if (setter != null) {
        methodTarget("Miniplayer playback style") { setter }.before {
            param(0).assign(PlayPauseIcons.miniplayerIcon(param(0), param(1)))
        }
    } else if (states.size == 3) {
        val state = methods("Legacy miniplayer playback state") {
            returns("V")
            params("I", "Ljava/lang/Runnable;")
            literals(*states)
        }.all.singleOrNull()?.method
        if (state != null) {
            val code = state.instructions
            for (index in code.indices.reversed()) {
                val call = code[index].methodRef ?: continue
                if (call.definingClass != state.owner || call.returnType != "V" ||
                    call.parameterTypes != listOf(DRAWABLE, "I")) continue
                val args = code[index].invokeRegisters ?: continue
                state.insertInstructions(index, buildInstructions {
                    invoke(Opcode.INVOKE_STATIC, PlayPauseIcons.miniplayerIcon.ref, listOf(args[1], args[2]))
                    moveResult(args[1], DRAWABLE)
                })
            }
        }
    }

    val closeId = resources.id("id", "modern_miniplayer_close")?.toLong()
    val close = runCatching { MiniplayerModernCloseButtonFingerprint.method }.getOrNull()
        ?: closeId?.let {
            methods("Legacy miniplayer close icon") {
                literals(it)
                calls { owner(DRAWABLE); name("setTint") }
            }.all.singleOrNull()?.method
        } ?: return
    val code = close.instructions
    val tint = code.indexOfLast { it.methodRef?.let { ref ->
        ref.definingClass == DRAWABLE && ref.name in listOf("setTint", "setTintMode")
    } == true }
    if (tint >= 0) {
        val icon = requireNotNull(code[tint].invokeRegisters).first()
        close.styleCloseIcon(tint, icon)
        return
    }
    val loader = code.indexOfLast { it.methodRef?.returnType == DRAWABLE }
    val result = code.getOrNull(loader + 1)
    if (loader >= 0 && result?.opcode == Opcode.MOVE_RESULT_OBJECT) {
        close.styleCloseIcon(loader + 2, requireNotNull(result.regA))
    }
}

private fun Method.styleCloseIcon(index: Int, register: Int) {
    insertInstructions(index, buildInstructions {
        invokeRange(Opcode.INVOKE_STATIC_RANGE, PlayerButtonIcons.miniplayerCloseIcon.ref, register, 1)
        moveResult(register, DRAWABLE)
    })
}
