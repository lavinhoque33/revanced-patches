/*
 * Copyright (C) 2024-2026 anddea
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Original author(s):
 * - anddea (https://github.com/anddea)
 * - Francesco Marastoni (https://github.com/Francesco146)
 * - inotia00 (https://github.com/inotia00)
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-10-21.
 * Modified by lavinhoque33, 2026-12-03.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 *
 * ------------------------------------------------------------------------
 * GPLv3 Section 7 – Additional Terms & Attribution Requirements
 * ------------------------------------------------------------------------
 *
 * This file contains substantial original work by the author(s) listed above.
 *
 * In accordance with Section 7 of the GNU General Public License v3.0,
 * the following additional terms apply to this file:
 *
 * 1. Source Credit Preservation (Section 7(b)): This specific copyright notice
 *    and the list of original authors above must be preserved in any copy
 *    or derivative work. You may add your own copyright notice below it,
 *    but you may not remove the original one.
 *
 * 2. Origin & Modification Marking (Section 7(c)): Modified versions must be
 *    clearly marked as such (e.g., by adding a "Modified by" line or a new
 *    copyright notice) and must not be misrepresented as the original work.
 *
 * 3. Version Control Attribution (Section 7(b)): Any ports or substantial
 *    modifications must retain historical authorship credit in version control
 *    systems (e.g., Git), listing original author(s) appropriately and
 *    modifiers as committers or co-authors.
 *
 * 4. User Interface Attribution (Section 7(b)): Any works containing or
 *    derived from this material must maintain a visible credit or
 *    acknowledgment to the original author(s) within the application's
 *    user interface (e.g., in an "About" or "Credits" section).
 */

package app.morphe.patches.youtube.shorts.components

import app.morphe.patches.shared.addInMorpheOrder
import app.morphe.patches.shared.descendants
import app.morphe.patches.shared.morpheOrderPatch
import app.morphe.patches.youtube.utils.playservice.is_19_34_or_greater
import app.morphe.extension.youtube.settings.PlaylistsSettings
import app.morphe.extension.youtube.patches.components.bindings.ShortsButtonFilter
import app.morphe.extension.youtube.patches.components.bindings.ShortsCustomActionsFilter
import app.morphe.extension.youtube.patches.shorts.bindings.AnimationFeedbackPatch
import app.morphe.extension.youtube.patches.shorts.bindings.CustomActionsActions
import app.morphe.extension.youtube.patches.shorts.bindings.CustomActionsPatch
import app.morphe.extension.youtube.patches.shorts.bindings.ShortsMenuItemPatch
import app.morphe.extension.youtube.patches.shorts.bindings.ShortsPatch
import app.morphe.extension.youtube.patches.shorts.bindings.ShortsRepeatStatePatch
import app.morphe.extension.youtube.patches.utils.bindings.ReturnYouTubeChannelNamePatch
import app.morphe.extension.youtube.patches.voiceovertranslation.bindings.VoiceOverTranslationPatch
import app.morphe.patches.shared.ANYWHERE
import app.morphe.patches.shared.bundledResource
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.insertLiteralOverride
import app.morphe.patches.shared.litho.addLithoFilter
import app.morphe.patches.shared.mainactivity.injectOnCreateMethodCall
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.morphe.patches.shared.misc.fix.proto.fixProtoLibraryPatch
import app.morphe.patches.shared.textcomponent.hookSpannableString
import app.morphe.patches.shared.textcomponent.textComponentPatch
import app.morphe.patches.youtube.layout.dimming.shortsDimmingPatch
import app.morphe.patches.youtube.player.fullscreen.openVideosFullscreenHookPatch
import app.morphe.patches.youtube.player.overlaybuttons.geminiButton
import app.morphe.patches.youtube.utils.bottomSheetMenuItemBuilderFingerprint
import app.morphe.patches.youtube.utils.indexOfSpannedCharSequenceInstruction
import app.morphe.patches.youtube.general.downloads.videoFlyoutMenuHookPatch
import app.morphe.patches.youtube.utils.commandrouter.commandRouterHookPatch
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.engagement.engagementPanelHookPatch
import app.morphe.patches.youtube.utils.extension.Constants.COMPONENTS_PATH
import app.morphe.patches.youtube.utils.litho.lithoFilterPatch
import app.morphe.patches.youtube.utils.fix.litho.lithoLayoutPatch
import app.morphe.patches.youtube.utils.lottie.LOTTIE_ANIMATION_VIEW_CLASS_DESCRIPTOR
import app.morphe.patches.youtube.utils.lottie.lottieAnimationViewHookPatch
import app.morphe.patches.youtube.utils.mainactivity.mainActivityResolvePatch
import app.morphe.patches.youtube.utils.navigation.addBottomBarContainerHook
import app.morphe.patches.youtube.utils.navigation.navigationBarHookPatch
import app.morphe.patches.youtube.utils.patch.PatchList.SHORTS_COMPONENTS
import app.morphe.patches.youtube.utils.playertype.playerTypeHookPatch
import app.morphe.patches.youtube.utils.playservice.*
import app.morphe.patches.youtube.utils.resourceid.*
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.utils.toolbar.hookToolBar
import app.morphe.patches.youtube.utils.toolbar.toolBarHookPatch
import app.morphe.patches.youtube.video.information.hookShortsVideoInformation
import app.morphe.patches.youtube.video.information.videoInformationPatch
import app.morphe.patches.youtube.video.playbackstart.ModernShortsPlaybackStartIntentFingerprint
import app.morphe.patches.youtube.video.playbackstart.playbackStartDescriptorPatch
import app.morphe.patches.youtube.video.playbackstart.playbackStartVideoIdReference
import app.morphe.patches.youtube.video.playbackstart.shortsPlaybackStartIntentFingerprint
import app.morphe.patches.youtube.video.videoid.hookPlayerResponseVideoId
import app.morphe.patches.youtube.video.videoid.videoIdPatch
import app.reseam.patch.ClassTarget
import app.reseam.patch.ExtMethod
import app.reseam.patch.PatchRuntime
import app.reseam.patch.FieldTarget
import app.reseam.patch.MethodTarget
import app.reseam.patch.PointMatch
import app.reseam.patch.XmlElement
import app.reseam.patch.after
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.field
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.resourceRef
import app.reseam.patch.types.Instruction

