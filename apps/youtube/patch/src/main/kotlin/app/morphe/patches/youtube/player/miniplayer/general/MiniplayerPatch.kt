/*
 * Portions of this file are ported from Morphe:
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 *
 * Modified by lavinhoque33, 2026-10-21.
 * Modified by lavinhoque33, 2026-12-03.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.player.miniplayer.general

import app.morphe.patches.shared.fallenInto
import app.morphe.patches.youtube.utils.playservice.is_21_39_or_greater
import app.morphe.extension.youtube.settings.PlayerMiniplayerSettings
import app.morphe.extension.youtube.patches.player.bindings.LegacyMiniplayerOverlayButton
import app.morphe.extension.youtube.patches.player.bindings.MinimalMiniplayerPatch
import app.morphe.extension.youtube.patches.player.bindings.MiniplayerPatch
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.insertLiteralOverride
import app.morphe.patches.shared.overrideFeatureFlag
import app.morphe.patches.shared.overrideResult
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.patch.PatchList.MINIPLAYER
import app.morphe.patches.youtube.utils.playservice.is_20_05_or_greater
import app.morphe.patches.youtube.utils.playservice.is_20_31_or_greater
import app.morphe.patches.youtube.utils.playservice.is_20_37_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_04_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_29_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_30_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_32_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.playertype.PlayerTypeEnumFingerprint
import app.morphe.patches.youtube.utils.playertype.playerTypeHookPatch
import app.morphe.patches.youtube.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.youtube.utils.seekbarOnDrawFingerprint
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.MethodTarget
import app.reseam.patch.PointMatch
import app.reseam.patch.PointTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.resourceRef
import app.reseam.patch.settings.onSummary
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction

private val rows = SettingsRows()

private val rectLeft = field("Landroid/graphics/Rect;", "left", "I")
private val rectTop = field("Landroid/graphics/Rect;", "top", "I")
private val rectRight = field("Landroid/graphics/Rect;", "right", "I")
private val rectBottom = field("Landroid/graphics/Rect;", "bottom", "I")

/** Overrides the value each `return` of this boolean method gives back, skipping those Morphe's code never reaches. */
private fun MethodTarget.overrideReturns(override: app.reseam.patch.ExtMethod) =
    points { opcode(Opcode.RETURN) }.all.filter { it.fallenInto }.forEach {
        it.captureArgumentAs("result", 0).before { capture("result").assign(call(override, capture("result"))) }
    }

/** Replaces this number constant with the int [value], keeping its register. */
private fun PointTarget.replaceConstant(value: Int) {
    val register = checkNotNull(instruction.regA) { "$this loads no register" }
    method.method.replaceInstruction(index, buildInstructions { constInt(register.toInt(), value) }.single())
}

