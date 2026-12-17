/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-24.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.patches.youtube.general.downloads

import app.morphe.extension.youtube.patches.general.offline.bindings.OfflineStreamSource
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.youtube.video.information.videoTimeHook
import app.morphe.patches.youtube.video.videoid.hookVideoId
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.regB
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.invoke
import app.reseam.patch.klass
import app.reseam.patch.methodTarget
import app.reseam.patch.methods
import app.reseam.patch.point
import app.reseam.patch.replace
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef
import app.reseam.patch.types.NewField

private const val EXO_PLAYER = "Landroidx/media3/exoplayer/ExoPlayer;"
private const val ANDROID_URI = "Landroid/net/Uri;"
private const val ANDROID_CONTEXT = "Landroid/content/Context;"

private val frameworkPlayerSelection = methods("framework watch player selection") {
    exactFlags(AccessFlags.PRIVATE or AccessFlags.FINAL)
    returns("V")
    paramCount(1)
    strings("AndroidFwPlayer: Factory failed to create a MediaPlayer for the stream")
}

// Just before constructing the adapter, the stock controller checks the request flag,
// the experiment flag (until 21.48), and finally the presence of a video ID on the FormatStreamModel.
private val requestChecks = listOf(
    Opcode.IGET_BOOLEAN, Opcode.IGET_WIDE, Opcode.INVOKE_VIRTUAL, Opcode.MOVE_RESULT_WIDE, Opcode.IF_EQZ,
)
private val experimentChecks = listOf(Opcode.INVOKE_VIRTUAL, Opcode.MOVE_RESULT, Opcode.IF_EQZ)
private val videoIdChecks = listOf(Opcode.IGET_OBJECT, Opcode.IF_EQZ)
private val backendSelections = listOf(requestChecks + experimentChecks + videoIdChecks, requestChecks + videoIdChecks)

/** Stock watch has its own ABI and is offered only when the whole local progressive path resolves. */
internal fun PatchRuntime.installOfflineStockWatch(): Boolean {
    val install = try {
        resolveStockWatch()
    } catch (unsupported: OfflineWatchAbiException) {
        log.warn("YouTube ${manifest.versionName}: stock watch for downloads unavailable: ${unsupported.message}")
        return false
    }
    install()
    OfflineStreamSource.isStockWatchSupported.target.replace { returnTrue() }
    hookVideoId(OfflineStreamSource.onVideoLoaded)
    videoTimeHook(OfflineStreamSource.onPlayerTime)
    return true
}

