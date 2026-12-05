// Modified by lavinhoque33, 2026-12-04
package app.morphe.patches.music.ads.general

import app.morphe.extension.music.patches.ads.bindings.MusicAdsPatch
import app.morphe.extension.music.patches.ads.bindings.PremiumMenuPromotionPatch
import app.morphe.patches.music.utils.proto.elementProtoParserHookPatch
import app.morphe.patches.music.utils.proto.hasElementProtoParser
import app.morphe.patches.music.utils.proto.hookElement
import app.morphe.extension.music.patches.ads.bindings.PremiumPromotionPatch
import app.morphe.extension.music.patches.ads.bindings.PremiumRenewalPatch
import app.morphe.patches.music.navigation.components.navigationBarComponentsPatch
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.Constants.COMPONENTS_PATH
import app.morphe.patches.music.utils.litho.lithoFilterPatch
import app.morphe.patches.music.utils.mainactivity.mainActivityResolvePatch
import app.morphe.patches.music.utils.navigation.navigationBarHookPatch
import app.morphe.patches.music.utils.patch.PatchList.HIDE_ADS
import app.morphe.patches.music.utils.playservice.is_7_28_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.resourceid.buttonContainer
import app.morphe.patches.music.utils.resourceid.floatingLayout
import app.morphe.patches.music.utils.resourceid.privacyTosFooter
import app.morphe.patches.music.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.ads.adsPatch
import app.morphe.patches.shared.containing
import app.morphe.patches.shared.litho.addLithoFilter
import app.morphe.patches.shared.mainactivity.onStartMethod
import app.morphe.patches.shared.mainactivity.onStopMethod
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.hasResourceId
import app.morphe.patches.shared.mapping.resourceMappingPatch
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.point
import app.reseam.patch.redirectTo

private const val ADS_FILTER_CLASS_DESCRIPTOR =
    "$COMPONENTS_PATH/AdsFilter;"

private val rows = SettingsRows()

@Suppress("unused")
val adsPatch = adsPatch(
    name = HIDE_ADS.title,
    block = {
        description(HIDE_ADS.summary)
        compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

        dependsOn(
            settingsPatch,
            lithoFilterPatch,
            navigationBarComponentsPatch, // for 'Hide upgrade button' setting
            navigationBarHookPatch,
            sharedResourceIdPatch,
            resourceMappingPatch,
            versionCheckPatch,
            mainActivityResolvePatch,
            elementProtoParserHookPatch,
        )

        settings(musicSettings) { rows.sections() }
    },
    hideVideoAds = MusicAdsPatch.hideMusicAds,
    hideVideoAdsOverride = MusicAdsPatch.hideMusicAdsOverride,
    executeBlock = {
        // Hide the ad overlay drawn over the player while an ad plays on a cast device.
        if (hasResourceId(ResourceType.LAYOUT, "default_ad_overlay")
            && hasResourceId(ResourceType.ID, "skip_ad_button")
            && AdOverlayInflateFingerprint.containing(adOverlaySkipButtonLookup).isNotEmpty()
        ) {
            AdOverlayInflateFingerprint.containing(adOverlaySkipButtonLookup).single().point(block = adOverlaySkipButtonLookup)
                .captureArgumentAs("overlayRoot", 0)
                .before { MusicAdsPatch.hideAdOverlay(capture("overlayRoot")) }
        }

        // region patch for hide premium promotion popup

        // get premium bottom sheet
        floatingLayoutFingerprint.point { literal(floatingLayout) }
            .next { opcode(Opcode.MOVE_RESULT_OBJECT) }
            .captureAs("view")
            .after { PremiumPromotionPatch.hidePremiumPromotionBottomSheet(capture("view")) }

        // get premium dialog in player
        if (is_7_28_or_greater) {
            onStartMethod.before { PremiumPromotionPatch.onAppForegrounded() }
            onStopMethod.before { PremiumPromotionPatch.onAppBackgrounded() }

            getPremiumDialogFingerprint.point {
                invokeVirtual { owner("Landroid/app/Dialog;"); name("setContentView"); params("Landroid/view/View;") }
            }.redirectTo(PremiumPromotionPatch.hidePremiumPromotionDialog)
        }

        // endregion

        // region patch for hide premium renewal banner

        notifierShelfFingerprint.point { literal(buttonContainer) }
            .next { checkCast("Landroid/widget/LinearLayout;") }
            .captureAs("buttonContainer")
            .after { PremiumRenewalPatch.hidePremiumRenewal(capture("buttonContainer")) }

        // endregion

        // region patch for hide get premium

        // get premium button at the top of the account switching menu
        // 9.40: `const/16` instead of `const/4` in the matched sequence; same hook point (the iget-boolean).
        val premiumTextView = if (getPremiumTextViewFingerprint.all.isNotEmpty()) {
            getPremiumTextViewFingerprint.single().point(block = premiumTextViewFlag(Opcode.CONST_4))
                .previous { opcode(Opcode.IGET_BOOLEAN) }
        } else {
            getPremiumTextViewV940Fingerprint.point(block = premiumTextViewFlag(Opcode.CONST_16))
                .previous { opcode(Opcode.IGET_BOOLEAN) }
        }
        premiumTextView.captureAs("showGetPremium").after { capture("showGetPremium").assign(bool(false)) }

        // get premium button at the bottom of the account switching menu
        val footerLiteral = accountMenuFooterFingerprint.point { literal(privacyTosFooter) }
        val footerView = requireNotNull(footerLiteral.next { opcode(Opcode.IGET_OBJECT) }.instruction.fieldRef)
        // The walker method reads the panel and sets its visibility. The extension gives the visibility, so the
        // setting works in both directions instead of the stock check being removed.
        footerLiteral.next { opcode(Opcode.INVOKE_VIRTUAL) }
            .next { opcode(Opcode.INVOKE_VIRTUAL) }
            .callee()
            .point { field { owner(footerView.definingClass); name(footerView.name); type(footerView.fieldType) } }
            .next { invokeVirtual { owner("Landroid/view/View;"); name("setVisibility"); params("I") } }
            .captureArgumentAs("panel", 0)
            .captureArgumentAs("visibility", 1, "I")
            .before {
                capture("visibility").assign(
                    MusicAdsPatch.getPremiumLabelVisibility(capture("panel"), capture("visibility"))
                )
            }

        // The Download item of a menu can have a Premium badge and trial line in its element.
        if (hasElementProtoParser()) {
            hookElement(PremiumMenuPromotionPatch.hideMenuItemPremiumPromo)
            rows.addSwitchPreference(CategoryType.ADS, "revanced_hide_premium_menu_promotion")
        } else {
            log.warn("Hide Premium offer in menus: skipped, this version has no element proto parser.")
        }

        addLithoFilter(ADS_FILTER_CLASS_DESCRIPTOR)

        // endregion

        listOf(
            "revanced_hide_fullscreen_ads",
            "revanced_hide_general_ads",
            "morphe_music_hide_get_premium_label",
            "revanced_hide_music_ads",
            "revanced_hide_paid_promotion_label",
            "revanced_hide_premium_promotion",
            "revanced_hide_premium_renewal",
            "revanced_hide_promotion_alert_banner",
        ).forEach { rows.addSwitchPreference(CategoryType.ADS, it) }

        HIDE_ADS.markIncluded()
    }
)