private fun MethodTarget.feedbackViewField(literal: Long) = point { literal(literal) }.next {
    opcode(Opcode.IPUT_OBJECT)
    field { owner(this@feedbackViewField.owner) }
}.field("feedback view field $literal")

private fun Instruction.referencesLottieAnimationView() =
    typeRef == LOTTIE_ANIMATION_VIEW_CLASS_DESCRIPTOR ||
            methodRef?.parameterTypes?.contains(LOTTIE_ANIMATION_VIEW_CLASS_DESCRIPTOR) == true

private fun FieldTarget.isReadBy(instruction: Instruction) =
    instruction.opcode == Opcode.IGET_OBJECT && instruction.fieldRef?.let {
        it.definingClass == owner && it.name == name && it.fieldType == type
    } == true

/** The method of the feedback class that plays only the animation of [feedbackViewField]. */
private fun shortsPlaybackStateMethod(feedbackClass: ClassTarget, feedbackViewFields: List<FieldTarget>, feedbackViewField: FieldTarget) =
    feedbackClass.methods("Shorts feedback method of $feedbackViewField") {
        returns("V")
        params()
        custom {
            instructions.any { feedbackViewField.isReadBy(it) } &&
                    instructions.count { instruction -> feedbackViewFields.any { it.isReadBy(instruction) } } == 1 &&
                    instructions.any { it.referencesLottieAnimationView() }
        }
    }.single()

/** Whether the Shorts play and pause feedback views are hooked, so their background can be changed. */
private var isPlayPauseFeedbackHooked = false

private const val FEEDBACK_BINDING_MAX_DISTANCE = 4
private const val FEEDBACK_RESOURCE_DIRECTORY = "youtube/shorts/feedback"

/** Must match PlayPauseFeedbackBackground.STOCK_OPACITY and OPACITY_STEP. */
private const val FEEDBACK_STOCK_BACKGROUND_OPACITY = 60
private const val FEEDBACK_OPACITY_STEP = 5

/**
 * Calls the extension with every Shorts feedback view that the class of [reelFeedbackFingerprint] binds
 * from the resource [literal]. Newer versions bind the views again after inflating a stub,
 * so more than one method can bind them.
 *
 * @return Whether at least one binding was hooked.
 */
private fun hookFeedbackViewBindings(literal: Long, hook: ExtMethod): Boolean {
    var hookCount = 0

    klass(reelFeedbackFingerprint.owner).classDef.methods.forEach { method ->
        val code = method.instructions
        // In reverse order to keep the indices of the other bindings of this method valid.
        code.indices.filter { code[it].literal == literal }.reversed().forEach literalLoop@{ literalIndex ->
            // The binding is: const, findViewById, move-result-object, check-cast LottieAnimationView.
            val findViewIndex = (literalIndex + 1 until code.size)
                .firstOrNull { code[it].methodRef?.name == "findViewById" } ?: return@literalLoop
            val cast = code.getOrNull(findViewIndex + 2)
            if (findViewIndex - literalIndex > FEEDBACK_BINDING_MAX_DISTANCE ||
                cast?.opcode != Opcode.CHECK_CAST || cast.typeRef != LOTTIE_ANIMATION_VIEW_CLASS_DESCRIPTOR
            ) {
                return@literalLoop
            }

            val view = cast.regA ?: return@literalLoop
            method.insertInstructions(
                findViewIndex + 3,
                buildInstructions { invoke(Opcode.INVOKE_STATIC, hook.ref, listOf(view)) },
            )
            hookCount++
        }
    }

    return hookCount > 0
}

/**
 * Adds a copy of the stock Shorts play and pause feedback animation for each background opacity
 * that can be selected, except for the stock opacity.
 * The names must match PlayPauseFeedbackBackground.getRawName().
 */
private fun PatchRuntime.addPlayPauseFeedbackOpacityVariants() {
    listOf("pause_tap_feedback", "play_tap_feedback").forEach { feedback ->
        val template = bundledResource(FEEDBACK_RESOURCE_DIRECTORY, "template/$feedback.json.tpl").decodeToString()

        for (opacity in 0..100 step FEEDBACK_OPACITY_STEP) {
            if (opacity == FEEDBACK_STOCK_BACKGROUND_OPACITY) continue

            val name = "${feedback}_opacity_${opacity.toString().padStart(3, '0')}"
            resources.addFile(
                "raw",
                name,
                "res/raw/$name.json",
                template.replace("BACKGROUND_OPACITY", opacity.toString()).encodeToByteArray(),
            )
        }
    }
}

/** Replaces the stub of the Shorts speed education so the extension can leave it out. */
private fun hookShortsSpeedEducation(): Boolean {
    val stubId = getResourceId(ResourceType.ID, "reel_speedmaster_edu_stub")
    if (stubId == -1L) return false

    val stubType = "Landroid/view/ViewStub;"
    methods("Shorts speed education stub binding") {
        name("<init>")
        literals(stubId)
    }.all.forEach { target ->
        val method = target.method
        val code = method.instructions
        val literalIndex = code.indexOfFirst { it.literal == stubId }
        if (literalIndex < 0) return@forEach

        // The binding is: const, findViewById, move-result-object, check-cast ViewStub, iput-object.
        val find = code.getOrNull(literalIndex + 1)
        val result = code.getOrNull(literalIndex + 2)
        val cast = code.getOrNull(literalIndex + 3)
        val store = code.getOrNull(literalIndex + 4)
        val stubRegister = result?.regA ?: return@forEach
        val field = store?.fieldRef ?: return@forEach
        val isBinding = find?.methodRef?.let { it.name == "findViewById" && it.parameterTypes == listOf("I") } == true &&
            find.invokeRegisters?.getOrNull(1) == code[literalIndex].regA &&
            result.opcode == Opcode.MOVE_RESULT_OBJECT &&
            cast?.opcode == Opcode.CHECK_CAST && cast.typeRef == stubType && cast.regA == stubRegister &&
            store.opcode == Opcode.IPUT_OBJECT && store.regA == stubRegister &&
            field.fieldType == stubType && field.definingClass == method.owner
        if (!isBinding) return@forEach

        // Verify the UI accepts an absent stub. Both layout implementations go through this binding.
        val acceptsAbsentStub = klass(method.owner).classDef.methods.any { consumer ->
            consumer.returnType == "V" && consumer.parameterTypes == listOf("Z") &&
                consumer.instructions.windowed(3).any { (read, check, inflate) ->
                    read.opcode == Opcode.IGET_OBJECT && read.fieldRef == field &&
                        check.opcode == Opcode.IF_EQZ && check.regA == read.regA &&
                        inflate.methodRef?.descriptor == "$stubType->inflate()Landroid/view/View;" &&
                        inflate.invokeRegisters?.firstOrNull() == read.regA
                }
        }
        if (!acceptsAbsentStub) return@forEach

        method.insertInstructions(
            literalIndex + 4,
            buildInstructions {
                invokeRange(Opcode.INVOKE_STATIC_RANGE, ShortsPatch.getShortsSpeedEducationStub.ref, stubRegister, 1)
                moveResult(stubRegister, stubType)
            },
        )
        return true
    }

    return false
}

