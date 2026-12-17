/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.LibraryLanding
import app.morphe.extension.music.patches.downloads.bindings.LibraryRestore
import app.reseam.patch.ClassTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.ValueRef
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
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
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef
import app.reseam.patch.types.NewField

private const val OPTIONAL = "Lj\$/util/Optional;"
private const val THROWABLE = "Ljava/lang/Throwable;"
private const val ACTIVITY = "Lcom/google/android/apps/youtube/music/activities/MusicActivity;"
private const val LANDING_ID = "FEmusic_library_landing"
private const val OFFLINE_ID = "FEmusic_offline"
private const val BUNDLE = "Landroid/os/Bundle;"

private data class LandingSlots(
    val model: String, val adapter: String, val chip: String, val contents: String, val wrapper: String,
    val message: String, val item: String, val commit: String, val replace: String, val insert: String,
    val remove: String? = null, val legacy: LegacySlots? = null,
)

private data class LegacySlots(
    val binders: String, val composer: String, val binder: String, val child: String,
    val getter: String, val stableKey: String, val saved: String,
)

private fun landingSlots(version: String) = when (version) {
    "9.50.51" -> LandingSlots("t", "x", "aq", "q", "Lwix;", "Lamxu;", "Laqhs;", "ba", "ah", "V")
    "9.45.51" -> LandingSlots("s", "w", "an", "p", "Lwgo;", "Lammy;", "Lapwf;", "aT", "ad", "S")
    "9.40.51" -> LandingSlots("s", "w", "ak", "o", "Lwbb;", "Lambp;", "Lapjy;", "aR", "ae", "T")
    "9.15.51" -> LandingSlots("B", "I", "at", "j", "Laoxy;", "Lbtbf;", "Lbzmc;", "aM", "R", "R", "Z")
    "8.30.54" -> LandingSlots("s", "z", "ai", "h", "Lamrc;", "Lboal;", "Lbtmq;", "J", "B", "B",
        legacy = LegacySlots("g", "Lazvi;", "Lbadh;", "Lazum;", "fh", "S", "Lbagg;"))
    "8.28.54" -> LandingSlots("s", "z", "ai", "i", "Lamkt;", "Lbnkz;", "Lbsud;", "I", "A", "A",
        legacy = LegacySlots("h", "Lazis;", "Lazqp;", "Lazhw;", "fc", "R", "Laztm;"))
    "8.12.54" -> LandingSlots("r", "y", "ai", "i", "Lakoq;", "Lblaw;", "Lbqhe;", "H", "y", "y",
        legacy = LegacySlots("h", "Laxce;", "Laxjy;", "Laxbi;", "eG", "Q", "Laxmu;"))
    else -> error("Unknown Music Library slot ABI $version")
}

private fun ClassTarget.nativeField(name: String, type: String? = null): FieldRef =
    classDef.instanceFields.single { it.name == name && (type == null || it.fieldType == type) }.ref

private fun ClassTarget.nativeMethod(name: String, descriptor: String) =
    checkNotNull(classDef.method(name, descriptor)) { "Missing Library method ${this.descriptor}->$name$descriptor" }
        .downloadTarget()

private fun ValueRef.serialize(ref: MethodRef) = callVirtual(ref.definingClass, ref.name, ref.proto)

/** An extension lookup: `checkIsLite` on an extension field, or (direct) `Object get(Key)` with that field as key. */
private fun PatchRuntime.readsBrowseEndpoint(
    steps: List<app.reseam.patch.types.Instruction>, direct: Boolean,
): Boolean {
    val extensions = steps.filter { it.opcode == Opcode.SGET_OBJECT }.mapNotNull { it.fieldRef?.fieldType }
    return extensions.isNotEmpty() && steps.any { step ->
        val ref = step.methodRef ?: return@any false
        if (!direct) return@any ref.name.endsWith("checkIsLite")
        val key = ref.parameterTypes.singleOrNull()
        ref.returnType == DOWNLOAD_OBJECT && key != null && extensions.any { extension ->
            generateSequence(extension) { bytecode.findClass(it)?.superclass }.any { it == key }
        }
    }
}

