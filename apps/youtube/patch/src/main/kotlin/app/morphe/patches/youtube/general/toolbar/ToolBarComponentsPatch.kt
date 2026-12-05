/*
 * Copyright (C) 2024-2026 anddea
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Original author(s):
 * - anddea (https://github.com/anddea)
 * - inotia00 (https://github.com/inotia00)
 *
 * Licensed under the GNU General Public License v3.0.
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
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.general.toolbar

import app.morphe.extension.youtube.patches.components.bindings.LayoutComponentsFilter
import app.morphe.extension.youtube.patches.general.bindings.GeneralPatch
import app.morphe.extension.youtube.patches.general.bindings.NavigationBridge
import app.morphe.extension.youtube.patches.general.bindings.NavigationButtonsPatch
import app.morphe.extension.youtube.patches.general.bindings.ToolbarBridge
import app.morphe.extension.youtube.patches.general.bindings.ToolbarButtonOrderPatch
import app.morphe.extension.youtube.patches.utils.bindings.CastButtonPatch
import app.morphe.patches.shared.addInMorpheOrder
import app.morphe.patches.shared.beforeReturnsFallenInto
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.misc.fix.proto.ProtobufClassParseByteArrayFingerprint
import app.morphe.patches.shared.misc.fix.proto.ProtobufClassParseByteArrayWithRegistryFingerprint
import app.morphe.patches.shared.misc.fix.proto.fixProtoLibraryPatch
import app.morphe.patches.shared.misc.fix.proto.immutableMethod
import app.morphe.patches.shared.misc.fix.proto.mutableCopyMethod
import app.morphe.patches.shared.morpheOrderPatch
import app.morphe.patches.shared.overrideFeatureFlag
import app.morphe.patches.shared.paramsLike
import app.morphe.patches.youtube.utils.castbutton.castButtonPatch
import app.morphe.patches.youtube.utils.castbutton.hookToolBarCastButton
import app.morphe.patches.youtube.utils.castbutton.nativeBooleanDecision
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.patch.PatchList.TOOLBAR_COMPONENTS
import app.morphe.patches.youtube.utils.playertype.playerTypeHookPatch
import app.morphe.patches.youtube.utils.playservice.is_19_16_or_greater
import app.morphe.patches.youtube.utils.playservice.is_19_46_or_greater
import app.morphe.patches.youtube.utils.playservice.is_20_15_or_greater
import app.morphe.patches.youtube.utils.playservice.is_20_31_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_13_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.youtube.utils.resourceid.ytPremiumWordMarkHeader
import app.morphe.patches.youtube.utils.resourceid.ytWordMarkHeader
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.utils.toolbar.hookToolBar
import app.morphe.patches.youtube.utils.toolbar.toolBarHookPatch
import app.reseam.patch.FieldTarget
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.typeRef
import app.reseam.patch.field
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.klass
import app.morphe.patches.shared.overrideResult
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.redirectTo
import app.reseam.patch.types.MethodRef

private val SearchTermThumbnailFingerprint = method("SearchTermThumbnailFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    paramsLike("L", "I")
    calls(MethodRef("Ljava/util/Iterator;", "next", "()Ljava/lang/Object;"))
    literals(0L, 8L)
    calls(MethodRef("Landroid/widget/ImageView;", "setVisibility", "(I)V"))
    calls(MethodRef("Landroid/widget/ImageView;", "setImageDrawable", "(Landroid/graphics/drawable/Drawable;)V"))
    calls(MethodRef("Landroid/net/Uri;", "parse", "(Ljava/lang/String;)Landroid/net/Uri;"))
    strings("ss_rds")
}

private val rows = SettingsRows()

@Suppress("unused")
val toolBarComponentsPatch = patch(TOOLBAR_COMPONENTS.title) {
    description(TOOLBAR_COMPONENTS.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(
        castButtonPatch,
        morpheOrderPatch,
        fixProtoLibraryPatch,
        playerTypeHookPatch,
        sharedResourceIdPatch,
        settingsPatch,
        toolBarHookPatch,
        versionCheckPatch,
    )

    settings(youtubeSettings) { rows.sections() }

    execute {
        var settingArray = arrayOf(
            "PREFERENCE_SCREEN: GENERAL",
            "SETTINGS: TOOLBAR_COMPONENTS"
        )

        // region patch for change YouTube header

        // Invoke YouTube's header attribute into extension.
        arrayOf(
            ytPremiumWordMarkHeader,
            ytWordMarkHeader
        ).forEach { literal ->
            methods("header attribute $literal") { literals(literal) }
                .points("header attribute $literal") { literal(literal) }
                .forEach {
                    captureAs("attribute", "I").after {
                        capture("attribute").assign(GeneralPatch.getHeaderAttributeId())
                    }
                }
        }

        // YouTube's headers have the form of AttributeSet, which is decoded from YouTube's built-in classes.
        ToolbarBridge.headerDrawable.implement {
            returnValue(call(attributeResolverFingerprint, param(0), param(1)))
        }

        // The sidebar's header is lithoView. Add a listener to change it.
        drawerContentViewFingerprint.points { invokeVirtual { name("addView") } }.all.last()
            .captureArgumentAs("view", 1)
            .before { GeneralPatch.setDrawerNavigationHeader(capture("view")) }

        if (!is_20_31_or_greater) {
            // Override the header in the search bar.
            val premiumHeader = classTarget("setActionBarRingoFingerprint class") {
                setActionBarRingoFingerprint.method.classDef
            }.method("<init>").point { opcode(Opcode.IPUT_BOOLEAN) }

            premiumHeader.after { thisObject.set(premiumHeader.field(), GeneralPatch.overridePremiumHeader()) }
        }

        // endregion

        // region patch for hide cast button

        if (hookToolBarCastButton()) settingArray += "SETTINGS: HIDE_TOOLBAR_COMPANION"
        if (hookToolbarMessages()) settingArray += "SETTINGS: HIDE_TOOLBAR_MESSAGES"
        if (hookSearchAsk()) settingArray += "SETTINGS: HIDE_SEARCH_ASK"

        // endregion

        // region patch for hide create button

        hookToolBar(GeneralPatch.hideCreateButton)

        // endregion

        // region patch for hide notification button

        hookToolBar(GeneralPatch.hideNotificationButton)

        // endregion

        // region patch for hide search button

        hookToolBar(GeneralPatch.hideSearchButton)

        toolbarSearchButtonFingerprint.points { invoke { name("setShowAsAction") } }.all.last()
            .redirectTo(GeneralPatch.hideSearchButtonMenuItem)

        // endregion

        // region patch for hide search bar back button

        listOf(searchBarParentFingerprint, searchResultFingerprint).forEach {
            addInMorpheOrder(it, GeneralPatch.setSearchBarBackButtonActive) {
                it.before { GeneralPatch.setSearchBarBackButtonActive() }
            }
            it.beforeReturnsFallenInto { view -> GeneralPatch.setSearchBarBackButtonView(checkNotNull(view)) }
        }

        SearchBarBackButtonOnExitFingerprint.before { GeneralPatch.clearSearchBarBackButtonView() }

        listOf(SearchBarBackButtonOnResumeFingerprint, SearchResultsBackButtonOnResumeFingerprint).forEach {
            it.point { opcode(Opcode.INVOKE_SUPER) }.after { GeneralPatch.setSearchBarBackButtonActive() }
        }

        AppCompatToolbarNavigationIconSetterFingerprint.beforeReturnsFallenInto {
            GeneralPatch.applySearchBarBackButtonSpacing(thisObject, param(0))
        }

        // endregion

        // region patch for search in channel

        hookToolBar(GeneralPatch.openSearchInChannel)

        SearchRequestLoaderFingerprint.before {
            param(0).assign(GeneralPatch.overrideSearchInChannelRequestQuery(param(0)))
        }

        // endregion

        // region patch for hide search term thumbnail

        if (is_20_15_or_greater) {
            SearchTermThumbnailFingerprint.points {
                invoke(Opcode.INVOKE_INTERFACE, Opcode.INVOKE_VIRTUAL) {
                    params("Landroid/widget/ImageView;", "Landroid/net/Uri;")
                }
            }.forEach {
                captureArgumentAs("imageView", 1).captureArgumentAs("uri", 2).before {
                    capture("uri").assign(
                        LayoutComponentsFilter.hideSearchTermThumbnails(capture("imageView"), capture("uri"))
                    )
                }
            }
        } else {
            // The thumbnail is set from its image view field to the first const/4 after the image is loaded.
            val imageView = createSearchSuggestionsFingerprint
                .points { invokeInterface { owner("Ljava/util/Iterator;"); name("next") } }.all.last()
                .next { opcode(Opcode.IGET_OBJECT); field { type("Landroid/widget/ImageView;") } }
            val thumbnailSet = imageView
                .next { invokeStatic { owner("Landroid/net/Uri;"); name("parse") } }
                .next { opcode(Opcode.CONST_4) }
            imageView.before { whenTrue(GeneralPatch.hideSearchTermThumbnail()) { jumpTo(thumbnailSet) } }

            if (is_19_16_or_greater) {
                overrideFeatureFlag(searchFragmentFeatureFlagFingerprint, SEARCH_FRAGMENT_FEATURE_FLAG) {
                    GeneralPatch.hideSearchTermThumbnailFlag(it)
                }
            }
        }

        settingArray += "SETTINGS: HIDE_SEARCH_TERM_THUMBNAIL"

        // endregion

        // region patch for hide voice search button

        searchBarFingerprintMatch0.next { invokeVirtual { name("setVisibility") } }
            .redirectTo(GeneralPatch.hideVoiceSearchButtonVisibility)

        searchResultFingerprint.point { calls(voiceInputControllerFingerprint) }
            .next { invokeVirtual { name("setOnClickListener") } }
            .captureArgumentAs("view", 0)
            .after { GeneralPatch.hideVoiceSearchButton(capture("view")) }

        // endregion

        // region patch for hide You may like section

        if (is_20_15_or_greater) {
            val searchSuggestionEndpointField = SearchSuggestionEndpoint2021FingerprintMatch0.field("searchSuggestionEndpointField")
            implementSearchSuggestionEndpoint(searchSuggestionEndpointField)

            // Includes trending searches ("You may like") and search history.
            val searchSuggestionCollectionField = SearchBoxTypingStringFingerprintMatch0.field("searchSuggestionCollectionField")
            val typedStringField = SearchBoxTypingStringFingerprintMatch2.field("typedStringField")

            SearchBoxTypingStringFingerprint.before {
                val searchBox = param(0)
                searchBox.set(
                    searchSuggestionCollectionField,
                    GeneralPatch.filterYouMayLikeSection(
                        searchBox.field(typedStringField),
                        searchBox.field(searchSuggestionCollectionField),
                    ),
                )
            }

            settingArray += "SETTINGS: HIDE_YOU_MAY_LIKE_SECTION"
        } else if (is_19_46_or_greater && !is_20_15_or_greater) {
            implementSearchSuggestionEndpoint(
                searchSuggestionEndpointFingerprint
                    .points { invokeStatic { owner("Landroid/text/TextUtils;"); name("isEmpty") } }.all.last()
                    .previous { opcode(Opcode.IGET_OBJECT); field { type("Ljava/lang/String;") } }
                    .field("searchSuggestionEndpointField")
            )

            searchSuggestionCollectionFingerprint.before {
                param(0).assign(GeneralPatch.removeYouMayLikeSection(param(0), param(1)))
            }

            overrideFeatureFlag(roundEdgeSearchBarFeatureFlagFingerprint, ROUND_EDGE_SEARCH_BAR_FEATURE_FLAG) {
                GeneralPatch.disableRoundSearchBar(it)
            }

            settingArray += "SETTINGS: HIDE_YOU_MAY_LIKE_SECTION"
        }

        val toolbarMenu = methods("Toolbar menu measurement") {
            inClass(klass("Landroid/support/v7/widget/ActionMenuView;"))
            name("onMeasure")
            params("I", "I")
            returns("V")
        }.all.singleOrNull()
        if (toolbarMenu != null) {
            hookToolBar(ToolbarButtonOrderPatch.onToolbarButton)
            toolbarMenu.before { ToolbarButtonOrderPatch.orderToolbarButtons(thisObject) }
            CastButtonPatch.toolbarCastViewVisibility.target.before {
                ToolbarButtonOrderPatch.onToolbarCastView(param(0))
            }
            settingArray += "SETTINGS: TOOLBAR_BUTTON_ORDER"
        } else {
            log.warn("Toolbar button order: this YouTube version has no supported toolbar menu.")
        }

        hookToolBar(NavigationButtonsPatch.setToolbarSettingsOnClickListener)

        // Some pages have their own toolbar, such as the You tab and the channel pages, which the swap
        // of the create button and the fix of its upload button do not change in the toolbar of the guide.
        // The toolbar buttons of all pages are created with their renderer.
        val rendererType = ToolBarButtonFingerprint.point { invoke { name("setShowAsAction") } }
            .next { opcode(Opcode.IGET_OBJECT) }
            .field("rendererField")
            .type
        classTarget("ToolBarButtonFingerprint class") { ToolBarButtonFingerprint.method.classDef }
            .method("<init>")
            .before {
                val renderer = paramOfType(rendererType)
                renderer.assign(NavigationButtonsPatch.getToolbarButtonRenderer(renderer).cast(rendererType))
            }

        // The commands of the buttons are extensions, which are parsed only with the extension registry.
        NavigationBridge.generatedRegistry.implement {
            returnValue(
                callStatic(
                    "Lcom/google/protobuf/ExtensionRegistryLite;",
                    "getGeneratedRegistry",
                    "()Lcom/google/protobuf/ExtensionRegistryLite;",
                )
            )
        }
        NavigationBridge.parseWithRegistry.implement {
            val messageType = ProtobufClassParseByteArrayWithRegistryFingerprint.parameterTypes.first()
            returnValue(
                call(ProtobufClassParseByteArrayWithRegistryFingerprint, param(0).cast(messageType), param(1), param(2))
                    .cast("Lcom/google/protobuf/MessageLite;")
            )
        }

        val buttonsClass = TopBarRendererSecondaryFilterFingerprintMatch0.next { opcode(Opcode.CHECK_CAST) }
            .instruction.typeRef!!
        NavigationBridge.parseToolbarButton.implement {
            val defaultInstance = staticField(field(buttonsClass, "a", buttonsClass))
            returnValue(
                call(ProtobufClassParseByteArrayFingerprint, defaultInstance, param(0))
                    .cast("Lcom/google/protobuf/MessageLite;")
            )
        }

        TopBarRendererSecondaryFilterFingerprintMatch0.captureArgumentAs("buttons", 0).before {
            val buttons = capture("buttons")
            whenFalse(buttons.cast(immutableMethod.owner).call(immutableMethod)) {
                buttons.assign(call(mutableCopyMethod, buttons))
                // Remove toolbar buttons hidden by the user before layout.
                NavigationButtonsPatch.updateToolbarButtons(buttons)
            }
        }

        if (is_21_13_or_greater && !hookHomeToolbarNotifications(TopBarRendererSecondaryFilterFingerprint)) {
            log.warn("Home toolbar Notifications fallback: native model or account-state hook not found.")
        }

        settingArray += "SETTINGS: SHOW_TOOLBAR_SETTINGS_BUTTON"

        // endregion

        // region patch for hide YouTube Doodles

        yoodlesImageViewFingerprint.points { invokeVirtual { name("setImageDrawable") } }
            .forEach { redirectTo(GeneralPatch.hideYouTubeDoodles) }

        // endregion

        // region add settings

        rows.addPreference(settingArray)
        TOOLBAR_COMPONENTS.markIncluded()

        // endregion

    }
}

private fun implementSearchSuggestionEndpoint(endpointField: FieldTarget) {
    ToolbarBridge.isSearchSuggestionEndpoint.implement {
        whenInstanceOf(param(0), endpointField.owner) { returnTrue() }
        returnFalse()
    }
    ToolbarBridge.searchSuggestionEndpoint.implement {
        returnValue(param(0).cast(endpointField.owner).field(endpointField))
    }
}

private val toolbarImageEnum = method("Toolbar Messages icon enum") {
    name("<clinit>")
    strings("MESSAGE_BUBBLE_OVERLAP")
    custom { classDef.superclass == "Ljava/lang/Enum;" }
}

private fun hookToolbarMessages(): Boolean {
    val icon = runCatching { toolbarImageEnum.owner }.getOrNull() ?: return false
    val drawable = ToolBarButtonFingerprint.point {
        invoke { owner("Landroid/content/res/Resources;"); name("getDrawable") }
    }
    val loadIcon = drawable.previous {
        invoke(Opcode.INVOKE_STATIC) { owner(icon); params("I"); returns(icon) }
    }.next { opcode(Opcode.MOVE_RESULT_OBJECT) }
    if (runCatching { loadIcon.index }.isFailure) return false
    val method = ToolBarButtonFingerprint.method
    val action = drawable.next {
        invokeInterface { owner("Landroid/view/MenuItem;"); name("setActionView"); params("Landroid/view/View;") }
    }
    val menuReg = runCatching { action.instruction.invokeRegisters?.firstOrNull() }.getOrNull() ?: return false
    if (menuReg != method.registersSize - method.insSize + 1) return false
    loadIcon.captureAs("icon").after {
        GeneralPatch.hideToolbarMessagesButton(capture("icon"), param(0).cast("Landroid/view/MenuItem;"))
    }
    return true
}

private const val SEARCH_ASK = 45763762L

private fun hookSearchAsk(): Boolean {
    val id = getResourceId(ResourceType.ID, "ai_mode")
    if (id < 0) return false
    val layout = method("Search fragment Ask view") {
        returns("Landroid/view/View;")
        params("Landroid/view/LayoutInflater;", "Landroid/view/ViewGroup;", "Landroid/os/Bundle;")
        literals(id)
        calls { owner("Landroid/widget/EditText;"); name("setHint"); params("Ljava/lang/CharSequence;") }
    }
    val builder = runCatching { layout.method }.getOrNull() ?: return false
    val calls = builder.instructions.mapNotNull { it.methodRef }.filter {
        it.definingClass == builder.owner && it.proto == "()Z"
    }.toSet()
    val decisions = methods("Search fragment Ask decisions") {
        inClass(klass(builder.owner))
        params()
        returns("Z")
        custom { calls.any { it.name == name } }
    }
    val direct = decisions.all.mapNotNull { it.nativeBooleanDecision(SEARCH_ASK) }.singleOrNull()
    val result = direct ?: run {
        val getter = methods("Legacy search Ask flag") {
            params()
            returns("Z")
            literals(SEARCH_ASK)
        }.all.singleOrNull() ?: return false
        decisions.points {
            where { methodRef?.let { it.definingClass == getter.owner && it.name == getter.name && it.proto == getter.proto } == true }
            then { opcode(Opcode.MOVE_RESULT) }
        }.all.singleOrNull() ?: return false
    }
    result.overrideResult { GeneralPatch.showSearchAsk(it) }
    return true
}