/**
 * Lets the extension hide rows of the Shorts three-dot menu.
 *
 * The menu rows come from the bottom sheet menu item builder. It reads the icon of a row and then its title,
 * and returns an absent row if the title is null. The extension is given the title and the icon type of the row.
 *
 * Nothing is changed and false is returned if the builder does not have the expected shape.
 */
private fun hookShortsMenuItemFilter(): Boolean {
    val builder = bottomSheetMenuItemBuilderFingerprint.method
    val code = builder.instructions
    val titleIndex = indexOfSpannedCharSequenceInstruction(builder)
    // The icon is read by the call just before the title call: invoke-static, move-result-object.
    if (titleIndex < 2 || code[titleIndex - 2].opcode != Opcode.INVOKE_STATIC ||
        code[titleIndex - 1].opcode != Opcode.MOVE_RESULT_OBJECT ||
        code[titleIndex + 1].opcode != Opcode.MOVE_RESULT_OBJECT
    ) {
        return false
    }

    val iconType = code[titleIndex - 2].methodRef?.returnType ?: return false
    val iconRegister = code[titleIndex - 1].regA ?: return false
    val titleRegister = code[titleIndex + 1].regA ?: return false
    if (iconRegister == titleRegister || iconRegister > 15 || titleRegister > 15) return false

    // The icon type number is the field that is read right before the icon type enum lookup.
    // Other int fields of the icon, such as its presence bit field, are read by a different instruction.
    val iconTypeFieldIndex = code.indices.firstOrNull { index ->
        val isIconIntField = code[index].opcode == Opcode.IGET &&
            code[index].fieldRef?.let { field -> field.definingClass == iconType && field.fieldType == "I" } == true
        isIconIntField && code.getOrNull(index + 1)?.opcode == Opcode.INVOKE_STATIC
    } ?: return false
    val iconTypeField = code[iconTypeFieldIndex].fieldRef ?: return false

    klass(iconType).apply {
        classDef.addInterface(ShortsMenuItemPatch.MenuIcon.descriptor)
        addMethod("patch_getIconType", "()I") { returnValue(thisObject.field(iconTypeField)) }
    }

    builder.insertInstructions(
        titleIndex + 2,
        buildInstructions {
            invoke(Opcode.INVOKE_STATIC, ShortsMenuItemPatch.hideMenuItem.ref, listOf(iconRegister, titleRegister))
            moveResult(titleRegister, "Ljava/lang/CharSequence;")
        },
    )
    return true
}

internal val shortsAnimationPatch = patch {
    dependsOn(
        lottieAnimationViewHookPatch,
        settingsPatch,
        versionCheckPatch
    )

    execute {
        reelFeedbackFingerprint.point { literal(reelFeedbackLike) }
            .next { checkCast(LOTTIE_ANIMATION_VIEW_CLASS_DESCRIPTOR) }
            .captureAs("view")
            .after { call(AnimationFeedbackPatch.setShortsLikeFeedback, capture("view")) }

        val playFeedbackViewField = reelFeedbackFingerprint.feedbackViewField(reelFeedbackPlay)
        val pauseFeedbackViewField = reelFeedbackFingerprint.feedbackViewField(reelFeedbackPause)
        val feedbackViewFields = listOf(
            playFeedbackViewField,
            pauseFeedbackViewField,
            reelFeedbackFingerprint.feedbackViewField(reelFeedbackLike),
        )
        val feedbackClass = classTarget("reelFeedbackFingerprint class") { reelFeedbackFingerprint.method.classDef }
        shortsPlaybackStateMethod(feedbackClass, feedbackViewFields, playFeedbackViewField)
            .before { VoiceOverTranslationPatch.onShortsPlaybackStarted() }
        shortsPlaybackStateMethod(feedbackClass, feedbackViewFields, pauseFeedbackViewField)
            .before { VoiceOverTranslationPatch.onShortsPlaybackPaused() }

        if (likeTapFeedbackCairo != -1L) {
            reelFeedbackFingerprint.points { literal(likeTapFeedbackCairo) }.all.firstOrNull()
                ?.captureAs("feedbackId", "I")
                ?.after { capture("feedbackId").assign(AnimationFeedbackPatch.getShortsLikeFeedbackId(capture("feedbackId"))) }
        }

        // Both are always tried, even if one of them fails.
        val isPauseHooked = hookFeedbackViewBindings(reelFeedbackPause, AnimationFeedbackPatch.setShortsPauseFeedback)
        val isPlayHooked = hookFeedbackViewBindings(reelFeedbackPlay, AnimationFeedbackPatch.setShortsPlayFeedback)
        isPlayPauseFeedbackHooked = isPauseHooked && isPlayHooked
        if (!isPlayPauseFeedbackHooked) {
            log.warn("Changing the Shorts Play & Pause button background is not supported on this YouTube version.")
        }

        resources.copyResources(
            "youtube/shorts/feedback",
            "raw",
            "like_tap_feedback_cairo.json",
            "like_tap_feedback_heart.json",
            "like_tap_feedback_heart_tint.json",
            "like_tap_feedback_hidden.json"
        )
        addPlayPauseFeedbackOpacityVariants()
    }
}

