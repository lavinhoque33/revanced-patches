// Modified by lavinhoque33, 2026-12-04.

/*
 * Portions of this file are ported from Morphe:
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * Portions of this file are modified by anddea:
 * Copyright (C) 2026 anddea
 * https://github.com/anddea/revanced-patches
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to Morphe contributions.
 *
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavinhoque33, 2026-10-21.
 * Modified by lavinhoque33, 2026-12-03.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.feed.components

import app.morphe.extension.shared.settings.preference.bindings.UrlLink
import app.morphe.extension.youtube.patches.bindings.UnwatchedChannelButton
import app.morphe.extension.youtube.patches.bindings.UnwatchedVideosButton
import app.morphe.extension.youtube.patches.components.bindings.ChannelGridReflow
import app.morphe.extension.youtube.patches.components.bindings.FeedComponentsFilter
import app.morphe.extension.youtube.patches.components.bindings.LegacyElementFilter
import app.morphe.extension.youtube.patches.components.bindings.WatchedVideoFilter
import app.morphe.extension.youtube.patches.feed.bindings.ChannelTabs
import app.morphe.extension.youtube.patches.feed.bindings.FeedPatch
import app.morphe.extension.youtube.patches.feed.bindings.SubscriptionsRailPatch
import app.morphe.extension.youtube.settings.AisListSettings
import app.morphe.extension.youtube.settings.FeedCarouselShelfSettings
import app.morphe.extension.youtube.settings.preference.bindings.AiSListStats
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.litho.addLithoFilter
import app.morphe.patches.shared.litho.hookElementDecode
import app.morphe.patches.shared.mainactivity.onCreateMethod
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.morphe.patches.shared.overrideLiteralResult
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.engagement.engagementPanelHookPatch
import app.morphe.patches.youtube.utils.extension.Constants.COMPONENTS_PATH
import app.morphe.patches.youtube.utils.litho.lithoFilterPatch
import app.morphe.patches.youtube.utils.mainactivity.mainActivityResolvePatch
import app.morphe.patches.youtube.utils.navigation.addBrowseIdHook
import app.morphe.patches.youtube.utils.navigation.addBrowseRailOwnerHook
import app.morphe.patches.youtube.utils.navigation.addBrowseRailSeedHook
import app.morphe.patches.youtube.utils.navigation.addSearchResultsHook
import app.morphe.patches.youtube.utils.navigation.browseIdHookPatch
import app.morphe.patches.youtube.utils.navigation.navigationBarHookPatch
import app.morphe.patches.youtube.utils.navigation.planBrowseRailSeedHook
import app.morphe.patches.youtube.utils.patch.PatchList.HIDE_FEED_COMPONENTS
import app.morphe.patches.youtube.utils.playertype.playerTypeHookPatch
import app.morphe.patches.youtube.utils.playservice.is_20_02_or_greater
import app.morphe.patches.youtube.utils.playservice.is_20_10_or_greater
import app.morphe.patches.youtube.utils.playservice.is_20_21_or_greater
import app.morphe.patches.youtube.utils.playservice.is_20_22_or_greater
import app.morphe.patches.youtube.utils.playservice.is_20_26_or_greater
import app.morphe.patches.youtube.utils.playservice.is_20_28_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_13_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_41_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.proto.elementProtoParserHookPatch
import app.morphe.patches.youtube.utils.proto.hookElement
import app.morphe.patches.youtube.utils.resourceid.bar
import app.morphe.patches.youtube.utils.resourceid.captionToggleContainer
import app.morphe.patches.youtube.utils.resourceid.channelListSubMenu
import app.morphe.patches.youtube.utils.resourceid.contentPill
import app.morphe.patches.youtube.utils.resourceid.horizontalCardList
import app.morphe.patches.youtube.utils.resourceid.relatedChipCloudMargin
import app.morphe.patches.youtube.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.youtube.utils.sectionlist.isSectionListHooked
import app.morphe.patches.youtube.utils.sectionlist.sectionListHookPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.utils.toolbar.hookToolBarWithImageView
import app.morphe.patches.youtube.utils.toolbar.toolBarHookPatch
import app.reseam.patch.CodeScope
import app.reseam.patch.ExtMethod
import app.reseam.patch.MethodTarget
import app.reseam.patch.PointTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.ref
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onSummary

private const val FEED_COMPONENTS_FILTER_CLASS_DESCRIPTOR =
    "$COMPONENTS_PATH/FeedComponentsFilter;"
private const val FEED_VIDEO_VIEWS_FILTER_CLASS_DESCRIPTOR =
    "$COMPONENTS_PATH/FeedVideoViewsFilter;"
private const val KEYWORD_FILTER_CLASS_DESCRIPTOR =
    "$COMPONENTS_PATH/KeywordContentFilter;"
private const val AISLIST_FILTER_CLASS_DESCRIPTOR =
    "$COMPONENTS_PATH/AiSListFilter;"

private val rows = SettingsRows()

private const val SUBSCRIPTIONS_RAIL_DIMEN = "parent_view_width_in_wide_mode"

// The bits of a style that say which values are set, its percent width and its maximum width in pixels.
private const val STYLE_BITS_FIELD = "a"
private const val STYLE_PERCENT_WIDTH_FIELD = "c"
private const val STYLE_MAX_WIDTH_FIELD = "f"

/**
 * The fields that lead from a component to its style, with their types. The names are not derived: they were
 * read from the stock apks of the versions that narrow the rail, and every one of them is checked before the
 * apk is changed.
 */
