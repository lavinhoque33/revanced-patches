// Modified by lavinhoque33, 2026-12-04.
// Modified by lavin33, 2026-12-04.

/*
 * Copyright 2026 Morphe.
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-05.
 */

package app.morphe.patches.youtube.misc.privacy.ghostplay

import app.morphe.extension.youtube.patches.ghostplay.bindings.GhostChannelManagerDialog
import app.morphe.extension.youtube.patches.ghostplay.bindings.GhostHistoryDialog
import app.morphe.extension.youtube.patches.ghostplay.bindings.GhostPlayPatch
import app.morphe.extension.youtube.patches.ghostplay.bindings.GhostPlayToolbarButton
import app.morphe.extension.youtube.patches.ghostplay.bindings.GhostExternalLinks
import app.morphe.extension.youtube.settings.GhostSettings
import app.morphe.extension.youtube.settings.PreferenceIcons
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.extension.youtube.videoplayer.bindings.GhostPlayButton
import app.morphe.patches.shared.bundledResource
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.descendants
import app.morphe.patches.shared.misc.request.buildRequestPatch
import app.morphe.patches.shared.misc.request.hasNativeMediaHeaderBridge
import app.morphe.patches.shared.misc.request.hasNativeMediaRequestHook
import app.morphe.patches.shared.misc.request.hookBuildRequest
import app.morphe.patches.shared.misc.request.hookMediaRequest
import app.morphe.patches.shared.misc.request.mediaRequestPatch
import app.morphe.patches.shared.settings.addTranslations
import app.morphe.patches.shared.trackingurlhook.hookTrackingUrl
import app.morphe.patches.shared.trackingurlhook.trackingUrlHookPatch
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.player.overlaybuttons.overlayButtonsPatch
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.navigation.addBrowseIdHook
import app.morphe.patches.youtube.utils.navigation.addSearchResultsHook
import app.morphe.patches.youtube.utils.navigation.browseIdHookPatch
import app.morphe.patches.youtube.utils.navigation.navigationBarHookPatch
import app.morphe.patches.youtube.utils.playercontrols.injectControl
import app.morphe.patches.youtube.utils.playercontrols.playerControlsPatch
import app.morphe.patches.youtube.utils.playservice.is_20_26_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.utils.toolbar.hookToolBarWithImageView
import app.morphe.patches.youtube.utils.toolbar.toolBarHookPatch
import app.morphe.patches.youtube.video.information.hookVideoInformation
import app.morphe.patches.youtube.video.information.videoInformationPatch
import app.morphe.patches.youtube.video.playerresponse.Hook
import app.morphe.patches.youtube.video.playerresponse.addPlayerResponseMethodHook
import app.morphe.patches.youtube.video.videoid.hookVideoId
import app.reseam.patch.settings.whenEnabled
import app.reseam.patch.reserveLocal
import app.reseam.patch.dex.opcode
import app.reseam.patch.PatchRuntime
import app.reseam.patch.RunList
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.types.MethodRef
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.patch
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.resourceRef
import app.reseam.patch.settings.SettingsPage
import app.reseam.patch.settings.enabledWhile
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onChange
import app.reseam.patch.settings.onEnabled
import app.reseam.patch.settings.onSummary
import app.reseam.patch.settings.section

private val included = RunList<Boolean>()
private val ghostPage = SettingsPage(
    "morphe_ghost_play_screen", YouTubeSettingsStrings.pageMorpheGhostPlayScreenTitle,
    parent = YouTubeSettingsPages.general, order = 10, summary = YouTubeSettingsStrings.pageMorpheGhostPlayScreenSummary,
    icon = PreferenceIcons.icon("account_switcher_key"),
)
private val ghostOptions = listOf(
    GhostSettings.ghostPlayModeActive,
    GhostSettings.ghostPlayToolbarButton, GhostSettings.ghostPlayFlyoutButton, GhostSettings.ghostPlayPlayerButton,
    GhostSettings.ghostPlayPersistMode, GhostSettings.ghostPlayAnonymizeRequests, GhostSettings.ghostPlayAutoShorts,
    GhostSettings.ghostPlayAutoSearch, GhostSettings.ghostPlayLocalHistory,
)

