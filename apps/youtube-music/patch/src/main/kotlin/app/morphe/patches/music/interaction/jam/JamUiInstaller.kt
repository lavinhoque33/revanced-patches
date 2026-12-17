/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3014
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.jam

import app.morphe.extension.music.patches.jam.bindings.JamArtwork
import app.morphe.extension.music.patches.jam.bindings.JamBypass
import app.morphe.extension.music.patches.jam.bindings.JamClock
import app.morphe.extension.music.patches.jam.bindings.JamMetadata
import app.morphe.extension.music.patches.jam.bindings.JamMirror
import app.morphe.extension.music.patches.jam.bindings.JamPalette
import app.morphe.extension.music.patches.jam.bindings.JamPlayback
import app.morphe.extension.music.patches.jam.bindings.JamPlayerState
import app.morphe.extension.music.patches.jam.bindings.JamUI
import app.morphe.patches.music.interaction.downloads.musicCodeUnits
import app.morphe.patches.music.utils.queue.decode
import app.morphe.patches.music.utils.queue.installQueueConstructorCapture
import app.morphe.patches.music.utils.queue.interfaceClosure
import app.morphe.patches.music.utils.queue.target
import app.morphe.patches.shared.misc.media.MediaSessionSetPlaybackStateFingerprintMatch0
import app.reseam.patch.PatchRuntime
import app.reseam.patch.ValueRef
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.opcode
import app.reseam.patch.klass
import app.reseam.patch.points

private const val OBJECT = "Ljava/lang/Object;"
private const val OPTIONAL = "Lj\$/util/Optional;"
private const val VIEW = "Landroid/view/View;"
private const val BITMAP = "Landroid/graphics/Bitmap;"
private const val CHAR_SEQUENCE = "Ljava/lang/CharSequence;"
private const val CLOCK_BAR = $$"Lapp/morphe/extension/music/patches/jam/JamClock$Bar;"
private const val PALETTE_SOURCE = $$"Lapp/morphe/extension/music/patches/jam/JamPalette$Source;"
private const val ROUTER = $$"Lapp/morphe/extension/music/patches/jam/JamPlayback$Router;"
private const val NOW_UI = $$"Lapp/morphe/extension/music/patches/jam/JamPlayback$NowUi;"
private const val PLAYER_ICON = $$"Lapp/morphe/extension/music/patches/jam/JamPlayerState$Icon;"
private const val AUTOPLAY_UI = $$"Lapp/morphe/extension/music/patches/jam/JamMirror$AutoplayUi;"

/**
 * Installs the Jam playback and now-playing hooks. [resolveJamUi] has already found every member.
 *
 * Reseam hooks stock methods in place instead of renaming them, so a method added here that must reach the
 * stock behavior without the hook marks the call with [JamBypass]; the hook then leaves that call alone.
 */
internal fun PatchRuntime.installJamUi(ui: JamUiAbi, currentItem: Method) {
    installClock(ui.clock)
    installPalette(ui.palette)
    installPlayback(ui.playback)
    installNowPlaying(ui.nowPlaying, currentItem)
    installArtwork(ui.artwork)
    ui.buttons.forEach(::installButton)
    installPlaybackIcon(ui.icon)
    installAutoplayUi(ui.autoplay)
}

/** Calls a native member the stock code called, as the stock code did, whether or not [site] declares it. */
private fun PatchRuntime.callOn(receiver: ValueRef, site: CallSite, vararg args: ValueRef): ValueRef {
    val ref = site.ref
    val declared = interfaceClosure(ref.definingClass).firstNotNullOfOrNull { type ->
        bytecode.findClass(type)?.methods?.firstOrNull { it.name == ref.name && it.proto == ref.proto }
    }
    if (declared != null) return receiver.call(declared.target(), *args)

    return if (site.viaInterface) {
        receiver.callInterface(ref.definingClass, ref.name, ref.proto, *args)
    } else {
        receiver.callVirtual(ref.definingClass, ref.name, ref.proto, *args)
    }
}

private fun PatchRuntime.installClock(clock: ClockAbi) {
    MediaSessionSetPlaybackStateFingerprintMatch0.captureArgumentAs("session", 0).before {
        JamClock.capture(capture("session"))
    }

    val setModel = clock.setModel.target()
    setModel.before {
        whenFalse(JamBypass.take()) {
            param(0).assign(JamClock.model(thisObject, param(0)).cast(clock.modelType))
        }
    }

    val timeBar = klass(clock.timeBarType)
    timeBar.classDef.addInterface(CLOCK_BAR)
    timeBar.addMethod("patch_jamCreateModel", "(JJIZ)$OBJECT") {
        val model = newInstance(clock.concreteModelType, "()V")
        model.set(clock.position, param(0))
        model.set(clock.duration, param(1))
        model.set(clock.trailingPosition, param(0))
        clock.overrideColors.forEach { model.set(it, param(2)) }
        model.set(clock.active, param(3))
        returnValue(model)
    }
    timeBar.addMethod("patch_jamRestore", "($OBJECT)V") {
        JamBypass.next()
        thisObject.call(setModel, param(0).cast(clock.modelType))
        thisObject.callVirtual(VIEW, "invalidate", "()V")
        returnVoid()
    }
    timeBar.addMethod("patch_jamDragging", "()Z") { returnValue(thisObject.call(clock.dragging.target())) }

    clock.seek.target().before { whenTrue(JamClock.offerSeek(param(0))) { returnVoid() } }
}