// YT uses "Miniplayer" without a space between 'mini' and 'player: https://support.google.com/youtube/answer/9162927.
@Suppress("unused")
val miniplayerPatch = patch(MINIPLAYER.title) {
    description(MINIPLAYER.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE.copy(versions = COMPATIBILITY_YOUTUBE.versions - "19.28.42"))

    dependsOn(
        sharedResourceIdPatch,
        playerTypeHookPatch,
        settingsPatch,
        versionCheckPatch,
    )

    settings(youtubeSettings) { rows.sections() }

    execute {

        var settingArray = arrayOf(
            "PREFERENCE_SCREEN: PLAYER",
            "SETTINGS: MINIPLAYER_COMPONENTS"
        )

        // region Enable tablet miniplayer

        // Parts of the YT code is removed in 20.37+ and the legacy player no longer works.
        if (!is_20_37_or_greater) {
            miniplayerOverrideNoContextFingerprint.overrideReturns(MiniplayerPatch.getLegacyTabletMiniplayerOverride)

            // endregion

            // region Legacy tablet Miniplayer hooks

            miniplayerOverrideFingerprintMatch0
                .next { invoke { returns("Z"); params("Landroid/content/Context;") } }
                .callee()
                .overrideReturns(MiniplayerPatch.getLegacyTabletMiniplayerOverride)

            miniplayerResponseModelSizeCheckFingerprintMatch5.captureArgumentAs("useTablet", 0).before {
                capture("useTablet").assign(MiniplayerPatch.getLegacyTabletMiniplayerOverride(capture("useTablet")))
            }
        }

        // endregion

        // region Enable modern miniplayer

        // 21.39: the modern miniplayer is always on and its config constructor (literal 45623000) with all the
        // miniplayer feature flags was removed, so the flag/type overrides have nothing to hook.
        // The settings that depended on the config class are hooked elsewhere below (or not shown) on 21.39.
        val modernConstructor = miniplayerModernConstructorFingerprint.all.firstOrNull()

        fun overrideModernFlag(literal: Long, hook: app.reseam.patch.ExtMethod) =
            checkNotNull(modernConstructor).point { literal(literal) }.insertLiteralOverride(hook)

        if (modernConstructor != null) klass(modernConstructor.owner).methods("modern miniplayer config methods") {}.forEach {
            if (AccessFlags.CONSTRUCTOR.isSet(this.method.info.accessFlags)) {
                point { opcode(Opcode.IPUT); field { type("I") } }.captureArgumentAs("type", 1).before {
                    capture("type").assign(MiniplayerPatch.getModernMiniplayerOverrideType(capture("type")))
                }
            } else {
                overrideReturns(MiniplayerPatch.getModernMiniplayerOverride)
            }
        }

        if (modernConstructor != null) {
            overrideModernFlag(MINIPLAYER_DRAG_DROP_FEATURE_KEY, MiniplayerPatch.getMiniplayerDragAndDrop)
            settingArray += "SETTINGS: MINIPLAYER_DRAG_AND_DROP"
        } else {
            // 21.39: the drag and drop flag is gone, the drag recogniser is always registered.
            // Disable it by consuming no touch events at the start of its touch handler.
            val dragRecognizer = MiniplayerDragRecognizerFingerprint.all.firstOrNull()
            if (dragRecognizer == null) {
                log.warn("\"Enable drag and drop\" is not supported in this version. Use YouTube versions up to 21.39.")
            } else {
                dragRecognizer.before {
                    whenFalse(MiniplayerPatch.getMiniplayerDragAndDrop(bool(true))) { returnFalse() }
                }
                settingArray += "SETTINGS: MINIPLAYER_DRAG_AND_DROP"
            }
        }

        if (modernConstructor != null) {
            overrideModernFlag(MINIPLAYER_MODERN_FEATURE_LEGACY_KEY, MiniplayerPatch.getModernMiniplayerOverride)
            overrideModernFlag(MINIPLAYER_MODERN_FEATURE_KEY, MiniplayerPatch.getModernFeatureFlagsActiveOverride)
            overrideModernFlag(MINIPLAYER_DOUBLE_TAP_FEATURE_KEY, MiniplayerPatch.getMiniplayerDoubleTapAction)
        }

        if (!is_21_32_or_greater) {
            checkNotNull(modernConstructor).point { literal(MINIPLAYER_INITIAL_SIZE_FEATURE_KEY) }
                .next { opcode(Opcode.LONG_TO_INT) }
                .overrideResult { call(MiniplayerPatch.getMiniplayerDefaultSize, it) }

            // Smaller sizes can be used, but the miniplayer will always start in size 170 if set any smaller.
            // The 170 initial limit probably could be patched to allow even smaller initial sizes,
            // but 170 is already half the horizontal space and smaller does not seem useful.
            if (is_21_04_or_greater) {
                // From 21.04 the minimum is the float 192.0f, which this still overwrites with the int 170.
                ModernMiniplayerMinimumSizeFingerprint.all.first().modernMiniplayerMinimumSize().replaceConstant(170)
            } else {
                miniplayerMinimumSizeFingerprint.point { opcode(Opcode.CONST_16); literal(192L) }.replaceConstant(170)
            }

            settingArray += "SETTINGS: MINIPLAYER_WIDTH_DIP"
        } else if (modernConstructor == null) {
            // 21.39: the miniplayer config class holding the initial size flag is gone, so the default
            // size is hooked in the bounds controller constructor. The same const register is reused for the
            // minimum size (first DisplayMetrics call) and the initial width (second DisplayMetrics call),
            // so the minimum is lowered to 170 and 192 is reloaded for the initial width, which is then overridden.
            val sizeConstructor = ModernMiniplayerMinimumSizeFingerprint.all.firstOrNull()
            if (sizeConstructor == null) {
                log.warn("\"Initial size\" is not supported in this version. Use YouTube versions up to 21.39.")
            } else {
                val minimum = sizeConstructor.modernMiniplayerMinimumSize()
                if (minimum.instruction.literal == 192.0f.toRawBits().toLong()) {
                    // 21.45 inlines both dp conversions, sharing their float multiplier.
                    val widthRegister = minimum.instruction.regA
                    val widthMultiply: app.reseam.patch.PointMatch.() -> Unit = {
                        opcode(Opcode.MUL_FLOAT_2ADDR)
                        where { regB == widthRegister }
                    }
                    minimum.next(block = widthMultiply).next(block = widthMultiply)
                        .captureArgumentAs("initialSize", 1, "F")
                        .before {
                            capture("initialSize").assign(MiniplayerPatch.getMiniplayerDefaultSizeDp(float(192f)))
                        }
                    minimum.replaceConstant(170f.toRawBits())
                } else {
                    minimum.next { opcode(Opcode.INVOKE_STATIC) }.next { opcode(Opcode.INVOKE_STATIC) }
                        .captureArgumentAs("initialSize", 1)
                        .before { capture("initialSize").assign(MiniplayerPatch.getMiniplayerDefaultSize(int(192))) }
                    minimum.replaceConstant(170)
                }

                settingArray += "SETTINGS: MINIPLAYER_WIDTH_DIP"
            }
        }

        if (modernConstructor != null) {
            overrideModernFlag(MINIPLAYER_ROUNDED_CORNERS_FEATURE_KEY, MiniplayerPatch.getRoundedCornersOverride)
            settingArray += "SETTINGS: MINIPLAYER_ROUNDED_CORNERS"
        } else {
            val roundedCorners = MiniplayerRoundedCornersFingerprint.all.firstOrNull()
            val nonRoundedProvider = roundedCorners?.method?.instructions?.firstNotNullOfOrNull { instruction ->
                instruction.fieldRef?.takeIf {
                    instruction.opcode == Opcode.SGET_OBJECT && it.fieldType == "Landroid/view/ViewOutlineProvider;"
                }
            }
            if (roundedCorners == null || nonRoundedProvider == null) {
                log.warn("\"Enable rounded corners\" is not supported in this version. Use YouTube versions up to 21.39.")
            } else {
                roundedCorners.miniplayerRoundedCornersOutlineProvider().captureArgumentAs("outline", 1).before {
                    whenFalse(MiniplayerPatch.getRoundedCornersOverride(bool(true))) {
                        param(0).callVirtual("Landroid/view/View;", "setClipToOutline", "(Z)V", bool(false))
                        capture("outline").assign(staticField(nonRoundedProvider))
                    }
                }
                settingArray += "SETTINGS: MINIPLAYER_ROUNDED_CORNERS"
            }
        }

        // The search results page uses its own flag, so going back to it shows the miniplayer.
        SearchMiniplayerOnCloseHandlerFingerprint.forEach {
            point { literal(MINIPLAYER_DISABLED_SEARCH_FEATURE_KEY) }.insertLiteralOverride(MiniplayerPatch.getMiniplayerOnCloseHandler)
        }

        overrideFeatureFlag(miniplayerOnCloseHandlerFingerprint, MINIPLAYER_DISABLED_FEATURE_KEY) {
            call(MiniplayerPatch.getMiniplayerOnCloseHandler, it)
        }

        if (modernConstructor != null) {
            overrideModernFlag(MINIPLAYER_HORIZONTAL_DRAG_FEATURE_KEY, MiniplayerPatch.getHorizontalDragOverride)
        }

        val horizontalDragPlaybackCallbackClass =
            checkNotNull(MiniplayerHorizontalDragPlaybackFingerprintMatch2.instruction.methodRef).definingClass

        klass(horizontalDragPlaybackCallbackClass).method("onAnimationEnd").before {
            whenTrue(MiniplayerPatch.pausePlaybackWithHorizontalDrag()) { returnVoid() }
        }

        val previousRectField = MiniplayerRectDragFieldsNameFingerprintMatch1.field("previousRectField")
        if (is_20_37_or_greater) {
            // Exposed so the bar shape can be applied on demand. Only this setter runs the
            // pass that lays the player out, the plain one records the rect and nothing redraws.
            val boundsControllerClass = klass(MiniplayerHorizontalRepositionFingerprint.owner)
            boundsControllerClass.classDef.addInterface(MinimalMiniplayerPatch.MiniplayerBoundsController.descriptor)
            boundsControllerClass.addMethod("patch_setBounds", "(Landroid/graphics/Rect;)V") {
                thisObject.call(MiniplayerHorizontalRepositionFingerprint, param(0))
                returnVoid()
            }
            // Morphe inserts this later at the method start, so it runs before the offscreen check.
            MiniplayerHorizontalRepositionFingerprint.before { MinimalMiniplayerPatch.setBoundsController(thisObject) }
        }
        MiniplayerHorizontalRepositionFingerprint.before {
            param(0).assign(
                MiniplayerPatch.blockOffscreenMiniplayerHorizontalReposition(param(0), thisObject.field(previousRectField))
            )
        }

        // the horizontal drag flag is gone in 21.39 and YouTube's
        // built-in behaviour is on, so this hook is the only switch, and is always applied.
        MiniplayerOffscreenHandlerFingerprintMatch1.after {
            whenTrue(MiniplayerPatch.getHorizontalDrag()) { returnVoid() }
        }

        NextGenWatchLayoutOnInterceptTouchEventFingerprint.before {
            MiniplayerPatch.enableOffScreenMiniplayerButtonPressed(param(0))
        }

        // 21.39 has no miniplayer config constructor, so the
        // maximize animation flag is gone, but horizontal drag is controlled by the offscreen handler hook above.
        if (modernConstructor != null) {
            overrideModernFlag(MINIPLAYER_ANIMATED_EXPAND_FEATURE_KEY, MiniplayerPatch.getMaximizeAnimation)
        } else if (is_21_30_or_greater) {
            bypassNativeMaximizeAnimation()
        }
        if (is_21_30_or_greater) preserveCollapsedTopBarLayout()

        settingArray += "SETTINGS: MINIPLAYER_HORIZONTAL_DRAG"
        settingArray += "SETTINGS: MINIPLAYER_DISABLE_HORIZONTAL_DRAG_PLAYBACK"
        // 21.39 always has the horizontal drag, so the settings start on there.
        rows.show(PlayerMiniplayerSettings.miniplayerHorizontalDrag.copy(default = is_21_39_or_greater))
        rows.show(PlayerMiniplayerSettings.miniplayerDisableHorizontalDragPlayback.copy(default = is_21_39_or_greater))
        settingArray += "SETTINGS: MINIPLAYER_DISABLE_HORIZONTAL_REPOSITION"

        // Snap to sides and stop auto-move on scroll. Must run before the minimal miniplayer region,
        // which adds a method to the same controller class.
        settingArray += installFloatingMiniplayerMotion()

        if (is_21_29_or_greater) {
            // The picker offers fewer types from here on; the row says so (Automotive is gone).
            onSummary(PlayerMiniplayerSettings.miniplayerType) { returnValue(MiniplayerPatch.typeSummary()) }
        }

        settingArray += if (is_21_29_or_greater) {
            "SETTINGS: MINIPLAYER_TYPE_21_29"
        } else if (is_20_37_or_greater) {
            "SETTINGS: MINIPLAYER_TYPE_20_37"
        } else {
            "SETTINGS: MINIPLAYER_TYPE_20_03"
        }

        // endregion

        // region Add hooks to hide modern miniplayer buttons.

        val buttons = mutableListOf(
            MiniplayerModernExpandButtonFingerprintMatch1 to MiniplayerPatch.hideMiniplayerExpandButton,
            MiniplayerModernCloseButtonFingerprintMatch1 to MiniplayerPatch.hideMiniplayerCloseButton,
            MiniplayerModernActionButtonFingerprintMatch1 to MiniplayerPatch.hideMiniplayerActionButton,
        )
        if (!is_21_29_or_greater) {
            buttons += MiniplayerModernOverlayViewFingerprintMatch1 to MiniplayerPatch.adjustMiniplayerOpacity
        }
        buttons.forEach { (view, hook) ->
            view.captureAs("view").after { call(hook, capture("view")) }
        }

        if (is_20_05_or_greater && (is_21_29_or_greater || installLegacyOverlayButtons())) {
            installDefaultMiniplayerTouchObserver()
            MiniplayerPatch.supportsDefaultOverlayButtons.target.alwaysReturn(true)
        }
        settingArray += "SETTINGS: MINIPLAYER_OVERLAY_BUTTONS_19_26"

        // 21.39: the lazily created miniplayer views are wrapped by the controls class, and the (View)V
        // listener that received every view is gone. Only the old listener is hooked if it still exists,
        // otherwise the subtitle TextView is hooked where it is looked up.
        val addViewListener = miniplayerModernAddViewListenerFingerprint.all.firstOrNull()
            ?.takeIf { it.name != "onViewAttachedToWindow" && it.name != "onViewDetachedFromWindow" }

        if (addViewListener != null) {
            addViewListener.before { MiniplayerPatch.hideMiniplayerSubTexts(param(0)) }
        } else {
            val subtitleText = MiniplayerModernSubtitleTextFingerprint.all.firstOrNull()
            if (subtitleText != null) {
                subtitleText.miniplayerModernSubtitleText().captureAs("subtitle").after {
                    MiniplayerPatch.hideMiniplayerSubTexts(capture("subtitle"))
                }
            } else {
                log.warn("\"Hide subtexts\" is not supported in this version. Use YouTube versions up to 21.39.")
            }
        }

        // endregion

        // region Fix minimal miniplayer using the wrong pause/play bold icons

        // Fix bold icons always shown for 20.31 to 21.16
        if (is_20_31_or_greater && !is_21_29_or_greater) {
            MiniplayerSetIconsLegacyFingerprint.points { invokeInterface { returns("Z"); params() } }.forEach {
                next { opcode(Opcode.MOVE_RESULT) }.overrideResult { call(MiniplayerPatch.allowBoldIcons, it) }
            }
        }

        // endregion

        // region Minimal miniplayer.

        if (is_20_37_or_greater) {
            MiniplayerLegacyControlsFingerprintMatch1.captureAs("controls").after {
                MinimalMiniplayerPatch.setLegacyControls(capture("controls"))
            }

            MiniplayerLegacyControlsVisibilityFingerprintMatch1.captureAs("visibility", "I").after {
                capture("visibility").assign(MinimalMiniplayerPatch.getLegacyControlsVisibility(capture("visibility")))
            }

            // YouTube sets the action button icon together with its content description, which
            // is the exact playback state at the moment it changes.
            MiniplayerSetIconsFingerprintMatch0.after { MinimalMiniplayerPatch.setPlaybackIcon(param(1)) }

            // Only this method recalculates the rect the video is laid out with. Insert after
            // the early return, so the unchanged rect is what gets compared.
            MiniplayerHorizontalRepositionFingerprintMatch0.before {
                param(0).assign(MinimalMiniplayerPatch.getMinimalBarBounds(param(0)))
            }

            // Written on the rect itself rather than through its getter, because the field is
            // also read directly, including while animating.
            MiniplayerHorizontalRepositionFingerprint.points {
                invokeStatic { params("F", "Landroid/graphics/Rect;", "Landroid/graphics/Rect;"); returns("V") }
            }.forEach {
                captureArgumentAs("videoRect", 2).after { MinimalMiniplayerPatch.applyVideoRect(capture("videoRect")) }
            }

            MiniplayerOffscreenHandlerFingerprint.before {
                val bounds = MinimalMiniplayerPatch.getMiniplayerBounds(param(0), param(1), param(2), param(3))
                param(0).assign(bounds.field(rectLeft))
                param(1).assign(bounds.field(rectTop))
                param(2).assign(bounds.field(rectRight))
                param(3).assign(bounds.field(rectBottom))
            }
        }

        // 21.39+ hides the container of the minimal bar once it has faded it out, and nothing is drawn in a hidden one.
        if (is_21_39_or_greater) hookMinimalBarContainerVisibility()

        // The progress bar under the glass bar is cut to the straight bottom edge of the glass.
        seekbarOnDrawFingerprint.before { MinimalMiniplayerPatch.clipSeekbar(thisObject, param(0)) }

        // endregion

        if (!is_21_29_or_greater) {
            settingArray += "SETTINGS: MINIPLAYER_TYPE_MODERN"
        }

        if (is_20_37_or_greater) {
            settingArray += "SETTINGS: MINIPLAYER_HIDE_TITLE"
        }

        // region add settings

        rows.addPreference(settingArray)
        MINIPLAYER.markIncluded()

        // endregion

    }
}

