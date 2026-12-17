/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/2269
 * https://github.com/MorpheApp/morphe-patches/pull/3033
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.music.layout.lyrics

import app.morphe.extension.music.patches.lyrics.bindings.DeviceLyricsTab
import app.morphe.extension.music.patches.lyrics.bindings.LockScreenLyrics
import app.morphe.extension.music.patches.lyrics.bindings.LyricsBridge
import app.morphe.extension.music.patches.lyrics.bindings.LyricsButtonPatch
import app.morphe.extension.music.patches.lyrics.bindings.LyricsPanelInstaller
import app.morphe.extension.music.patches.lyrics.bindings.LyricsPatch
import app.morphe.extension.music.patches.lyrics.bindings.MiniPlayerLyrics
import app.morphe.extension.music.settings.LyricsSettings
import app.morphe.extension.music.settings.MusicSettingsStrings
import app.morphe.extension.music.settings.preference.bindings.LyricsAbout
import app.morphe.extension.music.settings.preference.bindings.LyricsClearCache
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.player.components.ModernMiniPlayerConstructorFingerprintMatch1
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC_THIRD_PARTY_LYRICS
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.litho.lithoFilterPatch
import app.morphe.patches.music.utils.patch.PatchList.THIRD_PARTY_LYRICS
import app.morphe.patches.music.utils.playservice.is_9_00_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.proto.elementProtoParserHookPatch
import app.morphe.patches.music.utils.proto.hasElementProtoParser
import app.morphe.patches.music.utils.proto.hookElement
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.music.video.information.videoInformationPatch
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.descendants
import app.morphe.patches.shared.litho.addLithoFilter
import app.morphe.patches.shared.mapping.resourceMappingPatch
import app.morphe.patches.shared.misc.fix.proto.ProtobufClassParseByteArrayFingerprint
import app.morphe.patches.shared.misc.fix.proto.ProtobufClassParseByteArrayWithRegistryFingerprint
import app.morphe.patches.shared.misc.media.MediaSessionSetMetadataFingerprintMatch0
import app.morphe.patches.shared.misc.media.MediaSessionSetPlaybackStateFingerprintMatch0
import app.morphe.patches.shared.misc.media.hookMediaSessionArgument
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.morpheOrderPatch
import app.reseam.patch.PatchRuntime
import app.reseam.patch.XmlDocument
import app.reseam.patch.XmlElement
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.methodTarget
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.resourceRef
import app.reseam.patch.settings.StringRef
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onSummary

private const val LYRICS_PANEL_FILTER =
    "Lapp/morphe/extension/music/patches/components/LyricsPanelFilter;"

private const val PLAYER_LIVE_LYRICS_VIEW =
    "app.morphe.extension.music.patches.lyrics.ui.PlayerLiveLyricsView"

private val PLAYER_LIVE_LYRICS_STRIP = """
    <$PLAYER_LIVE_LYRICS_VIEW xmlns:android="http://schemas.android.com/apk/res/android"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:visibility="gone" />
""".trimIndent()

private val rows = SettingsRows()

