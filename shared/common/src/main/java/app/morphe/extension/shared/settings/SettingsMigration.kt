// Modified by lavinhoque33, 2026-12-04

@file:JvmName("SettingsMigration")

package app.morphe.extension.shared.settings

import android.content.Context
import android.content.SharedPreferences
import app.morphe.extension.music.patches.lyrics.AiProviders
import app.morphe.extension.music.patches.lyrics.MiniLyricsFormatter
import app.morphe.extension.music.settings.LyricsSettings
import app.morphe.extension.shared.patches.PatchStatus
import app.morphe.extension.youtube.settings.CaptionsSettings
import app.morphe.extension.youtube.settings.DeprecatedSettings
import app.morphe.extension.youtube.settings.GeneralNavigationBarSettings
import app.morphe.extension.youtube.settings.GeneralOverrideButtonsSettings
import app.morphe.extension.youtube.settings.GeneralSettings
import app.morphe.extension.youtube.settings.PlayerActionButtonsSettings
import app.morphe.extension.youtube.settings.PlayerMiniplayerSettings
import app.morphe.extension.youtube.settings.LiveChatTranslationSettings
import app.morphe.extension.youtube.settings.ShortsSettings
import app.morphe.extension.youtube.settings.SwipeControlsSettings
import app.morphe.extension.youtube.sponsorblock.SponsorBlockSettings
import app.reseam.runtime.Export
import app.reseam.runtime.SettingValue
import app.reseam.runtime.TextValue
import org.json.JSONObject
import java.util.Locale

/** Where the Morphe build of these patches kept its settings. */
private const val MORPHE_SETTINGS = "revanced"

/** The stage 0 build copied all raw values and only knew how to type its four sample switches. */
private const val STAGE_ZERO_MOVED = "reseam_settings_moved"
private const val MIGRATED_KEYS = "__rvx_morphe_migrated_keys"
private const val VISIT_COMMUNITY = "morphe_hide_comments_visit_the_community_section"
private const val VISIT_COMMUNITY_MIGRATED = "morphe_comments_visit_the_community_migrated"
private const val PENDING_BACKUP = "__rvx_morphe_backup"

private const val OPEN_SHORTS_IN_REGULAR_PLAYER = "revanced_open_shorts_in_regular_player"

/** Keys the Reseam preview stored YouTube settings under, which now use Morphe's key: old key to new key. */
private val PREVIEW_RENAMED_YOUTUBE_KEYS = mapOf(
    "revanced_hide_player_flyout_menu_additional_settings" to "morphe_hide_player_flyout_additional_settings",
)

/** Morphe's default YouTube Music package. Reseam's default names a different app. */
private const val MORPHE_DEFAULT_MUSIC_PACKAGE = "anddea.youtube.music"
private val RVX_KEY_PREFIXES = listOf("revanced_", "morphe_", "sb_", "ryd_")

// A reset of a sample switch on a stage 0 install must not restore its old Morphe value.
private val YOUTUBE_SAMPLE_TOGGLES = setOf(
    "revanced_disable_continue_watching_prompt",
    "revanced_hide_shorts_dimming",
)
private val MUSIC_SAMPLE_TOGGLES = setOf(
    "revanced_settings_shortcut",
    "morphe_music_disable_audio_ducking",
)

private val SB_CATEGORIES = setOf(
    "sponsor", "selfpromo", "interaction", "highlight", "intro",
    "outro", "preview", "filler", "music_offtopic", "unsubmitted",
)

/** Morphe's stored values by key: booleans as booleans, every other value as text. */
private typealias Stored = MutableMap<String, Any?>

/**
 * Moves the settings an update from the Morphe build left behind into this bundle's settings, once,
 * with the conversions Morphe's YouTube build ran on its stored values each time it loaded them.
 */
@Export
fun moveMorpheYouTubeSettings(context: Context) {
    move(context, music = false)
}

