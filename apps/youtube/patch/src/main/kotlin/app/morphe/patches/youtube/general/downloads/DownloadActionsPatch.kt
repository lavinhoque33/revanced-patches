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
 * Modified by lavinhoque33, 2026-10-21.
 * Modified by lavinhoque33, 2026-12-03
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

/*
 * Portions of this file are ported from Morphe:
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to Morphe contributions.
 */

package app.morphe.patches.youtube.general.downloads

import app.morphe.extension.youtube.patches.general.bindings.DownloadActionsPatch
import app.morphe.extension.youtube.patches.general.bindings.NavigationButtonsPatch
import app.morphe.extension.youtube.patches.general.offline.bindings.OfflinePcmPlayer
import app.morphe.extension.youtube.patches.general.offline.bindings.OfflinePlayer
import app.morphe.extension.youtube.patches.general.offline.bindings.OfflineScreens
import app.morphe.extension.youtube.patches.general.offline.bindings.OfflineServiceHooks
import app.morphe.extension.youtube.patches.utils.bindings.FlyoutUtils
import app.morphe.patches.shared.ANYWHERE
import app.morphe.patches.shared.addInMorpheOrder
import app.morphe.patches.shared.bundledResource
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.litho.addLithoFilter
import app.morphe.patches.shared.misc.fix.proto.ProtobufClassParseByteArrayFingerprint
import app.morphe.patches.shared.misc.fix.proto.fixProtoLibraryPatch
import app.morphe.patches.shared.misc.portableexport.portableExportResources
import app.morphe.patches.shared.morpheOrderPatch
import app.morphe.patches.shared.settings.addValues
import app.morphe.patches.youtube.utils.bottomsheet.bottomSheetFlyoutMenuPatch
import app.morphe.patches.youtube.utils.auth.authHookPatch
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.litho.lithoFilterPatch
import app.morphe.patches.youtube.utils.patch.PatchList.HOOK_DOWNLOAD_ACTIONS
import app.morphe.patches.youtube.utils.patch.PatchList.SPOOF_VIDEO_STREAMS
import app.morphe.patches.youtube.utils.playservice.is_21_04_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_05_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.utils.toolBarButtonFingerprint
import app.morphe.patches.youtube.utils.toolbar.hookToolBar
import app.morphe.patches.youtube.utils.toolbar.toolBarHookPatch
import app.morphe.patches.youtube.video.information.hookPlayWhenReady
import app.morphe.patches.youtube.video.information.videoInformationPatch
import app.reseam.patch.CodeScope
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointMatch
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.field
import app.reseam.patch.fieldOfType
import app.reseam.patch.klass
import app.reseam.patch.invoke
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.replace
import app.reseam.patch.types.MethodRef

private const val OFFLINE_PLAYLIST_ENDPOINT_OUTER_CLASS_DESCRIPTOR =
    $$"Lcom/google/protos/youtube/api/innertube/OfflinePlaylistEndpointOuterClass$OfflinePlaylistEndpoint;"

private val FeedPopupWindowFlyoutFingerprint = methods("FeedPopupWindowFlyoutFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    params()
    calls(
        MethodRef(
            "Landroid/widget/PopupWindow;",
            "setOnDismissListener",
            $$"(Landroid/widget/PopupWindow$OnDismissListener;)V"
        )
    )
}

private val rows = SettingsRows()