private class StyleFields(val props: String, val propsType: String, val style: String, val styleType: String)

private val SUBSCRIPTIONS_RAIL_STYLE_FIELDS = mapOf(
    "21.39.525" to StyleFields("n", "Lhco;", "d", "Lhcm;"),
    "21.45.90" to StyleFields("m", "Lhgm;", "d", "Lhgk;"),
    "21.49.128" to StyleFields("n", "Lhdx;", "d", "Lhdv;"),
)

/**
 * Where the converter builds the component of the list of channels of the rail, the writes of the builder that it
 * keeps in a field, and the fields from the builder to the style of the component.
 */
private class ListCapPlan(
    val converter: MethodTarget,
    val build: PointTarget,
    val builderWrites: List<PointTarget>,
    val builderType: String,
    val component: FieldRef,
    val props: FieldRef,
    val style: FieldRef,
    val bits: FieldRef,
    val percentWidth: FieldRef,
    val maxWidth: FieldRef,
)

/**
 * Narrows the vertical rail of the Subscriptions page in the wide layout when the channel names are hidden.
 * The rail gets its width from a dimen in a method of its own, which is hooked to return the compact width
 * when the rail belongs to the Subscriptions page. The browse fragment gives each rail its page when it
 * creates and binds the rail, and the width never gives a page.
 * <p>
 * The list of channels in the rail is 100% wide, as wide as the stock rail, so it needs a maximum width of the
 * narrow rail, which is set to its style right before the converter builds its component. The width of the rail
 * and the maximum width of the list only work together, so both are installed, or none is: the rail keeps the
 * stock width when either one cannot be found, and in the versions that were not checked.
 * <p>
 * The browse fragment also sizes its feed from the width of its container minus the stock rail until the feed has
 * a width of its own, which is the first layout of the page. That read gets the compact width too, as a third
 * hook that is installed with the other two, or not at all.
 */
