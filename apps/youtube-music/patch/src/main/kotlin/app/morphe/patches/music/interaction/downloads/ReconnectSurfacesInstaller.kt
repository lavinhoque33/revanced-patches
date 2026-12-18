/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 * Written by lavinhoque33, 2026-11-26.
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.ReconnectSurfaces
import app.reseam.patch.ClassTarget
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.replace
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef

private const val SURFACES = "${DOWNLOADS_PACKAGE}ReconnectSurfaces"
private const val PRESENTER = "$SURFACES\$Presenter;"
private const val CONTROLLER = "$SURFACES\$Controller;"
private const val TITLE = "$SURFACES\$Title;"
private const val MESSAGE = "$SURFACES\$Message;"
private const val SOURCE = "$SURFACES\$Source;"
private const val COMMAND_PARSER = "$SURFACES\$CommandParser;"
private const val OPTIONAL = "Lj\$/util/Optional;"
private const val TITLE_TEXT = "Lcom/google/android/libraries/youtube/common/ui/YouTubeTextView;"
private const val VIEW = "Landroid/view/View;"

/** The controller's panel resolver and the registry that it asks for each panel key. */
private class PanelTraceAbi(
    val registry: String,
    val resolver: String,
    val resolverState: String,
    val resolverResult: String,
    val lookupResult: String,
)

/**
 * The redesigned player's presenter of the actions beside the title, its engagement panel controller and the
 * title that draws the Related chevron. [titleType] is the player's tab view, which owns the title getter.
 */
private class SurfacesAbi(
    val presenter: String,
    val pillView: String,
    val action: String,
    val controller: String,
    val panelName: String,
    val panelParameters: List<String>,
    val panelId: MethodRef,
    val titleType: String,
    val titleRefresh: String,
    val trace: PanelTraceAbi? = null,
    val binder: String = "f",
    val register: String = "q",
    val titleText: String = "r",
)

/** The redesigned player's ABI by version. Older versions keep the legacy Lyrics and Related tabs. */
private fun reconnectSurfacesAbi(version: String): SurfacesAbi? = when (version) {
    // The direct binder is `g`: 9.50 added a `f(String, Z)` before it. The title's related text is the second of three.
    "9.50.51" -> SurfacesAbi(
        "Ljpg;", "Ljpm;", "Lalih;", "Lvqv;", "x",
        listOf("Lallf;", "Lamuo;", "Z", "Laknd;", "Z", "Laelu;"),
        MethodRef("Luak;", "z", "(Lallf;)Ljava/lang/String;"), "Ljqi;", "w",
        PanelTraceAbi("Lvqz;", "e", "Lvpz;", "Lvqb;", "Lvqx;"),
        binder = "g", register = "p", titleText = "o",
    )
    "9.45.51" -> SurfacesAbi(
        "Ljls;", "Ljlw;", "Lakya;", "Lvoy;", "y",
        listOf("Lalax;", "Lamjv;", "Z", "Lakda;", "Z", "Laedt;"),
        MethodRef("Lsza;", "bx", "(Lalax;)Ljava/lang/String;"), "Ljmv;", "y",
        PanelTraceAbi("Lvpc;", "f", "Lvof;", "Lvoh;", "Lvpa;"),
    )
    "9.40.51" -> SurfacesAbi(
        "Ljlw;", "Ljma;", "Lakmy;", "Lvki;", "x",
        listOf("Lakpu;", "Lalyo;", "Z", "Lajsj;", "Z", "Ladsk;"),
        MethodRef("Ltwf;", "R", "(Lakpu;)Ljava/lang/String;"), "Ljna;", "x",
    )
    else -> null
}

/**
 * The surfaces of the redesigned player that a song played from its local copy lacks after the connection returns:
 * the Lyrics pill and the engagement panel it opens, and the command behind the title (the Related page). The
 * metadata read of the saved Watch transport already holds the song's own served response; this gives the player's
 * own code that response, so nothing is drawn or opened by the fork.
 *
 * The presenter's direct binder binds the pill. The engagement panels of a response are registered by a controller
 * from the same response; its single-panel method is filtered while a response is replayed, so that only the panel
 * the pill refers to is registered. The title answers with an optional command, which is empty for a local song; its
 * getter is wrapped to answer the command of the response while that response's song is the one playing.
 *
 * Older versions keep the legacy Lyrics and Related tabs of [prepareSavedWatchTabs], which serve them there.
 * A missing stock shape warns and leaves the surfaces stock; it never fails the run.
 */