internal fun PatchRuntime.prepareLibraryRestore(commandType: String): () -> Unit {
    val slots = landingSlots(checkNotNull(manifest.versionName))
    val binder = method("Music Library native tab binder") {
        returns("V")
        params(DOWNLOAD_LIST, OPTIONAL)
        custom { !isStatic && instructions.any { it.opcode == Opcode.NEW_INSTANCE &&
            it.typeRef?.endsWith("/ui/refresh/MusicSwipeRefreshLayout;") == true } }
    }
    val host = klass(binder.owner)
    val start = host.classDef.methods.single { m -> m.instructions.any { it.methodRef == binder.method.ref() } }
        .downloadTarget()
    val modelType = start.parameterTypes.single()
    val model = klass(modelType)
    val code = binder.method.instructions
    val hostFields = code.mapNotNull { it.fieldRef }.distinct().filter { it.definingClass == host.descriptor }
    val modelField = hostFields.single { it.name == slots.model && it.fieldType == modelType }
    // The browse id getter reads the endpoint extension through `checkIsLite` up to 9.45 and through a plain
    // `get(extension)` of the message since 9.50.
    fun browseIdGetters(direct: Boolean) =
        generateSequence(model.classDef) { it.superclass?.let { superType -> bytecode.findClass(superType) } }
            .flatMap { cls -> cls.methods.asSequence() }.filter {
                !it.isStatic && it.name != "toString" && it.proto == "()$DOWNLOAD_STRING" &&
                    readsBrowseEndpoint(it.instructions, direct)
            }.toList()
    val command = browseIdGetters(direct = false).ifEmpty { browseIdGetters(direct = true) }
        .map { checkNotNull(it.instructions.first().fieldRef) }.single()
    check(command.fieldType == commandType)
    val commandSerializer = downloadSerializer(commandType)
    val published = hostFields.single { it.name == slots.adapter && it.fieldType == OPTIONAL }
    val chip = host.nativeField(slots.chip)
    val selected = klass(chip.fieldType).nativeMethod("j", "()Z")

    val tabIndex = (0..code.size - 5).first { index ->
        val getter = code[index + 3].methodRef
        code[index].methodRef?.descriptor == "Ljava/util/Iterator;->next()$DOWNLOAD_OBJECT" &&
            code[index + 1].opcode == Opcode.MOVE_RESULT_OBJECT && code[index + 2].opcode == Opcode.CHECK_CAST &&
            getter?.definingClass == code[index + 2].typeRef && getter?.parameterTypes?.isEmpty() == true &&
            getter.returnType.startsWith('L') && getter.returnType != OPTIONAL && code[index + 4].opcode == Opcode.MOVE_RESULT_OBJECT
    }
    val tab = checkNotNull(code[tabIndex + 3].methodRef).returnType
    val tabRegister = code[tabIndex + 4].regA
    val content = klass(tab)
    val sectionType = content.classDef.methods.single {
        it.name == "<init>" && it.parameterTypes.singleOrNull()?.startsWith('L') == true
    }.parameterTypes.single()
    val section = content.classDef.instanceFields.single { it.fieldType == sectionType }.ref
    val defaultSection = downloadProtoDefault(sectionType)
    val sectionSerializer = downloadSerializer(sectionType)
    val bindPoint = binder.points {
        opcode(Opcode.INVOKE_VIRTUAL)
        where { methodRef?.proto == "($tab)V" && invokeRegisters?.lastOrNull() == tabRegister }
    }.all.single { it.index > tabIndex }
    val bind = bindPoint.instruction.methodRef!!
    val adapter = klass(bind.definingClass)
    val commit = adapter.classDef.methods.single {
        it.name == slots.commit && it.returnType == "V" && it.parameterTypes.firstOrNull() == tab
    }.downloadTarget()
    val bindArgs = bindPoint.captureArgumentAs("landingAdapter", 0, adapter.descriptor)
        .captureArgumentAs("landingContent", 1, tab)
    val savedIndex = bindPoint.index + 2
    check(code[bindPoint.index - 1].opcode == Opcode.IF_NEZ && code[bindPoint.index + 1].opcode == Opcode.GOTO)
    check(code.drop(savedIndex).take(20).any { it.methodRef?.name == "onRestoreInstanceState" })
    val savedBind = binder.points { opcode(checkNotNull(code[savedIndex].opcode)) }.all.single { it.index == savedIndex }
    val contents = adapter.nativeField(slots.contents, DOWNLOAD_LIST)
    val rendererMessage = klass(slots.wrapper).nativeField("a", slots.message)
    val rendererSerializer = downloadSerializer(slots.message)
    val rendererDefault = downloadProtoDefault(slots.item)
    val mutate = prepareLandingMutations(adapter, content, slots, rendererDefault, contents)

    val cacheMetadata = method("Music browse disk-cache metadata") {
        name("toString")
        strings(", wasLoadedFromDiskCache=")
    }
    val label = cacheMetadata.method.indexOfFirstString(", wasLoadedFromDiskCache=")!!
    val disk = cacheMetadata.method.instructions.drop(label + 1).first { it.opcode == Opcode.IGET_BOOLEAN }.fieldRef!!
    val metadataType = cacheMetadata.owner
    val metadata = model.classDef.instanceFields.single {
        it.fieldType in listOf(metadataType, klass(metadataType).classDef.superclass)
    }.ref
    val diskGetter = if (metadata.fieldType == metadataType) null else klass(metadataType).classDef.methods.single {
        it.proto == "()Z" && it.instructions.firstOrNull()?.fieldRef == disk
    }.name

    val persistent = method("Music persistent browse default failure") {
        returns(DOWNLOAD_FUTURE)
        params(DOWNLOAD_OBJECT)
        strings("Failed to load response from PersistentBrowseService", "handleDefaultBrowse")
    }
    val failureModel = klass(persistent.owner).classDef.instanceFields.single { it.fieldType == modelType }.ref
    val modelRead = persistent.points {
        opcode(Opcode.IGET_OBJECT)
        where { fieldRef == failureModel }
    }.all.single()
    val modelRegister = requireNotNull(modelRead.instruction.regA)
    val failureCode = persistent.method.instructions
    val factoryPoint = persistent.points {
        opcode(Opcode.INVOKE_STATIC)
        where { methodRef?.proto == "($DOWNLOAD_STRING)$sectionType" }
    }.all.single()
    val generateSection = factoryPoint.next { opcode(Opcode.MOVE_RESULT_OBJECT) }
    val nativeMetadata = persistent.points {
        where { methodRef?.let { it.definingClass == modelType && it.proto == "()Z" } == true }
    }.all.last { it.index in (modelRead.index + 1) until factoryPoint.index &&
        it.instruction.invokeRegisters?.firstOrNull() == modelRegister
    }.captureArgumentAs("libraryModel", 0, modelType)
    val sideloaded = persistent.method.indexOfFirstString("FEmusic_library_sideloaded_tracks")
    val marker = persistent.method.indexOfFirstString("handleDefaultBrowse")!!
    val logger = persistent.points {
        opcode(Opcode.INVOKE_STATIC_RANGE)
        where { methodRef?.parameterTypes?.lastOrNull() == THROWABLE }
    }.all.first { it.index in (marker + 1) until modelRead.index }
    val failureCast = persistent.points { opcode(Opcode.CHECK_CAST); where { typeRef == THROWABLE } }.all
        .single { it.index < marker }.captureAs("libraryFailure", THROWABLE)
    val fallback = if (sideloaded != null) {
        persistent.points { opcode(Opcode.IF_EQZ) }.all.first { it.index in (sideloaded + 1) until modelRead.index }
    } else {
        val next = logger.index + 1
        check(failureCode[next].opcode == Opcode.SGET_OBJECT)
        persistent.points { opcode(Opcode.SGET_OBJECT) }.all.single { it.index == next }
    }
    val miss = FieldRef(modelType, "rvxLandingCacheMiss", "Z")
    val destroy = host.nativeMethod("onDestroyView", "()V")
    val hidden = host.nativeMethod("onHiddenChanged", "(Z)V")
    val installRestart = prepareLibraryTabRestore(commandType, host, modelType, command)
    val installHeader = prepareLibraryHeader(host, content, section, modelType)
    val installReload = prepareLibraryReload(host, adapter, content, commandType, commit, installHeader != null)
    val changeOwner = generateSequence(host.classDef) { cls -> cls.superclass?.let(bytecode::findClass) }
        .first { cls -> cls.instanceFields.any { it.name == modelField.name && it.fieldType == modelType } }
    val declaredModel = FieldRef(changeOwner.descriptor, modelField.name, modelType)
    val change = changeOwner.methods.single {
        it.proto == "($modelType)V" && it.instructions.any { step ->
            step.opcode == Opcode.IPUT_OBJECT && step.fieldRef == declaredModel
        }
    }.downloadTarget()

    return {
        model.classDef.addInterface("${DOWNLOADS_PACKAGE}LibraryLanding\$Page;")
        model.classDef.addField(NewField(miss.name, "Z", (AccessFlags.PRIVATE or AccessFlags.VOLATILE).toUInt()))
        model.addMethod("rvxLandingCommand", "()[B") {
            val root = thisObject.field(command)
            whenNotNull(root) { returnValue(root.serialize(commandSerializer)) }
            returnNull()
        }
        model.addMethod("rvxLandingMarkNoCache", "()V") {
            thisObject.set(miss, bool(true))
            returnVoid()
        }
        model.addMethod("rvxLandingTakeNoCache", "()Z") {
            val flag = thisObject.field(miss)
            thisObject.set(miss, bool(false))
            returnValue(flag)
        }
        content.classDef.addInterface("${DOWNLOADS_PACKAGE}LibraryLanding\$Holder;")
        content.addMethod("rvxContentBytes", "()[B") { returnValue(thisObject.field(section).serialize(sectionSerializer)) }
        content.addMethod("rvxLandingNoCache", "()Z") {
            whenEqual(thisObject.field(section), staticField(defaultSection)) { returnTrue() }
            returnFalse()
        }
        adapter.classDef.addInterface("${DOWNLOADS_PACKAGE}LibraryLanding\$Adapter;")
        adapter.addMethod("rvxLandingContents", "()$DOWNLOAD_LIST") { returnValue(thisObject.field(contents)) }
        adapter.addMethod("rvxLandingRenderBytes", "($DOWNLOAD_OBJECT)[B") {
            whenInstanceOf(param(0), slots.wrapper) {
                returnValue(param(0).cast(slots.wrapper).field(rendererMessage).serialize(rendererSerializer))
            }
            returnNull()
        }
        mutate()
        commit.before { LibraryLanding.adapterChanging(thisObject) }
        host.classDef.addInterface("${DOWNLOADS_PACKAGE}LibraryLanding\$Host;")
        host.addMethod("rvxLive", "()Z") {
            whenTrue(thisObject.callVirtual(host.descriptor, "isAdded", "()Z")) {
                whenFalse(thisObject.callVirtual(host.descriptor, "isHidden", "()Z")) { returnTrue() }
            }
            returnFalse()
        }
        host.addMethod("rvxLandingSelected", "()Z") {
            val state = thisObject.field(chip)
            whenNotNull(state) { returnValue(state.call(selected)) }
            returnFalse()
        }
        host.addMethod("rvxLandingModel", "()$DOWNLOAD_OBJECT") { returnValue(thisObject.field(modelField)) }
        host.addMethod("rvxLandingFromDisk", "()Z") {
            val page = thisObject.field(modelField)
            whenNotNull(page) {
                val info = page.field(metadata)
                whenNotNull(info) {
                    returnValue(if (diskGetter == null) info.field(disk) else info.callVirtual(metadata.fieldType, diskGetter, "()Z"))
                }
            }
            returnFalse()
        }
        host.addMethod("rvxLandingAdapter", "()$DOWNLOAD_OBJECT") {
            returnValue(thisObject.field(published).callVirtual(OPTIONAL, "orElse", "($DOWNLOAD_OBJECT)$DOWNLOAD_OBJECT", nullObject))
        }
        start.before { LibraryLanding.pageStarted() }
        change.before { LibraryLanding.modelChanging(thisObject, param(0)) }
        destroy.before { LibraryLanding.hostChanging(thisObject) }
        hidden.before { LibraryLanding.hostHidden(thisObject, param(0)) }
        val bindingHost = binder.reserveLocal("rvxLibraryHost", host.descriptor)
        val bindingAdapter = binder.reserveLocal("rvxLibraryFreshAdapter", adapter.descriptor)
        val bindingHolder = binder.reserveLocal("rvxLibraryFreshHolder", tab)
        binder.before { local(bindingHost).assign(thisObject) }
        bindArgs.before {
            local(bindingAdapter).assign(capture("landingAdapter"))
            local(bindingHolder).assign(capture("landingContent"))
        }
        bindPoint.after {
            LibraryLanding.freshContentAccepted(local(bindingHost), local(bindingAdapter), local(bindingHolder))
        }
        savedBind.before {
            val owner = local(bindingHost)
            val active = owner.callVirtual(host.descriptor, "rvxLandingAdapter", "()$DOWNLOAD_OBJECT")
            whenNotNull(active) { LibraryLanding.savedContentAccepted(owner, active) }
        }
        // Keep the model field read out of the stock lambda, where its 4-bit operands compete with live registers.
        val cachedMissModel = klass(persistent.owner).addMethod(
            "rvxLandingWithoutCache", "($THROWABLE)$modelType", AccessFlags.PRIVATE,
        ) {
            val page = thisObject.field(failureModel)
            whenTrue(LibraryLanding.canOpenWithoutCache(page, param(0))) { returnValue(page) }
            returnNull()
        }
        val browseModel = persistent.reserveLocal("rvxLibraryBrowseModel", modelType)
        val noCache = persistent.reserveLocal("rvxLibraryNoCache", "Z")
        val localFailure = persistent.reserveLocal("rvxLibraryFailure", THROWABLE)
        val callback = persistent.reserveLocal("rvxLibraryCallback", persistent.owner)
        persistent.before { local(callback).assign(thisObject) }
        failureCast.after { local(localFailure).assign(capture("libraryFailure")) }
        modelRead.captureAs("stockBrowseModel", modelType).after {
            local(browseModel).assign(capture("stockBrowseModel"))
        }
        fallback.before {
            val candidate = local(callback).call(cachedMissModel, local(localFailure))
            whenNotNull(candidate) {
                local(browseModel).assign(candidate)
                local(noCache).assign(bool(true))
                jumpTo(nativeMetadata)
            }
        }
        nativeMetadata.before {
            // Both predecessors supply the typed receiver. The jump skipped the stock register's field read.
            capture("libraryModel").assign(local(browseModel))
        }
        generateSection.captureAs("libraryFallbackSection", sectionType).after {
            whenTrue(local(noCache)) { capture("libraryFallbackSection").assign(staticField(defaultSection)) }
        }
        installHeader?.invoke()
        installReload()
        installRestart()
        LibraryRestore.offlineLandingAvailable.target.alwaysReturn(true)
    }
}