private fun PatchRuntime.narrowSubscriptionsRail() {
    val styleFields = SUBSCRIPTIONS_RAIL_STYLE_FIELDS[manifest.versionName]
        ?: return skipSubscriptionsRail(
            "Only YouTube 21.39.525, 21.45.90 and 21.49.128 can limit the list of channels."
        )

    val dimenId = getResourceId(ResourceType.DIMEN, SUBSCRIPTIONS_RAIL_DIMEN)
    if (dimenId < 0) return skipSubscriptionsRail("The app has no rail width for the wide layout.")

    val railWidth = subscriptionsRailWidth(dimenId)
        ?: return skipSubscriptionsRail("The method that sets the rail width was not found.")
    val method = railWidth.method
    val code = method.instructions
    val dimenIndex = code.indexOfFirst { it.opcode == Opcode.CONST && it.literal == dimenId }
    val readsDimen = code.getOrNull(dimenIndex + 1)?.methodRef?.name == "getDimensionPixelSize" &&
            code.getOrNull(dimenIndex + 2)?.opcode == Opcode.MOVE_RESULT
    if (dimenIndex < 0 || !readsDimen) return skipSubscriptionsRail("The rail width is not read in a known way.")

    // The rail is the object that holds the frame, which is read just before its context gives the resources.
    val contextIndex = (0 until dimenIndex).lastOrNull {
        code[it].opcode == Opcode.INVOKE_VIRTUAL && code[it].methodRef?.let { call ->
            call.definingClass == "Landroid/widget/FrameLayout;" && call.name == "getContext"
        } == true
    } ?: -1
    val thisRegister = method.registersSize - method.insSize
    val frameLoad = code.getOrNull(contextIndex - 1)
    if (contextIndex < 1 || AccessFlags.STATIC.isSet(method.info.accessFlags.toInt()) ||
        frameLoad?.opcode != Opcode.IGET_OBJECT || frameLoad.regB != thisRegister ||
        frameLoad.fieldRef?.definingClass != railWidth.owner
    ) {
        return skipSubscriptionsRail("The rail that holds the frame was not found.")
    }
    val frameField = railWidth.points {
        opcode(Opcode.IGET_OBJECT)
        field { type("Landroid/widget/FrameLayout;") }
    }.all.singleOrNull { it.index == contextIndex - 1 }?.field()
        ?: return skipSubscriptionsRail("The rail that holds the frame was not found.")
    val width = railWidth.points { opcode(Opcode.MOVE_RESULT) }.all.singleOrNull { it.index == dimenIndex + 2 }
        ?: return skipSubscriptionsRail("The rail width is not read in a known way.")

    val listCap = planSubscriptionsListCap(styleFields)
        ?: return skipSubscriptionsRail("The list of channels was not found where its component is built.")
    val seed = planBrowseRailSeedHook(SUBSCRIPTIONS_RAIL_DIMEN)
        ?: return skipSubscriptionsRail("The first layout of the feed does not read the rail width in a known way.")

    // Nothing has been changed so far, and the first change can still be refused.
    if (!addBrowseRailOwnerHook(railWidth.owner, SubscriptionsRailPatch.onRailOwner)) {
        return skipSubscriptionsRail("The page that owns the rail cannot be told when the rail is bound.")
    }

    width.captureAs("width", "I").after {
        capture("width").assign(
            SubscriptionsRailPatch.getRailWidth(capture("width"), thisObject.field(frameField), thisObject)
        )
    }
    installSubscriptionsListCap(listCap)
    addBrowseRailSeedHook(seed, SubscriptionsRailPatch.getSeedRailWidth)
}

/**
 * Finds the call that builds a component in the converter, which is followed by the clear of the builder that the
 * converter keeps in a field, and checks every field between the builder and the style of the component.
 * Nothing is changed.
 */
private fun PatchRuntime.planSubscriptionsListCap(styleFields: StyleFields): ListCapPlan? {
    val converter = componentCreate() ?: return null
    val method = converter.method
    val parameters = method.parameterTypes
    if (AccessFlags.STATIC.isSet(method.info.accessFlags.toInt()) || parameters.size < 2) return null

    // The call is found by its shape, not as the first return: the Litho filter adds a return before the stock one.
    val code = method.instructions
    val buildIndex = code.indices.singleOrNull {
        code.isComponentBuild(it, method.returnType, parameters.first())
    } ?: return null
    val clear = code[buildIndex + 3]
    val builderField = clear.fieldRef ?: return null
    if (clear.regA != code[buildIndex + 2].regA) return null

    val builderClass = bytecode.findClass(builderField.fieldType) ?: return null
    val componentClass = bytecode.findClass(method.returnType) ?: return null
    val propsClass = bytecode.findClass(styleFields.propsType) ?: return null
    val styleClass = bytecode.findClass(styleFields.styleType) ?: return null

    val component = builderClass.fields.singleOrNull {
        it.fieldType == method.returnType && isPublicInstance(it.accessFlags.toInt())
    }?.ref ?: return null
    val build = converter.points { invokeInterface { returns(method.returnType) } }.all
        .singleOrNull { it.index == buildIndex } ?: return null
    val builderWrites = converter.points {
        opcode(Opcode.IPUT_OBJECT)
        field { owner(builderField.definingClass); name(builderField.name); type(builderField.fieldType) }
    }.all

    return ListCapPlan(
        converter,
        build,
        builderWrites,
        builderField.fieldType,
        component,
        componentClass.writableField(styleFields.props, styleFields.propsType) ?: return null,
        propsClass.writableField(styleFields.style, styleFields.styleType) ?: return null,
        styleClass.writableField(STYLE_BITS_FIELD, "I") ?: return null,
        styleClass.writableField(STYLE_PERCENT_WIDTH_FIELD, "F") ?: return null,
        styleClass.writableField(STYLE_MAX_WIDTH_FIELD, "I") ?: return null,
    )
}