/** As [moveMorpheYouTubeSettings], with the conversions of Morphe's YouTube Music build. */
@Export
fun moveMorpheMusicSettings(context: Context) {
    move(context, music = true)
}

internal fun importMorpheBackup(context: Context, music: Boolean, file: JSONObject): Int =
    move(context, music, file)

/**
 * The installed schema is the allowlist, including hidden stored settings. Keep unknown inputs
 * in their original store or staged backup until the patch that defines the key is installed.
 */
@Synchronized
private fun move(context: Context, music: Boolean, backup: JSONObject? = null): Int {
    val morphe = context.getSharedPreferences(MORPHE_SETTINGS, Context.MODE_PRIVATE)
    val bundle = YouTubeSharedSettings.spoofVideoStreams.bundle
    val reseam = context.getSharedPreferences("reseam.$bundle", Context.MODE_PRIVATE)
    if (!music) reseam.renamePreviewKeys(PREVIEW_RENAMED_YOUTUBE_KEYS)
    val previousBackup = reseam.getString(PENDING_BACKUP, null)
    val source = morphe.all.toMutableMap()
    if (!music) readOldYouTubeStores(context, source)
    if (source.isEmpty() && previousBackup == null && backup == null
        && (music || reseam.getBoolean(VISIT_COMMUNITY_MIGRATED, false))
    ) return 0

    val schema = readLegacyDestinationSchema(context, bundle, music)
    val pending = previousBackup?.let(::JSONObject) ?: JSONObject()
    if (backup != null) {
        backup.keys().forEach { key ->
            when (val value = backup.opt(key)) {
                is String, is Number, is Boolean -> pending.put(key, value)
            }
        }
    }

    val fromBackup = expandBackupKeys(pending, music)
    convert(context, music, source, fromBackup = false)
    convert(context, music, fromBackup, fromBackup = true)
    val stages = reseam.getStringSet(MIGRATED_KEYS, null)
    val processed = stages?.toMutableSet() ?: mutableSetOf()
    val stageZeroMoved = morphe.getBoolean(STAGE_ZERO_MOVED, false)
    val stageZeroSamples = when {
        !stageZeroMoved -> emptySet()
        music -> MUSIC_SAMPLE_TOGGLES
        else -> YOUTUBE_SAMPLE_TOGGLES
    }
    val current = reseam.all
    var editor: SharedPreferences.Editor? = null
    fun edit() = editor ?: reseam.edit().also { editor = it }
    var restored = 0
    var playbackInFeedsImported = false

    for ((key, definition) in schema) {
        if (key in processed) continue
        val existing = current[key]
        if (existing != null) {
            // A pre-schema stage 0 copy may have the wrong primitive type. A value written by
            // Reseam already has the right type; do not rewrite it, even if it equals the default.
            if (stageZeroMoved) {
                when {
                    !definition.hasStorageType(existing) -> writeValue(edit(), key, definition.decode(existing))
                    definition.isNoncanonicalChoice(existing) -> {
                        val value = definition.decode(source[key]) ?: definition.decode(existing)
                        if (value != null) writeValue(edit(), key, value)
                    }
                }
            }
            processed.add(key)
        } else if (key in stageZeroSamples) {
            processed.add(key)
        } else {
            val value = definition.decode(fromBackup[key]) ?: definition.decode(source[key]) ?: continue
            writeValue(edit(), key, value)
            if (!music && key == "morphe_playback_in_feeds") playbackInFeedsImported = true
            processed.add(key)
            restored++
        }
    }

    if (processed.isNotEmpty() && processed != stages) edit().putStringSet(MIGRATED_KEYS, processed)
    if (backup != null && pending.length() != 0) edit().putString(PENDING_BACKUP, pending.toString())
    // Playback in feeds
    if (playbackInFeedsImported && "morphe_playback_in_feeds_imported" in schema) {
        edit().putBoolean("morphe_playback_in_feeds_imported", true)
    }
    editor?.apply()
    if (!music && VISIT_COMMUNITY in schema && !reseam.getBoolean(VISIT_COMMUNITY_MIGRATED, false)) {
        migrateVisitTheCommunity(reseam, source, fromBackup)
    }
    return restored
}

