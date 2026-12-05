/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.player.components

import app.morphe.extension.music.patches.player.bindings.MusicPlayerLightLike
import app.morphe.extension.music.patches.player.bindings.MusicPlayerLightTheme
import app.morphe.patches.music.utils.playservice.is_9_39_or_greater
import app.morphe.extension.music.patches.player.bindings.PlayerPatch
import app.morphe.patches.music.utils.playservice.is_8_12_or_greater
import app.morphe.patches.music.utils.playservice.is_8_51_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.resourceid.sharedResourceIdPatch
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.RunList
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.jumps
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.redirectTo
import app.reseam.patch.reserveLocal
import app.reseam.patch.dex.fieldRef

private const val WATCH = "Lcom/google/android/apps/youtube/music/watchpage/"
private const val PILL = "Lcom/google/android/apps/youtube/music/player/audiovideoswitcher/ui/AudioVideoSwitcherToggleView;"
private const val ARTWORK = "Lcom/google/android/apps/youtube/music/ui/image/AutoCropImageView;"
private const val DRAWABLE = "Landroid/graphics/drawable/Drawable;"
private const val TINT = "Landroid/content/res/ColorStateList;"
private const val BITMAP = "Landroid/graphics/Bitmap;"
private const val BACKDROP = $$"Lapp/morphe/extension/music/patches/player/MusicPlayerLightTheme$BackdropPainter;"

private val light = RunList<Unit>()
private val playerOptions = RunList<MethodTarget>()

internal fun enableMusicPlayerLightTheme() = light.add(Unit)
internal fun installPlayerBackdropOptions(painter: MethodTarget) = playerOptions.add(painter)

private fun MethodTarget.gradient() = point { opcode(Opcode.FILLED_NEW_ARRAY) }
    .next { opcode(Opcode.MOVE_RESULT_OBJECT) }.captureAs("colors", "[I")

internal val musicPlayerLightThemePatch = patch {
    dependsOn(sharedResourceIdPatch, versionCheckPatch)

    afterDependents {
        val options = playerOptions.values.singleOrNull()
        if (light.values.isEmpty() || !is_8_12_or_greater) {
            options?.gradient()?.after { capture("colors").assign(PlayerPatch.changePlayerBackgroundColor(capture("colors"))) }
            return@afterDependents
        }
        val painter = if (is_8_51_or_greater) {
            ModernPlayerBackgroundFingerprint
        } else {
            switchToggleColorFingerprint.point { opcode(Opcode.INVOKE_DIRECT) }.callee()
        }
        hookLightBackdrop(painter, options != null)
        hookArtwork()
        hookMiniplayerDefault(painter)
        hookLikeAnimation()
        hookControls(painter)
    }
}

private fun PatchRuntime.hookLightBackdrop(painter: MethodTarget, withOptions: Boolean) {
    val presenter = painter.method.classDef
    val presenterType = klass(presenter.descriptor)
    val constructor = presenterType.methods("Music player backdrop constructor") {
        name("<init>")
        custom { parameterTypes.firstOrNull()?.endsWith("WatchWhileLayout;") == true }
    }.all.single()
    val watchType = constructor.parameterTypes.first()
    val storedWatch = constructor.point { opcode(Opcode.IPUT_OBJECT); field { type(watchType) } }
    val watchField = checkNotNull(storedWatch.instruction.fieldRef)

    val code = painter.method.instructions
    val branch = painter.method.jumps(1)?.branch
    if (branch != null) {
        val paint = code[branch]
        val start = painter.point("Native Music backdrop paint") { where { this == paint } }
        painter.before {
            whenTrue(MusicPlayerLightTheme.refreshingArtwork(thisObject.field(watchField))) { jumpTo(start) }
        }
    }

    presenter.addInterface(BACKDROP)
    presenterType.addMethod("rvxRepaintArtwork", "(IIJ)V") {
        thisObject.call(painter, param(0), param(1), param(2))
        returnVoid()
    }
    storedWatch.after {
        MusicPlayerLightTheme.bindBackdrop(thisObject.field(watchField), thisObject.cast(BACKDROP))
    }
    painter.gradient().after {
        val colors = capture("colors")
        val watch = thisObject.field(watchField)
        if (withOptions) {
            val chosen = PlayerPatch.changePlayerBackgroundColor(colors)
            whenEqual(chosen, colors) {
                colors.assign(MusicPlayerLightTheme.paintBackdrop(chosen, watch, param(0), param(1), bool(false)))
            } otherwise {
                colors.assign(MusicPlayerLightTheme.paintBackdrop(chosen, watch, param(0), param(1), bool(true)))
            }
        } else {
            colors.assign(MusicPlayerLightTheme.paintBackdrop(colors, watch, param(0), param(1), bool(false)))
        }
    }

    painter.points { invokeVirtual { owner("Landroid/widget/ImageView;"); name("setImageTintList"); params(TINT) } }
        .forEach { redirectTo(MusicPlayerLightTheme.setPlayPauseTint) }
    painter.points { invokeVirtual { owner("Landroid/view/View;"); name("setBackground"); params(DRAWABLE) } }
        .forEach { redirectTo(MusicPlayerLightTheme.setPageBackground) }
}