internal val shortsCustomActionsResourcesPatch = patch {
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(geminiButton)

    execute {
        resources.copyResources(
            "youtube/overlaybuttons/rounded",
            "drawable",
            "revanced_vot_bold_button_icon.xml",
            "revanced_vot_button_icon.xml",
        )
    }
}

private const val BOTTOM_SHEET_MENU_EMPTY = "Bottom Sheet Menu is empty. No menu items were supported."
private const val LIVE_HEADER_RENDERER_NULL = "Header renderer is null, header cannot be presented."
private const val RECYCLER_VIEW_TYPE = "Landroid/support/v7/widget/RecyclerView;"
private const val MAP_TYPE = "Ljava/util/Map;"

/** The static method that receives the sender map and builds the sheets of [sheetType]. */
private fun shortsSheetController(sheetType: String) = methods("shortsSheetControllerFingerprint") {
    returns("V")
    flags(AccessFlags.STATIC)
    calls { returns(sheetType) }
    custom { parameterTypes.count { it == MAP_TYPE } == 1 }
}.all.firstOrNull()

/**
 * Binds every sheet of [sheetType] to the sender of the menu that creates it, before either of the
 * renderer paths shows it. Returns false, without changing any code, when this version has no such site.
 */
private fun bindShortsSheetOrigin(sheetType: String): Boolean {
    val controller = shortsSheetController(sheetType) ?: return false
    val mapParameter = controller.parameterTypes.indexOf(MAP_TYPE)

    val factoryCalls = controller.points { invoke(Opcode.INVOKE_STATIC_RANGE) { returns(sheetType) } }.all
    val factoryResults = controller.points {
        invoke(Opcode.INVOKE_STATIC_RANGE) { returns(sheetType) }
        then { resultOf() }
    }.all
    if (factoryResults.isEmpty() || factoryResults.size != factoryCalls.size) {
        return false
    }

    factoryResults.forEach {
        it.captureAs("sheet").after {
            CustomActionsPatch.bindBottomSheetMenu(capture("sheet"), param(mapParameter))
        }
    }
    return true
}

internal val shortsCustomActionsPatch = patch {
    dependsOn(
        lithoFilterPatch,
        lithoLayoutPatch,
        playerTypeHookPatch,
        toolBarHookPatch,
        videoIdPatch,
        videoInformationPatch,
        versionCheckPatch,
        // Popup menus report their anchor, which tells the Shorts player menu from other menus.
        videoFlyoutMenuHookPatch,
    )

    execute {
        if (!is_18_34_or_greater) {
            return@execute
        }

        // region hook toolbar more button

        hookToolBar(CustomActionsPatch.setToolbarMenu)

        // toolbar in Shorts livestream
        // YouTube 21.39 inlined this into LiveHeaderController.t(Z)V; fall back to that fingerprint.
        val liveHeader = (liveHeaderElementsContainerFingerprint.all + liveHeaderElementsContainerFingerprint2139.all).first()
        val addElementsContainer = if (liveHeader.method.instructions.any { it.stringValue == LIVE_HEADER_RENDERER_NULL }) {
            liveHeader.point {
                string(LIVE_HEADER_RENDERER_NULL)
                then(within = ANYWHERE) { invoke { name("addView") } }
            }
        } else {
            liveHeader.point { invoke { name("addView") } }
        }
        addElementsContainer.captureArgumentAs("view", 1).after {
            CustomActionsPatch.onLiveHeaderElementsContainerCreate(capture("view"))
        }

        // endregion

        // region add litho filter

        hookPlayerResponseVideoId(ShortsCustomActionsFilter.newPlayerResponseVideoId)
        hookShortsVideoInformation(ShortsCustomActionsFilter.newShortsVideoStarted)

        addLithoFilter(SHORTS_PLAYER_FLYOUT_MENU_FILTER_CLASS_DESCRIPTOR)

        // endregion

        shortsDownloadTargetBound = is_21_04_or_greater && hookShortsDownloadTarget()
        if (is_21_04_or_greater && !shortsDownloadTargetBound) {
            log.warn("Could not bind the active Shorts reel for downloads on this YouTube version.")
        }

        if (!is_19_02_or_greater) {
            return@execute
        }

        // region hook flyout menu

        val builder = bottomSheetMenuListBuilderFingerprint
        val bottomSheetMenuClass = builder.owner
        if (!bindShortsSheetOrigin(bottomSheetMenuClass)) {
            log.warn("Could not identify the sender of Shorts custom-action sheets on this YouTube version.")
            return@execute
        }
        val addToList = builder.point { invokeVirtual { name("add") } }
        val addReference = addToList.instruction.methodRef!!
        val listField = addToList.writer(0).field("bottom sheet menu list field")
        val optionalType = addToList.previous { invokeVirtual { returns("Ljava/lang/Object;") } }.instruction.methodRef!!.definingClass
        val bottomSheetMenuObject = builder.point {
            invoke(Opcode.INVOKE_STATIC_RANGE) { returns("V") }
            where { methodRef?.parameterTypes?.getOrNull(1) == "Ljava/lang/Object;" }
        }.instruction.methodRef!!.parameterTypes[0]
        val itemBuilder = builder.point {
            invokeVirtual { params(bottomSheetMenuObject); returns(optionalType) }
        }.instruction.methodRef!!

        // The modern renderer takes a separate path for menu items with this flag.
        // Pass the flag along so the extension can retain a normal item as its template.
        // The flag is combined into the result with or-int/2addr: the masked 0x1000 bit before
        // YouTube 21.39, and the result of an if-ne on the item type since.
        builder.point { checkCast(bottomSheetMenuObject) }
            .captureAs("menuObject")
            .next { opcode(Opcode.OR_INT_2ADDR) }
            .captureArgumentAs("elementTransformer", 1, "Z")
            .next {
                opcode(Opcode.IGET_OBJECT)
                field { owner(listField.owner); name(listField.name); type(listField.type) }
            }
            .captureArgumentAs("sheet", 0)
            .before {
                CustomActionsPatch.setFlyoutMenuObject(
                    capture("sheet"),
                    capture("menuObject"),
                    capture("elementTransformer"),
                )
            }

        builder.point { string(BOTTOM_SHEET_MENU_EMPTY) }
            .previous {
                opcode(Opcode.IGET_OBJECT)
                field { owner(listField.owner); name(listField.name); type(listField.type) }
            }
            .captureAs("menuList")
            .captureArgumentAs("menu", 0)
            .after { CustomActionsPatch.addFlyoutMenu(capture("menu"), capture("menuList")) }

        // The built item is changed after the app builds it from the menu object kept by setFlyoutMenuObject.
        val itemBuilderMethod = bottomSheetMenuItemBuilderFingerprint
        val runnableField = itemBuilderMethod.point {
            opcode(Opcode.IPUT_OBJECT)
            field { type("Ljava/lang/Runnable;") }
        }.field("runnableField")
        val iconField = itemBuilderMethod.point {
            opcode(Opcode.IPUT_OBJECT)
            field { type("Landroid/graphics/drawable/Drawable;") }
        }.field("iconField")
        val titleField = bytecode.findClass(iconField.owner)!!.fields.first { it.fieldType == "Ljava/lang/String;" }
            .let { field(iconField.owner, it.name, it.fieldType) }

        CustomActionsActions.addFlyoutMenu.implement {
            val item = param(0).cast(bottomSheetMenuClass)
                .callVirtual(bottomSheetMenuClass, itemBuilder.name, itemBuilder.proto, param(2).cast(bottomSheetMenuObject))
            whenTrue(item.callVirtual(optionalType, "isPresent", "()Z")) {
                val menuItem = item.callVirtual(optionalType, "get", "()Ljava/lang/Object;").cast(runnableField.owner)
                menuItem.set(titleField, param(3))
                menuItem.set(iconField, param(4))
                menuItem.set(runnableField, param(5))
                param(1).cast(listField.type).callVirtual(addReference.definingClass, addReference.name, addReference.proto, menuItem)
            }
            returnVoid()
        }

        if (is_19_11_or_greater) {
            // The type of the Shorts flyout menu is RecyclerView; it is created while the sheet builds its list.
            val menuListRead = builder.point { string(BOTTOM_SHEET_MENU_EMPTY) }.previous {
                opcode(Opcode.IGET_OBJECT)
                field { owner(listField.owner); name(listField.name); type(listField.type) }
            }.index
            val recyclerViewInit = builder.points {
                invokeDirect { owner(RECYCLER_VIEW_TYPE); name("<init>") }
            }.all.firstOrNull { it.index > menuListRead }

            if (recyclerViewInit == null) {
                log.warn("Could not find the Shorts flyout menu list view on this YouTube version.")
            } else {
                recyclerViewInit.captureArgumentAs("recyclerView", 0).after {
                    CustomActionsPatch.onFlyoutMenuCreate(thisObject, capture("recyclerView"))
                }
            }
        } else {
            // The type of the Shorts flyout menu is ListView.
            val dismiss = bottomSheetMenuDismissFingerprint.point {
                invoke { name("dismiss"); returns("V"); params() }
            }.instruction.methodRef!!

            bottomSheetMenuItemClickFingerprint.before {
                whenTrue(CustomActionsPatch.onBottomSheetMenuItemClick(thisObject, param(0), param(1))) {
                    thisObject.callVirtual(dismiss.definingClass, dismiss.name, dismiss.proto)
                    returnVoid()
                }
            }
        }

        // endregion

    }
}