private fun PatchRuntime.installPalette(palette: PaletteAbi) {
    val source = klass(palette.type)
    source.classDef.addInterface(PALETTE_SOURCE)

    val entry = palette.entry.target()
    entry.before {
        whenFalse(JamBypass.take()) {
            whenTrue(JamPalette.intercept(thisObject.cast(PALETTE_SOURCE))) { returnVoid() }
        }
    }
    source.addMethod("patch_jamRestorePalette", "()V") {
        JamBypass.next()
        thisObject.call(entry)
        returnVoid()
    }

    palette.extractorConstructors.forEach { constructor ->
        installQueueConstructorCapture(constructor) { JamPalette.captureExtractor(thisObject) }
    }
    source.addMethod("patch_jamExtract", "($BITMAP)$OBJECT") {
        val extractor = palette.extractor?.let { thisObject.field(it) }
            ?: JamPalette.capturedExtractor().cast(palette.extract.owner)
        returnValue(extractor.call(palette.extract.target(), param(0)))
    }
    source.addMethod("patch_jamPublish", "($OBJECT)V") {
        val result = param(0).cast(palette.extract.returnType)
        callOn(thisObject.field(palette.publisher), palette.publish, result)
        callOn(thisObject, palette.localPublish, result)
        returnVoid()
    }
}

private fun PatchRuntime.installPlayback(playback: PlaybackAbi) {
    val commandType = playback.command.type

    playback.routers.forEach { router ->
        val dispatch = router.dispatch.target()
        val owner = klass(router.type)
        owner.classDef.addInterface(ROUTER)

        dispatch.before {
            whenFalse(JamBypass.take()) {
                whenTrue(JamUI.enabled()) {
                    JamPlayback.capture(thisObject.cast(ROUTER))
                    val bytes = param(0).callVirtual(commandType, "toByteArray", "()[B")
                    whenTrue(JamPlayback.offer(thisObject.cast(ROUTER), param(0), param(1), bytes)) { returnVoid() }
                }
            }
        }
        owner.addMethod("patch_jamDispatch", "($OBJECT$OBJECT)V") {
            JamBypass.next()
            thisObject.call(dispatch, param(0).cast(commandType), param(1).cast("Ljava/util/Map;"))
            returnVoid()
        }
        owner.addMethod("patch_jamWatch", "([B)V") {
            val command = decode(playback.command, param(0))
            val noContext = callStatic("Ljava/util/Collections;", "emptyMap", "()Ljava/util/Map;")
            JamBypass.next()
            thisObject.call(dispatch, command, noContext)
            returnVoid()
        }
    }
}

private fun PatchRuntime.installNowPlaying(now: NowPlayingAbi, currentItem: Method) {
    currentItem.target().before {
        val host = JamMirror.now()
        whenNotNull(host) { returnValue(callStatic(OPTIONAL, "of", "($OBJECT)$OPTIONAL", host)) }
    }

    val presenter = klass(now.presenter.owner)
    presenter.classDef.addInterface(NOW_UI)
    now.presenter.target().before { JamPlayback.observe(thisObject.cast(NOW_UI)) }
    presenter.addMethod("patch_jamRefreshNow", "()V") {
        thisObject.call(now.presenter.target(), nullObject)
        returnVoid()
    }

    // Replace the invoke itself: the native text register can still hold a live String after setText returns.
    now.textWrites.forEach { method ->
        method.target().points("JamTextWrites:${method.owner}->${method.name}${method.proto}") {
            invokeVirtual {
                name("setText")
                params(CHAR_SEQUENCE)
                returns("V")
            }
        }.all.forEach { call ->
            val registers = checkNotNull(call.instruction.invokeRegisters)
            val opcode = if (call.instruction.opcode == Opcode.INVOKE_VIRTUAL_RANGE)
                Opcode.INVOKE_STATIC_RANGE else Opcode.INVOKE_STATIC
            method.replaceInstruction(
                call.index,
                buildInstructions { invoke(opcode, JamMetadata.setText.ref, registers) }.single(),
            )
        }
    }

    now.bindings.forEach { binding ->
        val owner = klass(binding.type)
        owner.classDef.addInterface(NOW_UI)
        binding.entry.target().before { JamPlayback.observe(thisObject.cast(NOW_UI)) }
        owner.addMethod("patch_jamRefreshNow", "()V") {
            thisObject.call(binding.refresh.target())
            returnVoid()
        }

        binding.entry.target().points("JamQueueLookup:${binding.type}") {
            invoke {
                name(binding.itemLookup.name)
                params("I")
                returns(now.itemType)
            }
            then { opcode(Opcode.MOVE_RESULT_OBJECT) }
        }.forEach {
            captureAs("item", now.itemType).after {
                capture("item").assign(JamPlayback.chooseItem(capture("item")).cast(now.itemType))
            }
        }
    }
}