/** Previously this comments entry followed the community-post filter on the selected feed. */
private fun migrateVisitTheCommunity(reseam: SharedPreferences, source: Stored, backup: Stored) {
    val migrated = (backup[VISIT_COMMUNITY_MIGRATED] ?: source[VISIT_COMMUNITY_MIGRATED])
        ?.toString()?.toBoolean() == true
    val posts = app.morphe.extension.youtube.settings.FeedCommunityPostsSettings
    val current = reseam.all
    val home = (current[posts.hideCommunityPostsHomeRelatedVideos.key] as? Boolean)
        ?: posts.hideCommunityPostsHomeRelatedVideos.default
    val subscriptions = (current[posts.hideCommunityPostsSubscriptions.key] as? Boolean)
        ?: posts.hideCommunityPostsSubscriptions.default
    reseam.edit().apply {
        if (!migrated && !current.containsKey(VISIT_COMMUNITY) && home && subscriptions) {
            putBoolean(VISIT_COMMUNITY, true)
        }
        putBoolean(VISIT_COMMUNITY_MIGRATED, true)
    }.apply()
}

private fun writeValue(editor: SharedPreferences.Editor, key: String, value: Any?) {
    when (value) {
        is Boolean -> editor.putBoolean(key, value)
        is String -> editor.putString(key, value)
        null -> editor.remove(key)
    }
}

/** Moves the value a preview build stored under an old key to the new key, unless the new key already has one. */
private fun SharedPreferences.renamePreviewKeys(renamed: Map<String, String>) {
    val current = all
    var editor: SharedPreferences.Editor? = null
    for ((oldKey, newKey) in renamed) {
        val value = current[oldKey] ?: continue
        val edit = editor ?: edit().also { editor = it }
        if (newKey !in current) writeValue(edit, newKey, value)
        edit.remove(oldKey)
    }
    editor?.apply()
}

private fun convert(context: Context, music: Boolean, stored: Stored, fromBackup: Boolean) {
    if (stored.isEmpty()) return
    convertShared(stored)
    if (music) convertMusic(stored) else convertYouTube(context, stored, fromBackup)
}

private fun convertShared(stored: Stored) {
    val sanitize = YouTubeSharedSettings.sanitizeSharingLinks
    stored.moveChanged("revanced_sanitize_sharing_links", true, sanitize)
    stored.moveChanged("morphe_sanitize_url_query", true, sanitize)

    // Stream spoofing wins over the PoToken provider when both are on.
    val spoof = YouTubeSharedSettings.spoofVideoStreams
    val poToken = YouTubeSharedSettings.potokenProvider
    if (stored.valueOf(spoof).legacyBoolean() == true && stored.valueOf(poToken).legacyBoolean() == true) {
        stored[poToken.key] = false
    }
}