private fun PatchRuntime.installLegacyOverlayButtons(): Boolean {
    val layout = "floaty_bar_controls"
    if (!resources.exists("layout", layout)) return false
    val ids = listOf("floaty_close_button", "floaty_play_pause_button").map {
        resources.id("id", it) ?: return false
    }
    val attributes = arrayOf(
        "id", "background", "layout_width", "layout_height", "src", "scaleType", "tint",
        "layout_centerVertical", "contentDescription", "layout_alignParentEnd", "visibility",
    )
    var installed = false
    resources.editXml("layout", layout) {
        val views = findByTag("ImageView")
        val buttons = ids.map { id ->
            views.singleOrNull { it["android:id"]?.let(::resourceRef) == id } ?: return@editXml
        }
        for (button in buttons) {
            val replacement = createElement(LegacyMiniplayerOverlayButton.descriptor.removeSurrounding("L", ";").replace('/', '.'))
            for (name in attributes) {
                val attribute = "android:$name"
                val value = button[attribute] ?: continue
                val id = resourceRef(value)
                if (id == null || value.startsWith('?')) replacement[attribute] = value
                else replacement.setResourceRef(attribute, id)
            }
            requireNotNull(button.parent).insertBefore(replacement, button)
            button.remove()
        }
        installed = true
    }
    return installed
}