private val shortsNavigationBarMethods = methods("shortsNavigationBarMethods") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    params("Landroid/view/View;", "Landroid/os/Bundle;")
    strings("r_pfvc")
    literals(bottomBarContainer)
}

private fun MethodTarget.readsBottomBarContainerHeight() = points("Shorts navigation bar height read") {
    literal(bottomBarContainer)
    then(within = ANYWHERE) { invoke { name("getHeight") } }
}.all.isNotEmpty()

/** The methods of the class of [container] that read the height of the bottom bar container, in 21.49+. */
private fun shortsNavigationBarHeightGetters(container: MethodTarget) =
    klass(container.owner).methods("Shorts navigation bar height getters") {
        returns("I")
        params()
        literals(bottomBarContainer)
        calls { name("getHeight") }
    }.all

internal val shortsNavigationBarPatch = patch {
    dependsOn(
        navigationBarHookPatch,
        playerTypeHookPatch,
    )

    execute {
        val heightReaders = shortsNavigationBarMethods.all.flatMap { container ->
            // 21.49+ reads the height of the bottom bar container in a separate method.
            if (container.readsBottomBarContainerHeight()) {
                listOf(container)
            } else {
                shortsNavigationBarHeightGetters(container)
            }
        }
        check(heightReaders.isNotEmpty()) { "shortsNavigationBarPatch failed" }
        heightReaders.forEach {
            it.point { literal(bottomBarContainer) }
                .next { invoke { name("getHeight") } }
                .next { resultOf() }
                .captureAs("height")
                .after { capture("height").assign(ShortsPatch.setNavigationBarHeight(capture("height"))) }
        }

        addBottomBarContainerHook(ShortsPatch.setNavigationBar)
    }
}

/** The calls that look the loop behavior enum up from an ordinal value or an earlier object. */
private fun reelLoopBehaviorLookups(reelEnumClass: String) = ReelPlaybackRepeatFingerprint.points {
    if (is_21_25_or_greater) {
        invoke { returns(reelEnumClass); paramCount(2) }
        where { methodRef?.parameterTypes?.all { it.startsWith("L") } == true }
    } else if (is_21_10_or_greater) {
        invoke { returns(reelEnumClass); paramCount(1) }
        where { methodRef?.parameterTypes?.all { it.startsWith("L") } == true }
    } else {
        invoke { owner(reelEnumClass); returns(reelEnumClass); params("I") }
    }
    then { resultOf() }
}

