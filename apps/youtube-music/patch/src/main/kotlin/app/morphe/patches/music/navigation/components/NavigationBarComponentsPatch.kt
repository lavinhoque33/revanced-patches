/*
 * Copyright (C) 2026 anddea
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Original author(s):
 * - anddea (https://github.com/anddea)
 * - inotia00 (https://github.com/inotia00)
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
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

package app.morphe.patches.music.navigation.components

import app.morphe.extension.music.patches.bindings.MusicGlassMiniplayer
import app.morphe.extension.music.patches.bindings.MusicGlassNavigationBar
import app.morphe.extension.music.patches.navigation.bindings.NavigationPatch
import app.morphe.extension.music.settings.NavigationBarSettings
import app.morphe.extension.music.settings.PlayerSettings
import app.morphe.extension.music.settings.preference.bindings.MusicGlassMiniplayerDialog
import app.morphe.extension.music.settings.preference.bindings.MusicGlassNavigationBarDialog
import app.morphe.extension.music.settings.preference.bindings.MusicSettingsRows
import app.morphe.patches.music.general.startpage.changeStartPagePatch
import app.morphe.patches.music.player.components.playerComponentsPatch
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.patch.PatchList.NAVIGATION_BAR_COMPONENTS
import app.morphe.patches.music.utils.playservice.is_8_51_or_greater
import app.morphe.patches.music.utils.playservice.is_9_15_or_greater
import app.morphe.patches.music.utils.playservice.is_9_39_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.resourceid.colorGrey
import app.morphe.patches.music.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.music.utils.resourceid.text1
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.insertLiteralOverride
import app.morphe.patches.shared.misc.fix.proto.fixProtoLibraryPatch
import app.morphe.patches.shared.misc.media.MediaSessionSetPlaybackStateFingerprintMatch0
import app.morphe.patches.shared.misc.media.hookMediaSessionArgument
import app.morphe.patches.shared.morpheOrderPatch
import app.reseam.patch.MethodTarget
import app.reseam.patch.PointMatch
import app.reseam.patch.PointTarget
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.settings.onAction

private const val TEXT_VIEW = "Landroid/widget/TextView;"
private const val SPANNED = "Landroid/text/Spanned;"

internal val navigationBarComponentsResourcePatch = patch {
    dependsOn(versionCheckPatch)

    execute {
        // The floating miniplayer, used with the glass navigation bar, gets the same room on its sides
        // as the pages and the capsule. The attribute is only read by the floating miniplayer.
        if (is_9_39_or_greater) {
            listOf(
                "watch_while_layout",
                // Inflated instead of the layout above when a server flag defers the player.
                "watch_while_layout_deferred"
            ).forEach { layout ->
                resources.editXml("layout", layout) {
                    declareNamespace("app", "http://schemas.android.com/apk/res-auto")
                    if (root["app:floatingMiniPlayerHorizontalMargin"] != null) {
                        root["app:floatingMiniPlayerHorizontalMargin"] = "@dimen/item_large_spacing"
                    }
                }
            }
        }
        resources.editXml("layout", "image_with_text_tab") {
            val imageView = findByTag("ImageView").first()
            if (imageView["android:layout_weight"] == null) {
                imageView["android:layout_weight"] = "0.5"
            }
        }
    }
}

private val rows = SettingsRows()

@Suppress("unused")
val navigationBarComponentsPatch = patch(NAVIGATION_BAR_COMPONENTS.title) {
    description(NAVIGATION_BAR_COMPONENTS.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    dependsOn(
        changeStartPagePatch,
        playerComponentsPatch,
        navigationBarComponentsResourcePatch,
        sharedResourceIdPatch,
        settingsPatch,
        versionCheckPatch,
        morpheOrderPatch,
        fixProtoLibraryPatch,
    )

    settings(musicSettings) { rows.sections() }

    execute {
        fun PointTarget.hookNavigationTab() = captureArgumentAs("tab", 0).before {
            NavigationPatch.hideNavigationButton(capture("tab"))
            // Older targets lack the upstream content-height hook; keep their navigation unchanged.
            if (is_9_15_or_greater) MusicGlassNavigationBar.navigationTabCreated(capture("tab"))
        }

        /**
         * Enable custom navigation bar color
         */
        tabLayoutFingerprint.point { literal(colorGrey) }
            .next { invokeVirtual { name("setBackgroundColor") } }
            .captureArgumentAs("color", 1)
            .before { capture("color").assign(NavigationPatch.enableCustomNavigationBarColor()) }

        /**
         * Hide navigation labels
         */
        if (!is_8_51_or_greater) {
            val label = legacyTabLayoutTextFingerprint.point { literal(text1) }.next { opcode(Opcode.CHECK_CAST) }
            val labelType = label.instruction.typeRef
            if (labelType != TEXT_VIEW) error("Method signature parameter did not match: $labelType")

            label.captureAs("label").after { NavigationPatch.hideNavigationLabel(capture("label")) }
        } else {
            /**
             * YouTube Music 9.15 keeps the navigation entity model but moves tab
             * rendering into a synthetic callback. Hook its resolved values so
             * the existing runtime replacement behavior can be reused.
             */
            TabLayoutTextFingerprintMatch8.hookNavigationTab()

            if (is_9_15_or_greater) {
                TabLayoutTextFingerprint.hookNavigationLabelText()
            }

            // The tab bar draws the tab from the icon type the renderer reads here, so the type is recorded for the
            // hooks of the tab views and replaced for the buttons the user replaced. No other screen is touched.
            TabLayoutTextFingerprintMatch7.captureAs("iconType", TabLayoutIconType).after {
                NavigationPatch.setLastAppNavigationEnum(capture("iconType"))
                capture("iconType").assign(
                    NavigationPatch.replaceNavigationIconType(capture("iconType")).cast(TabLayoutIconType)
                )
            }
            TabLayoutTextFingerprintMatch3.captureAs("label").after {
                NavigationPatch.hideNavigationLabel(capture("label"))
            }

            if (is_9_15_or_greater) {
                // 9.40: item class is obfuscated differently (Laoio;); derive it from the
                // check-cast after Iterator.next() instead of hardcoding Lbxjp;.
                val navigationItem = TabLayoutTextFingerprintMatch3.previous { iteratorNext() }
                    .next { opcode(Opcode.CHECK_CAST) }
                val navigationItemType = requireNotNull(navigationItem.instruction.typeRef)
                val browseIdField = requireNotNull(
                    navigationItem.next {
                        opcode(Opcode.IGET_OBJECT)
                        field { owner(navigationItemType); type("Ljava/lang/String;") }
                    }.instruction.fieldRef
                )
                navigationItem.captureAs("item").after {
                    NavigationPatch.replaceBrowseId(
                        capture("item"),
                        capture("item").field(browseIdField),
                        string(browseIdField.name),
                    )
                }
            }
        }

        /**
         * Hide navigation bar & buttons
         */
        if (!is_8_51_or_greater) {
            val mapPut = legacyTabLayoutTextFingerprint.point {
                invokeInterface { owner("Ljava/util/Map;"); name("put") }
            }
            // The browse id is read from the navigation item right before it is put in the map.
            val browseIdRead = mapPut.previous {
                opcode(Opcode.IGET_OBJECT)
                field { type("Ljava/lang/String;") }
            }
            val browseIdField = requireNotNull(browseIdRead.instruction.fieldRef)

            legacyTabLayoutTextFingerprint.point { invokeVirtual { name("getVisibility") } }.hookNavigationTab()

            browseIdRead.captureArgumentAs("item", 0)
                .next { invokeInterface { owner("Ljava/util/Map;"); name("put") } }
                .captureArgumentAs("browseId", 1)
                .before {
                    capture("browseId").assign(
                        NavigationPatch.replaceBrowseId(capture("item"), capture("browseId"), string(browseIdField.name))
                    )
                }

            legacyTabLayoutTextFingerprint.hookNavigationLabelText()

            val legacyIconType = legacyTabLayoutTextEnumLookup.instruction.methodRef!!.parameterTypes.first()
            legacyTabLayoutTextEnumLookup.captureArgumentAs("iconType", 1, legacyIconType).before {
                NavigationPatch.setLastAppNavigationEnum(capture("iconType"))
                capture("iconType").assign(
                    NavigationPatch.replaceNavigationIconType(capture("iconType")).cast(legacyIconType)
                )
            }
        }

        // The tabs the extension adds are built by the pivot item class the list holds, so every installer
        // depends on the search tab hook finding that class. The edits of the renderer come last.
        val pivotRenderer = if (is_8_51_or_greater) TabLayoutTextFingerprint.method else legacyTabLayoutTextFingerprint.method
        val pivotItem = installSearchTabFilter(pivotRenderer)
        if (pivotItem == null) {
            log.warn("Hide Search tab: native Search pivot hook unavailable on ${manifest.versionName}.")
        }
        // Selecting a tab redraws the icons of the tabs outside the renderer, from the icon type of their items.
        // The redraws get the same icon type filter, so a replaced button keeps its replacement icon.
        if (pivotItem != null) {
            val iconType = if (is_8_51_or_greater) {
                TabLayoutIconType
            } else {
                legacyTabLayoutTextEnumLookup.instruction.methodRef!!.parameterTypes.first()
            }
            val itemType = pivotItem.descriptor
            val rendererDescriptor = pivotRenderer.descriptor
            methods("navigation tab icon redraws") {
                returns("V")
                calls { owner("Landroid/widget/ImageView;"); name("setImageResource"); params("I") }
                custom {
                    descriptor != rendererDescriptor && instructions.any {
                        it.opcode == Opcode.INVOKE_STATIC && it.methodRef?.let { ref ->
                            ref.definingClass == iconType && ref.returnType == iconType &&
                                ref.parameterTypes == listOf("I")
                        } == true
                    } && instructions.any {
                        it.typeRef == itemType || it.fieldRef?.definingClass == itemType ||
                            it.methodRef?.definingClass == itemType
                    }
                }
            }.points {
                invokeStatic { owner(iconType); params("I"); returns(iconType) }
                then { opcode(Opcode.MOVE_RESULT_OBJECT) }
            }.forEach {
                captureAs("iconType", iconType).after {
                    capture("iconType").assign(
                        NavigationPatch.replaceNavigationIconType(capture("iconType")).cast(iconType)
                    )
                }
            }
        }
        val pivotTabFactory = pivotItem != null && installPivotTabFactory(pivotItem)
        val samplesTabRestorable = pivotTabFactory && supportsSamplesTab()
        // The Settings button is told apart by the icon type the renderer records for each tab.
        val settingsButtonAvailable = pivotTabFactory
        val toolbarSamplesButtonHidden = installToolbarSamplesButtonHook()

        rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_swipe_navigation")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_enable_custom_navigation_bar_color")
        rows.addTextPreference(CategoryType.NAVIGATION, "revanced_custom_navigation_bar_color_value")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_hide_navigation_home_button")
        if (samplesTabRestorable) rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_restore_navigation_samples_tab")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_hide_navigation_samples_button")
        if (toolbarSamplesButtonHidden) rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_hide_toolbar_samples_button")
        if (pivotItem != null) rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_hide_navigation_search_tab")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_hide_navigation_explore_button")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_hide_navigation_library_button")
        if (settingsButtonAvailable) rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_show_navigation_settings_button")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_hide_navigation_upgrade_button")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_replace_navigation_samples_button")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_replace_navigation_upgrade_button")
        rows.add(CategoryType.NAVIGATION, "revanced_replace_navigation_button_about")
        onAction(PlayerSettings.miniplayerGlassStyle) { MusicGlassMiniplayerDialog.show(activity) }
        onAction(NavigationBarSettings.navigationBarGlassSize) { MusicGlassNavigationBarDialog.show(activity) }
        onAction(NavigationBarSettings.replaceNavigationButtonAbout) { MusicSettingsRows.showReplaceNavigationButtonAbout(activity) }
        rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_hide_navigation_bar")
        rows.addSwitchPreference(CategoryType.NAVIGATION, "revanced_hide_navigation_label")

        if (is_9_39_or_greater) {
            MediaSessionSetPlaybackStateFingerprintMatch0.hookMediaSessionArgument(MusicGlassMiniplayer.onSetPlaybackState)

            val playerTouchHandlers = PlayerPageTouchFingerprint.all
            if (playerTouchHandlers.size != 2) {
                error("Expected both PlayerPageBehavior touch handlers")
            }
            playerTouchHandlers.forEach {
                it.before {
                    whenTrue(MusicGlassMiniplayer.ignorePlayerTouch(param(1), param(2))) { returnFalse() }
                }
            }
            // The time bars of the player and of the miniplayer share an obfuscated class. The time bar
            // of the miniplayer has no id, so the class is marked for the glass miniplayer to find it.
            val timeBarClass = requireNotNull(
                bytecode.findClass("Lcom/google/android/apps/youtube/music/watchpage/MusicPlaybackControlsTimeBar;")
            ).superclass!!
            requireNotNull(bytecode.findClass(timeBarClass))
                .addInterface($$"Lapp/morphe/extension/music/patches/MusicGlassMiniplayer$TimeBar;")

            rows.addSwitchPreference(CategoryType.PLAYER, "morphe_music_miniplayer_glass")
            rows.show(CategoryType.PLAYER, PlayerSettings.miniplayerGlassStyle)
            rows.store(
                PlayerSettings.miniplayerGlassCornerRadius,
                PlayerSettings.miniplayerGlassArtworkPadding,
                PlayerSettings.miniplayerGlassRim,
                PlayerSettings.miniplayerGlassOpacity,
                PlayerSettings.miniplayerGlassBottomSpacing,
            )
            rows.add(CategoryType.PLAYER, "morphe_music_miniplayer_glass_blur")
            rows.addSwitchPreference(CategoryType.PLAYER, "morphe_music_miniplayer_glass_light")
            rows.addSwitchPreference(CategoryType.PLAYER, "morphe_music_miniplayer_glass_album_tint")
            rows.addSwitchPreference(CategoryType.PLAYER, "morphe_music_miniplayer_glass_spinning_artwork")
            rows.addSwitchPreference(CategoryType.PLAYER, "morphe_music_miniplayer_glass_hide_progress_bar")
        }

        if (is_9_15_or_greater) {
            // The glass navigation bar uses the floating miniplayer of the app.
            if (is_9_39_or_greater) {
                // Override every read so native margins and the player behavior use the same spacing.
                val marginField = FloatingMiniplayerBottomMarginFingerprintMatch3.field()
                classTarget("floating miniplayer margin owner") { requireNotNull(bytecode.findClass(marginField.owner)) }
                    .methods("floating miniplayer margin reads") {
                        accesses { owner(marginField.owner); name(marginField.name); type(marginField.type) }
                    }
                    .points("floating miniplayer margin read") {
                        opcode(Opcode.IGET)
                        field { owner(marginField.owner); name(marginField.name); type(marginField.type) }
                    }
                    .forEach {
                        // IGET already supplies a low register for the result. Reuse it without growing the frame.
                        val margin = checkNotNull(instruction.regA)
                        val insertAt = index + 1
                        method.method.apply {
                            ensureOutsSize(1)
                            insertInstructions(insertAt, buildInstructions {
                                invoke(Opcode.INVOKE_STATIC, MusicGlassMiniplayer.getBottomSpacing.ref, listOf(margin))
                                moveResult(margin, "I")
                            })
                        }
                    }

                FloatingMiniplayerFeatureFlagFingerprint.forEach {
                    point { literal(FLOATING_MINIPLAYER_FEATURE_FLAG) }
                        .insertLiteralOverride(MusicGlassNavigationBar.useFloatingMiniplayer)
                }
            }

            // The glass navigation bar leaves the room around the capsule clear, so the page is laid out
            // behind the bar, down to the bottom of the screen.
            WatchWhileLayoutOnMeasureFingerprintMatch1
                .captureArgumentAs("content", 0)
                .captureArgumentAs("height", 2)
                .before {
                    capture("height").assign(MusicGlassNavigationBar.getContentHeight(capture("content"), capture("height")))
                }

            rows.addSwitchPreference(CategoryType.NAVIGATION, "morphe_music_navigation_bar_glass")
            rows.addSwitchPreference(CategoryType.NAVIGATION, "morphe_music_navigation_bar_glass_light")
            rows.add(CategoryType.NAVIGATION, "morphe_music_navigation_bar_glass_blur")
            rows.addSwitchPreference(CategoryType.NAVIGATION, "morphe_music_navigation_bar_glass_album_tint")
            rows.addSwitchPreference(CategoryType.NAVIGATION, "morphe_music_navigation_bar_glass_hide_indicator")
            rows.show(CategoryType.NAVIGATION, NavigationBarSettings.navigationBarGlassSize)
            rows.store(
                NavigationBarSettings.navigationBarGlassHeight,
                NavigationBarSettings.navigationBarGlassWidth,
                NavigationBarSettings.navigationBarGlassButtonSpacing,
                NavigationBarSettings.navigationBarGlassBottomSpacing,
                NavigationBarSettings.navigationBarGlassOpacity,
                NavigationBarSettings.navigationBarGlassRim,
            )
        }

        NAVIGATION_BAR_COMPONENTS.markIncluded()

    }
}

private fun PointMatch.iteratorNext() =
    invokeInterface { owner("Ljava/util/Iterator;"); name("next") }

/** The first label text the tab sets goes through [NavigationPatch.replaceNavigationLabel]. */
private fun MethodTarget.hookNavigationLabelText() =
    point { invokeVirtual { name("setText") } }
        .captureArgumentAs("label", 1, SPANNED)
        .before { capture("label").assign(NavigationPatch.replaceNavigationLabel(capture("label"))) }