@Suppress("unused")
val lyricsPatch = patch(THIRD_PARTY_LYRICS.title) {
    description(THIRD_PARTY_LYRICS.summary)
    dependsOn(
        sharedExtensionPatch,
        settingsPatch,
        lithoFilterPatch,
        videoInformationPatch,
        versionCheckPatch,
        morpheOrderPatch,
        elementProtoParserHookPatch,
        resourceMappingPatch,
    )

    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC_THIRD_PARTY_LYRICS)

    settings(musicSettings) { rows.sections() }

    execute {
        // The copy, romanize, and jump-to-current buttons need their icons whether or not the patches
        // that own these resources are applied.
        resources.copyResources(
            "music/lyrics",
            "drawable",
            "morphe_yt_copy_bold.xml",
            "morphe_yt_romanize.xml",
            "morphe_yt_crosshair.xml",
        )

        if (!is_9_00_or_greater) {
            log.warn("Third-party lyrics is not supported in this version. Use YouTube Music 9.00.00 or later.")
            return@execute
        }

        THIRD_PARTY_LYRICS.markIncluded()

        addLyricsPreferences()
        onAction(LyricsSettings.lyricsClearCache) { LyricsClearCache.show(activity) }
        onSummary(LyricsSettings.lyricsClearCache) { returnValue(LyricsClearCache.summary()) }
        onSummary(LyricsSettings.lyricsAbout) { returnValue(LyricsAbout.summary()) }

        // The live lyrics strip goes below the title and artist of the player.
        addPlayerLiveLyricsStrip()

        // The panel content is built by Elements, so there is no view to hook. The timed
        // lyrics component is the earliest signal that the opened panel is the lyrics one.
        addLithoFilter(LYRICS_PANEL_FILTER)

        // The server disables the Lyrics button under the player for tracks it has no lyrics
        // for, so it is enabled again to open the panel with the third-party lyrics. A version
        // without the hook keeps the disabled button; the lyrics tab is enabled in either case.
        if (hasElementProtoParser()) {
            hookElement(LyricsButtonPatch.enableLyricsButton)

            if (!hookLyricsCommandResolver()) {
                log.warn("Live lyrics strip: off-screen Lyrics action unavailable; using the player tab or button.")
            }
        } else {
            log.warn("The Lyrics button of tracks without official lyrics cannot be enabled in this version.")
        }

        // The app builds the watch next response of device files itself, with only a Songs tab,
        // so there is no lyrics tab to show the panel in. A lyrics tab is added to that response,
        // and the page of the tab is replaced with one that only holds the panel.
        val tabRendererType = requireNotNull(SideloadedWatchNextResponseFingerprintMatch1.instruction.typeRef)
        val tabType = SideloadedWatchNextResponseFingerprintMatch4.field().owner
        val tabDefaultInstance = SideloadedWatchNextResponseFingerprint.point {
            opcode(Opcode.SGET_OBJECT)
            field { owner(tabType); type(tabType) }
        }.field()

        // Only the Songs tab is added, in either of the paths that build the response.
        val addTabCalls = SideloadedWatchNextResponseFingerprint.points { invoke { params(tabType); returns("V") } }
        val addTabMethod = requireNotNull(addTabCalls.all.last().instruction.methodRef)
        addTabCalls.forEach {
            captureArgumentAs("tabsBuilder", 0).after { DeviceLyricsTab.addTab(capture("tabsBuilder")) }
        }

        LyricsBridge.defaultTab.implement { returnValue(staticField(tabDefaultInstance)) }

        // The app's own parser of generated messages takes the default instance and the bytes.
        val messageType = ProtobufClassParseByteArrayFingerprint.parameterTypes.first()
        LyricsBridge.parseTab.implement {
            returnValue(call(ProtobufClassParseByteArrayFingerprint, param(0).cast(messageType), param(1)))
        }
        LyricsBridge.appendTab.implement {
            param(0).cast(addTabMethod.definingClass).callVirtual(
                addTabMethod.definingClass,
                addTabMethod.name,
                addTabMethod.proto,
                param(1).cast(tabType),
            )
            returnVoid()
        }

        val tabbedViewField = TabControllerAddTabFingerprintMatch1.field()
        val tabModelType = TabControllerAddTabFingerprint.parameterTypes.first()
        val tabRendererField = tabModelConstructorFingerprintMatch0(tabModelType, tabRendererType).field()

        TabControllerAddTabFingerprint.before {
            param(2).assign(
                DeviceLyricsTab.onAddTab(thisObject.field(tabbedViewField), thisObject, param(0), param(2))
            )
        }

        // Like the app, only check the tab renderer for null before casting it.
        LyricsBridge.serializeTabRenderer.implement {
            val renderer = param(0).cast(tabModelType).field(tabRendererField)
            whenNull(renderer) { returnNull() }
            returnValue(renderer.cast(tabRendererType).callVirtual(tabRendererType, "toByteArray", "()[B"))
        }

        LyricsBridge.removeTab.implement {
            param(0).cast(TabControllerRemoveTabFingerprint.owner)
                .call(TabControllerRemoveTabFingerprint, param(1).cast(tabModelType))
            returnVoid()
        }

        // Some accounts get lyrics as a player tab instead of an engagement panel. A tab page can
        // be built long before it is selected, so the litho filter alone can't install the panel.
        TabbedViewTabSelectedFingerprint.before { LyricsPanelInstaller.onTabSelected(thisObject) }

        // Some accounts get the panel without a heading, and then nothing in the view tree
        // tells the lyrics panel from the other panels sharing the same container. The panel
        // the app itself put in the container is what tells them apart. Panels with a
        // heading do not need this, so a miss here leaves the rest of the patch working.
        val engagementPanelType = runCatching { hookEngagementPanelChanged() }.onFailure {
            log.warn(
                "Engagement panel controller not found, a lyrics panel shown without a " +
                    "heading will not be used: ${it.message}"
            )
        }.getOrNull()

        // The panel identifier says which panel this is in any language, and with or without
        // a heading. The app reads it with a static helper taking the panel renderer, and the
        // panel hands out its renderer through the only method of the panel type that takes
        // nothing and returns that type.
        if (engagementPanelType != null) {
            val identifierHelper = requireNotNull(PanelIdentifierFingerprintMatch0.instruction.methodRef)
            val rendererType = identifierHelper.parameterTypes.single()
            val panelClass = requireNotNull(bytecode.findClass(engagementPanelType))
            val rendererGetter = panelClass.methods.single { method ->
                method.parameterTypes.isEmpty() && method.returnType == rendererType
            }

            LyricsBridge.panelIdentifier.implement {
                val panel = param(0).cast(engagementPanelType)
                val renderer = if (panelClass.isInterface) {
                    panel.callInterface(rendererGetter.owner, rendererGetter.name, rendererGetter.proto)
                } else {
                    panel.callVirtual(rendererGetter.owner, rendererGetter.name, rendererGetter.proto)
                }
                whenNull(renderer) { returnNull() }
                returnValue(
                    callStatic(identifierHelper.definingClass, identifierHelper.name, identifierHelper.proto, renderer)
                )
            }
        } else {
            LyricsBridge.panelIdentifier.implement { returnNull() }
        }

        MediaSessionSetMetadataFingerprintMatch0.hookMediaSessionArgument(LyricsPatch.onSetMetadata)
        MediaSessionSetMetadataFingerprintMatch0
            .hookMediaSessionArgument(MiniPlayerLyrics.onMediaSessionSetMetadata, withSession = true)
        MediaSessionSetMetadataFingerprintMatch0
            .hookMediaSessionArgument(LockScreenLyrics.onMediaSessionSetMetadata, withSession = true)

        MediaSessionSetPlaybackStateFingerprintMatch0.hookMediaSessionArgument(LyricsPatch.onSetPlaybackState)

        // The miniplayer constructor looks up the title and subtitle of the miniplayer, which is where the lyrics
        // line is written.
        if (LyricsMiniPlayerConstructorFingerprint.all.size == 1) {
            ModernMiniPlayerConstructorFingerprintMatch1.captureArgumentAs("parent", 0).before {
                MiniPlayerLyrics.onMiniPlayerViewCreated(capture("parent"))
            }
        } else {
            log.warn(
                "Show Miniplayer Lyrics: the miniplayer was not found in ${manifest.versionName}. " +
                    "The setting has no effect."
            )
        }

        // Explicit playback controls keep the lyrics clock in sync before MediaSession reports the change.
        if (LyricsPauseVideoFingerprint.all.size == 1 && LyricsPlayVideoFingerprint.all.size == 1) {
            LyricsPauseVideoFingerprint.single().before { LyricsPatch.onPauseVideo() }
            LyricsPlayVideoFingerprint.single().before { LyricsPatch.onPlayVideo() }
        } else {
            log.warn("Third-party lyrics: playback clock hooks unavailable on ${manifest.versionName}.")
        }
    }
}

