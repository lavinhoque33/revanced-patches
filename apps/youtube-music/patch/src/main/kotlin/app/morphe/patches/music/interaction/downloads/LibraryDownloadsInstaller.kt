/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.NativeDownloads
import app.morphe.extension.music.patches.downloads.bindings.OfflineReplayHooks
import app.morphe.patches.shared.overrideResult
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.points
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val OFFLINE_SERVICE = "com/google/android/apps/youtube/music/offline/service/OfflineBrowsePageGenerationService"
private const val SIDELOADED_SERVICE =
    "com/google/android/apps/youtube/music/sideloaded/service/SideloadedBrowsePageGenerationService"
private const val THROWABLE = "Ljava/lang/Throwable;"
private const val EXECUTOR = "Ljava/util/concurrent/Executor;"

@OptIn(ExperimentalUnsignedTypes::class)
internal fun Method.redirectDownloadCall(index: Int, ref: MethodRef) {
    val replacement = when (val instruction = instructions[index]) {
        is Instruction.Invoke -> instruction.copy(field0 = instruction.field0.copy(method = ref))
        is Instruction.InvokeRange -> instruction.copy(field0 = instruction.field0.copy(method = ref))
        else -> error("Music download redirect at $descriptor[$index] is not a method invocation")
    }
    replaceInstruction(index, replacement)
}

internal fun PatchRuntime.downloadSerializer(message: String): MethodRef =
    generateSequence(bytecode.findClass(message)) { cls -> cls.superclass?.let { bytecode.findClass(it) } }
        .firstNotNullOf { it.method("toByteArray", "()[B")?.ref() }

internal fun PatchRuntime.prepareDeviceLibraryChips(): () -> Unit {
    val files = method("Music sideloaded browse service") { name("<clinit>"); strings(SIDELOADED_SERVICE) }.owner
    val offline = method("Music offline browse service") { name("<clinit>"); strings(OFFLINE_SERVICE) }.owner
    // The service's instance method: 9.50 also has a static token-to-string helper of the same shape.
    val factory = klass(files).classDef.methods.single { m ->
        !m.isStatic && m.parameterTypes.size == 1 && m.returnType.startsWith('L') && m.instructions.any {
            it.opcode == Opcode.INVOKE_INTERFACE && it.methodRef?.let { getter ->
                getter.definingClass == m.parameterTypes[0] && getter.proto == "()$DOWNLOAD_STRING"
            } == true
        }
    }
    val continuation = factory.instructions.mapNotNull { it.methodRef }.single {
        it.definingClass == factory.parameterTypes[0] && it.proto == "()$DOWNLOAD_STRING"
    }
    val selector = bytecode.classes.filter { cls ->
        cls.fields.any { it.fieldType == files } && cls.fields.any { it.fieldType == offline }
    }.flatMap { it.methods }.single {
        it.proto == factory.proto && it.instructions.any { instruction -> instruction.methodRef == continuation }
    }
    val reads = listOf(selector, factory).map { source ->
        source.downloadTarget().points { where { methodRef == continuation } }.all.single()
            .next { opcode(Opcode.MOVE_RESULT_OBJECT) }
    }
    return { reads.forEach { it.overrideResult { token -> NativeDownloads.libraryContinuation(token) } } }
}

