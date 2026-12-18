/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3014
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.jam

import app.morphe.extension.music.patches.jam.bindings.JamBar
import app.morphe.extension.music.patches.jam.bindings.JamUI
import app.morphe.extension.music.settings.JamSettings
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.mainactivity.mainActivityResolvePatch
import app.morphe.patches.music.utils.playservice.is_9_00_or_greater
import app.morphe.patches.music.utils.playservice.is_9_50_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.queue.nativeQueue
import app.morphe.patches.music.utils.queue.nativeQueueBridgePatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.music.video.information.videoInformationPatch
import app.morphe.patches.shared.mainactivity.injectOnCreateMethodCall
import app.morphe.patches.shared.mapping.resourceMappingPatch
import app.morphe.patches.shared.morpheOrderPatch
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.XmlElement
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.dex.Opcode
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.resourceRef
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onEnabled
import app.reseam.patch.settings.onSummary

private const val EXTENSION_PACKAGE = "app.morphe.extension.music.patches.jam"
private const val ACCESS_WIFI_STATE = "android.permission.ACCESS_WIFI_STATE"
private const val COMPANION_PACKAGE = "app.morphe.jam.companion"
private const val VERSION_WARNING = "Jam queue sharing requires YouTube Music 9.00 or newer. Skipping."
private const val SETTINGS_KEYS_PREFIX = "morphe_music_jam_"
private const val WATCH_WHILE_LAYOUT = "Lcom/google/android/apps/youtube/music/watchpage/ui/WatchWhileLayout;"
private const val TYPED_ARRAY = "Landroid/content/res/TypedArray;"
private const val PEEK_HEIGHT_ATTRIBUTE = 3L
private const val PEEK_HEIGHT_ATTRIBUTE_950 = 2L

private val rows = SettingsRows()
private var installed = false

/**
 * Lets nearby devices share one queue through the Jam Layer companion app.
 *
 * The Jam bar and the player edits work in an installed and in a mounted app. An installed app reaches the Jam Layer
 * directly, which needs the manifest entries of [jamBridgeManifestPatch]. A mounted app, which keeps the manifest of
 * the installed app, reaches the official Jam Layer through RVX Runtime instead.
 * The native queue it routes is shared with other patches through [nativeQueueBridgePatch]. Playback routing, the time
 * bar, palette, artwork, labels and the autoplay section follow the shared session through [installJamUi].
 */