private fun convertYouTube(context: Context, stored: Stored, fromBackup: Boolean) {
    stored.renamePlaylistSetting("wide_drag_handles", true, fromBackup)
    stored.renamePlaylistSetting("hide_removal_snackbar", false, fromBackup)
    stored.remove("morphe_player_control_buttons_background_opacity").legacyText()
        ?.toIntOrNull()?.takeIf { it in 0..100 }?.let { opacity ->
            stored.putIfAbsent("morphe_player_transport_background_opacity", opacity)
            stored.putIfAbsent("morphe_player_other_overlay_background_opacity", opacity)
        }

    // Reseam's base already had these ports under new keys. Prefer the current spelling.
    for (suffix in YOUTUBE_RENAMED_SETTINGS) {
        stored.remove("revanced_$suffix")?.let { stored.putIfAbsent("morphe_$suffix", it) }
    }

    val actionBar = PlayerActionButtonsSettings.videoActionBarLayout.key
    val tabletLayout = stored.remove(GeneralSettings.deprecatedTabletLayoutInPlayer.key).legacyBoolean() == true
    val oldActionBar =
        stored.remove(PlayerActionButtonsSettings.deprecatedRestoreOldVideoActionBar.key).legacyBoolean() == true
    if (actionBar !in stored && (tabletLayout || oldActionBar)) {
        stored[actionBar] = if (tabletLayout) "CLASSIC_TWO_ROWS" else "CLASSIC"
    }

    if (stored.remove(GeneralNavigationBarSettings.deprecatedDisableTranslucentNavigationBar.key)
            .legacyBoolean() == true
    ) {
        stored[GeneralNavigationBarSettings.navigationBarStyle.key] = "OPAQUE"
    }

    convertSwipeSwitchesToZones(stored)

    val musicButtons = GeneralOverrideButtonsSettings.overrideYoutubeMusicButtons
    stored.moveChanged(DeprecatedSettings.deprecatedMorpheOverrideYoutubeMusicButton.key, false, musicButtons)
    stored.moveChanged(DeprecatedSettings.deprecatedRevancedOverrideYoutubeMusicButton.key, false, musicButtons)
    stored.moveChanged(
        DeprecatedSettings.deprecatedRevancedThirdPartyYoutubeMusicPackageName.key,
        PatchStatus.PackageNameYouTubeMusic(),
        GeneralOverrideButtonsSettings.morpheMusicPackageName,
    )
    // An in-place update from Morphe keeps the Music app it opened, which Reseam's new default would not.
    // Stock YouTube writes its own "youtube" store too, so only RVX keys prove an update.
    val rvxUpdate = stored.keys.any { key -> RVX_KEY_PREFIXES.any { key.startsWith(it) } }
    if (!fromBackup && rvxUpdate) {
        stored.putIfAbsent(GeneralOverrideButtonsSettings.morpheMusicPackageName.key, MORPHE_DEFAULT_MUSIC_PACKAGE)
    }

    // The old size applied to vertical zones only, so it carries over to both directions.
    val rectSize = stored.remove(DeprecatedSettings.deprecatedSwipeOverlayRectSize.key).legacyText()?.toIntOrNull()
    rectSize?.takeIf { it != 20 }?.let { size ->
        val zone = size.coerceIn(0, 50).toString()
        stored[SwipeControlsSettings.swipeVerticalZone.key] = zone
        stored[SwipeControlsSettings.swipeHorizontalZone.key] = zone
    }

    // From 21.29 onward the fork discarded miniplayer types removed from YouTube.
    val miniplayer = PlayerMiniplayerSettings.miniplayerType.key
    (stored[miniplayer] as? String)?.uppercase(Locale.ROOT)?.let { type ->
        val renamed = if (type == "PHONE") "MINIMAL" else type
        stored[miniplayer] = if (renamed !in CURRENT_MINIPLAYERS && context.isVersionAtLeast("21.29")) {
            "MODERN_4"
        } else {
            renamed
        }
    }

    val captionsMigrated = CaptionsSettings.autoCaptionsStyleMigrated.key
    if (stored[captionsMigrated].legacyBoolean() != true) {
        val style = CaptionsSettings.autoCaptionsStyle.key
        if (style !in stored && stored[BaseAppSettings.disableAutoCaptions.key].legacyBoolean() == true) {
            stored[style] = "BOTH_DISABLED"
            stored[captionsMigrated] = true
        }
    }
    if (stored.remove(OPEN_SHORTS_IN_REGULAR_PLAYER).legacyBoolean() == true) {
        stored.setIfDefault(ShortsSettings.shortsPlayerType, "REGULAR_PLAYER")
    }
    val client = LiveChatTranslationSettings.spoofVideoStreamsClientType
    val oldClient = (stored[client.key] as? String)?.uppercase(Locale.ROOT)
    if (oldClient in OBSOLETE_YOUTUBE_CLIENTS) stored.remove(client.key)
    convertSponsorBlockColors(stored)
}