private fun PatchRuntime.installArtwork(artwork: ArtworkAbi) {
    artwork.update.target().before {
        param(0).assign(JamArtwork.choose(thisObject.field(artwork.image), param(0)))
    }
}

private fun PatchRuntime.installButton(click: Method) {
    click.target().before { whenTrue(JamPlayback.playButton(param(0))) { returnVoid() } }
}

private fun PatchRuntime.installPlaybackIcon(icon: PlaybackIconAbi) {
    val owner = klass(icon.render.owner)
    owner.classDef.addInterface(PLAYER_ICON)

    val render = icon.render.target()
    render.before {
        whenFalse(JamBypass.take()) {
            param(0).assign(JamPlayerState.model(thisObject.cast(PLAYER_ICON), param(0)).cast(icon.modelType))
        }
    }
    owner.addMethod("patch_jamView", "()$VIEW") { returnValue(thisObject.field(icon.view)) }

    val constructor = "(${icon.stateType}Z)V"
    owner.addMethod("patch_jamState", "(Z)$OBJECT") {
        whenTrue(param(0)) {
            returnValue(newInstance(icon.modelType, constructor, staticField(icon.playing), bool(false)))
        }
        returnValue(newInstance(icon.modelType, constructor, staticField(icon.paused), bool(false)))
    }
    owner.addMethod("patch_jamRender", "($OBJECT)V") {
        JamBypass.next()
        thisObject.call(render, param(0).cast(icon.modelType))
        returnVoid()
    }
}

/**
 * Mirrors the host's suggestion count and, for a participant, keeps the native boundary header that the participant's
 * own radio mode would hide.
 */
private fun PatchRuntime.installAutoplayUi(autoplay: AutoplayUiAbi) {
    val owner = klass(autoplay.ownerType)
    owner.classDef.addInterface(AUTOPLAY_UI)

    forceParticipantHeader(autoplay)
    val refresh = autoplay.refresh.target()
    refresh.after { JamMirror.autoplayUi(thisObject.cast(AUTOPLAY_UI)) }
    owner.addMethod("patch_jamAutoplayLimit", "(I)V") {
        callOn(thisObject.field(autoplay.limiter), autoplay.setLimit, param(0))
        whenEqual(param(0), int(0)) { callOn(thisObject.field(autoplay.header), autoplay.clearHeader) }
        returnVoid()
    }
    owner.addMethod("patch_jamRefreshAutoplayUi", "()V") {
        thisObject.call(refresh)
        returnVoid()
    }
}

/**
 * Participants need the native boundary even when their local radio mode hides it. While a Jam is active the
 * refresh skips its early exits and feature-flag branches and goes straight to creating the header, with the
 * header added at the first position.
 *
 * The jump is spliced as plain instructions: the register that holds the position belongs to the stock method,
 * and a jump by label would land before the hooks at its destination. The offsets are in code units from the
 * jump itself, and the second jump is taken always, because it tests the register it has just zeroed.
 */
private fun forceParticipantHeader(autoplay: AutoplayUiAbi) {
    val refresh = autoplay.refresh
    val code = refresh.instructions
    val position = autoplay.headerIndexRegister
    val prepare = buildInstructions {
        constInt(position, 0)
        autoplay.headerSetup.forEach { setup ->
            val field = setup.field
            if (field != null) iget(setup.register, checkNotNull(setup.source), field)
            else constInt(setup.register, checkNotNull(setup.literal))
        }
    }
    val zeroUnits = prepare.sumOf { it.musicCodeUnits() }
    val toHeader = (0 until autoplay.headerStart).sumOf { code[it].musicCodeUnits() }
    val skipUnits = 4 + zeroUnits
    // Both jumps are 16-bit, and the second one lands on the stock instruction after this block.
    val jumpUnits = toHeader + 2
    check(jumpUnits <= Short.MAX_VALUE) { "Jam autoplay header is too far from the start of the refresh" }

    refresh.insertInstructions(0, buildInstructions {
        invoke(Opcode.INVOKE_STATIC, JamMirror.active.ref, emptyList())
        moveResult(0, "Z")
        ifEqz(0, skipUnits)
        prepare.forEach(::add)
        ifEqz(position, jumpUnits)
    })
}
