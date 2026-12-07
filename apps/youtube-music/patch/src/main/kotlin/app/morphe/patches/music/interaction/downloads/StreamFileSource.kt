/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-07.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.interaction.downloads

import app.morphe.extension.music.patches.downloads.bindings.StreamSwap
import app.morphe.extension.music.patches.downloads.bindings.StreamSwapDataSource
import app.morphe.patches.shared.overrideResult
import app.reseam.patch.PatchRuntime
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.points
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.NewField

private const val URI = "Landroid/net/Uri;"
private const val READ_WINDOW = 0x19000L

/** Source shape shared by the supported media3 families, not by class or method name. */
internal fun PatchRuntime.prepareStreamFileSource(): () -> Unit {
    val specString = method("Music media3 DataSpec") {
        returns(DOWNLOAD_STRING)
        params()
        strings("DataSpec[")
    }
    val spec = specString.owner
    val specUri = klass(spec).classDef.instanceFields.single { it.fieldType == URI }.ref
    val (position, length) = specString.method.instructions.filter { it.opcode == Opcode.IGET_WIDE }
        .mapNotNull { it.fieldRef }.filter { it.definingClass == spec }.distinct().also {
            check(it.size == 2) { "DataSpec must expose the requested position and length" }
        }

    val reader = method("Music cache source selection") {
        params("Z")
        returns("V")
        literals(READ_WINDOW)
    }.method
    val cache = klass(reader.owner)
    val cacheOpen = cache.classDef.methods.single { it.parameterTypes == listOf(spec) && it.returnType == "J" }
    val openCode = cacheOpen.instructions
    val select = openCode.indexOfFirst { it.methodRef == reader.ref() }
    val flag = checkNotNull(openCode[select].invokeRegisters).last()
    val flagValue = openCode.take(select).last { it.regA == flag }
    check(flagValue.opcode == Opcode.CONST_4 && flagValue.literal == 0L) { "Cache open is not an initial read" }
    val cacheRead = cache.classDef.methods.single { it.proto == "([BII)I" }.downloadTarget()
    val cacheUri = cache.classDef.methods.single { it.proto == "()$URI" }.downloadTarget()
    val cacheHeaders = cache.classDef.methods.single { it.proto == "()$DOWNLOAD_MAP" }.downloadTarget()

    val nativeOpen = method("Music plain file media source") {
        returns("J")
        params(spec)
        strings("c.FileNotFound;src.")
        custom { instructions.any { it.methodRef?.descriptor == "Ljava/io/RandomAccessFile;->seek(J)V" } }
    }
    val file = klass(nativeOpen.owner)
    val fileCtor = file.classDef.methods.single { it.name == "<init>" && it.parameterTypes == listOf(DOWNLOAD_STRING) }
    val fileRead = file.classDef.methods.single { it.proto == "([BII)I" }.downloadTarget()
    val fileUri = file.classDef.methods.single { it.proto == "()$URI" }.downloadTarget()
    val fileClose = file.classDef.methods.single {
        it.proto == "()V" && it.instructions.any {
            it.methodRef?.descriptor == "Ljava/io/RandomAccessFile;->close()V"
        }
    }.downloadTarget()
    val cacheClose = cache.classDef.methods.single { it.name == fileClose.name && it.proto == "()V" }.downloadTarget()
    val builderCtor = reader.instructions.mapNotNull { it.methodRef }.first {
        it.name == "<init>" && it.definingClass != spec && it.parameterTypes == listOf(spec)
    }
    val builder = klass(builderCtor.definingClass).classDef
    val builderUri = builder.instanceFields.single { it.fieldType == URI }.ref
    val dataSpec = builder.methods.single { it.parameterTypes.isEmpty() && it.returnType == spec }.downloadTarget()

    val loopback = method("Music offline loopback predicate") {
        returns("Z")
        params(URI)
        strings("127.0.0.1", "localhost")
    }.method.ref()
    val guard = method("Music offline source loopback check") {
        returns("J")
        params(spec)
        custom { instructions.any { it.methodRef == loopback } }
    }.points { where { methodRef == loopback } }.all.single()
    val guardResult = guard.next { opcode(Opcode.MOVE_RESULT) }
    val localReader = FieldRef(cache.descriptor, "rvxStreamFileReader", file.descriptor)
    val readWitness = FieldRef(file.descriptor, "rvxStreamReadWitness", FILE_READ_WITNESS)

    return {
        cache.classDef.addField(NewField(localReader.name, localReader.fieldType, AccessFlags.PRIVATE.toUInt()))
        file.classDef.addField(NewField(readWitness.name, readWitness.fieldType, AccessFlags.PUBLIC.toUInt()))
        guardResult.overrideResult { StreamSwap.blocksLoopback(param(0).field(specUri)) }
        cacheOpen.downloadTarget().before {
            val data = param(0)
            val original = data.field(specUri)
            val routed = StreamSwapDataSource.route(original, data.field(position), data.field(length))
            whenNotNull(routed) {
                val copy = newInstance(builder.descriptor, builderCtor.proto, data)
                copy.set(builderUri, routed)
                val replacement = copy.call(dataSpec)
                whenTrue(StreamSwapDataSource.isLocal(routed)) {
                    val source = newInstance(file.descriptor, fileCtor.proto, string("StreamSwap"))
                    source.set(readWitness, StreamSwapDataSource.inspectFileRead(original))
                    thisObject.set(localReader, source)
                    returnValue(source.call(nativeOpen, replacement))
                }
                // The original copy was deleted after selection. Stock sees the retained network URL and range.
                param(0).assign(replacement)
            }
        }
        cacheRead.before {
            val source = thisObject.field(localReader)
            whenNotNull(source) {
                val count = source.call(fileRead, param(0), param(1), param(2))
                val witness = source.field(readWitness)
                whenNotNull(witness) { witness.callVirtual(FILE_READ_WITNESS, "returned", "(I)V", count) }
                returnValue(count)
            }
        }
        cacheUri.before {
            val source = thisObject.field(localReader)
            whenNotNull(source) { returnValue(source.call(fileUri)) }
        }
        cacheHeaders.before {
            whenNotNull(thisObject.field(localReader)) {
                returnValue(callStatic("Ljava/util/Collections;", "emptyMap", "()$DOWNLOAD_MAP"))
            }
        }
        cacheClose.before {
            val source = thisObject.field(localReader)
            whenNotNull(source) {
                thisObject.set(localReader, nullObject)
                source.call(fileClose)
                returnVoid()
            }
        }
    }
}