private fun hookArtwork() {
    methods("Music player artwork binding") {
        returns("V")
        params(BITMAP)
        calls { owner(ARTWORK); name("setImageDrawable"); params(DRAWABLE) }
        calls { owner(ARTWORK); name("setImageBitmap"); params(BITMAP) }
    }.forEach {
        points { invokeVirtual { owner(ARTWORK); name("setImageDrawable"); params(DRAWABLE) } }.forEach {
            captureArgumentAs("artwork", 0).before { MusicPlayerLightTheme.bindArtwork(capture("artwork"), nullObject) }
        }
        points { invokeVirtual { owner(ARTWORK); name("setImageBitmap"); params(BITMAP) } }.forEach {
            captureArgumentAs("artwork", 0).captureArgumentAs("bitmap", 1).before {
                MusicPlayerLightTheme.bindArtwork(capture("artwork"), capture("bitmap"))
            }
        }
    }
}

private fun hookControls(painter: MethodTarget) {
    methods("Music player seek bar paint") {
        inClass(klass("${WATCH}MusicPlaybackControlsTimeBar;"))
        calls { owner("Landroid/graphics/Paint;"); name("setColor"); params("I") }
    }.points { invokeVirtual { owner("Landroid/graphics/Paint;"); name("setColor"); params("I") } }
        .forEach { redirectTo(MusicPlayerLightTheme.setSeekColor) }

    for (owner in audioVideoSwitchToggleFingerprint.all.map { it.owner }.distinct()) {
        klass(owner).methods("Music Song/Video pill alpha") {
            calls { owner(PILL); name("setAlpha"); params("F") }
        }.points { invokeVirtual { owner(PILL); name("setAlpha"); params("F") } }
            .forEach { redirectTo(MusicPlayerLightTheme.setPillAlpha) }
    }
    val pill = klass(PILL)
    pill.methods("Music playback pill image tint") {
        calls { owner("Landroid/widget/ImageView;"); name("setImageTintList"); params(TINT) }
    }.points { invokeVirtual { owner("Landroid/widget/ImageView;"); name("setImageTintList"); params(TINT) } }
        .forEach { redirectTo(MusicPlayerLightTheme.setPillImageTint) }
    pill.method("onLayout").points { invokeVirtual { owner(DRAWABLE); name("setBounds"); params("Landroid/graphics/Rect;") } }
        .forEach {
            val bounds = captureArgumentAs("selector", 0)
            val owner = method.reserveLocal("musicLightPillOwner", PILL)
            method.before { local(owner).assign(thisObject) }
            bounds.before { MusicPlayerLightTheme.bindPillSelector(local(owner), capture("selector")) }
        }
    if (is_9_39_or_greater) {
        val colors = pill.methods("Music pill paint animation") {
            returns("V")
            params()
            calls { params("I", "J"); returns("V") }
        }.points { invokeVirtual { params("I", "J"); returns("V") } }.all
        if (colors.size == 2 && colors[0].method.descriptor == colors[1].method.descriptor) {
            for ((index, point) in colors.sortedBy { it.index }.withIndex()) {
                val paint = if (index == 0) MusicPlayerLightTheme.pillFaceColor else MusicPlayerLightTheme.pillSelectionColor
                point.captureArgumentAs("color", 1).before { capture("color").assign(paint(thisObject, capture("color"))) }
            }
        }
    }
    klass(painter.method.classDef.descriptor).methods("Music light player title chevron") {
        returns("V")
        params()
        calls { name("setCompoundDrawablesRelativeWithIntrinsicBounds"); params("I", "I", "I", "I") }
    }.points { invokeVirtual { owner(DRAWABLE); name("setTint"); params("I") } }
        .forEach { redirectTo(MusicPlayerLightTheme.setTitleChevronTint) }
}