private fun installDefaultMiniplayerTouchObserver() {
    val layoutClass = NextGenWatchLayoutOnInterceptTouchEventFingerprint.method.classDef
    val layout = klass(layoutClass.descriptor)
    val proto = "(Landroid/view/MotionEvent;)Z"
    val parent = checkNotNull(layoutClass.superclass)
    if (layoutClass.method("dispatchTouchEvent", proto) != null) {
        layout.method("dispatchTouchEvent") { params("Landroid/view/MotionEvent;"); returns("Z") }.before {
            MiniplayerPatch.onDefaultMiniplayerTouch(thisObject, param(0))
        }
    } else {
        layout.addMethod("dispatchTouchEvent", proto, AccessFlags.PUBLIC) {
            MiniplayerPatch.onDefaultMiniplayerTouch(thisObject, param(0))
            returnValue(thisObject.callSuper(parent, "dispatchTouchEvent", proto, param(0)))
        }
    }
}

private fun PatchRuntime.bypassNativeMaximizeAnimation() {
    val methods = methods("native miniplayer maximize animation") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        params("I")
        returns("V")
        opcodeSequence(Opcode.IF_NE, Opcode.IGET_OBJECT)
    }
    val candidates = methods.all.mapNotNull { target ->
        val body = target.method.instructions
        fun isOwnFieldRead(index: Int): Boolean = body.getOrNull(index)?.let {
            it.opcode == Opcode.IGET_OBJECT && it.fieldRef?.definingClass == target.owner
        } == true
        for (start in body.indices) {
            if (body[start].opcode != Opcode.IF_NE || !isOwnFieldRead(start + 1)) continue
            for (move in (start + 2)..minOf(start + 8, body.lastIndex)) {
                if (body[move].opcode != Opcode.MOVE) continue
                val end = ((move + 1)..minOf(move + 7, body.lastIndex)).firstOrNull(::isOwnFieldRead) ?: continue
                return@mapNotNull target.point { where { this == body[start] } } to
                    target.point { where { this == body[end] } }
            }
        }
        null
    }
    val match = candidates.singleOrNull()
    if (match == null) {
        log.warn("Miniplayer maximize animation was not found; leaving it unchanged.")
        return
    }
    match.first.before {
        whenFalse(MiniplayerPatch.getNativeMaximizeAnimation()) { jumpTo(match.second) }
    }
}