private val OBSOLETE_YOUTUBE_CLIENTS =
    setOf("ANDROID_XR_SABR", "ANDROID_XR_DASH", "ANDROID_XR_EXPERIMENTAL", "VISIONOS_1_03", "VISIONOS_1_06_AV1")

// Hide status bar keeps the fork's `revanced_` key since its stage 2 port.
private val YOUTUBE_RENAMED_SETTINGS =
    listOf("copy_comments", "copy_select_text", "copy_video_title", "miniplayer_glass")
private val CURRENT_MINIPLAYERS = setOf("MODERN_4", "MINIMAL_BAR", "MINIMAL_BAR_2", "DISABLED")

private fun Stored.renamePlaylistSetting(suffix: String, default: Boolean, fromBackup: Boolean) {
    val oldKey = "morphe_watch_later_$suffix"
    val key = "morphe_playlist_$suffix"
    val value = remove(oldKey).legacyBoolean() ?: return
    if (fromBackup) putIfAbsent(key, value)
    else if (value != default) this[key] = value
}

private fun convertSponsorBlockColors(stored: Stored) {
    // Colours saved before opacity was part of them.
    listOf(
        "sb_sponsor_color" to DeprecatedSettings.deprecatedSbCategorySponsorOpacity,
        "sb_selfpromo_color" to DeprecatedSettings.deprecatedSbCategorySelfPromoOpacity,
        "sb_interaction_color" to DeprecatedSettings.deprecatedSbCategoryInteractionOpacity,
        "sb_highlight_color" to DeprecatedSettings.deprecatedSbCategoryHighlightOpacity,
        "sb_hook_color" to DeprecatedSettings.deprecatedSbCategoryHookOpacity,
        "sb_intro_color" to DeprecatedSettings.deprecatedSbCategoryIntroOpacity,
        "sb_outro_color" to DeprecatedSettings.deprecatedSbCategoryOutroOpacity,
        "sb_preview_color" to DeprecatedSettings.deprecatedSbCategoryPreviewOpacity,
        "sb_filler_color" to DeprecatedSettings.deprecatedSbCategoryFillerOpacity,
        "sb_music_offtopic_color" to DeprecatedSettings.deprecatedSbCategoryMusicOfftopicOpacity,
    ).forEach { (color, opacity) ->
        val oldColor = (stored[color] as? String)?.trim() ?: return@forEach
        if (oldColor.removePrefix("#").length != 6) return@forEach
        val alpha = stored[opacity.key].legacyText()?.toFloatOrNull()?.takeIf { it in 0f..1f }
            ?: opacity.default.toFloat()
        stored[color] = SponsorBlockSettings.migrateOldColorString(oldColor, alpha)
    }
}

/** The former independent gesture switches become the four edge actions. */
private fun convertSwipeSwitchesToZones(stored: Stored) {
    val swipe = SwipeControlsSettings
    stored.takeChanged(swipe.swipeBrightness.key, true)?.let {
        stored.setIfDefault(swipe.swipeLeftZone, "OFF")
    }
    stored.takeChanged(swipe.swipeVolume.key, true)?.let {
        stored.setIfDefault(swipe.swipeRightZone, "OFF")
    }
    val speed = stored.takeChanged(swipe.swipeSpeed.key, true)
    val seek = stored.takeChanged(swipe.swipeSeek.key, true)
    val switched = stored.takeChanged(swipe.swipeSwitchSpeedAndSeek.key, false)
    if (speed == null && seek == null && switched == null) return
    val speedAction = if (speed == null) "SPEED" else "OFF"
    val seekAction = if (seek == null) "SEEK" else "OFF"
    val switch = switched != null
    stored.setIfDefault(swipe.swipeTopZone, if (switch) speedAction else seekAction)
    stored.setIfDefault(swipe.swipeBottomZone, if (switch) seekAction else speedAction)
}