internal fun PatchRuntime.prepareDownloadsChip(): () -> Unit {
    val service = method("Music Downloads response service") { name("<clinit>"); strings(OFFLINE_SERVICE) }.owner
    val entry = klass(service).classDef.methods.single {
        !it.isStatic && it.returnType == "V" && it.parameterTypes.size == 3 && it.parameterTypes.all { s -> s.startsWith('L') }
    }.downloadTarget()
    val request = method("Music Downloads continuation request") {
        name("<init>")
        strings("OfflineBrowsePageGenerationService")
    }
    val requestClass = klass(request.owner)
    check(requestClass.classDef.superclass == entry.parameterTypes.first() && request.parameterTypes.size == 2)
    val messageType = request.parameterTypes[1]
    val message = requestClass.classDef.instanceFields.single { it.fieldType == messageType }.ref
    val serialize = downloadSerializer(messageType)
    val callback = entry.parameterTypes[2]
    fun interfaces(type: String): Set<String> =
        setOf(type) + bytecode.findClass(type)?.interfaces.orEmpty().flatMap { interfaces(it) }
    val callbacks = interfaces(callback)
    fun created(type: String): List<String> = bytecode.findClass(type)?.methods.orEmpty().flatMap { m ->
        m.instructions.filter { it.opcode == Opcode.NEW_INSTANCE }.mapNotNull { it.typeRef }
    }
    val tasks = created(service).distinct()
    val built = (tasks + tasks.flatMap { created(it) }).toSet()
    val castResults = bytecode.classes.flatMap { cls ->
        cls.methods.flatMap { m ->
            val instructions = m.instructions
            instructions.mapIndexedNotNull { index, call ->
                val method = call.methodRef ?: return@mapIndexedNotNull null
                if (method.definingClass !in callbacks || method.proto != "($DOWNLOAD_OBJECT)V" ||
                    call.opcode != Opcode.INVOKE_INTERFACE) return@mapIndexedNotNull null
                val reg = call.invokeRegisters?.lastOrNull() ?: return@mapIndexedNotNull null
                (index - 1 downTo 0).firstNotNullOfOrNull { previous ->
                    instructions[previous].takeIf { it.regA == reg }
                }?.takeIf { it.opcode == Opcode.CHECK_CAST }?.typeRef
            }
        }
    }.toSet()
    val candidates = (built intersect castResults).flatMap { type ->
        val cls = klass(type).classDef
        cls.methods.filter {
            it.name == "<init>" && it.parameterTypes.firstOrNull()?.startsWith('L') == true &&
                it.parameterTypes.drop(1).all { p -> p == "I" }
        }.mapNotNull { ctor ->
            val page = ctor.parameterTypes.first()
            val holder = cls.instanceFields.mapNotNull { field ->
                bytecode.findClass(field.fieldType)?.instanceFields?.singleOrNull { it.fieldType == page }
                    ?.let { field.ref to it.ref }
            }.singleOrNull() ?: return@mapNotNull null
            val numbers = ctor.parameterTypes.drop(1).map { primitive ->
                cls.instanceFields.singleOrNull { it.fieldType == primitive }?.ref ?: return@mapNotNull null
            }
            PageEnvelope(ctor, holder.first, holder.second, numbers)
        }
    }
    val page = candidates.single()
    val response = klass(page.ctor.owner)
    val default = downloadProtoDefault(page.message.fieldType)
    val pageSerializer = downloadSerializer(page.message.fieldType)
    val refresh = prepareDownloadsPageRefresh(service)
    return {
        refresh?.invoke()
        requestClass.classDef.addInterface("${DOWNLOADS_PACKAGE}DownloadsPage\$PageRequest;")
        requestClass.addMethod("rvxRequestBytes", "()[B") {
            returnValue(thisObject.field(message).callVirtual(serialize.definingClass, serialize.name, serialize.proto))
        }
        response.classDef.addInterface("${DOWNLOADS_PACKAGE}DownloadsPage\$PageResponse;")
        response.addMethod("rvxPageBytes", "()[B") {
            returnValue(thisObject.field(page.holder).field(page.message)
                .callVirtual(pageSerializer.definingClass, pageSerializer.name, pageSerializer.proto))
        }
        response.addMethod("rvxWithPageBytes", "([B)$DOWNLOAD_OBJECT") {
            val parsed = parseDownloadProto(default, param(0))
            val args = listOf(parsed) + page.extra.map { thisObject.field(it) }
            returnValue(newInstance(response.descriptor, page.ctor.proto, *args.toTypedArray()))
        }
        entry.before {
            param(2).assign(OfflineReplayHooks.wrapDownloadsPage(param(0), param(1), param(2)).cast(callback))
        }
    }
}

private data class PageEnvelope(val ctor: Method, val holder: FieldRef, val message: FieldRef, val extra: List<FieldRef>)