private fun PatchRuntime.preserveCollapsedTopBarLayout() {
    val savedState = methods("top bar saved offset") {
        returns("Landroid/os/Parcelable;")
        params()
        strings("instance-offset")
    }.all.singleOrNull()
    val playerType = PlayerTypeEnumFingerprint.descriptor
    val collapseLayout = savedState?.let { state ->
        klass(state.owner).methods("top bar player mode checks") {
            returns("Z")
            params()
            calls { owner(playerType); returns("Z") }
        }.all.mapNotNull { it.playerModeResults(playerType) }.singleOrNull()
    }
    if (collapseLayout == null) {
        log.warn("Miniplayer collapse top bar checks were not found; leaving the layout unchanged.")
        return
    }
    collapseLayout.forEach { result ->
        result.captureAs("isExpandedPlayer").after { capture("isExpandedPlayer").assign(bool(false)) }
    }
}

/**
 * The results of the two player mode tests that decide if the top bar sits behind the status bar: the player is
 * sliding, then it is maximized or in fullscreen. Null unless the method has exactly these two tests.
 *
 * The points are matched by their calls, not by instructions copied from the stock body, and are all resolved before
 * the first edit. An edit renumbers the registers when it needs a scratch one (21.45 has none free in this method),
 * so a copied instruction no longer equals its edited twin, and an edit also pushes the second test out of the
 * window the first one is matched with.
 */