/**
 * The oldest builds kept settings in stores of their own, SponsorBlock categories without their
 * prefix. Morphe moved them into its store on every start.
 */
private fun readOldYouTubeStores(context: Context, stored: Stored) {
    context.readOldStore("sponsor-block", stored) { key ->
        when {
            key.startsWith("sb_") -> key
            key.removeSuffix("_color") in SB_CATEGORIES -> "sb_$key"
            else -> null
        }
    }
    context.readOldStore("ryd", stored) { key -> key.takeIf { it.startsWith("ryd_") } }
    context.readOldStore("youtube", stored) { key -> key.takeUnless { it.startsWith("sb_") || it.startsWith("ryd_") } }
}

private fun Context.readOldStore(name: String, stored: Stored, keyOf: (String) -> String?) {
    for ((key, value) in getSharedPreferences(name, Context.MODE_PRIVATE).all) {
        val target = keyOf(key) ?: continue
        // The fork uses revanced.xml first for the split player-opacity migration.
        if (target == "morphe_player_control_buttons_background_opacity" && target in stored) continue
        stored[target] = value
    }
}

private fun convertMusic(stored: Stored) {
    resolveMusicDownloadMode(stored)
    // The old in-app download switch must not enable the unrelated anddea implementation.
    for (key in CONSUMED_MUSIC_DOWNLOAD_KEYS) stored.remove(key)

    // Before this switch existed, the key alone enabled QuickLRC.
    val quickLrc = LyricsSettings.lyricsQuicklrcEnabled.key
    if (stored[quickLrc].legacyBoolean() != true &&
        (stored[LyricsSettings.lyricsTranscribeKey.key] as? String)?.isNotBlank() == true
    ) {
        stored[quickLrc] = true
    }
    if (stored.remove("morphe_music_lyrics_display_artist_first").legacyBoolean() == true) {
        stored.setIfDefault(LyricsSettings.lyricsMiniTrackFormat, MiniLyricsFormatter.ARTIST_FIRST_TRACK_FORMAT)
    }

    // The switches of lyrics v2.0.0 became entries of the provider lists.
    val translation = LyricsSettings.lyricsTranslationProviders
    val romanization = LyricsSettings.lyricsRomanizationProviders
    if (stored.remove("morphe_music_lyrics_use_ai_translation").legacyBoolean() == true) {
        stored.enableProvider(translation, AiProviders.TRANSLATION_ORDER, AiProviders.OPENAI_COMPATIBLE)
    }
    if (stored.remove("morphe_music_lyrics_use_ai_romanization").legacyBoolean() == true) {
        stored.enableProvider(romanization, AiProviders.ROMANIZATION_ORDER, AiProviders.OPENAI_COMPATIBLE)
    }
    if (stored.remove("morphe_music_lyrics_local_romanization").legacyBoolean() == true) {
        stored.enableProvider(romanization, AiProviders.ROMANIZATION_ORDER, AiProviders.LOCAL)
    }
}

private const val DOWNLOAD_MODE = "morphe_music_download_method"
private const val OLD_SONG_MODE = "morphe_music_song_download_method"
private const val OLD_PLAYLIST_MODE = "morphe_music_playlist_download_method"
private const val OLD_MODE_MIGRATED = "morphe_music_download_method_migrated"
private const val OLD_MODES_MIGRATED = "morphe_music_download_methods_migrated"
private const val OLD_DOWNLOAD_FILES = "morphe_music_in_app_downloads"
private const val OLD_STREAM_COPIES = "morphe_music_play_downloads_locally"
private const val EXTERNAL_DOWNLOAD_BUTTON = "revanced_external_downloader_action"
private const val EXTERNAL_DOWNLOAD_MENU = "revanced_external_downloader_flyout_menu"
private val CONSUMED_MUSIC_DOWNLOAD_KEYS = listOf(
    OLD_SONG_MODE, OLD_PLAYLIST_MODE, OLD_MODE_MIGRATED, OLD_MODES_MIGRATED, OLD_DOWNLOAD_FILES, OLD_STREAM_COPIES,
    "morphe_music_native_downloads", "morphe_music_downloads_mark", "morphe_music_downloads_sort",
)