private fun PatchRuntime.resolveStockWatch(): () -> Unit {
    val selection = frameworkPlayerSelection.all.oneStock("framework watch selection method")
    val code = selection.method.instructions
    val constructor = code.asSequence().filter { it.opcode == Opcode.INVOKE_DIRECT_RANGE }
        .mapNotNull { it.methodRef }
        .filter {
            it.name == "<init>" && it.parameterTypes.size == 5 && it.parameterTypes[0] == ANDROID_CONTEXT &&
                it.parameterTypes[3] == "J" && bytecode.findClass(it.definingClass)?.instanceFields?.any { field ->
                    field.fieldType == EXO_PLAYER
                } == true
        }.toList().oneStock("progressive Media3 adapter constructor")
    val allocation = code.indices.filter {
        code[it].opcode == Opcode.NEW_INSTANCE && code[it].typeRef == constructor.definingClass
    }.oneStock("progressive adapter allocation")
    val backendSelection = backendSelections.firstOrNull { shape ->
        allocation >= shape.size && code.subList(allocation - shape.size, allocation).map { it.opcode } == shape
    }
    requireWatch(backendSelection != null) { "progressive backend selection instructions changed" }
    val flagIndex = allocation - backendSelection!!.size
    val firstBranch = flagIndex + requestChecks.lastIndex
    val readFlag = code[flagIndex]
    val readLength = code[flagIndex + 2]
    val readVideoId = code[allocation - 2]
    val requestFlag = requireNotNull(readFlag.fieldRef)
    val videoId = requireNotNull(readVideoId.fieldRef)
    val length = requireNotNull(readLength.methodRef)
    val formatType = constructor.parameterTypes[2]
    val requestRegister = requireNotNull(readFlag.regB)
    val formatRegister = readVideoId.regB
    val position = requireNotNull(code[flagIndex + 1].regA)
    val lengthRegister = requireNotNull(code[flagIndex + 3].regA)
    requireWatch(
        readFlag.regA == code[firstBranch].regA && videoId.definingClass == formatType &&
            videoId.fieldType == "Ljava/lang/String;" &&
            length.definingClass == formatType && length.returnType == "J" &&
            formatRegister == readLength.invokeRegisters?.firstOrNull() &&
            requestRegister !in position..position + 1 && requestRegister !in lengthRegister..lengthRegister + 1,
    ) { "progressive selection operands changed" }

    val request = stockClass(requestFlag.definingClass)
    val controller = selection.method.classDef
    val requestFlagInfo = request.instanceFields.filter { it.ref == requestFlag }.oneStock("request flag")
    requireWatch(!AccessFlags.FINAL.isSet(requestFlagInfo.accessFlags)) { "progressive request flag is final" }
    val uri = stockClass(formatType).instanceFields.filter {
        it.fieldType == ANDROID_URI && AccessFlags.PUBLIC.isSet(it.accessFlags)
    }.oneStock("public format URI").ref
    val engine = controller.instanceFields.filter { field ->
        bytecode.findClass(field.fieldType)?.superclass == "Ljava/lang/Enum;" &&
            request.instanceFields.any { it.fieldType == field.fieldType }
    }.oneStock("controller engine enum").ref
    val requestEngine = request.instanceFields.filter { it.fieldType == engine.fieldType }
        .oneStock("request engine enum").ref
    val enumInit = stockClass(engine.fieldType).directMethods.filter { it.name == "<clinit>" }
        .oneStock("progressive engine enum initializer")
    val enumName = enumInit.instructions.indexOfFirst { it.stringValue == "ANDROID_BASE_EXOPLAYER" }
    requireWatch(enumName >= 0) { "progressive engine enum constant is absent" }
    val progressive = enumInit.instructions.asSequence().drop(enumName + 1)
        .firstOrNull { it.opcode == Opcode.SPUT_OBJECT }?.fieldRef
        ?: throw OfflineWatchAbiException("progressive engine enum constant has no field")
    requireWatch(progressive.definingClass == engine.fieldType && progressive.fieldType == engine.fieldType) {
        "progressive engine enum field changed"
    }

    val controllerInit = controller.directMethods.filter { it.name == "<init>" }.oneStock("controller constructor")
    val wrapperType = controllerInit.parameterTypes.firstOrNull()
        ?: throw OfflineWatchAbiException("framework controller has no wrapper parameter")
    val wrapper = controller.instanceFields.filter { it.fieldType == wrapperType }.oneStock("framework wrapper").ref
    val loadListener = controllerInit.instructions.asSequence().filter { it.opcode == Opcode.IGET_OBJECT }
        .mapNotNull { it.fieldRef }.filter { it.definingClass == wrapperType }.toList().oneStock("stock load listener")
    val requestListener = request.instanceFields.filter { it.fieldType == loadListener.fieldType }
        .oneStock("request load listener").ref

    val createAdapter = selection.point("stock progressive allocation") { newInstance(constructor.definingClass) }
    val requestRead = createAdapter.previous { where { opcode == Opcode.IGET_BOOLEAN && fieldRef == requestFlag } }
        .captureArgumentAs("request", 0, request.descriptor)
    val formatLength = requestRead.next { where { methodRef == length } }
        .captureArgumentAs("format", 0, formatType)
    val branch = formatLength.next { resultOf("J") }.next { opcode(Opcode.IF_EQZ) }
    val installTransport = resolveProgressiveTransport(constructor, uri)

    return {
        branch.before {
            val format = capture("format")
            whenTrue(OfflineStreamSource.useStockProgressiveExo(format.field(uri))) {
                whenNotNull(format.field(videoId)) {
                    val localRequest = capture("request")
                    localRequest.set(requestFlag, bool(true))
                    val stockEngine = staticField(progressive)
                    localRequest.set(requestEngine, stockEngine)
                    thisObject.set(engine, stockEngine)
                    localRequest.set(requestListener, thisObject.field(wrapper).field(loadListener))
                    jumpTo(createAdapter)
                }
            }
        }
        installTransport()
    }
}