private fun PatchRuntime.hookMiniplayerDefault(painter: MethodTarget) {
    val presenter = painter.method.classDef
    val owner = presenter.descriptor
    val stockFields = presenter.methods.asSequence().filter { it.proto == "()V" }.mapNotNull { method ->
        val index = method.indexOfFirstInstruction {
            val args = invokeRegisters
            opcode == Opcode.INVOKE_DIRECT && methodRef == painter.ref && args != null && args[1] == args[2]
        } ?: return@mapNotNull null
        val color = method.instructions[index].invokeRegisters?.get(1)
        method.instructions.take(index).lastOrNull { it.opcode == Opcode.IGET && it.regA == color }?.fieldRef
    }.distinct().toList()
    val stock = stockFields.singleOrNull() ?: return
    val constructor = klass(owner).methods("Music miniplayer initial color") {
        name("<init>")
        accesses { owner(stock.definingClass); name(stock.name); type("I") }
    }.all.singleOrNull() ?: return
    val write = constructor.point { opcode(Opcode.IPUT); field { owner(stock.definingClass); name(stock.name) } }
    write.captureArgumentAs("color", 1, "I").before {
        capture("color").assign(MusicPlayerLightTheme.miniplayerDefault(capture("color")))
    }
    if (!is_9_39_or_greater) return
    val gradient = "Landroid/graphics/drawable/GradientDrawable;"
    val tail = constructor.method.instructions.drop(write.index + 1)
    val face = tail.firstNotNullOfOrNull { insn ->
        insn.fieldRef?.takeIf { insn.opcode == Opcode.IPUT_OBJECT && it.fieldType == gradient && it.definingClass == owner }
    } ?: return
    val animators = tail.mapNotNull { it.methodRef }.filter {
        it.name == "<init>" && it.parameterTypes == listOf(owner)
    }.map { it.definingClass }.distinct()
    for (animator in animators) {
        klass(animator).methods("Music floating miniplayer face animator") {
            params("I")
            returns("V")
            accesses { owner(face.definingClass); name(face.name); type(gradient) }
        }.points { invokeVirtual { owner(gradient); name("setColor"); params("I") } }.forEach {
            redirectTo(MusicPlayerLightTheme.setFloatingMiniplayerColor)
        }
    }
}

private fun PatchRuntime.hookLikeAnimation() {
    val lottie = "Lcom/airbnb/lottie/LottieAnimationView;"
    val tree = "Lcom/facebook/litho/ComponentTree;"
    val text = "Ljava/lang/String;"
    val sites = methods("Music Like Lottie URL binder") {
        flags(AccessFlags.PROTECTED or AccessFlags.FINAL)
        returns("V")
        paramCount(3)
        calls { owner(lottie); name("getTag"); params("I") }
        custom { parameterTypes.all { it.startsWith('L') } && containsLiteral(
            app.morphe.patches.music.utils.resourceid.elementsLottieAnimationViewTagId,
        ) }
    }.all
    val method = sites.singleOrNull() ?: return
    val nativeType = method.parameterTypes[0]
    val componentTree = bytecode.findClass(nativeType)?.instanceFields?.singleOrNull {
        it.fieldType == tree && it.accessFlags.toInt() and AccessFlags.PUBLIC != 0
    }?.ref ?: return
    val root = bytecode.findClass(tree)?.methods?.singleOrNull { it.name == "getLithoView" && it.parameterTypes.isEmpty() }
        ?: return
    val context = method.reserveLocal("musicLightLikeContext", nativeType)
    method.before { local(context).assign(param(0)) }
    method.point { invokeVirtual { owner(lottie); name("getTag"); params("I") } }
        .previous { invokeInterface { params(); returns(text) } }
        .next { resultOf(text) }.captureAs("url").after {
            val owner = local(context).field(componentTree)
            whenNotNull(owner) {
                val view = owner.callVirtual(tree, root.name, root.proto)
                val url = capture("url")
                url.assign(MusicPlayerLightLike.selectAnimation(view, url))
            }
        }
}