// Mirrors the fork's DownloadMethodMigration.resolve, without linking the later downloads patch.
private fun resolveMusicDownloadMode(stored: Stored) {
    if (DOWNLOAD_MODE in stored) {
        val value = (stored[DOWNLOAD_MODE] as? String)?.uppercase(Locale.ROOT)
        stored[DOWNLOAD_MODE] = when (value) {
            "DEVICE_FILE", "DEVICE_FILES" -> "DEVICE_FILES"
            "DELEGATED" -> "DELEGATED"
            else -> "STREAM"
        }
        return
    }
    val songs = (stored[OLD_SONG_MODE] as? String)?.uppercase(Locale.ROOT)
    val playlists = (stored[OLD_PLAYLIST_MODE] as? String)?.uppercase(Locale.ROOT)
    val external = stored[EXTERNAL_DOWNLOAD_BUTTON].legacyBoolean() == true ||
        stored[EXTERNAL_DOWNLOAD_MENU].legacyBoolean() == true
    val mode = when {
        stored[OLD_MODE_MIGRATED].legacyBoolean() == true -> "STREAM"
        songs != null || playlists != null || stored[OLD_MODES_MIGRATED].legacyBoolean() == true -> when {
            songs == null || playlists == null || songs == "STREAM" || playlists == "STREAM" -> "STREAM"
            songs == "DEVICE_FILE" || playlists == "DEVICE_FILES" -> "DEVICE_FILES"
            else -> "DELEGATED"
        }
        stored[OLD_STREAM_COPIES].legacyBoolean() == true -> "STREAM"
        stored[OLD_DOWNLOAD_FILES].legacyBoolean() == true -> "DEVICE_FILES"
        external -> "DELEGATED"
        else -> return
    }
    stored[DOWNLOAD_MODE] = mode
}

private fun Stored.enableProvider(setting: TextValue, order: List<String>, provider: String) {
    val providers = valueOf(setting) as? String ?: setting.default
    this[setting.key] = AiProviders.withProviderEnabled(providers, order, provider, true)
}

/** The stored value, else the default, as Morphe's `Setting.get()` read it. */
private fun Stored.valueOf(setting: SettingValue<*>): Any? = this[setting.key] ?: setting.default

/** Whether the value equals the default, as Morphe's `Setting.isSetToDefault()`; Morphe also stored defaults. */
private fun Stored.isDefault(setting: SettingValue<*>) =
    valueOf(setting).toString().equals(setting.default.toString(), ignoreCase = setting !is TextValue)

private fun Stored.setIfDefault(setting: SettingValue<*>, value: Any) {
    if (isDefault(setting)) this[setting.key] = value
}

/** Removes a setting Morphe replaced, returning its value when that was not its default. */
private fun Stored.takeChanged(key: String, default: Any): Any? =
    remove(key)?.takeIf { !it.toString().equals(default.toString(), ignoreCase = default is Boolean) }

/** Morphe's `migrateOldSettingToNew`: a changed old value replaces the new one. */
private fun Stored.moveChanged(oldKey: String, default: Any, setting: SettingValue<*>) {
    takeChanged(oldKey, default)?.let { this[setting.key] = it }
}

private fun Context.isVersionAtLeast(version: String) =
    packageManager.getPackageInfo(packageName, 0).versionName.orEmpty() >= version