private fun MethodTarget.playerModeResults(playerType: String): List<PointTarget>? {
    val results = points("player mode test results") { playerModeResult(playerType) }.all
    val slidingThenMaximized = points("player mode test pair") {
        playerModeResult(playerType)
        then(within = PLAYER_MODE_TEST_WINDOW) { invoke { owner(playerType); returns("Z") } }
        then { opcode(Opcode.MOVE_RESULT) }
    }.all
    return results.takeIf { it.size == 2 && slidingThenMaximized.size == 1 }
}

/** A call of a boolean method of the player type enum and the `move-result` that follows it. */
private fun PointMatch.playerModeResult(playerType: String) {
    invoke { owner(playerType); returns("Z") }
    then { opcode(Opcode.MOVE_RESULT) }
}

/** How many instructions after the first test's result the second test's call may start. */
private const val PLAYER_MODE_TEST_WINDOW = 5

/**
 * The glass and the contents of the bar are drawn in the bar container while the player slides, which 21.39+ hides
 * once it has faded it out. Earlier versions only fade it, so nothing is hooked there.
 * Without this hook the extension leaves the slide as it was, see `isBarContainerVisibilityHooked`.
 * Ported from Morphe bd962fb68 (0xrxL).
 */
private fun PatchRuntime.hookMinimalBarContainerVisibility() {
    val measure = MiniplayerContainerMeasureFingerprint.all.firstOrNull()
    val read = measure?.points("minimal miniplayer container read") { minimalContainerRead() }?.all?.singleOrNull()
    val containerField = read?.let { measure.method.instructions.getOrNull(it.index - 1)?.fieldRef }
    val visibility = containerField?.let { field ->
        klass(measure.owner).methods("minimal miniplayer container visibility") {
            returns("V")
            params()
            custom { instructions.indexOfContainerVisibilityCall(field) >= 0 }
        }.all.singleOrNull()
    }

    if (containerField == null || visibility == null) {
        log.warn(
            "Visibility of the minimal miniplayer container not found, " +
                "the contents of the minimal bar are not shown while the player slides."
        )
        return
    }

    val body = visibility.method.instructions
    val call = body[body.indexOfContainerVisibilityCall(containerField)]
    visibility.point { where { this == call } }
        .captureArgumentAs("view", 0)
        .captureArgumentAs("show", 1, "Z")
        .before { capture("show").assign(MinimalMiniplayerPatch.showBarContainer(capture("view"), capture("show"))) }

    MinimalMiniplayerPatch.isBarContainerVisibilityHooked.target.alwaysReturn(true)
}

/**
 * The index of the call that sets the visibility of the minimal miniplayer container of the watch layout, which is
 * the static call taking the container view and whether it is shown. -1 in any other method.
 */
private fun List<Instruction>.indexOfContainerVisibilityCall(containerField: FieldRef): Int {
    val viewSetter = listOf("Landroid/view/View;", "Z")

    for (fieldIndex in 0 until size - 2) {
        if (this[fieldIndex].opcode != Opcode.IGET_OBJECT || this[fieldIndex].fieldRef != containerField) continue

        val view = this[fieldIndex + 1]
        if (view.opcode != Opcode.IGET_OBJECT || view.fieldRef?.fieldType != "Landroid/view/View;") continue

        val callRange = fieldIndex + 2..minOf(fieldIndex + 11, lastIndex)
        val callIndex = callRange.firstOrNull { index ->
            val call = this[index]
            call.opcode == Opcode.INVOKE_STATIC && call.methodRef?.let {
                it.parameterTypes == viewSetter && it.returnType == "V"
            } == true
        }
        if (callIndex != null) return callIndex
    }

    return -1
}