private fun PatchRuntime.prepareLandingMutations(
    adapter: ClassTarget, holder: ClassTarget, slots: LandingSlots, default: FieldRef, contents: FieldRef,
): () -> Unit {
    val legacy = slots.legacy
    val insert = adapter.nativeMethod(slots.insert, if (legacy == null) "(${slots.item}I)V" else
        "($DOWNLOAD_OBJECT${legacy.saved}I)V")
    val replace = if (legacy == null && slots.remove == null) adapter.nativeMethod(slots.replace, "(I${slots.item})V") else null
    val remove = slots.remove?.let { adapter.nativeMethod(it, "(I)V") }
    val convert = legacy?.let { holder.nativeMethod("c", "(${slots.item})$OPTIONAL") }
    val binders = legacy?.let { adapter.nativeField(it.binders, DOWNLOAD_LIST) }
    val composer = legacy?.let { adapter.nativeField("d", it.composer) }
    val key = legacy?.let { adapter.nativeMethod(it.stableKey, "(${it.binder})$DOWNLOAD_STRING") }
    val child = legacy?.let { klass(it.binder).nativeMethod(it.getter, "()${it.child}") }
    val childIndex = legacy?.let { klass(it.composer).nativeMethod("b", "(${it.child})I") }
    val removeChild = legacy?.let { klass(it.composer).nativeMethod("u", "(${it.child})V") }
    fun ValueRef.listSize() = callInterface(DOWNLOAD_LIST, "size", "()I")
    fun ValueRef.listRemove(index: ValueRef) = callInterface(DOWNLOAD_LIST, "remove", "(I)$DOWNLOAD_OBJECT", index)
    return {
        adapter.addMethod("rvxLandingAppend", "(I[B)V") {
            val item = parseDownloadProto(default, param(1))
            if (legacy == null) {
                thisObject.call(insert, item, param(0))
            } else {
                val native = call(convert!!, item)
                whenTrue(native.callVirtual(OPTIONAL, "isPresent", "()Z")) {
                    thisObject.call(insert, native.callVirtual(OPTIONAL, "get", "()$DOWNLOAD_OBJECT"), nullObject, param(0))
                }
            }
            returnVoid()
        }
        adapter.addMethod("rvxLandingReplace", "(I[B)Z") {
            val item = parseDownloadProto(default, param(1))
            val index = param(0)
            when {
                replace != null -> thisObject.call(replace, index, item)
                legacy == null -> {
                    val list = thisObject.field(contents)
                    val expected = callStatic("Ljava/lang/Math;", "incrementExact", "(I)I", list.listSize())
                    thisObject.call(insert, item, index)
                    whenNotEqual(expected, list.listSize()) { returnFalse() }
                    thisObject.call(remove!!, callStatic("Ljava/lang/Math;", "incrementExact", "(I)I", index))
                }
                else -> {
                    val native = call(convert!!, item)
                    whenFalse(native.callVirtual(OPTIONAL, "isPresent", "()Z")) { returnFalse() }
                    val list = thisObject.field(contents)
                    val visible = thisObject.field(binders!!)
                    val size = visible.listSize()
                    whenNotEqual(size, list.listSize()) { returnFalse() }
                    val before = visible.callInterface(DOWNLOAD_LIST, "get", "(I)$DOWNLOAD_OBJECT", index).cast(legacy.binder)
                    whenNotNull(call(key!!, before)) { returnFalse() }
                    val childView = before.callInterface(legacy.binder, child!!.name, child.proto)
                    val composite = thisObject.field(composer!!)
                    whenNotEqual(composite.call(childIndex!!, childView), index) { returnFalse() }
                    thisObject.call(insert, native.callVirtual(OPTIONAL, "get", "()$DOWNLOAD_OBJECT"), nullObject, index)
                    val expected = callStatic("Ljava/lang/Math;", "incrementExact", "(I)I", size)
                    whenNotEqual(expected, visible.listSize()) { returnFalse() }
                    val stale = callStatic("Ljava/lang/Math;", "incrementExact", "(I)I", index)
                    visible.listRemove(stale)
                    list.listRemove(stale)
                    composite.call(removeChild!!, childView)
                }
            }
            returnTrue()
        }
    }
}