/**
 * Adds the live lyrics strip to the player layout. A server flag on 9.39+ can inflate the deferred
 * watch_while_layout_player instead of watch_while_layout, so both get the strip.
 */
private const val LYRICS_COMMAND_RESOLVER =
    "Lapp/morphe/extension/music/patches/lyrics/LyricsButtonPatch\$CommandResolver;"
private const val EXTENSION_REGISTRY = "Lcom/google/protobuf/ExtensionRegistryLite;"

/** The Music tap dispatcher (also used by Playlist Track Tap). Optional: without it only the strip action is lost. */
private val lyricsCommandResolverFingerprint = methods("lyricsCommandResolverFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    paramCount(2)
    param(1, "Ljava/util/Map;")
    calls { owner("Ljava/util/concurrent/Executor;"); name("execute") }
    stringsContaining("Unknown command not resolved")
    custom { parameterTypes.first().startsWith("L") }
}

/** Reuses the Music tap dispatcher; the tab and mounted action remain usable without this hook. */
private fun PatchRuntime.hookLyricsCommandResolver(): Boolean {
    val resolver = lyricsCommandResolverFingerprint.all.singleOrNull() ?: return false
    val commandType = resolver.parameterTypes.first()
    val defaultInstance = bytecode.findClass(commandType)?.staticFields
        ?.singleOrNull { it.fieldType == commandType && AccessFlags.PUBLIC.isSet(it.accessFlags) }?.ref
        ?: return false
    val owner = klass(resolver.owner)

    owner.classDef.addInterface(LYRICS_COMMAND_RESOLVER)
    owner.addMethod("patch_resolveLyricsCommand", "([B)V", AccessFlags.PUBLIC) {
        val registry = callStatic(EXTENSION_REGISTRY, "getGeneratedRegistry", "()$EXTENSION_REGISTRY")
        val command = call(ProtobufClassParseByteArrayWithRegistryFingerprint, staticField(defaultInstance),
            param(0), registry).cast(commandType)

        thisObject.call(resolver, command, newInstance("Ljava/util/HashMap;"))
        returnVoid()
    }
    resolver.before { LyricsButtonPatch.setCommandResolver(thisObject.cast(LYRICS_COMMAND_RESOLVER)) }
    return true
}