/** Media3's stock scheme dispatcher reads content:// and file:// through a non-network base source. */
private fun PatchRuntime.resolveProgressiveTransport(constructor: MethodRef, formatUri: FieldRef): () -> Unit {
    val adapter = stockClass(constructor.definingClass)
    val init = adapter.directMethods.filter { it.name == "<init>" && it.proto == constructor.proto }
        .oneStock("progressive adapter constructor body").stockTarget()
    val nativeFactory = stockClass(constructor.parameterTypes[1])
    val factory = nativeFactory.interfaces.map { stockClass(it) }.filter { candidate ->
        candidate.methods.singleOrNull()?.let { it.parameterTypes.isEmpty() && it.returnType.startsWith('L') } == true
    }.oneStock("data-source factory interface")
    val createSource = factory.methods.single()
    val sourceType = createSource.returnType
    val defaultSource = bytecode.classesImplementing(sourceType).filter { candidate ->
        candidate.methods.any {
            it.indexOfFirstString("content") != null && it.indexOfFirstString("rawresource") != null
        } && candidate.directMethods.any { method ->
            method.name == "<init>" && method.parameterTypes == listOf(ANDROID_CONTEXT, sourceType)
        }
    }.oneStock("scheme-dispatching data source") // Its asset scheme is removed in 21.49.
    val defaultConstructor = defaultSource.directMethods.filter { method ->
        method.name == "<init>" && method.parameterTypes == listOf(ANDROID_CONTEXT, sourceType)
    }.oneStock("scheme-dispatching data source constructor")
    val placeholder = bytecode.classesImplementing(sourceType).filter { candidate ->
        candidate.methods.any { it.indexOfFirstString("PlaceholderDataSource cannot be opened") != null }
    }.oneStock("non-network placeholder data source")
    val noNetwork = placeholder.staticFields.filter {
        it.fieldType == placeholder.descriptor && AccessFlags.PUBLIC.isSet(it.accessFlags)
    }.oneStock("non-network placeholder instance").ref

    val factoryInitRef = init.method.instructions.filter { insn ->
        insn.opcode == Opcode.INVOKE_DIRECT && insn.methodRef?.let {
            it.name == "<init>" && it.parameterTypes.firstOrNull() == factory.descriptor
        } == true
    }.oneStock("progressive source factory initialization").methodRef!!
    val factoryInit = init.point { where { methodRef == factoryInitRef } }
        .captureArgumentAs("factory", 1, factory.descriptor)
    val prepare = adapter.methods.filter {
        it.parameterTypes.take(3) == listOf(ANDROID_CONTEXT, ANDROID_URI, "Ljava/util/Map;") && it.returnType == "V"
    }.oneStock("progressive adapter prepare")
    prepare.instructions.filter { it.opcode == Opcode.IGET_OBJECT && it.fieldRef == formatUri }
        .oneStock("progressive media URI read")
    val uriRead = prepare.stockTarget().point { where { fieldRef == formatUri && opcode == Opcode.IGET_OBJECT } }
        .captureAs("mediaUri", ANDROID_URI)
    val localUri = FieldRef(adapter.descriptor, "patchOfflineLocalUri", ANDROID_URI)
    val appContext = FieldRef(adapter.descriptor, "patchOfflineAppContext", ANDROID_CONTEXT)
    val installSurface = resolveOfflineStockWatchSurface(adapter, prepare, localUri)
    requireWatch(adapter.methods.none { it.name == createSource.name && it.proto == createSource.proto }) {
        "progressive adapter already exposes the data-source factory method"
    }

    return {
        adapter.addInterface(factory.descriptor)
        adapter.addField(NewField(localUri.name, localUri.fieldType, AccessFlags.PRIVATE.toUInt()))
        adapter.addField(NewField(appContext.name, appContext.fieldType, AccessFlags.PRIVATE.toUInt()))
        klass(adapter.descriptor).addMethod(createSource.name, createSource.proto) {
            returnValue(newInstance(
                defaultSource.descriptor, defaultConstructor.proto,
                thisObject.field(appContext), staticField(noNetwork),
            ))
        }
        factoryInit.before {
            val uri = OfflineStreamSource.stockProgressiveLocalUri(param(2).field(formatUri))
            whenNotNull(uri) {
                thisObject.set(localUri, uri)
                thisObject.set(
                    appContext, param(0).callVirtual(ANDROID_CONTEXT, "getApplicationContext", "()$ANDROID_CONTEXT"),
                )
                capture("factory").assign(thisObject.cast(factory.descriptor))
            }
        }
        uriRead.after {
            val uri = thisObject.field(localUri)
            whenNotNull(uri) { capture("mediaUri").assign(uri) }
        }
        installSurface()
    }
}

internal class OfflineWatchAbiException(message: String) : IllegalStateException(message)

internal inline fun requireWatch(condition: Boolean, detail: () -> String) {
    if (!condition) throw OfflineWatchAbiException(detail())
}

internal fun <T> List<T>.oneStock(label: String): T =
    singleOrNull() ?: throw OfflineWatchAbiException("$label: expected one match, found $size")

internal fun PatchRuntime.stockClass(descriptor: String): DexClass =
    bytecode.findClass(descriptor) ?: throw OfflineWatchAbiException("stock class $descriptor is absent")

internal fun Method.stockTarget() = methodTarget(descriptor) { this@stockTarget }