@Suppress("unused")
val ghostPlayPatch = patch(YouTubePatchStrings.ghostPlay) {
    description(YouTubePatchStrings.ghostPlayDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(
        sharedExtensionPatch, versionCheckPatch, playerControlsPatch, overlayButtonsPatch, videoInformationPatch,
        navigationBarHookPatch, browseIdHookPatch, toolBarHookPatch, trackingUrlHookPatch, buildRequestPatch,
        mediaRequestPatch,
    )
    settings(youtubeSettings) {
        if (included.values.isEmpty()) emptyList() else listOf(
            section(ghostPage, YouTubeSettingsStrings.pageMorpheGhostPlayScreenTitle,
                GhostSettings.ghostPlayEnabled, *ghostOptions.toTypedArray(), GhostSettings.ghostPlayChannelsManager,
                GhostSettings.ghostPlayHistoryLimit, GhostSettings.ghostPlayHistoryView),
        ) + if (externalLinksIncluded.values.isEmpty()) emptyList() else listOf(
            section(ghostPage, YouTubeSettingsStrings.pageMorpheGhostPlayScreenTitle,
                GhostSettings.ghostPlayExternalLinks, GhostSettings.ghostPlayExternalLinksShare),
        )
    }

    execute {
        if (!is_20_26_or_greater) {
            log.warn("Ghost mode not applied: pre-20.26 tracking and native header linkage is unverified.")
            return@execute
        }
        if (!hasNativeMediaHeaderBridge() || !hasNativeMediaRequestHook()) {
            log.warn("Ghost mode not applied: the native NetFetch header bridge is unavailable.")
            return@execute
        }
        if (!installTrackingGuards()) {
            log.warn("Ghost mode not applied: the required watch-time tracking sites were not found.")
            return@execute
        }

        hookTrackingUrl(GhostPlayPatch.blockTrackingUrl)
        hookBuildRequest(GhostPlayPatch.overrideRequestHeaders, hookHeader = true, includeBody = true)
        hookMediaRequest(GhostPlayPatch.onMediaRequest, replacesRequest = true)
        addPlayerResponseMethodHook(Hook.VideoId(GhostPlayPatch.onVideoResponse))
        hookVideoId(GhostPlayPatch.onVideoStarted)
        hookVideoInformation(GhostPlayPatch.onVideoMetadata)
        hookToolBarWithImageView(GhostPlayToolbarButton.onToolbarButton)
        addBrowseIdHook(GhostPlayToolbarButton.setBrowseId)
        addSearchResultsHook(GhostPlayToolbarButton.clearBrowseId)
        injectControl(GhostPlayButton.initializeButton, GhostPlayButton.setVisibility,
            GhostPlayButton.setVisibilityImmediate, GhostPlayButton.setVisibilityNegatedImmediate, topControl = false)
        addOverlayResources()
        if (installExternalLinks()) {
            enabledWhile(GhostSettings.ghostPlayExternalLinks, GhostSettings.ghostPlayEnabled)
            enabledWhile(GhostSettings.ghostPlayExternalLinksShare, GhostSettings.ghostPlayEnabled)
            // The mounted app has no share activity. Its share target lives in RVX Runtime and follows these.
            onChange(GhostSettings.ghostPlayExternalLinksShare) { GhostExternalLinks.syncShareTarget() }
            onChange(GhostSettings.ghostPlayEnabled) { GhostExternalLinks.syncShareTarget() }
            onSummary(GhostSettings.ghostPlayExternalLinksShare) { returnValue(GhostExternalLinks.shareSummary()) }
            GhostExternalLinks.isPatchIncluded.target.alwaysReturn(true)
            externalLinksIncluded.add(true)
        }

        ghostOptions.forEach { enabledWhile(it, GhostSettings.ghostPlayEnabled) }
        enabledWhile(GhostSettings.ghostPlayChannelsManager, GhostSettings.ghostPlayEnabled)
        enabledWhile(GhostSettings.ghostPlayHistoryLimit, GhostSettings.ghostPlayEnabled)
        enabledWhile(GhostSettings.ghostPlayHistoryView, GhostSettings.ghostPlayEnabled)
        onEnabled(GhostSettings.ghostPlayHistoryLimit) {
            whenEnabled(GhostSettings.ghostPlayLocalHistory) { returnTrue() }
            returnFalse()
        }
        onEnabled(GhostSettings.ghostPlayHistoryView) {
            whenEnabled(GhostSettings.ghostPlayLocalHistory) { returnTrue() }
            returnFalse()
        }
        onAction(GhostSettings.ghostPlayChannelsManager) { GhostChannelManagerDialog.show(activity, nullObject) }
        onAction(GhostSettings.ghostPlayHistoryView) { GhostHistoryDialog.showHistoryDialog(activity, nullObject) }
        GhostPlayPatch.isPatchIncluded.target.alwaysReturn(true)
        included.add(true)
    }
}

private val externalLinksIncluded = RunList<Boolean>()
private const val URL_ACTIVITY = "Lcom/google/android/apps/youtube/app/application/Shell_UrlActivity;"
private const val INTENT = "Landroid/content/Intent;"
private const val ACTIVITY = "Landroid/app/Activity;"

private val externalLinkResolver = methods("Ghost link resolver") {
    inClass(klass(URL_ACTIVITY))
    params("Z")
    returns("Z")
    calls(MethodRef(INTENT, "getData", "()Landroid/net/Uri;"))
}

private val externalLinkStart = methods("Ghost link dispatch") {
    inClass(klass(URL_ACTIVITY))
    name("startActivity")
    params(INTENT)
    returns("V")
}

private val activityFactory = methods("Ghost chooser activity factory") {
    inClass(klass("Landroidx/core/app/CoreComponentFactory;"))
    name("instantiateActivity")
    params("Ljava/lang/ClassLoader;", "Ljava/lang/String;", INTENT)
    returns(ACTIVITY)
}

private fun PatchRuntime.installExternalLinks(): Boolean {
    val resolve = externalLinkResolver.all.singleOrNull()
    val start = externalLinkStart.all.singleOrNull()
    val factory = activityFactory.all.singleOrNull()
    if (resolve == null || start == null || factory == null) {
        log.warn("Ghost external links not applied: could not resolve the URL activity hooks.")
        return false
    }

    // Only the private alias and prompt action get the chooser. The stock URL activity keeps its
    // entire lifecycle, including the peer initialization before its parent handles the intent.
    factory.before {
        val chooser = GhostExternalLinks.createPromptActivity(param(1), param(2))
        whenNotNull(chooser) { returnValue(chooser) }
    }
    resolve.before { whenFalse(GhostExternalLinks.onResolveLink(thisObject)) { returnFalse() } }
    start.before { whenTrue(GhostExternalLinks.shouldBlockStart(thisObject)) { returnVoid() } }
    return true
}

/**
 * Install-only: the share target activity needs a new Android manifest entry. The mounted app shares through
 * RVX Runtime instead, and its share row, hooks and sync live in [ghostPlayPatch].
 */
@Suppress("unused")
val ghostShareTargetPatch = patch(YouTubePatchStrings.ghostShareTarget) {
    description(YouTubePatchStrings.ghostShareTargetDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(ghostPlayPatch)

    execute {
        if (externalLinksIncluded.values.isEmpty()) return@execute
        manifest.edit {
            findByTag("application").single().appendChild(createElement("activity").apply {
                this["android:name"] = "app.morphe.extension.youtube.patches.ghostplay.GhostShareActivity"
                this["android:excludeFromRecents"] = "true"
                this["android:noHistory"] = "true"
                this["android:theme"] = "@android:style/Theme.Translucent.NoTitleBar"
                this["android:exported"] = "true"
                this["android:enabled"] = "false"
                this["android:label"] = "@string/morphe_ghost_play_share_label"
                appendChild(createElement("intent-filter").apply {
                    appendChild(createElement("action").apply { this["android:name"] = "android.intent.action.SEND" })
                    appendChild(createElement("category").apply {
                        this["android:name"] = "android.intent.category.DEFAULT"
                    })
                    appendChild(createElement("data").apply { this["android:mimeType"] = "text/plain" })
                })
            })
        }
        GhostExternalLinks.isShareTargetIncluded.target.alwaysReturn(true)
    }
}

private fun installTrackingGuards(): Boolean {
    val start = runCatching { stats2Ping.method }.getOrNull() ?: return false
    val logEvent = runCatching { stats2LogEvent.method }.getOrNull() ?: return false
    val stats2Id = runCatching { stats2DocId.instruction.fieldRef }.getOrNull() ?: return false
    val segment = runCatching { stats3Segment.method }.getOrNull() ?: return false
    val stats3Id = runCatching { stats3VideoId.instruction.fieldRef }.getOrNull() ?: return false
    val trackingUri = runCatching { ptrackingUri.index }.getOrNull() ?: return false
    if (start.owner != stats2Id.definingClass || logEvent.owner != stats2Id.definingClass || segment.owner != stats3Id.definingClass ||
        trackingUri != 1) return false

    val enter = stats3Segment.point { opcode(Opcode.MONITOR_ENTER) }
    val body = segment.instructions
    val enterIndex = enter.index
    if (enterIndex !in 0..3 || enterIndex + 2 >= body.size) return false
    val first = body[enterIndex + 1].opcode ?: return false
    val second = body[enterIndex + 2].opcode
    if ((first != Opcode.CONST_STRING || second != Opcode.IGET_BOOLEAN) &&
        (enterIndex != 0 || first != Opcode.IGET_BOOLEAN || second != Opcode.IF_EQZ)) return false

    val cleanupIndex = body.indices.lastOrNull { index ->
        val insn = body[index]
        val call = insn.methodRef
        insn.opcode == Opcode.INVOKE_DIRECT && call?.definingClass == segment.owner && call.proto == "()V" &&
            (index + 1..index + 2).any { reset ->
                (reset == index + 1 || body[index + 1].opcode == Opcode.CONST_4) &&
                    body.getOrNull(reset)?.opcode == Opcode.IPUT_BOOLEAN &&
                    body.getOrNull(reset + 1)?.opcode == Opcode.MONITOR_EXIT &&
                    body.getOrNull(reset + 2)?.opcode == Opcode.RETURN_VOID
            }
    } ?: return false
    val cleanupRef = requireNotNull(body[cleanupIndex].methodRef)
    val cleanup = stats3Segment.points { where { methodRef == cleanupRef && opcode == Opcode.INVOKE_DIRECT } }
        .all.lastOrNull() ?: return false
    if (cleanup.index != cleanupIndex) return false
    val reset = cleanup.next { opcode(Opcode.IPUT_BOOLEAN) }
    // The skip jumps to the cleanup call, so the value the reset stores must already be set on that path, or ART
    // rejects the method. When the reset's value is written before the cleanup, guard right after that write.
    val segmentOpen = reset.writer(1)
    val openIndex = runCatching { segmentOpen.index }.getOrNull() ?: return false
    val guard = if (openIndex > cleanupIndex) {
        enter.next { opcode(first) }
    } else {
        // Only the "already released" early return may run calls before the guard.
        val released = (enterIndex + 1 until openIndex).lastOrNull { body[it].opcode == Opcode.RETURN_VOID }
            ?: enterIndex
        if (openIndex <= enterIndex || (released + 1 until openIndex).any { body[it].methodRef != null }) return false
        segmentOpen
    }
    val ghostSegment = stats3Segment.reserveLocal("skipWatchTimeLog", "Z")

    stats2Ping.before { whenTrue(GhostPlayPatch.shouldBlockStats(thisObject.field(stats2Id))) { returnVoid() } }
    stats2LogEvent.before { whenTrue(GhostPlayPatch.shouldBlockStats(thisObject.field(stats2Id))) { returnVoid() } }
    guard.after {
        whenTrue(GhostPlayPatch.shouldBlockStats(thisObject.field(stats3Id))) {
            local(ghostSegment).assign(bool(true))
            jumpTo(cleanup)
        }
    }
    reset.captureArgumentAs("segmentOpen", 1, "Z").before {
        whenTrue(local(ghostSegment)) { capture("segmentOpen").assign(bool(false)) }
    }
    ptrackingUri.captureAs("uri").after { whenTrue(GhostPlayPatch.shouldBlockPtracking(capture("uri"))) { returnVoid() } }
    return true
}

private fun PatchRuntime.addOverlayResources() {
    resources.copyResources("ghostplay", "drawable", *listOf(
        "button_off", "button_off_bold", "button_on", "button_on_bold", "channels", "channels_bold", "flyout",
        "power", "timer", "open_normally",
    ).map { "morphe_ghost_play_$it.xml" }.toTypedArray())
    bundledResource("ghostplay", "strings.tsv").decodeToString().lineSequence()
        .filter { it.isNotEmpty() && !it.startsWith('#') }
        .forEach { row -> resources.addString(row.substringBefore('	'), row.substringAfter('	')) }
    // Languages with translated Ghost mode strings; they go in after the default strings they translate.
    addTranslations("ghostplay", setOf("ja-rJP", "tr-rTR", "ru-rRU", "uk-rUA"))
    resources.addId("morphe_ghost_play_button")
    resources.addId("morphe_ghost_play_button_placeholder")
    fun id(type: String, name: String) = requireNotNull(resources.id(type, name))
    val slotId = id("id", "revanced_loop_segment_button")
    val placeholderId = id("id", "revanced_loop_segment_button_placeholder")
    for (layout in listOf("youtube_controls_bottom_ui_container", "youtube_video_exploder_controls_bottom_ui_container")) {
        if (!resources.exists("layout", layout)) continue
        resources.editXml("layout", layout) {
            val container = root.descendants().firstOrNull { node ->
                node.children.any { resourceRef(it["android:id"].orEmpty()) == slotId }
            } ?: return@editXml
            val slot = container.children.first { resourceRef(it["android:id"].orEmpty()) == slotId }
            val placeholder = container.children.firstOrNull {
                resourceRef(it["android:id"].orEmpty()) == placeholderId
            } ?: return@editXml
            val ghost = slot.clone()
            ghost.setResourceRef("android:id", id("id", "morphe_ghost_play_button"))
            ghost.setResourceRef("android:src", id("drawable", "morphe_ghost_play_button_off"))
            ghost.setResourceRef("android:contentDescription", id("string", "morphe_ghost_play_dialog_title"))
            ghost["android:visibility"] = "gone"
            val ghostPlaceholder = placeholder.clone()
            ghostPlaceholder.setResourceRef("android:id", id("id", "morphe_ghost_play_button_placeholder"))
            container.insertBefore(ghost, slot)
            container.insertBefore(ghostPlaceholder, slot)
        }
    }
}