internal val shortsAutoplayPatch = patch {
    dependsOn(
        engagementPanelHookPatch,
        settingsPatch,
        versionCheckPatch,
    )

    compatibleWith(COMPATIBILITY_YOUTUBE)

    execute {
        if (!is_20_16_or_greater) return@execute

        // Main activity is used to check if app is in pip mode.
        addInMorpheOrder(YouTubeActivityOnCreateFingerprint, ShortsRepeatStatePatch.setMainActivity) { YouTubeActivityOnCreateFingerprint.before { ShortsRepeatStatePatch.setMainActivity(thisObject) } }

        val reelEnumClass = ReelEnumConstructorFingerprint.owner

        ReelEnumConstructorFingerprintMatch4.before {
            // Pass the first enum value to extension.
            // Any enum value of this type will work.
            ShortsRepeatStatePatch.setYTShortsRepeatEnum(staticField(field(reelEnumClass, "a", reelEnumClass)))
        }

        // As of YouTube 20.09, Google has removed the code for 'Autoplay' and 'Pause' from this method.
        // Manually restore the removed 'Autoplay' code after the first lookup.
        // Variable names are only a rough guess of what these methods do.
        val restoreAutoplay = !is_21_17_or_greater
        val userAction = if (restoreAutoplay) ReelPlaybackFingerprintMatch1.instruction.methodRef!! else null
        val reelSequenceController = if (restoreAutoplay) ReelPlaybackFingerprintMatch2.instruction.methodRef!! else null
        val reelSequenceControllerField = reelSequenceController?.let { controller ->
            ReelPlaybackRepeatFingerprint.point {
                opcode(Opcode.IGET_OBJECT)
                field { owner(ReelPlaybackRepeatFingerprint.owner); type(controller.definingClass) }
            }.field("reelSequenceControllerField")
        }

        // The behavior enums are looked up from an ordinal value to an enum type.
        reelLoopBehaviorLookups(reelEnumClass).all.forEachIndexed { index, lookup ->
            lookup.captureAs("behavior").after {
                val behavior = capture("behavior")
                behavior.assign(ShortsRepeatStatePatch.changeShortsRepeatBehavior(behavior).cast(reelEnumClass))
                if (index == 0 && userAction != null && reelSequenceController != null && reelSequenceControllerField != null) {
                    whenTrue(ShortsRepeatStatePatch.isAutoPlay(behavior)) {
                        val arguments = userAction.parameterTypes.mapIndexed { argument, type ->
                            when {
                                argument == 0 -> int(3)
                                type.startsWith("L") || type.startsWith("[") -> nullObject
                                else -> int(0)
                            }
                        }.toTypedArray()
                        val action = newInstance(userAction.definingClass, userAction.proto, *arguments)
                        thisObject.field(reelSequenceControllerField).callVirtual(
                            reelSequenceController.definingClass, reelSequenceController.name, reelSequenceController.proto, action,
                        )
                        // Autoplay was performed.
                        returnVoid()
                    }
                }
            }
        }
    }
}

internal val shortsRepeatPatch = patch {
    dependsOn(
        mainActivityResolvePatch,
        versionCheckPatch,
    )

    execute {
        if (is_20_16_or_greater) return@execute

        injectOnCreateMethodCall(ShortsRepeatStatePatch.setMainActivity)

        val enumMethod = reelEnumStaticFingerprint
        val enumClass = enumMethod.owner

        reelEnumConstructorFingerprint.points {
            opcode(Opcode.SPUT_OBJECT)
            field { type(enumClass) }
        }.forEach {
            val behaviorField = field()
            after { ShortsRepeatStatePatch.setYTShortsRepeatEnumLegacy(staticField(behaviorField)) }
        }

        reelPlaybackRepeatFingerprint.points {
            calls(enumMethod)
            then { resultOf() }
        }.forEach {
            captureAs("behavior").after {
                capture("behavior").assign(ShortsRepeatStatePatch.changeShortsRepeatBehavior(capture("behavior")).cast(enumClass))
            }
        }

        if (is_19_34_or_greater) {
            shortsHUDFeatureFingerprint.point { literal(SHORTS_HUD_FEATURE_FLAG) }.insertLiteralOverride(false)
        }
    }
}


internal val shortsTimeStampPatch = patch {
    dependsOn(versionCheckPatch)

    execute {

        if (!is_19_34_or_greater || is_20_18_or_greater) {
            return@execute
        }

        // region patch for enable time stamp

        listOf(
            Triple(shortsTimeStampPrimarySecondaryFingerprint, TIME_STAMP_PRIMARY_FEATURE_FLAG, ShortsPatch.enableShortsTimeStamp),
            Triple(shortsTimeStampPrimarySecondaryFingerprint, TIME_STAMP_SECONDARY_FEATURE_FLAG, ShortsPatch.enableShortsTimeStamp),
            Triple(shortsTimeStampTertiaryFingerprint, TIME_STAMP_TERTIARY_FEATURE_FLAG, ShortsPatch.enableShortsTimeStamp),
            Triple(shortsTimeStampQuaternaryFingerprint, TIME_STAMP_QUATERNARY_FEATURE_FLAG, ShortsPatch.enableShortsTimeStamp),
            Triple(shortsTimeStampClearDisplayFingerprint, TIME_STAMP_CLEAR_DISPLAY_FEATURE_FLAG, ShortsPatch.enableShortsTimeStampReverse),
            Triple(shortsClearModeFingerprint, CLEAR_MODE_FEATURE_FLAG, ShortsPatch.enableShortsClearMode),
        ).forEach { (fingerprint, literalValue, hook) ->
            fingerprint.point { literal(literalValue) }.insertLiteralOverride(hook)
        }

        shortsTimeStampPrimarySecondaryFingerprint.point { literal(TIME_STAMP_RELATIVE_INDEX_LITERAL) }
            .captureAs("relativeIndex", "I")
            .after { capture("relativeIndex").assign(ShortsPatch.enableShortsTimeStampIndex(capture("relativeIndex"))) }

        // endregion

        // Google hasn't finalized this feature, so the layout of the Shorts title and the Shorts timestamp overlap.
        // To fix the layout overlap issue, place the Shorts timestamp below the Shorts title.
        val footerContainer = resources.id("id", "reel_player_footer_container")
        resources.editXml("layout", "consumption_feed_player_overlay") {
            root.descendants()
                .filter { element -> element["android:id"]?.let(::resourceRef) == footerContainer }
                .forEach { it["yt:layout_constraintBottom_toTopOf"] = "@id/reel_vod_timestamps_container" }
        }
    }
}