private fun List<Instruction>.isComponentBuild(index: Int, componentType: String, parameterType: String): Boolean {
    val call = this[index].methodRef

    return this[index].opcode == Opcode.INVOKE_INTERFACE && call != null && call.returnType == componentType &&
            call.parameterTypes == listOf(parameterType) && index + 3 < size &&
            this[index + 1].opcode == Opcode.MOVE_RESULT_OBJECT && this[index + 2].opcode == Opcode.CONST_4 &&
            this[index + 3].opcode == Opcode.IPUT_OBJECT
}

private fun isPublicInstance(accessFlags: Int) =
    AccessFlags.PUBLIC.isSet(accessFlags) && !AccessFlags.STATIC.isSet(accessFlags)

/** The public instance field with the name and the type, which is not final as it can be written. */
private fun DexClass.writableField(name: String, type: String) = fields.singleOrNull {
    it.name == name && it.fieldType == type && isPublicInstance(it.accessFlags.toInt()) &&
            !AccessFlags.FINAL.isSet(it.accessFlags.toInt())
}?.ref

/**
 * Keeps the builder that the converter stores in its field, and gives the style of the component of the builder
 * the maximum width of the list right before the component is built.
 */
private fun installSubscriptionsListCap(plan: ListCapPlan) {
    val builderLocal = plan.converter.reserveLocal("subscriptionsListBuilder", plan.builderType)
    plan.converter.before { local(builderLocal).assign(nullObject) }
    plan.builderWrites.forEach { write ->
        write.captureArgumentAs("builder", 1, plan.builderType).after {
            local(builderLocal).assign(capture("builder"))
        }
    }

    // The props of a component and the style of the props are created when a value is set, so they can be missing.
    plan.build.before {
        val builder = local(builderLocal)
        whenNotNull(builder) {
            val component = builder.field(plan.component)
            whenNotNull(component) {
                val props = component.field(plan.props)
                whenNotNull(props) {
                    val style = props.field(plan.style)
                    whenNotNull(style) {
                        val maxWidth = SubscriptionsRailPatch.getVerticalListMaxWidth(
                            param(1),
                            style.field(plan.bits),
                            style.field(plan.percentWidth),
                        )
                        whenNotEqual(maxWidth, int(0)) {
                            style.set(plan.bits, SubscriptionsRailPatch.withMaxWidthBit(style.field(plan.bits)))
                            style.set(plan.maxWidth, maxWidth)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Regroups the cards of the grid of the channel Videos tab when 'Hide Members only videos' hides some, so the
 * public cards fill the freed places. The rows are rewritten in the response, which needs the bytes of the
 * elements before they are decoded, a hook that only YouTube 20.22+ has. Before that the app reads the
 * elements of a list in a loop, so the list is read once before it, to have all the rows of a page together.
 */
private fun PatchRuntime.addChannelGridReflow() {
    if (!is_20_22_or_greater) {
        if (!addLegacyGridPrefetch()) {
            log.warn(
                "Hide Members only videos does not hide the cards of the grid of the channel Videos tab: " +
                        "the list of the rows of the grid was not found."
            )
        }
        return
    }

    if (!hookElementDecode(ChannelGridReflow.rewrite)) {
        log.warn(
            "Hidden Members only videos leave empty places in the grid of the channel Videos tab: " +
                    "the hook that fills them was not found."
        )
        return
    }

    hookElement(ChannelGridReflow.recordElement)
}

/**
 * Hides the Premium videos, the videos by duration and the videos and comments by keywords before YouTube 20.21.
 * The buffers of the Litho components are not protocol buffers there and hold no texts of a video, so the filters
 * of the newer versions cannot read them. The same filters read the element of the video instead, which has them.
 */
private fun PatchRuntime.addLegacyElementFilter() {
    hookElement(LegacyElementFilter.filterElement)
    addLithoFilter(LegacyElementFilter.descriptor)

    log.warn(
        "Before YouTube 20.21 the filters skip Shorts inside shelves, Premium badges in search results " +
                "and comment author names."
    )
}

/**
 * Hides the watched videos of the feeds and of the channel pages, which needs the videos as protocol buffers.
 * Before YouTube 20.22 the buffer of a Litho component is the backing array of a ByteBuffer, which is
 * not a video that can be read, so the filter is not added there.
 */
private fun PatchRuntime.addWatchedVideosFilter() {
    if (!is_20_22_or_greater) {
        log.warn(
            "Hide watched videos is not supported before YouTube 20.22: " +
                    "the progress of the videos cannot be read from the buffers of that version."
        )
        return
    }

    hookElement(WatchedVideoFilter.filterElement)
    addLithoFilter(WatchedVideoFilter.descriptor)

    rows.addPreference(arrayOf("PREFERENCE_SCREEN: FEED", "SETTINGS: UNWATCHED_VIDEOS_FILTER"))

    addUnwatchedVideosToggle()
}

/**
 * The toolbar toggle and the channel chip of the watched videos filter reload the section list of the page,
 * so they are added only if the section list hook is available. The filter does not depend on them.
 */
private fun PatchRuntime.addUnwatchedVideosToggle() {
    if (!isSectionListHooked) {
        log.warn(
            "Unwatched videos: the toolbar toggle and the channel chip need the section list hook, " +
                    "which was not found. The watched videos filter works without them."
        )
        return
    }

    hookToolBarWithImageView(UnwatchedVideosButton.onToolbarIcon)
    hookElement(UnwatchedChannelButton.onElementLoaded)

    rows.addPreference(arrayOf("PREFERENCE_SCREEN: FEED", "SETTINGS: UNWATCHED_VIDEOS_TOGGLE"))
}

private fun PatchRuntime.skipSubscriptionsRail(reason: String) =
    log.warn("Subscriptions rail: $reason The rail keeps the stock width.")

/** The icon of the toolbar toggle of the watched videos filter. */
internal val unwatchedVideosResourcesPatch = patch {
    execute {
        resources.copyResources("unwatchedvideos", "drawable", "morphe_unwatched_videos_button.xml")
    }
}

/** Morphe's `injectLiteralInstructionViewCall`: hands [hook] the view found with [literal]. */
private fun MethodTarget.hookLiteralView(literal: Long, hook: ExtMethod) =
    point { literal(literal) }.next { opcode(Opcode.MOVE_RESULT_OBJECT) }.captureAs("view").after {
        call(hook, capture("view"))
    }

@Suppress("unused")
val feedComponentsPatch = patch(HIDE_FEED_COMPONENTS.title) {
    description(HIDE_FEED_COMPONENTS.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(
        mainActivityResolvePatch,
        navigationBarHookPatch,
        browseIdHookPatch,
        playerTypeHookPatch,
        sharedResourceIdPatch,
        settingsPatch,
        elementProtoParserHookPatch,
        engagementPanelHookPatch,
        lithoFilterPatch,
        sectionListHookPatch,
        toolBarHookPatch,
        versionCheckPatch,
        unwatchedVideosResourcesPatch,
    )

    settings(youtubeSettings) { rows.sections() }

    execute {
        hookElement(FeedComponentsFilter.hidePageHeaderButtons)
        hookElement(FeedComponentsFilter.hideMembersOnlyChip)
        addChannelGridReflow()

        // region patch for hide carousel shelf, subscriptions channel section, latest videos button

        listOf(
            // carousel shelf, only used to tablet layout.
            Triple(breakingNewsFingerprint, FeedPatch.hideBreakingNewsShelf, horizontalCardList),
            // subscriptions channel section.
            Triple(channelListSubMenuFingerprint, FeedPatch.hideSubscriptionsChannelSectionView, channelListSubMenu),
            // latest videos button
            Triple(contentPillFingerprint, FeedPatch.hideLatestVideosButton, contentPill),
            Triple(latestVideosButtonFingerprint, FeedPatch.hideLatestVideosButton, bar),
        ).forEach { (fingerprint, hook, literal) ->
            fingerprint.hookLiteralView(literal, hook)
        }

        // endregion

        // region patch for hide caption button

        val captionsButton = if (!is_21_13_or_greater) {
            captionsButtonSyntheticFingerprint.hookLiteralView(
                captionToggleContainer,
                FeedPatch.hideCaptionsButtonContainer,
            )
            captionsButtonFingerprint.point { literal(captionToggleContainer) }.previous { opcode(Opcode.IF_EQZ) }
        } else {
            ModernCaptionsButtonSyntheticFingerprintMatch1.captureAs("container").after {
                FeedPatch.hideCaptionsButtonContainer(capture("container"))
            }
            ModernCaptionsButtonFingerprintMatch0
        }
        captionsButton.captureAs("captionsButton", "Landroid/view/View;").before {
            capture("captionsButton").assign(FeedPatch.hideCaptionsButton(capture("captionsButton")))
        }

        // endregion

        // region patch for hide floating button

        if (!is_20_28_or_greater) {
            val floatingButton = onCreateMethod.point { string("fab") }.captureAs("fab")
                .next { invokeDirect { name("<init>") } }
            val afterFloatingButton = floatingButton.next { opcode(Opcode.CONST_STRING) }
            floatingButton.before {
                capture("fab").assign(FeedPatch.hideFloatingButton(capture("fab")))
                whenNull(capture("fab")) { jumpTo(afterFloatingButton) }
            }
        } else {
            method("hideFloatingButtonFingerprint") {
                name("<clinit>")
                returns("V")
                params()
                strings("fab")
            }.point { string("fab") }
                .captureAs("fab")
                .next { string("initFloatingActionButton") }
                .before { capture("fab").assign(FeedPatch.hideFloatingButton(capture("fab"))) }
        }

        // endregion

        // region patch for hide subscriptions channel section for tablet

        // Integrated as a litho component since YouTube 20.02.
        if (!is_20_02_or_greater) {
            arrayOf(
                channelListSubMenuTabletFingerprint,
                channelListSubMenuTabletSyntheticFingerprint
            ).forEach { fingerprint ->
                fingerprint.before {
                    whenTrue(FeedPatch.hideSubscriptionsChannelSection()) { returnVoid() }
                }
            }
        }

        // endregion

        // region patch for hide category bar

        filterBarHeightFingerprintMatch3.captureAs("height", "I").before {
            capture("height").assign(FeedPatch.hideCategoryBarInFeed(capture("height")))
        }

        searchResultsChipBarFingerprintMatch4.previous { opcode(Opcode.MOVE_RESULT) }.captureAs("height").after {
            capture("height").assign(FeedPatch.hideCategoryBarInSearch(capture("height")))
        }

        relatedChipCloudFingerprint.hookLiteralView(relatedChipCloudMargin, FeedPatch.hideCategoryBarInRelatedVideos)

        if (is_20_10_or_greater) {
            relatedChipCloudFingerprint.point { invokeVirtual { name("setMinimumHeight") } }
                .captureArgumentAs("height", 1)
                .before { capture("height").assign(FeedPatch.hideCategoryBarInRelatedVideosHeight(capture("height"))) }

            relatedChipCloudFingerprint.point { literal(45682279L) }.overrideLiteralResult {
                FeedPatch.hideCategoryBarInRelatedVideosFlag(it)
            }
        }

        // endregion

        // region patch for hide mix playlists

        val emptyComponent = ParseElementFromBufferFingerprintMatch4
        val emptyComponentField = emptyComponent.next { opcode(Opcode.IGET_OBJECT) }.field()
        val returnEmptyMix: CodeScope.() -> Unit = {
            whenTrue(FeedComponentsFilter.filterMixPlaylists(param(2))) {
                returnValue(call(emptyComponent.callee(), param(0)).field(emptyComponentField))
            }
        }
        if (is_21_41_or_greater) {
            ParseElementFromBufferFingerprint.before(block = returnEmptyMix)
        } else {
            ParseElementFromBufferFingerprintMatch0.before(block = returnEmptyMix)
        }

        // endregion

        // region patch for hide show more button

        showMoreButtonFingerprint.after { FeedPatch.hideShowMoreButton(result) }

        // endregion

        // region patch for hide channel tab

        channelTabRendererFingerprintMatch1.captureArgumentAs("selectedIndex", 1).before {
            capture("selectedIndex").assign(FeedPatch.getChannelTabSelectedIndex(capture("selectedIndex")))
        }

        // Hidden channel tabs are removed from the tab list once it is filled, before its tabs are built.
        val channelTab = channelTabRendererFingerprint.point {
            invokeInterface { owner("Ljava/util/Iterator;"); name("next") }
        }.next { opcode(Opcode.CHECK_CAST) }
        val channelTabClass = checkNotNull(channelTab.instruction.typeRef)
        val channelTabRenderer = channelTab.next {
            opcode(Opcode.IGET_OBJECT)
            field { owner(channelTabClass) }
        }.field()

        // 21.39: the 4-parameter tab builder no longer exists (now has 5+ params): the tab view builder
        // call moved out of this method into a per-tab handler method `handler(TabItem, int, X)V`
        // that is invoked inside the iterator loop, and the builder signature also changed.
        val channelTabName = if (channelTabBuilderFingerprint.all.isNotEmpty()) {
            val channelTabBuilder = channelTabBuilderFingerprint.all.distinctBy { it.returnType to it.parameterTypes }.single()
            channelTabRendererFingerprint.point {
                opcode(Opcode.INVOKE_INTERFACE)
                where {
                    methodRef?.let {
                        it.returnType == channelTabBuilder.returnType && it.parameterTypes == channelTabBuilder.parameterTypes
                    } == true
                }
            }
        } else {
            channelTabRendererFingerprint.point {
                invokeVirtual { owner(channelTabRendererFingerprint.owner); returns("V"); paramCount(3) }
                where { methodRef?.parameterTypes?.get(1) == "I" }
            }.callee().point {
                invoke(Opcode.INVOKE_INTERFACE, Opcode.INVOKE_INTERFACE_RANGE) { returns("Landroid/view/View;") }
                where {
                    methodRef?.parameterTypes?.let {
                        it.size >= 3 && it.take(3) == listOf("Ljava/lang/CharSequence;", "Ljava/lang/CharSequence;", "Z")
                    } == true
                }
            }
        }.previous { opcode(Opcode.IGET_OBJECT) }.field()

        ChannelTabs.channelTabName.implement {
            returnValue(
                param(0).cast(channelTabClass).field(channelTabRenderer)
                    .cast(channelTabName.owner).field(channelTabName)
            )
        }

        channelTabRendererFingerprint.point {
            invokeInterface { name("addAll"); paramCount(1) }
        }.captureArgumentAs("tabs", 0)
            .captureArgumentAs("originalTabs", 1)
            .also { addAll ->
                addAll.before { FeedPatch.setChannelTabs(capture("tabs"), capture("originalTabs")) }
                addAll.after { FeedPatch.hideChannelTabs(capture("tabs")) }
            }

        // endregion

        // region patch for narrow subscriptions rail

        narrowSubscriptionsRail()

        // endregion

        addLithoFilter(FEED_COMPONENTS_FILTER_CLASS_DESCRIPTOR)

        // The community posts are not hidden on the community page of a channel.
        addBrowseIdHook(FeedComponentsFilter.setBrowseId)
        addSearchResultsHook(FeedComponentsFilter.clearBrowseId)

        addLithoFilter(FEED_VIDEO_VIEWS_FILTER_CLASS_DESCRIPTOR)
        if (is_20_21_or_greater) {
            addLithoFilter(KEYWORD_FILTER_CLASS_DESCRIPTOR)
        }
        addLithoFilter(AISLIST_FILTER_CLASS_DESCRIPTOR)
        if (is_20_21_or_greater) {
            addLithoFilter("$COMPONENTS_PATH/VideoDurationFilter;")
            addLithoFilter("$COMPONENTS_PATH/PremiumExclusiveVideoFilter;")
        } else {
            addLegacyElementFilter()
        }
        addWatchedVideosFilter()

        // region add settings

        val hideExpandableCard = if (is_20_26_or_greater) {
            "SETTINGS: HIDE_EXPANDABLE_CARD"
        } else {
            "SETTINGS: LEGACY_HIDE_EXPANDABLE_CARD"
        }

        rows.addPreference(
            arrayOf(
                "PREFERENCE_SCREEN: FEED",
                "SETTINGS: HIDE_FEED_COMPONENTS",
                hideExpandableCard
            )
        )
        onAction(AisListSettings.aislistHiddenDay) { AiSListStats.resetHiddenDay(activity) }
        onAction(AisListSettings.aislistHiddenAllTime) { AiSListStats.resetHiddenAllTime(activity) }
        onSummary(AisListSettings.aislistHiddenDay) { returnValue(AiSListStats.hiddenDaySummary()) }
        onSummary(AisListSettings.aislistHiddenAllTime) { returnValue(AiSListStats.hiddenAllTimeSummary()) }
        onSummary(AisListSettings.aislistBlocklistChannels) { returnValue(AiSListStats.blocklistSummary()) }
        onSummary(AisListSettings.aislistWarnlistChannels) { returnValue(AiSListStats.warnlistSummary()) }
        onAction(AisListSettings.hideAislistAttribution) { UrlLink.open(activity, string("https://aisloplist.com")) }
        HIDE_FEED_COMPONENTS.markIncluded()

        // endregion

    }
}