internal fun PatchRuntime.prepareReconnectSurfaces(watch: SavedWatchAbi, command: String): (() -> Unit)? {
    val version = checkNotNull(manifest.versionName)
    val abi = reconnectSurfacesAbi(version)
    if (abi == null) {
        log.info("ReconnectSurfaces: skipped on $version, the legacy Lyrics and Related tabs serve it.")
        return null
    }
    return try {
        prepareSurfaces(abi, watch, command).also {
            log.info("ReconnectSurfaces: lyrics presenter ${abi.presenter}, panels ${abi.controller}, " +
                "related ${abi.titleType}.e() on $version.")
        }
    } catch (failure: Exception) {
        log.warn("ReconnectSurfaces: not installed on $version, ${failure.message}")
        null
    }
}

private fun PatchRuntime.prepareSurfaces(abi: SurfacesAbi, watch: SavedWatchAbi, command: String): () -> Unit {
    val presenter = klass(abi.presenter)
    val bind = presenter.classDef.methods.single {
        it.name == abi.binder && it.parameterTypes == listOf(DOWNLOAD_STRING, watch.reply)
    }.downloadTarget()
    val pill = presenter.classDef.methods.single {
        it.name == "d" && it.parameterTypes == listOf(abi.pillView, abi.action)
    }.downloadTarget()

    val controller = klass(abi.controller)
    val register = controller.classDef.methods.single {
        it.name == abi.register && it.parameterTypes == listOf(watch.reply)
    }.downloadTarget()
    val panel = controller.classDef.methods.single {
        it.name == abi.panelName && it.parameterTypes == abi.panelParameters
    }.downloadTarget()
    val panelFirst = panel.method.instructions.first().methodRef
    check(panelFirst != null && panelFirst.definingClass == abi.panelId.definingClass &&
        panelFirst.name == abi.panelId.name && panelFirst.proto == abi.panelId.proto) {
        "the panel method does not start with its panel id"
    }

    val title = klass(abi.titleType)
    val getter = title.classDef.methods.single {
        it.name == "e" && it.parameterTypes.isEmpty() && it.returnType == OPTIONAL
    }.downloadTarget()
    check(getter.method.instructions.any { it.methodRef?.name == "findFirst" }) {
        "the title getter does not read its command from a stream"
    }
    val refresh = title.classDef.methods.single {
        it.name == abi.titleRefresh && it.parameterTypes.isEmpty() && it.returnType == "V"
    }.downloadTarget()
    val titleText = title.watchField(abi.titleText, TITLE_TEXT)

    val action = klass(abi.action)
    val serializeAction = downloadSerializer(abi.action)
    val reply = klass(watch.reply)
    val payload = reply.watchField("a", watch.proto)
    val serializeProto = downloadSerializer(watch.proto)
    val host = klass(watch.host)
    val commandDefault = downloadProtoDefault(command)
    val trace = abi.trace?.let { prepareLookupTrace(it, abi, controller, command) }

    return {
        presenter.classDef.addInterface(PRESENTER)
        presenter.addMethod("rvxBindLyrics", "($DOWNLOAD_STRING$DOWNLOAD_OBJECT)V") {
            thisObject.call(bind, param(0), param(1).cast(watch.reply))
            returnVoid()
        }
        // The stock visibility observer calls the binder again with the actual Watch reply when the player opens.
        bind.before { ReconnectSurfaces.presenter(thisObject, param(0), param(1)) }
        pill.before { ReconnectSurfaces.pillAction(thisObject, param(1)) }

        action.classDef.addInterface(MESSAGE)
        action.addMethod("rvxMessageBytes", "()[B") {
            returnValue(thisObject.callVirtual(serializeAction.definingClass, serializeAction.name,
                serializeAction.proto))
        }

        controller.classDef.addInterface(CONTROLLER)
        controller.addMethod("rvxRegisterPanels", "($DOWNLOAD_OBJECT)V") {
            thisObject.call(register, param(0).cast(watch.reply))
            returnVoid()
        }
        register.before { ReconnectSurfaces.controller(thisObject) }
        panel.before {
            val id = callStatic(abi.panelId.definingClass, abi.panelId.name, abi.panelId.proto, param(0))
            whenFalse(ReconnectSurfaces.allowsPanel(id)) { returnVoid() }
        }

        reply.classDef.addInterface(SOURCE)
        reply.addMethod("rvxMetadataBytes", "()[B") {
            returnValue(thisObject.field(payload).callVirtual(serializeProto.definingClass, serializeProto.name,
                serializeProto.proto))
        }

        host.classDef.addInterface(COMMAND_PARSER)
        host.addMethod("rvxParseCommand", "([B)$DOWNLOAD_OBJECT") {
            returnValue(parseDownloadProto(commandDefault, param(0)))
        }

        installRelatedGetter(title, getter, refresh, titleText)
        trace?.invoke()
    }
}