internal val shortsToolBarPatch = patch {
    dependsOn(versionCheckPatch)

    execute {
        if (!is_20_40_or_greater) {
            shortsToolBarFingerprintMatch0.captureArgumentAs("visible", 1).before {
                capture("visible").assign(ShortsPatch.hideShortsToolBar(capture("visible")))
            }
        }
    }
}

private const val BUTTON_FILTER_CLASS_DESCRIPTOR =
    "$COMPONENTS_PATH/ShortsButtonFilter;"
private const val SHELF_FILTER_CLASS_DESCRIPTOR =
    "$COMPONENTS_PATH/ShortsShelfFilter;"
private const val RETURN_YOUTUBE_CHANNEL_NAME_FILTER_CLASS_DESCRIPTOR =
    "$COMPONENTS_PATH/ReturnYouTubeChannelNameFilterPatch;"
private const val SHORTS_PLAYER_FLYOUT_MENU_FILTER_CLASS_DESCRIPTOR =
    "$COMPONENTS_PATH/ShortsCustomActionsFilter;"

private val rows = SettingsRows()

@Suppress("unused")
val shortsComponentPatch = patch(SHORTS_COMPONENTS.title) {
    description(SHORTS_COMPONENTS.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(
        morpheOrderPatch,
        settingsPatch,
        fixProtoLibraryPatch,

        shortsCustomActionsResourcesPatch,

        shortsAnimationPatch,
        shortsAutoplayPatch,
        shortsCustomActionsPatch,
        shortsDimmingPatch,
        shortsNavigationBarPatch,
        shortsRepeatPatch,
        shortsTimeStampPatch,
        shortsToolBarPatch,

        commandRouterHookPatch,
        engagementPanelHookPatch,
        lithoFilterPatch,
        lithoLayoutPatch,
        navigationBarHookPatch,
        openVideosFullscreenHookPatch,
        playbackStartDescriptorPatch,
        playerTypeHookPatch,
        sharedResourceIdPatch,
        textComponentPatch,
        versionCheckPatch,
        videoInformationPatch,
    )

    settings(youtubeSettings) { rows.sections() }

    execute {
        // The non-litho buttons are hooked only before 20.18; shortsButtonFingerprint does not resolve on 21.39.
        fun hideButton(id: Long, hook: ExtMethod, reversed: Boolean) {
            if (is_20_18_or_greater) return
            val literal = shortsButtonFingerprint.point { literal(id) }
            val cast = if (reversed) literal.previous { opcode(Opcode.CHECK_CAST) } else literal.next { opcode(Opcode.CHECK_CAST) }
            cast.captureAs("button").after { call(hook, capture("button")) }
        }

        val settingArray = mutableListOf("SETTINGS: SHORTS_COMPONENTS")

        if (is_18_34_or_greater) {
            settingArray += "SETTINGS: SHORTS_CUSTOM_ACTIONS_SHARED"
            rows.show(
                PlaylistsSettings.shortsCustomActionsSpeedDialogType.copy(
                    default = if (is_19_34_or_greater) "CUSTOM_MODERN" else "CUSTOM_LEGACY"
                )
            )
            settingArray += "SETTINGS: SHORTS_CUSTOM_ACTIONS_TOOLBAR"
        }

        if (is_19_02_or_greater) {
            settingArray += "SETTINGS: SHORTS_CUSTOM_ACTIONS_FLYOUT_MENU"
        }

        if (is_19_34_or_greater) {
            settingArray += "SETTINGS: SHORTS_REPEAT_STATE_BACKGROUND"
        }

        if (is_19_34_or_greater && !is_20_18_or_greater) {
            settingArray += "SETTINGS: SHORTS_TIME_STAMP"
        }

        if (isPlayPauseFeedbackHooked) {
            settingArray += "SETTINGS: SHORTS_PLAY_PAUSE_BUTTON_BACKGROUND"
        }

        if (!is_20_40_or_greater) settingArray += "SETTINGS: SHORTS_HIDE_TOOLBAR"

        if (is_21_39_or_greater && hookShortsSpeedEducation()) {
            settingArray += "SETTINGS: HIDE_SHORTS_SPEED_EDUCATION"
        } else {
            log.warn("Hiding the Shorts 2× tutorial is not supported on this YouTube version.")
        }

        if (hookShortsMenuItemFilter()) {
            settingArray += "SETTINGS: SHORTS_MENU_ITEMS"
        } else {
            log.warn("Hiding Shorts menu items is not supported on this YouTube version.")
        }

        val railButtons = hookShortsRailButtons()
        if (railButtons.clearScreen) settingArray += "SETTINGS: SHORTS_CLEAR_SCREEN_BUTTON"
        if (railButtons.download) settingArray += "SETTINGS: SHORTS_DOWNLOAD_BUTTON"
        if (railButtons.description) settingArray += "SETTINGS: SHORTS_DESCRIPTION_BUTTON"
        if (railButtons.quality) settingArray += "SETTINGS: SHORTS_QUALITY_BUTTON"

        // region patch for hide comments button (non-litho)

        hideButton(rightComment, ShortsPatch.hideShortsCommentsButton, false)

        // endregion

        // region patch for hide like button (non-litho)

        if (!is_20_18_or_greater) {
            val likeIcon = shortsButtonFingerprint.point { literal(reelRightLikeIcon) }
            val afterLikeButton = likeIcon.next { opcode(Opcode.CONST_CLASS) }
                .next { opcode(Opcode.INVOKE_STATIC) }
                .next { where { true } }
            likeIcon.after { whenTrue(ShortsPatch.hideShortsLikeButton()) { jumpTo(afterLikeButton) } }
        }

        // endregion

        // region patch for hide sound button

        if (!is_21_05_or_greater && shortsPivotLegacyFingerprint.all.isEmpty()) {
            check(reelPlayerRightPivotV2Size != -1L) { "ReelPlayerRightPivotV2Size is not found" }
            // Invoke Sound button dimen into extension.
            methods("reelPlayerRightPivotV2Size users") { literals(reelPlayerRightPivotV2Size) }.points {
                opcode(Opcode.CONST)
                literal(reelPlayerRightPivotV2Size)
            }.forEach {
                captureAs("dimen", "I").after {
                    capture("dimen").assign(ShortsPatch.getShortsSoundButtonDimenId(capture("dimen")))
                }
            }
        }

        // endregion

        // region patch for hide remix button (non-litho)

        hideButton(reelDynRemix, ShortsPatch.hideShortsRemixButton, true)

        // endregion

        // region patch for hide share button (non-litho)

        hideButton(reelDynShare, ShortsPatch.hideShortsShareButton, true)

        // endregion

        // region patch for hide paused header

        shortsPausedHeaderPoints.forEach {
            previous { opcode(Opcode.IF_NEZ) }.captureArgumentAs("paused", 0).before {
                capture("paused").assign(ShortsPatch.hideShortsPausedHeaderOverride(capture("paused")))
            }
        }

        // endregion

        // region patch for return shorts channel name

        hookSpannableString(ReturnYouTubeChannelNamePatch.onCharSequenceLoaded)

        hookShortsVideoInformation(ReturnYouTubeChannelNamePatch.newShortsVideoStarted)

        // endregion

        // region patch for open Shorts in regular player

        val playbackStartIntent =
            if (is_21_04_or_greater) ModernShortsPlaybackStartIntentFingerprint else shortsPlaybackStartIntentFingerprint
        val videoIdGetter = playbackStartVideoIdReference
        addInMorpheOrder(playbackStartIntent, ShortsPatch.openShortInRegularPlayer) {
            playbackStartIntent.before {
                val videoId = param(0).cast(videoIdGetter.definingClass)
                    .callVirtual(videoIdGetter.definingClass, videoIdGetter.name, videoIdGetter.proto)
                whenTrue(ShortsPatch.openShortInRegularPlayer(videoId)) { returnVoid() }
            }
        }

        // endregion

        // region Disable experimental Shorts flags

        // Flags might be present in earlier targets, but they are not found in 19.47.53.
        // If these flags are forced on, the experimental layout is still not used, and
        // it appears the features requires additional server side data to fully use.
        if (is_20_07_or_greater) {
            // Experimental Shorts player uses Android native buttons and not Litho,
            // and the layout is provided by the server.
            //
            // Since the buttons are native components and not Litho, it should be possible to
            // fix the RYD Shorts loading delay by asynchronously loading RYD and updating
            // the button text after RYD has loaded.
            shortsExperimentalPlayerFeatureFlagFingerprint.after { returnValue(bool(false)) }

            // Experimental UI renderer must also be disabled since it requires the
            // experimental Shorts player.  If this is enabled but Shorts player
            // is disabled then the app crashes when the Shorts player is opened.
            renderNextUIFeatureFlagFingerprint.after { returnValue(bool(false)) }
        }

        // endregion Disable experimental Shorts flags.

        addLithoFilter(BUTTON_FILTER_CLASS_DESCRIPTOR)

        // region Show the navigation bar below the Shorts that show the comment bar instead of it.

        // The Shorts opened from a channel show the comment bar below them instead of the
        // navigation bar. When "Hide preview comment" hides the comment bar, nothing is shown
        // in place of the navigation bar. The navigation bar is kept for these Shorts.
        if (is_20_07_or_greater) {
            val navigationBarField = ShortsNavigationBarModeFingerprintMatch0.field("navigationBarField")
            val navigationBarModeField = ShortsNavigationBarModeFingerprintMatch3.field("navigationBarModeField")
            val modeRead: PointMatch.() -> Unit = {
                opcode(Opcode.IGET_OBJECT)
                field { owner(navigationBarField.owner); name(navigationBarField.name); type(navigationBarField.type) }
                then { opcode(Opcode.IF_NEZ) }
                then { opcode(Opcode.SGET_OBJECT) }
                then {
                    opcode(Opcode.IGET)
                    field { owner(navigationBarModeField.owner); name(navigationBarModeField.name); type(navigationBarModeField.type) }
                }
            }

            // Every read of the mode, such as by the Shorts pager and by the page of the Short.
            methods("Shorts navigation bar mode reads") {
                accesses { owner(navigationBarModeField.owner); name(navigationBarModeField.name) }
            }.points(block = modeRead).forEach {
                previous { opcode(Opcode.IF_NEZ) }.previous { opcode(Opcode.IGET_OBJECT) }
                    .captureArgumentAs("config", 0)
                    .before { ShortsButtonFilter.setReelWatchConfig(capture("config")) }
                captureAs("mode").after {
                    capture("mode").assign(ShortsButtonFilter.getNavigationBarMode(capture("mode")))
                }
            }
        } else {
            log.warn("Restoring navigation below hidden Shorts preview comments requires YouTube 20.07 or newer.")
        }

        // endregion

        // region Hide the empty bar below a Short.

        // The container of the bar below a Short keeps its height when the filter hides the bar,
        // such as the comment bar, so the Short is shown above an empty black bar.
        if (is_20_51_or_greater) {
            val bottomActionBarContainer = getResourceId(ResourceType.ID, "reel_bottom_action_bar_container")
            val containerView: PointMatch.() -> Unit = {
                literal(bottomActionBarContainer)
                then(within = ANYWHERE) { invoke { name("findViewById") } }
                then { resultOf() }
            }
            methods("reel_bottom_action_bar_container users") {
                literals(bottomActionBarContainer)
            }.points(block = containerView).forEach {
                captureAs("view").after { ShortsButtonFilter.hideEmptyBottomActionBar(capture("view")) }
            }
        } else {
            log.warn("Collapsing the empty Shorts bottom action bar requires YouTube 20.51 or newer.")
        }

        // endregion


        addLithoFilter(SHELF_FILTER_CLASS_DESCRIPTOR)
        addLithoFilter(RETURN_YOUTUBE_CHANNEL_NAME_FILTER_CLASS_DESCRIPTOR)

        // region add settings

        rows.addPreference(settingArray.toTypedArray())
        SHORTS_COMPONENTS.markIncluded()

        // endregion

    }
}

