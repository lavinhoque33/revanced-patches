/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/1837
 * See NOTICE for the GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-05.
 */

package app.morphe.patches.youtube.layout.flyout

import app.morphe.extension.youtube.patches.bindings.AddToQueuePatch
import app.morphe.extension.youtube.patches.bindings.LocalQueuePatch
import app.morphe.extension.youtube.patches.general.bindings.DownloadActionsPatch
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.morphe.patches.shared.mapping.resourceMappingPatch
import app.morphe.patches.shared.paramsLike
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.interaction.feedactions.feedVideoActionsHookPatch
import app.morphe.patches.youtube.general.downloads.FeedFlyoutButtonsInitializerFingerprintMatch1
import app.morphe.patches.youtube.general.downloads.FeedFlyoutButtonsInitializerFingerprintMatch7
import app.morphe.patches.youtube.general.downloads.FeedFlyoutButtonsInitializerFingerprintMatch8
import app.morphe.patches.youtube.general.downloads.videoFlyoutMenuHookPatch
import app.morphe.extension.youtube.patches.queue.bindings.ThumbnailQueuePatch
import app.morphe.patches.youtube.layout.playlistautoplay.NavigationIntentEnumFingerprint
import app.morphe.patches.youtube.utils.dismiss.dismissPlayerHookPatch
import app.morphe.patches.youtube.utils.dismiss.hookDismissObserver
import app.morphe.patches.youtube.utils.proto.elementProtoParserHookPatch
import app.morphe.patches.youtube.utils.proto.hookElement
import app.morphe.patches.youtube.video.videoid.hookPlayerResponseVideoId
import app.morphe.patches.youtube.video.videoid.hookVideoId
import app.morphe.patches.youtube.video.videoid.videoIdPatch
import app.morphe.patches.youtube.layout.playlistautoplay.navigationIntentHandlerFingerprint
import app.morphe.patches.youtube.layout.playlistautoplay.navigationIntentWrapperClass
import app.morphe.patches.youtube.layout.playlistautoplay.nextControlHook
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.loadvideo.loadVideoHookPatch
import app.morphe.patches.youtube.utils.loadvideo.queuedVideoStartHook
import app.morphe.patches.youtube.utils.playservice.is_21_05_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_13_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.video.information.playerStatusMethod
import app.morphe.patches.youtube.video.information.videoEndMethod
import app.morphe.patches.youtube.video.information.videoInformationPatch
import app.reseam.patch.PatchRuntime
import app.reseam.patch.RunList
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.field
import app.reseam.patch.fieldOfType
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.methods
import app.reseam.patch.point
import app.reseam.patch.replace
import app.reseam.patch.reserveLocal

private const val SLEEP_TIMER = "Lapp/morphe/extension/youtube/patches/LocalQueuePatch\$SleepTimerController;"
private const val TEXT_VIEW = "Landroid/widget/TextView;"
private const val CHAR_SEQUENCE = "Ljava/lang/CharSequence;"
private val rows = SettingsRows()
private val thumbnailHookInstalled = RunList<Unit>()

private val contextualMenuClass = classTarget("contextual queue row builder class") {
    methods("contextual queue row dimensions") {
        literals(getResourceId(ResourceType.DIMEN, "poster_art_width_default"))
    }.all.map { it.method.owner }.distinct().single().let { checkNotNull(bytecode.findClass(it)) }
}
private val contextualMenuBuilder = method("contextual queue row builder") {
    inClass(contextualMenuClass)
    flags(AccessFlags.PUBLIC or AccessFlags.FINAL or AccessFlags.SYNTHETIC)
    returns("V")
    paramsLike("L", "L")
    calls { owner(TEXT_VIEW); name("setText"); params(CHAR_SEQUENCE) }
}
private val contextualMenuClick = method("contextual queue row click") {
    inClass(contextualMenuClass)
    name("onClick")
    params("Landroid/view/View;")
}
private val cancelSleepTimer = method("cancel sleep timer") {
    flags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    params("Z")
    returns("V")
    literals(getResourceId(ResourceType.STRING, "sleeptimer_snackbar_canceled_text"))
}
private val sleepTimerClass = classTarget("sleep timer controller") { cancelSleepTimer.method.classDef }
private val sleepTimerEndEvent = method("sleep timer end-of-video event") {
    inClass(sleepTimerClass)
    flags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    params("I", "Z")
    returns("V")
    opcode(Opcode.IGET_OBJECT)
    opcode(Opcode.SGET_OBJECT)
}