/** Track menu identity independently of which actions are selected. */
internal val videoFlyoutMenuHookPatch = patch {
    dependsOn(morpheOrderPatch, lithoFilterPatch, sharedResourceIdPatch, versionCheckPatch, bottomSheetFlyoutMenuPatch)

    execute {
        // Track the top-level player menu even when Hide player flyout menu is excluded.
        addLithoFilter("Lapp/morphe/extension/youtube/patches/components/PlayerFlyoutMenuFilter;")

        val flyoutBufferClass = classTarget("FlyoutBufferClassFingerprint class") { FlyoutBufferClassFingerprint.method.classDef }
        val bufferField = flyoutBufferClass.fieldOfType("[B")
        flyoutBufferClass.classDef.addInterface(DownloadActionsPatch.ProtocolBufferFieldInterface.descriptor)
        flyoutBufferClass.addMethod("patch_getBuffer", "()[B") { returnValue(thisObject.field(bufferField)) }

        fun addFlyoutVideoIdInterface(messageType: String) {
            val message = klass(messageType)
            // The video ID is the only String field initialized to an empty value.
            val videoIdStringField = message.method("<init>").point {
                string("")
                then(within = 3) {
                    opcode(Opcode.IPUT_OBJECT)
                    field { owner(messageType); type("Ljava/lang/String;") }
                }
            }.field("videoIdStringField")

            message.classDef.addInterface(DownloadActionsPatch.FlyoutMenuVideoIdInterface.descriptor)
            message.addMethod("patch_getVideoId", "()Ljava/lang/String;") {
                returnValue(thisObject.field(videoIdStringField))
            }
        }

        // Full watch history does not use Litho.
        FlyoutMenuItemMessageFingerprint.forEach {
            val messageType = point {
                literal(42357L)
                then(within = 11) { opcode(Opcode.INSTANCE_OF) }
            }.instruction.typeRef!!
            addFlyoutVideoIdInterface(messageType)
        }

        // Playlists in the "You" tab use a separate generated message on 20.21+.
        SingularGeneratedExtensionFingerprint.forEach {
            val messageType = point {
                invoke { name("registerDefaultInstance") }
                then(within = 3) { opcode(Opcode.SGET_OBJECT) }
            }.field().type
            addFlyoutVideoIdInterface(messageType)
        }

        FeedFlyoutBufferObjectFingerprint.before { DownloadActionsPatch.extractFlyoutVideoIdFromMap(param(1)) }

        FullHistoryFlyoutBufferObjectFingerprintMatch2.captureAs("bufferObject").after {
            DownloadActionsPatch.extractFlyoutVideoId(capture("bufferObject"))
        }

        val enumIntField = FeedFlyoutButtonsInitializerFingerprintMatch7.field("enumIntField")
        val enumMethod = FeedFlyoutButtonsInitializerFingerprintMatch8.callee("enumMethod")
        FeedFlyoutButtonsInitializerFingerprintMatch1.captureAs("enum").next {
            opcode(Opcode.CONST_4)
            then(within = ANYWHERE) { opcode(Opcode.IF_NEZ) }
        }.captureArgumentAs("text", 0).before {
            val button = call(enumMethod, capture("enum").field(enumIntField))
            DownloadActionsPatch.setCurrentFlyoutButton(button, capture("text"))
        }

        val feedBottomSheetFlyoutFingerprint =
            if (is_21_04_or_greater) ModernFeedBottomSheetFlyoutFingerprint
            else FeedBottomSheetFlyoutFingerprint

        addInMorpheOrder(feedBottomSheetFlyoutFingerprint, DownloadActionsPatch.setQueueBottomSheetFlyout) {
            feedBottomSheetFlyoutFingerprint.after { DownloadActionsPatch.setQueueBottomSheetFlyout(result) }
        }

        val popupWindowFlyouts = FeedPopupWindowFlyoutFingerprint.all
        check(popupWindowFlyouts.size in 2..4) { "Expected 2 to 4 popup window flyouts, found ${popupWindowFlyouts.size}" }
        popupWindowFlyouts.forEach {
            it.points {
                invokeVirtual {
                    owner("Landroid/widget/PopupWindow;")
                    name("setOnDismissListener")
                    params($$"Landroid/widget/PopupWindow$OnDismissListener;")
                    returns("V")
                }
            }.all.last().captureArgumentAs("popupWindow", 0).before {
                FlyoutUtils.setPopupWindowFlyout(capture("popupWindow"))
            }

            // The anchor of the show binds a Shorts player popup to its own menu instance.
            it.points {
                invokeVirtual {
                    owner("Landroid/widget/PopupWindow;")
                    name("showAtLocation")
                    params("Landroid/view/View;", "I", "I", "I")
                    returns("V")
                }
            }.all.firstOrNull()?.captureArgumentAs("popupWindow", 0)?.captureArgumentAs("anchor", 1)?.before {
                FlyoutUtils.setPopupWindowAnchor(capture("popupWindow"), capture("anchor"))
            }
        }
    }
}