private fun PatchRuntime.addPlayerLiveLyricsStrip() {
    val hostIds = listOf("title_and_artist_container", "current_song_view").map { resources.id("id", it) }

    XmlDocument.compile(PLAYER_LIVE_LYRICS_STRIP).use { strip ->
        listOf("watch_while_layout", "watch_while_layout_player")
            .filter { resources.exists("layout", it) }
            .forEach { layout ->
                var added = false
                resources.editXml("layout", layout) {
                    val host = root.findPlayerTitleHost(hostIds)
                    if (host != null) {
                        host.appendChild(adopt(strip.root))
                        added = true
                    }
                }

                if (!added) {
                    log.warn("Live lyrics below the track title: no vertical title layout in $layout.xml. Skipping it.")
                }
            }
    }
}

/**
 * The vertical container of the title and artist in the player layout, where the live lyrics strip goes below them.
 * Music 9.15 and older wrap them in title_and_artist_container beside the secondary action bar, and newer
 * versions use current_song_view itself. A horizontal container would put the strip beside the title.
 */
private fun XmlElement.findPlayerTitleHost(hostIds: List<UInt?>): XmlElement? {
    val host = hostIds.firstNotNullOfOrNull { id ->
        id?.let { descendants().firstOrNull { element -> element.hasId(it) } }
    }

    return host?.takeIf { it.isVertical() }
}

private fun XmlElement.hasId(id: UInt) = resourceRef(this["android:id"].orEmpty()) == id

private fun XmlElement.isVertical() = this["android:orientation"].let { it == "vertical" || it == "1" }

/**
 * Hooks the method of the engagement panel controller that assigns the panel it shows, and
 * returns the panel type.
 */
private fun PatchRuntime.hookEngagementPanelChanged(): String {
    val controller = EngagementPanelControllerFingerprint.classDef
    val controllerType = controller.descriptor

    // Only instance fields the controller reassigns can hold the panel it shows,
    // and leaving the primitive ones out keeps flags from matching as a type.
    val panelFieldTypes = controller.instanceFields.filter { field ->
        field.fieldType.startsWith("L") && !AccessFlags.FINAL.isSet(field.accessFlags)
    }.mapTo(mutableSetOf()) { it.fieldType }

    // The only method taking that type along with a flag is the one that assigns it.
    val setCurrentPanel = controller.methods.single { method ->
        method.returnType == "V" &&
            method.parameterTypes.size == 2 &&
            method.parameterTypes[1] == "Z" &&
            method.parameterTypes[0] in panelFieldTypes
    }
    val panelType = setCurrentPanel.parameterTypes.first()

    // Hooked after the assignment, because the argument is cleared to null
    // before it when the panel is being closed rather than shown. The panel
    // is also handed to other objects here, so the owner is checked too.
    methodTarget("setCurrentPanel") { setCurrentPanel }
        .point {
            opcode(Opcode.IPUT_OBJECT)
            field { owner(controllerType); type(panelType) }
        }
        .captureArgumentAs("panel", 1)
        .after { LyricsPanelInstaller.onEngagementPanelChanged(capture("panel")) }

    return panelType
}