@Suppress("unused")
val addToQueuePatch = patch(YouTubePatchStrings.addToQueue) {
    description(YouTubePatchStrings.addToQueueDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(feedVideoActionsHookPatch, settingsPatch, videoFlyoutMenuHookPatch, loadVideoHookPatch, resourceMappingPatch,
        versionCheckPatch, videoInformationPatch, dismissPlayerHookPatch, videoIdPatch, elementProtoParserHookPatch)
    settings(youtubeSettings) { rows.sections() }

    execute {
        if (!is_21_05_or_greater) {
            log.warn("Add to queue requires YouTube 21.05 or later")
            return@execute
        }
        rows.addPreference(arrayOf("PREFERENCE_SCREEN: FEED", "SETTINGS: ADD_TO_QUEUE"))
        hookContextualMenu()
        val navigation = navigationIntentWrapperClass.fieldOfType(NavigationIntentEnumFingerprint.owner)
        navigationIntentHandlerFingerprint.forEach {
            before {
                whenTrue(LocalQueuePatch.shouldCancelNavigation(param(0).field(navigation))) { returnVoid() }
            }
        }

        // The player Next button of some builds plays the recommendation without a navigation request.
        if (nextControlHook(LocalQueuePatch.shouldCancelNextControl) == 0) {
            log.warn("Add to queue: the Next button was not found, so it skips the local queue.")
        }

        if (is_21_13_or_greater) {
            playerStatusMethod.point { opcode(Opcode.SGET_OBJECT) }.before {
                whenTrue(LocalQueuePatch.shouldCancelPlayerEnded(param(0))) { returnVoid() }
            }
        } else {
            videoEndMethod.before {
                whenTrue(LocalQueuePatch.shouldCancelEndOfVideo()) { returnVoid() }
            }
        }
        hookSleepTimer()

        // Without the sequencer the queue cannot start a video in the background, so it leaves the Next button,
        // the media controls and the end of the video to YouTube there and never loses a video.
        if (queuedVideoStartHook()) {
            hookPlayerResponseVideoId(LocalQueuePatch.onPlayerResponseVideoId)
        } else {
            log.warn(
                "Add to queue: the playback sequencer was not found, " +
                    "so the queue does not play the next video while the app is in the background."
            )
        }

        AddToQueuePatch.isPatchIncluded.target.replace { returnTrue() }
        LocalQueuePatch.isPatchIncluded.target.replace { returnTrue() }
        if (hookThumbnailQueueAccessibility()) {
            thumbnailHookInstalled.add(Unit)
            rows.addPreference(arrayOf("SETTINGS: QUEUE_THUMBNAIL_BUTTON"))
            ThumbnailQueuePatch.isPatchIncluded.target.replace { returnTrue() }
            hookDismissObserver(ThumbnailQueuePatch.onPlayerDismissed)
            hookVideoId(ThumbnailQueuePatch.onVideoLoaded)
        }
    }

    afterDependents {
        if (thumbnailHookInstalled.values.isNotEmpty()) hookElement(ThumbnailQueuePatch.markCard)
    }
}

private fun PatchRuntime.hookContextualMenu() {
    val enumInt = FeedFlyoutButtonsInitializerFingerprintMatch7.field("queue enum value")
    val enumName = FeedFlyoutButtonsInitializerFingerprintMatch8.callee("queue button enum")
    val infoReader = FeedFlyoutButtonsInitializerFingerprintMatch1
        .previous { opcode(Opcode.INVOKE_STATIC) }.callee("contextual button info")
    val infoType = infoReader.parameterTypes.single()
    val text = contextualMenuBuilder.reserveLocal("queue row text", CHAR_SEQUENCE)
    val setText = contextualMenuBuilder.point {
        invokeVirtual { owner(TEXT_VIEW); name("setText"); params(CHAR_SEQUENCE) }
    }
    setText.captureArgumentAs("rowText", 1).before { local(text).assign(capture("rowText")) }
    val tag = setText.next { invokeStatic { returns("I"); params(infoType) } }
    val tagReader = checkNotNull(tag.instruction.methodRef)
    tag.captureArgumentAs("buttonInfo", 0).before {
        val button = call(enumName, call(infoReader, capture("buttonInfo")).field(enumInt))
        DownloadActionsPatch.setCurrentFlyoutButton(button, local(text))
    }

    // This callback also binds images; the menu-item branch casts to the queue metadata type.
    contextualMenuClick.point {
        opcode(Opcode.IGET_OBJECT)
        field { owner(contextualMenuClass.descriptor) }
        then { opcode(Opcode.CHECK_CAST) }
        then { invokeStatic { owner(tagReader.definingClass) } }
    }.previous { opcode(Opcode.CHECK_CAST) }.captureAs("clickedInfo", infoType).after {
        val button = call(enumName, call(infoReader, capture("clickedInfo")).field(enumInt))
        val name = button.callVirtual("Ljava/lang/Enum;", "name", "()Ljava/lang/String;")
        whenTrue(AddToQueuePatch.replaceOnItemClick(name)) { returnVoid() }
    }
}

private fun PatchRuntime.hookSleepTimer() {
    val state = cancelSleepTimer.point { opcode(Opcode.IGET_OBJECT) }.field("sleep timer state")
    val end = sleepTimerEndEvent.point { opcode(Opcode.SGET_OBJECT) }.field("sleep timer end state")
    sleepTimerClass.classDef.addInterface(SLEEP_TIMER)
    sleepTimerClass.addMethod("patch_isSetToEndOfVideo", "()Z") {
        whenEqual(thisObject.field(state), staticField(end)) { returnTrue() }
        returnFalse()
    }
    sleepTimerClass.method("<init>").after { LocalQueuePatch.setSleepTimerController(thisObject.cast(SLEEP_TIMER)) }
}