private fun PatchRuntime.prepareLibraryTabRestore(
    commandType: String, host: ClassTarget, model: String, command: FieldRef,
): () -> Unit {
    val navigation = method("Music restore navigation") {
        returns("V")
        params(DOWNLOAD_STRING, commandType)
        strings("FEmusic_search", "hide_search_back_action")
    }
    val optionalRead = "${OPTIONAL}->orElse($DOWNLOAD_OBJECT)$DOWNLOAD_OBJECT"
    val consumer = method("Music saved Library command") {
        returns("V")
        custom { instructions.any { it.methodRef?.descriptor == optionalRead } && instructions.any {
            it.methodRef?.let { ref -> ref.name == navigation.name && ref.proto == navigation.proto } == true
        } }
    }
    val call = consumer.method.instructions.indexOfFirst {
        it.methodRef?.let { ref -> ref.name == navigation.name && ref.proto == navigation.proto } == true
    }
    val savedRead = consumer.points { where { methodRef?.descriptor == optionalRead } }.all.last { it.index < call }
        .captureArgumentAs("startFallback", 1, DOWNLOAD_OBJECT)
    val savedCast = savedRead.next { opcode(Opcode.MOVE_RESULT_OBJECT) }.next { opcode(Opcode.CHECK_CAST) }
        .captureAs("savedStartCommand", commandType)
    val direct = method("Music direct offline Library tab start") {
        returns("V")
        strings(LANDING_ID, OFFLINE_ID)
        custom { instructions.any { it.methodRef?.let { ref -> ref.name == navigation.name && ref.proto == navigation.proto } == true } }
    }
    val startDownload = direct.method.indexOfFirstString(OFFLINE_ID)!!
    val factory = direct.method.instructions[startDownload + 1].methodRef!!
    check(factory.proto == "($DOWNLOAD_STRING)$commandType")
    val dispatch = direct.points {
        where { methodRef?.let { it.name == navigation.name && it.proto == navigation.proto } == true }
    }.all.single { it.index == startDownload + 3 }
        .captureArgumentAs("navigator", 0, navigation.owner)
        .captureArgumentAs("tab", 1, DOWNLOAD_STRING)
        .captureArgumentAs("downloadCommand", 2, commandType)
    val create = klass(ACTIVITY).nativeMethod("onCreate", "($BUNDLE)V")
    val destroy = klass(ACTIVITY).nativeMethod("onDestroy", "()V")
    val fragmentCreate = generateSequence(host.classDef) { it.superclass?.let { type -> bytecode.findClass(type) } }
        .mapNotNull { it.method("onCreate", "($BUNDLE)V") }
        .single { it.indexOfFirstString("model") != null }.downloadTarget()
    val modelCast = fragmentCreate.points { opcode(Opcode.CHECK_CAST); where { typeRef == model } }.all.first()
        .captureAs("restoredModel", model)
    val navigator = klass(navigation.owner)
    return {
        create.before { LibraryRestore.activityCreated(thisObject) }
        destroy.before { LibraryRestore.activityDestroyed(thisObject) }
        // 9.50 reuses the fallback's register before the cast, so the fallback is kept in a local of its own.
        val fallback = consumer.reserveLocal("rvxLibraryStartFallback", DOWNLOAD_OBJECT)
        savedRead.before { local(fallback).assign(capture("startFallback")) }
        savedCast.after {
            val saved = capture("savedStartCommand")
            saved.assign(LibraryRestore.restoreLibraryStart(saved, local(fallback)).cast(commandType))
        }
        navigator.classDef.addInterface("${DOWNLOADS_PACKAGE}LibraryRestore\$Navigator;")
        navigator.addMethod("rvxOpenLibrary", "($DOWNLOAD_STRING$DOWNLOAD_OBJECT)V") {
            thisObject.call(navigation, param(0), param(1).cast(commandType))
            returnVoid()
        }
        navigation.before { LibraryRestore.navigationChanging() }
        direct.before { LibraryRestore.navigationChanging() }
        dispatch.before {
            whenTrue(LibraryRestore.shouldPrepareDirectOfflineStart()) {
                val tab = capture("tab")
                val landing = callStatic(factory.definingClass, factory.name, factory.proto, tab)
                whenTrue(LibraryRestore.openDirectOfflineStart(capture("navigator"), tab, capture("downloadCommand"), landing)) {
                    returnVoid()
                }
            }
        }
        modelCast.after {
            whenInstanceOf(thisObject, host.descriptor) {
                val page = capture("restoredModel")
                whenNotNull(page) {
                    val tag = thisObject.callVirtual(fragmentCreate.owner, "getTag", "()$DOWNLOAD_STRING")
                    whenTrue(LibraryRestore.restoreSavedFragment(tag, page.field(command))) {
                        page.set(command, callStatic(factory.definingClass, factory.name, factory.proto, string(LANDING_ID)))
                    }
                }
            }
        }
    }
}