/** The title keeps the stock getter under another name and answers with the song's command when stock has none. */
private fun installRelatedGetter(
    title: ClassTarget,
    getter: MethodTarget,
    refresh: MethodTarget,
    titleText: FieldRef,
) {
    val stock = getter.method.clone("rvxStockRelated").downloadTarget()
    getter.replace {
        val answer = thisObject.call(stock)
        whenTrue(answer.callVirtual(OPTIONAL, "isPresent", "()Z")) { returnValue(answer) }
        val related = ReconnectSurfaces.related(thisObject)
        whenNull(related) { returnValue(answer) }
        returnValue(callStatic(OPTIONAL, "of", "($DOWNLOAD_OBJECT)$OPTIONAL", related))
    }

    title.classDef.addInterface(TITLE)
    title.addMethod("rvxRefreshRelated", "()V") {
        thisObject.call(refresh)
        thisObject.field(titleText).callVirtual(VIEW, "setClickable", "(Z)V", bool(true))
        returnVoid()
    }
}

/**
 * Observe the actual direct and nested key lookups of the controller's panel resolver, without changing stock
 * dispatch. The resolver asks its registry three times; the third is a different endpoint family, not a show-panel
 * path.
 */
private fun PatchRuntime.prepareLookupTrace(
    trace: PanelTraceAbi,
    abi: SurfacesAbi,
    controller: ClassTarget,
    command: String,
): () -> Unit {
    val resolver = controller.classDef.methods.single {
        it.name == trace.resolver && it.parameterTypes == listOf(command, trace.resolverState, "Z", "Z") &&
            it.returnType == trace.resolverResult
    }
    val registry = klass(trace.registry)
    val watchController = registry.watchField("d", abi.controller)
    val lookup = registry.classDef.methods.single {
        it.name == "a" && it.parameterTypes == listOf(DOWNLOAD_STRING) && it.returnType == trace.lookupResult
    }
    val lookupRef = MethodRef(trace.registry, lookup.name, "($DOWNLOAD_STRING)${trace.lookupResult}")
    val lookupTarget = lookup.downloadTarget()
    val code = resolver.instructions
    val positions = code.indices.filter {
        code[it].opcode == Opcode.INVOKE_VIRTUAL && code[it].methodRef == lookupRef
    }
    check(positions.size == 3) { "unexpected native panel resolver" }

    return {
        for ((branch, position) in positions.take(2).withIndex()) {
            val nested = branch == 1
            val name = if (nested) "rvxFindNestedPanel" else "rvxFindDirectPanel"
            registry.addMethod(name, lookupRef.proto) {
                val found = thisObject.call(lookupTarget, param(0))
                ReconnectSurfaces.panelLookup(thisObject.field(watchController), param(0), found, bool(nested))
                returnValue(found)
            }
            resolver.redirectDownloadCall(position, MethodRef(trace.registry, name, lookupRef.proto))
        }
    }
}
