/*
 * Copyright 2026 Morphe.
 * Copyright (C) 2026 lavinhoque33
 * https://github.com/MorpheApp/morphe-patches/pull/5137
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.video.effects

import app.morphe.extension.music.patches.bindings.VideoEffectMenuPatch
import app.morphe.extension.music.settings.VideoSettings
import app.morphe.extension.youtube.settings.VideoEffectsSettings
import app.morphe.extension.youtube.settings.preference.bindings.VideoEffectCustomEffectsDialog
import app.morphe.extension.youtube.settings.preference.bindings.VideoEffectListDialog
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.playservice.is_9_15_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.video.information.videoIdHook
import app.morphe.patches.music.video.information.videoInformationPatch
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.misc.fix.proto.findProtoByteArrayParser
import app.morphe.patches.shared.misc.fix.proto.fixProtoLibraryPatch
import app.morphe.patches.shared.misc.videoeffects.addVideoEffectsHooks
import app.reseam.patch.MethodTarget
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.points
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onSummary
import app.reseam.patch.types.FieldRef

private const val LIST = "Ljava/util/List;"
private const val VIEW = "Landroid/view/View;"

private val rows = SettingsRows()

@Suppress("unused")
val videoEffectsPatch = patch(MusicPatchStrings.videoEffects) {
    description(MusicPatchStrings.videoEffectsDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(sharedExtensionPatch, versionCheckPatch, videoInformationPatch, fixProtoLibraryPatch)
    settings(musicSettings) { rows.sections() }

    execute {
        if (!is_9_15_or_greater) {
            return@execute log.warn("Video effects: this patch needs YouTube Music 9.15 or newer. Skipping it.")
        }

        val menu = try {
            findPlayerMenuHooks()
        } catch (missing: MissingMenuPart) {
            return@execute log.warn("Video effects: the player menu has no ${missing.message}. Skipping it.")
        }
        val missingRenderer = addVideoEffectsHooks(::videoIdHook)
        if (missingRenderer != null) {
            return@execute log.warn("Video effects: the video renderer has no $missingRenderer. Skipping it.")
        }
        menu.install()
        resources.copyResources("shared/videoeffects", "drawable", "morphe_ic_video_effect_delete.xml")

        rows.show(CategoryType.VIDEO, VideoEffectsSettings.videoEffectDialog)
        rows.show(CategoryType.VIDEO, VideoEffectsSettings.videoEffectsCustomEditor)
        rows.show(CategoryType.VIDEO, VideoSettings.videoEffectMenu)
        rows.store(VideoEffectsSettings.videoEffect, VideoEffectsSettings.videoEffectsCustom)
        onAction(VideoEffectsSettings.videoEffectDialog) { VideoEffectListDialog.show(activity) }
        onSummary(VideoEffectsSettings.videoEffectDialog) { returnValue(VideoEffectListDialog.summary()) }
        onAction(VideoEffectsSettings.videoEffectsCustomEditor) { VideoEffectCustomEffectsDialog.show(activity) }
    }
}

private class MissingMenuPart(part: String) : Exception(part)

private fun <T : Any> T?.orMissing(part: String): T = this ?: throw MissingMenuPart(part)

private class PlayerMenuHooks(
    val items: MethodTarget,
    val itemDefault: FieldRef,
    val parser: MethodTarget,
    val click: MethodTarget,
    val clickItem: FieldRef,
) {
    fun install() {
        val addItem = klass(items.owner).addMethod(
            "patch_addVideoEffectMenuItem", "($LIST)$LIST", AccessFlags.PRIVATE or AccessFlags.STATIC,
        ) {
            val bytes = VideoEffectMenuPatch.getVideoEffectMenuItem(param(0))
            whenNotNull(bytes) {
                val item = call(parser, staticField(itemDefault).cast(parser.parameterTypes[0]), bytes)
                returnValue(VideoEffectMenuPatch.addVideoEffectMenuItem(param(0), item))
            }
            returnValue(param(0))
        }
        items.after { result.assign(call(addItem, result)) }
        // There is no native command; the stock handler still closes the menu.
        click.before { VideoEffectMenuPatch.onMenuItemClick(thisObject.field(clickItem)) }
    }
}

/** Resolves every menu hook before the renderer or menu changes. */
private fun findPlayerMenuHooks(): PlayerMenuHooks {
    val items = methods("Music player menu app items") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns(LIST)
        paramCount(2)
        param(1, "Z")
        calls { name("isEmpty"); params(); returns("Z") }
        opcode(Opcode.INSTANCE_OF)
        custom { parameterTypes[0].startsWith("L") }
    }.all.mapNotNull { candidate ->
        if (candidate.method.instructions.none { it.opcode == Opcode.RETURN_OBJECT }) return@mapNotNull null
        candidate.itemType()?.let { candidate to it }
    }.singleOrNull().orMissing("app items method")
    val (appItems, itemType) = items
    val itemDefault = klass(itemType).methods("Music menu item initializer") {
        name("<clinit>")
    }.all.singleOrNull()?.points("Menu item default instance") {
        opcode(Opcode.SPUT_OBJECT)
        field { owner(itemType); type(itemType) }
    }?.all?.firstOrNull()?.instruction?.fieldRef.orMissing("menu item default instance")

    val click = methods("Music menu item view") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("V")
        params()
        strings("toggleMenuItemMutations")
        accesses { type("Landroid/widget/FrameLayout;") }
    }.all.map { it.owner }.distinct().flatMap { owner ->
        klass(owner).methods("Music menu item click") {
            name("onClick")
            returns("V")
            params(VIEW)
            accesses { owner(owner); type(itemType) }
        }.all
    }.singleOrNull().orMissing("menu item click method")
    val clickItem = click.points("Clicked menu item read") {
        opcode(Opcode.IGET_OBJECT)
        field { owner(click.owner); type(itemType) }
    }.all.firstOrNull()?.instruction?.fieldRef.orMissing("clicked item field")

    val parser = findProtoByteArrayParser().orMissing("proto parser")
    return PlayerMenuHooks(appItems, itemDefault, parser, click, clickItem)
}

private fun MethodTarget.itemType(): String? {
    val code = method.instructions
    val emptyCheck = code.indexOfFirst { instruction ->
        instruction.methodRef?.let { it.name == "isEmpty" && it.parameterTypes.isEmpty() && it.returnType == "Z" }
            ?: false
    }
    var instanceOfCount = 0
    for (index in emptyCheck + 1 until code.size) {
        val instruction = code[index]
        if (instruction.opcode == Opcode.INSTANCE_OF) instanceOfCount++
        if (instanceOfCount >= 2 && instruction.opcode == Opcode.INVOKE_INTERFACE) {
            val call = instruction.methodRef ?: continue
            if (call.parameterTypes.isEmpty() && call.returnType.startsWith("L")) return call.returnType
        }
    }
    return null
}