/** Adds the settings in the upstream section order. */
private fun addLyricsPreferences() {
    fun add(section: StringRef?, vararg keys: String) =
        keys.forEach { rows.add(CategoryType.LYRICS, "morphe_music_lyrics_$it", section) }

    add(null, "enabled", "word_smooth_sweep", "relax_scroll", "blur_inactive", "duet_opposite_side")
    add(
        MusicPatchStrings.lyricsSectionService,
        "source_dialog", "source_advice", "translation_provider_dialog", "translation_language_dialog",
        "romanization_provider_dialog", "romanize_language_dialog", "allow_transliteration", "clear_cache",
    )
    // RVX edits these from the provider lists, the language and dictionary dialogs and the AI section switch,
    // not from rows of their own. Stored, they stay in the schema that migration and import read.
    rows.store(
        LyricsSettings.lyricsSource,
        LyricsSettings.lyricsTranslationProviders,
        LyricsSettings.lyricsRomanizationProviders,
        LyricsSettings.lyricsTranslationLanguage,
        LyricsSettings.lyricsRomanizeLanguage,
        LyricsSettings.lyricsLocalDictionaries,
        LyricsSettings.lyricsRimeBuiltinSelected,
        LyricsSettings.lyricsTranslate,
        LyricsSettings.lyricsTranslateOnly,
        LyricsSettings.lyricsRomanize,
        LyricsSettings.lyricsRomanizeOnly,
        LyricsSettings.lyricsUseEmbedded,
        LyricsSettings.lyricsQuicklrcEnabled,
        LyricsSettings.lyricsTranscribeKey,
        LyricsSettings.lyricsCaptionCookies,
        LyricsSettings.appleMusicToken,
        LyricsSettings.spotifyToken,
        LyricsSettings.deezerArl,
        LyricsSettings.musixmatchToken,
        LyricsSettings.lyricsDeeplApiKey,
        LyricsSettings.lyricsAiBaseUrl,
        LyricsSettings.lyricsAiApiToken,
        LyricsSettings.lyricsAiModel,
        LyricsSettings.lyricsAiReasoningEffort,
        LyricsSettings.lyricsAiExtraBody,
        LyricsSettings.lyricsAiExtraHeaders,
        LyricsSettings.lyricsAiTranslationPrompt,
        LyricsSettings.lyricsAiRomanizationPrompt,
        LyricsSettings.lyricsAiRubyPrompt,
        LyricsSettings.lyricsAiSectionPrompt,
        LyricsSettings.lyricsRimeCustomDicts,
        LyricsSettings.lyricsRubyLanguage,
    )
    add(
        MusicPatchStrings.lyricsSectionDisplay,
        "text_size", "word_sync", "spring_scroll", "gap_dots",
        "focus_spotlight", "line_scale", "split_background", "show_section",
        "use_ai_section", "hide_played", "hide_unplayed", "hide_info",
        "force_capitalize", "strip_trailing_punctuation", "han_form", "swap_trans_roma",
        "force_center",
    )
    add(
        MusicPatchStrings.lyricsSectionPanel,
        "tap_to_seek", "keep_screen_on", "dynamic_background", "dynamic_background_animated",
        "show_copy_button", "show_refresh_button", "show_translate_button", "show_romanize_button",
        "show_current_button",
    )
    add(
        MusicPatchStrings.lyricsSectionSync,
        "offset_ms", "sb_matching", "player_live", "miniplayer", "mediasession",
        "mini_track_format_dialog", "mini_encapsulation", "mini_char_limit_dialog", "mini_instrumental",
        "mini_next_offset_ms",
    )
    rows.store(
        LyricsSettings.lyricsMiniTrackFormat,
        LyricsSettings.lyricsMiniArtistMinMs,
        LyricsSettings.lyricsMiniArtistMaxMs,
        LyricsSettings.lyricsMiniCharLimit,
        LyricsSettings.lyricsMiniArtistCharLimit,
        LyricsSettings.lyricsMiniFullWidthMultiplier,
    )
    add(MusicPatchStrings.lyricsSectionFilters, "custom_regex", "text_filter", "credit_line_regex")
    add(MusicSettingsStrings.sectionAboutTitle, "about")
}