@Suppress("unused")
val jamQueueSharingPatch = patch(MusicPatchStrings.jamQueueSharing) {
    description(MusicPatchStrings.jamQueueSharingDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(
        nativeQueueBridgePatch,
        sharedExtensionPatch,
        settingsPatch,
        mainActivityResolvePatch,
        videoInformationPatch,
        versionCheckPatch,
        resourceMappingPatch,
        morpheOrderPatch,
    )

    settings(musicSettings) { rows.sections() }

    execute {
        installed = false
        if (!is_9_00_or_greater) return@execute log.warn(VERSION_WARNING)

        val queue = nativeQueue ?: return@execute log.warn(
            "Jam queue sharing could not use the native queue bridge. Skipping.",
        )
        val jamQueue = try {
            resolveJamQueue(queue)
        } catch (error: Exception) {
            return@execute log.warn("Jam queue sharing could not resolve the queue: ${error.describe()}. Skipping.")
        }
        val ui = try {
            resolveJamUi(queue)
        } catch (error: Exception) {
            val reason = error.describe()
            return@execute log.warn("Jam queue sharing could not resolve the playback UI: $reason. Skipping.")
        }
        val peekHeight = resolvePeekHeight()
            ?: return@execute log.warn("Jam queue sharing could not find the bottom sheet peek height. Skipping.")

        installJamQueue(queue, jamQueue)
        installJamRow(queue)
        installJamUi(ui, queue.currentItem.accessor)
        installPeekHeight(peekHeight)
        addJamBar()
        addJamRows()
        JamUI.isPatchIncluded.target.alwaysReturn(true)
        installed = true
    }

    // Registered once the patch has applied, so a patch that skipped or rolled back leaves no call behind.
    afterDependents {
        if (installed) injectOnCreateMethodCall(JamUI.install)
    }
}

/**
 * Install-only: the direct bridge needs a service, the WiFi permission and the companion package in the manifest.
 * A mounted app keeps the manifest of the installed app and bridges through RVX Runtime.
 */
@Suppress("unused")
val jamBridgeManifestPatch = patch(MusicPatchStrings.jamBridgeManifest) {
    description(MusicPatchStrings.jamBridgeManifestDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(jamQueueSharingPatch)

    execute {
        if (!installed) return@execute

        addJamManifestEntries()
    }
}

/** Where in the queue resolvers the failure happened, so a warning from an unknown app version is actionable. */
private fun Throwable.resolverLine(): String {
    val frames = stackTrace.filter { it.fileName in RESOLVER_FILES }
    if (frames.isEmpty()) return "unknown location"

    return frames.take(MAX_RESOLVER_FRAMES).joinToString(" < ") { "${it.methodName}:${it.lineNumber}" }
}

private const val MAX_RESOLVER_FRAMES = 3
private val RESOLVER_FILES = setOf("JamQueue.kt", "JamUiAbi.kt")

private fun Throwable.describe() = "$message (${resolverLine()})"

private fun PatchRuntime.addJamManifestEntries() = manifest.edit {
    val manifestRoot = root
    val permissions = findByTag("uses-permission")
    if (permissions.none { it["android:name"] == ACCESS_WIFI_STATE }) {
        manifestRoot.appendChild(createElement("uses-permission").apply { this["android:name"] = ACCESS_WIFI_STATE })
    }

    findByTag("application").single().appendChild(
        createElement("service").apply {
            this["android:name"] = "$EXTENSION_PACKAGE.JamBridgeService"
            this["android:exported"] = "true"
        },
    )

    val companion = createElement("package").apply { this["android:name"] = COMPANION_PACKAGE }
    val queries = findByTag("queries").firstOrNull()
        ?: createElement("queries").also { manifestRoot.appendChild(it) }
    queries.appendChild(companion)
}

/** Puts the Jam bar above the player's tab strip. */
private fun PatchRuntime.addJamBar() {
    val tabs = checkNotNull(resources.id("id", "bottom_sheet_tabbed_view")) {
        "Missing bottom_sheet_tabbed_view"
    }

    resources.editXml("layout", "player_bottom_sheet") {
        val tabbedView = root.children.single { resourceRef(it["android:id"].orEmpty()) == tabs }

        root.insertBefore(
            createElement("$EXTENSION_PACKAGE.JamBar").apply {
                this["android:layout_width"] = "match_parent"
                this["android:layout_height"] = "48dp"
            },
            tabbedView,
        )
    }
}

private fun PatchRuntime.addJamRows() {
    listOf("enabled", "download", "controls", "companion_package").forEach { setting ->
        rows.add(CategoryType.PLAYER, "$SETTINGS_KEYS_PREFIX$setting", MusicPatchStrings.jamQueueSharingSection)
    }

    onAction(JamSettings.jamDownload) { JamUI.download(activity) }
    onAction(JamSettings.jamControls) { JamUI.open(activity) }
    onAction(JamSettings.jamCompanionPackage) { JamUI.configureCompanion(activity) }
    // A mounted app pairs with the official Jam Layer through RVX Runtime, so there is no package to choose.
    onSummary(JamSettings.jamCompanionPackage) { returnValue(JamUI.companionSummary()) }
    onEnabled(JamSettings.jamCompanionPackage) { returnValue(JamUI.companionConfigurable()) }
}

// 9.50 removed the attribute before bottomSheetPeekHeight, which is now styleable index 2.
private fun peekHeightAttribute() = if (is_9_50_or_greater) PEEK_HEIGHT_ATTRIBUTE_950 else PEEK_HEIGHT_ATTRIBUTE

private val peekHeightFingerprint = method("JamPeekHeightFingerprint") {
    name("<init>")
    params("Landroid/content/Context;", "Landroid/util/AttributeSet;")
    custom { owner == WATCH_WHILE_LAYOUT }
}

/**
 * The player's bottom sheet reads its collapsed height once, which the Jam bar adds to: the dimension read right
 * after the attribute's index.
 */
private fun resolvePeekHeight(): PointTarget? = try {
    val attribute = peekHeightAttribute()
    val read = if (is_9_50_or_greater) {
        // Index 2 is common, so only the read right after it counts.
        peekHeightFingerprint.points { literal(attribute) }.all.mapNotNull { index ->
            runCatching {
                index.next { invokeVirtual { owner(TYPED_ARRAY); name("getDimensionPixelSize") } }
                    .takeIf { it.index == index.index + 1 }
            }.getOrNull()
        }.single()
    } else {
        peekHeightFingerprint.point { literal(attribute) }
            .next { invokeVirtual { owner(TYPED_ARRAY); name("getDimensionPixelSize") } }
    }
    read.next { opcode(Opcode.MOVE_RESULT) }.takeIf { it.index >= 0 }
} catch (error: Exception) {
    null
}

private fun installPeekHeight(point: PointTarget) {
    point.captureAs("peek", "I").after {
        capture("peek").assign(JamBar.getBottomSheetPeekHeight(thisObject, capture("peek")))
    }
}