internal fun PatchRuntime.prepareSavedDetails(): () -> Unit {
    val error = method("Music detail response failure") {
        returns("V")
        strings("AbstractDetailPageFragment onEntityError.")
        custom { !isStatic && parameterTypes.size == 2 && parameterTypes.last() == THROWABLE }
    }
    val base = klass(error.owner)
    val state = error.parameterTypes.first()
    val stateClass = klass(state).classDef
    val success = base.classDef.methods.single {
        !it.isStatic && it.returnType == "V" && it.parameterTypes == listOf(state, DOWNLOAD_OBJECT)
    }.downloadTarget()
    val request = base.classDef.methods.flatMap { it.instructions }.filter { it.opcode == Opcode.INSTANCE_OF }
        .mapNotNull { it.typeRef }.distinct().single { bytecode.findClass(it)?.superclass == state }
    val id = klass(request).classDef.methods.single {
        !it.isStatic && it.name != "toString" && it.proto == "()$DOWNLOAD_STRING"
    }.downloadTarget()
    // The older success callbacks do not cast the generic result. Follow the persistent browse envelope there.
    val model = success.method.instructions.filter { it.opcode == Opcode.INSTANCE_OF }.mapNotNull { it.typeRef }
        .distinct().singleOrNull() ?: run {
        val metadata = method("Music browse response metadata") { strings("BrowseResponseMetadata{responseTimeMs=") }.owner
        val types = listOf(metadata, klass(metadata).classDef.superclass)
        method("Music persistent browse failure") {
            returns(DOWNLOAD_FUTURE)
            strings("Failed to load response from PersistentBrowseService")
        }.method.instructions.mapNotNull { it.methodRef }.single {
            it.name == "<init>" && it.parameterTypes.size == 2 && it.parameterTypes[1] in types
        }.parameterTypes.first()
    }
    val modelClass = klass(model)
    val modelCtor = modelClass.classDef.methods.single { it.name == "<init>" && it.parameterTypes.size == 1 }
    val proto = modelCtor.parameterTypes.single()
    val payload = modelClass.classDef.instanceFields.single { it.fieldType == proto }.ref
    val serialize = downloadSerializer(proto)
    val default = downloadProtoDefault(proto)
    val create = checkNotNull(base.classDef.method("onCreate", "(Landroid/os/Bundle;)V"))
    check(create.indexOfFirstString("defer_entity_loading") != null)
    val issue = base.classDef.methods.single {
        it.returnType == "V" && it.parameterTypes == listOf(state) &&
            AccessFlags.ABSTRACT.isSet(it.info.accessFlags) && create.instructions.any { s -> s.methodRef == it.ref() }
    }.downloadTarget()
    val deferred = base.classDef.methods.single {
        it.proto == "()V" && it.instructions.any { s -> s.methodRef == issue.method.ref() }
    }
    val current = create.instructions.filter { it.opcode == Opcode.IGET_OBJECT }.mapNotNull { it.fieldRef }
        .distinct().single { it.definingClass == base.descriptor && it.fieldType == state }
    val phase = stateClass.instanceFields.single { bytecode.findClass(it.fieldType)?.superclass == "Ljava/lang/Enum;" }.ref
    val initial = checkNotNull(stateClass.method("<init>", "()V")).instructions.mapNotNull { it.fieldRef }
        .single { it.definingClass == phase.fieldType && it.fieldType == phase.fieldType }
    val canceled = error.method.instructions.take(4).mapNotNull { it.fieldRef }
        .single { it.definingClass == phase.fieldType && it.fieldType == phase.fieldType }
    val flags = stateClass.methods.single { !it.isStatic && it.proto == "(I)Z" }.downloadTarget()
    val requestContext = stateClass.instanceFields.single { it.fieldType == DOWNLOAD_MAP }.ref
    val detail = bytecode.classes.filter { cls -> cls.method(issue.method.name, issue.method.proto) != null }
        .flatMap { cls ->
            val bridge = cls.method(issue.method.name, issue.method.proto)!!
            cls.methods.filter { m ->
                m.proto == "($request)V" && AccessFlags.PUBLIC.isSet(m.info.accessFlags) &&
                    AccessFlags.FINAL.isSet(m.info.accessFlags) && bridge.instructions.any { it.methodRef == m.ref() } &&
                    m.instructions.any { it.methodRef?.let { ref ->
                        ref.returnType == DOWNLOAD_FUTURE && ref.parameterTypes.size == 2 && ref.parameterTypes[1] == EXECUTOR
                    } == true }
            }
        }.single().downloadTarget()
    val fragment = klass(detail.owner)
    val serviceType = detail.method.instructions.mapNotNull { it.methodRef }.single {
        it.returnType == DOWNLOAD_FUTURE && it.parameterTypes.size == 2 && it.parameterTypes[1] == EXECUTOR
    }.definingClass
    val service = detail.method.instructions.filter { it.opcode == Opcode.IGET_OBJECT }.mapNotNull { it.fieldRef }
        .distinct().single { it.fieldType == serviceType && it.definingClass == fragment.descriptor }
    val installSavedModel = prepareSavedModel(fragment, service, modelCtor.ref(), default)
    val issueSites = listOf(create, deferred).map { method ->
        method to method.instructions.indices.single { method.instructions[it].methodRef == issue.method.ref() }
    }
    val bridgeName = "rvxLoadInitialBrowse"
    val idName = "rvxPageId"
    val owns = "rvxOwnsDetail"
    val idDesc = "($state)$DOWNLOAD_STRING"
    val ownDesc = "($DOWNLOAD_OBJECT)Z"
    return {
        issueSites.forEach { (source, index) ->
            source.redirectDownloadCall(index, MethodRef(base.descriptor, bridgeName, "($state)V"))
        }
        modelClass.classDef.addInterface("${DOWNLOADS_PACKAGE}OfflineBrowsePages\$Bytes;")
        modelClass.addMethod("rvxBrowseBytes", "()[B") {
            returnValue(thisObject.field(payload).callVirtual(serialize.definingClass, serialize.name, serialize.proto))
        }
        fragment.classDef.addInterface("${DOWNLOADS_PACKAGE}OfflineReplay\$DetailPage;")
        installSavedModel()
        base.addMethod(idName, idDesc) {
            whenInstanceOf(param(0), request) { returnValue(param(0).cast(request).call(id)) }
            returnNull()
        }
        base.addMethod(bridgeName, "($state)V") {
            whenFalse(OfflineReplayHooks.openInitialBrowse(thisObject, param(0))) { thisObject.call(issue, param(0)) }
            returnVoid()
        }
        base.addMethod(owns, ownDesc) {
            val active = thisObject.field(current)
            whenNotNull(active) {
                whenEqual(active, param(0)) {
                    whenNotEqual(active.field(phase), staticField(canceled)) { returnTrue() }
                }
            }
            returnFalse()
        }
        base.addMethod("rvxInitialBrowseId", "($DOWNLOAD_OBJECT)$DOWNLOAD_STRING") {
            val active = thisObject.field(current)
            whenInstanceOf(active, request) {
                whenEqual(active, param(0)) {
                    whenEqual(active.field(phase), staticField(initial)) {
                        whenFalse(active.call(flags, int(2))) {
                            val browse = thisObject.callVirtual(base.descriptor, idName, idDesc, active)
                            returnValue(OfflineReplayHooks.initialDetailId(browse, active.field(requestContext)))
                        }
                    }
                }
            }
            returnNull()
        }
        base.addMethod("rvxFinishInitialBrowse", "($DOWNLOAD_OBJECT$DOWNLOAD_OBJECT)Z") {
            whenTrue(thisObject.callVirtual(base.descriptor, owns, ownDesc, param(0))) {
                thisObject.call(success, param(0).cast(state), param(1))
                returnTrue()
            }
            returnFalse()
        }
        base.addMethod("rvxIssueDetail", "($DOWNLOAD_OBJECT)V") {
            thisObject.call(issue, param(0).cast(state))
            returnVoid()
        }
        base.addMethod("rvxFailDetail", "($DOWNLOAD_OBJECT$THROWABLE)V") {
            thisObject.call(error, param(0).cast(state), param(1))
            returnVoid()
        }
        success.before {
            val browse = thisObject.callVirtual(base.descriptor, idName, idDesc, param(0))
            OfflineReplayHooks.onBrowseResponse(thisObject, param(0), browse, param(1))
        }
        error.before { whenTrue(OfflineReplayHooks.keepSavedDetail(thisObject, param(0), param(1))) { returnVoid() } }
        detail.before { whenTrue(OfflineReplayHooks.refreshSavedDetail(thisObject, param(0))) { returnVoid() } }
    }
}