@Suppress("unused")
val downloadActionsPatch = patch(HOOK_DOWNLOAD_ACTIONS.title) {
    description(HOOK_DOWNLOAD_ACTIONS.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(
        morpheOrderPatch,
        offlinePlayerHostPatch,
        authHookPatch,
        portableExportResources,
        videoInformationPatch,
        videoFlyoutMenuHookPatch,
        fixProtoLibraryPatch,
        toolBarHookPatch,
    )

    settings(youtubeSettings) { rows.sections() }

    execute {
        DownloadActionsPatch.isPatchIncluded.target.replace { returnTrue() }
        OfflinePlayer.createPlaybackEngine.target.replace {
            returnValue(OfflinePcmPlayer.create(param(0), param(1), param(2)))
        }
        // YouTube's main player does not request audio focus; notify the PCM player explicitly.
        hookPlayWhenReady(OfflinePlayer.onMainPlayerPlayWhenReady)

        addInMorpheOrder(offlineVideoEndpointFingerprint, DownloadActionsPatch.inAppVideoDownloadButtonOnClick) {
            offlineVideoEndpointFingerprint.before {
                whenTrue(DownloadActionsPatch.inAppVideoDownloadButtonOnClick(param(0), param(1), param(2))) {
                    returnVoid()
                }
            }
        }

        FeedFlyoutButtonsInitializerFingerprintMatch10.captureArgumentAs("runnable", 1).before {
            capture("runnable").assign(DownloadActionsPatch.replaceQueueButtonRunnable(capture("runnable")))
        }
        // Removes the right-side native queue badge when the action is overridden.
        FeedFlyoutButtonsInitializerFingerprint.points {
            invoke(Opcode.INVOKE_DIRECT, Opcode.INVOKE_STATIC) { returns("Landroid/graphics/drawable/Drawable;") }
            then { resultOf() }
        }.all.lastOrNull()?.captureAs("badge")?.after {
            capture("badge").assign(DownloadActionsPatch.hideQueueFlyoutBadge(capture("badge")))
        }
        if (!is_21_05_or_greater) {
            FeedFlyoutButtonsInitializerOnItemClickFingerprint.before {
                whenTrue(DownloadActionsPatch.replaceQueueOnItemClick(param(2))) { returnVoid() }
            }
        }

        hookPlaylistDownload()
        hookDownloadKeepAlive()

        // The Downloads page can be reached directly by a browse or as a command from the You tab.
        val browseIdCheck = browseEndpointCommandFingerprintMatch0.next { invokeVirtual { name("equals") } }
        val constant = browseEndpointCommandFingerprintMatch0.instruction.regA
        val browseIdArgument = if (browseIdCheck.instruction.invokeRegisters!!.first() == constant) 1 else 0
        browseIdCheck.captureArgumentAs("browseId", browseIdArgument).before {
            whenTrue(OfflineScreens.openLibraryInsteadOfBrowse(capture("browseId"))) { returnVoid() }
        }
        addInMorpheOrder(commandResolverFingerprint, OfflineScreens.openLibraryInsteadOfCommand) {
            commandResolverFingerprint.before {
                whenTrue(OfflineScreens.openLibraryInsteadOfCommand(param(0))) { returnVoid() }
            }
        }

        val youTabButtonHooked = hookYouTabDownloadsButton()
        rows.addPreference(
            listOfNotNull(
                "SETTINGS: HOOK_DOWNLOAD_ACTIONS",
                "SETTINGS: OFFLINE_DOWNLOAD_OPTIONS",
                "SETTINGS: OVERRIDE_PLAY_NEXT_IN_QUEUE",
                "SETTINGS: SHOW_OFFLINE_LIBRARY_BUTTON".takeIf { youTabButtonHooked },
            ).toTypedArray()
        )

        addValues(bundledResource("youtube/downloads", "strings.xml").inputStream())
        resources.copyResources("youtube/swipecontrols", "drawable", "revanced_ic_sc_brightness_auto.xml")
        HOOK_DOWNLOAD_ACTIONS.markIncluded()
    }

    afterDependents { installStockWatchPreference() }
}

private fun PatchRuntime.installStockWatchPreference() {
    // Spoof is optional, so wait until all selected patches have executed to consult its run-scoped status.
    if (!SPOOF_VIDEO_STREAMS.included || !installOfflineStockWatch()) return
    rows.addPreference(arrayOf("SETTINGS: OFFLINE_USE_YOUTUBE_PLAYER"))
    youtubeSettings.register(downloadActionsPatch, rows.sections())
}

private fun PatchRuntime.hookPlaylistDownload() {
    if (!is_21_04_or_greater) {
        // Before 21.04 the playlist header constructs a separate click listener.
        val onClickListenerClass = downloadPlaylistButtonOnClickFingerprintMatch0.previous {
            opcode(Opcode.INVOKE_VIRTUAL_RANGE)
            where { methodRef?.parameterTypes?.firstOrNull() == "Ljava/lang/String;" }
        }.instruction.methodRef!!.returnType

        klass(onClickListenerClass).method("onClick").point { invokeStatic { name("isEmpty") } }
            .captureArgumentAs("playlistId", 0, "Ljava/lang/String;").before {
                val id = capture("playlistId")
                id.assign(DownloadActionsPatch.inAppPlaylistDownloadButtonOnClick(id))
            }
    }

    // Newer playlist commands carry the id directly; older handlers can decode it from the endpoint.
    if ("Ljava/lang/String;" in offlinePlaylistEndpointFingerprint.parameterTypes) {
        offlinePlaylistEndpointFingerprint.before {
            whenTrue(DownloadActionsPatch.inAppPlaylistDownloadMenuOnClick(paramOfType("Ljava/lang/String;"))) {
                returnVoid()
            }
        }
    } else {
        check(!is_21_04_or_greater) {
            "YouTube ${manifest.versionName}: the 21.04+ playlist download command has no String playlist id"
        }
        val playlistIdField = offlinePlaylistEndpointFingerprint.point {
            opcode(Opcode.IGET_OBJECT)
            field { owner(OFFLINE_PLAYLIST_ENDPOINT_OUTER_CLASS_DESCRIPTOR); type("Ljava/lang/String;") }
        }.field("playlistIdField")

        offlinePlaylistEndpointFingerprint.point { checkCast(OFFLINE_PLAYLIST_ENDPOINT_OUTER_CLASS_DESCRIPTOR) }
            .captureAs("endpoint").after {
                val playlistId = capture("endpoint").field(playlistIdField)
                whenTrue(DownloadActionsPatch.inAppPlaylistDownloadMenuOnClick(playlistId)) { returnVoid() }
            }
    }

    setPlaylistDownloadButtonVisibilityFingerprintMatch0.captureAs("visible").after {
        val visible = capture("visible")
        visible.assign(DownloadActionsPatch.overridePlaylistDownloadButtonVisibility(visible))
    }
}

private fun PatchRuntime.hookDownloadKeepAlive() {
    // Only fork acquisition actions claim this stock dataSync service.
    val onCreate = offlineKeepAliveServiceOnCreateFingerprint.single()
    val service = klass(onCreate.owner)
    val superclass = requireNotNull(onCreate.method.classDef.superclass)
    onCreate.point {
        invokeDirect { owner(service.descriptor); params() }
        where { methodRef?.name != "<init>" }
    }.before {
        whenTrue(OfflineServiceHooks.onKeepAliveServiceCreate(thisObject)) { returnVoid() }
    }
    offlineKeepAliveServiceOnStartCommandFingerprint.single().before {
        whenTrue(OfflineServiceHooks.onKeepAliveServiceStartCommand(thisObject, param(0), param(2))) {
            returnValue(int(START_NOT_STICKY))
        }
    }

    if (offlineKeepAliveServiceOnDestroyFingerprint.all.isEmpty()) {
        // 21.13.164 inherits onDestroy. Preserve the inherited lifecycle.
        check(superclass == "Landroid/app/Service;") {
            "YouTube ${manifest.versionName}: dataSync service teardown changed ($superclass)"
        }
        service.addMethod("onDestroy", "()V", AccessFlags.PUBLIC) {
            OfflineServiceHooks.onKeepAliveServiceDestroy(thisObject)
            thisObject.callSuper(superclass, "onDestroy", "()V")
            returnVoid()
        }
    } else {
        offlineKeepAliveServiceOnDestroyFingerprint.single().before {
            whenTrue(OfflineServiceHooks.onKeepAliveServiceDestroy(thisObject)) {
                thisObject.callSuper(superclass, "onDestroy", "()V")
                returnVoid()
            }
        }
    }

    if (offlineKeepAliveServiceOnTimeoutFingerprint.all.isEmpty()) {
        // 20.05.46 predates Service.onTimeout(int, int). The platform's default is a no-op.
        check(superclass == "Landroid/app/Service;") {
            "YouTube ${manifest.versionName}: dataSync service timeout inheritance changed ($superclass)"
        }
        service.addMethod("onTimeout", "(II)V", AccessFlags.PUBLIC) {
            OfflineServiceHooks.onKeepAliveServiceTimeout(thisObject)
            returnVoid()
        }
    } else {
        offlineKeepAliveServiceOnTimeoutFingerprint.single().before {
            whenTrue(OfflineServiceHooks.onKeepAliveServiceTimeout(thisObject)) { returnVoid() }
        }
    }
}

private fun PatchRuntime.hookYouTabDownloadsButton(): Boolean {
    // The You tab builds its toolbar from page renderers in a loop (21.39.525: Lpvt;->aI).
    // Add a copy of YouTube's Settings button with the download icon and our library click action.
    val toolbarMenuItemClass = toolBarButtonFingerprint.owner
    val isToolbarMenuItemFactory: MethodRef.() -> Boolean = {
        returnType == toolbarMenuItemClass && parameterTypes.size == 4 && parameterTypes[2] == "Ljava/util/List;"
    }
    val addsMenuItem: PointMatch.() -> Unit = {
        invokeVirtual { paramCount(1) }
        argument(1) { resultOf(toolbarMenuItemClass) }
    }
    val builders = methods("You tab toolbar builders") {
        param(0, "Ljava/util/List;")
        calls { returns(toolbarMenuItemClass); hasParam("Ljava/util/List;") }
        callsMethod(isToolbarMenuItemFactory)
    }
    val factoryCalls = builders.points {
        invokeVirtual()
        where { methodRef?.isToolbarMenuItemFactory() == true }
    }.all
    val loopSites = builders.points {
        invokeVirtual()
        where { methodRef?.isToolbarMenuItemFactory() == true }
        then { opcode(Opcode.MOVE_RESULT_OBJECT) }
        then(block = addsMenuItem)
        then { opcode(Opcode.GOTO, Opcode.GOTO_16, Opcode.GOTO_32) }
    }.all
    if (factoryCalls.isEmpty() || factoryCalls.size != loopSites.size) {
        log.warn(
            "YouTube ${manifest.versionName}: Downloads toolbar unavailable " +
                "(${factoryCalls.size} menu factories, ${loopSites.size} append-loop sites).",
        )
        return false
    }
    factoryCalls.forEach { factoryCall ->
        val factoryReference = factoryCall.instruction.methodRef!!
        val rendererClass = factoryReference.parameterTypes[1]
        val factory = factoryCall
            .captureArgumentAs("toolbar", 0)
            .captureArgumentAs("context", 1)
            .captureArgumentAs("renderer", 2)
            .captureArgumentAs("extra", 4)
        factory.before { NavigationButtonsPatch.prepareToolbarDownloadsButton(capture("renderer")) }

        val add = factory.next {
            resultOf()
            then(block = addsMenuItem)
        }
        val addReference = add.instruction.methodRef!!
        add.captureArgumentAs("builder", 0).after {
            addDownloadsButton(rendererClass, factoryReference, addReference)
        }
    }
    hookToolBar(NavigationButtonsPatch.setToolbarDownloadsOnClickListener)
    return true
}

/** Adds YouTube's Settings button, rebuilt with the download icon, as the next menu item of the You tab toolbar. */
private fun CodeScope.addDownloadsButton(rendererClass: String, factory: MethodRef, add: MethodRef) {
    val bytes = NavigationButtonsPatch.takeToolbarDownloadsButton()
    whenNotNull(bytes) {
        val defaultRenderer = staticField(field(rendererClass, "a", rendererClass))
        val renderer = call(ProtobufClassParseByteArrayFingerprint, defaultRenderer, bytes).cast(rendererClass)
        val item = capture("toolbar").callVirtual(
            factory.definingClass, factory.name, factory.proto,
            capture("context"), renderer, newInstance("Ljava/util/ArrayList;"), capture("extra"),
        )
        capture("builder").callVirtual(add.definingClass, add.name, add.proto, item)
    }
}
