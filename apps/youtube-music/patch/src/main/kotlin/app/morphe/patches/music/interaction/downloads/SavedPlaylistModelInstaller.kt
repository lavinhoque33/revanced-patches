/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.patches.music.interaction.downloads

import app.reseam.patch.ClassTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.ref
import app.morphe.patches.music.utils.queue.ref
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.typeRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef
import app.reseam.patch.types.NewField

private const val PROTO = "Lcom/google/protobuf/MessageLite;"
private const val CONTEXT = "Landroid/content/Context;"
private const val EXECUTOR = "Ljava/util/concurrent/Executor;"
private const val BRIDGE = "rvxSavedPageModel"
private const val DESCRIPTOR = "([B)$DOWNLOAD_OBJECT"

/** Native parser registers renderable extensions the generic protobuf parser alone does not register. */
internal fun PatchRuntime.prepareSavedModel(
    fragment: ClassTarget, service: FieldRef, constructor: MethodRef, default: FieldRef,
): () -> Unit {
    val parser = method("Music renderable saved browse parser") {
        returns(PROTO)
        params("[B", PROTO)
        strings("Exception while parsing InnerTube response")
        custom { !isStatic && instructions.any { instruction ->
            instruction.opcode == Opcode.INVOKE_VIRTUAL && instruction.methodRef?.let { ref ->
                ref.returnType == "V" && ref.parameterTypes.size == 3 && ref.parameterTypes.drop(1) ==
                    listOf("Ljava/lang/Class;", "[B")
            } == true
        } }
    }
    val serviceClass = klass(service.fieldType)
    val init = serviceClass.classDef.methods.single { it.name == "<init>" }.ref()
    val identity = init.parameterTypes[2]
    val (provider, get) = bytecode.classes.asSequence().flatMap { it.methods.asSequence() }.filter {
        it.proto == "()$DOWNLOAD_OBJECT" && AccessFlags.PRIVATE.isSet(it.info.accessFlags) &&
            AccessFlags.FINAL.isSet(it.info.accessFlags)
    }.mapNotNull { factory ->
        val code = factory.instructions
        (6 until code.size).firstNotNullOfOrNull { index ->
            val ctor = code[index].methodRef ?: return@firstNotNullOfOrNull null
            if (code[index].opcode != Opcode.INVOKE_DIRECT_RANGE || ctor.name != "<init>" ||
                ctor.parameterTypes.size != 5 || ctor.parameterTypes.take(2) != listOf(CONTEXT, identity) ||
                ctor.parameterTypes.drop(3) != listOf(EXECUTOR, parser.owner)) {
                return@firstNotNullOfOrNull null
            }
            // 9.45 moves the provided parser before the cast; 9.50 casts it in place and allocates the cache
            // instance between the cast and the constructor call.
            var step = index - 1
            if (code[step].opcode == Opcode.NEW_INSTANCE) step--
            if (code[step].opcode != Opcode.CHECK_CAST || code[step].typeRef != parser.owner) {
                return@firstNotNullOfOrNull null
            }
            step--
            if (code[step].opcode == Opcode.MOVE_OBJECT) step--
            if (step < 2 || code[step].opcode != Opcode.MOVE_RESULT_OBJECT ||
                code[step - 1].opcode != Opcode.INVOKE_INTERFACE) return@firstNotNullOfOrNull null
            val provider = code[step - 2].fieldRef ?: return@firstNotNullOfOrNull null
            val get = code[step - 1].methodRef ?: return@firstNotNullOfOrNull null
            if (provider.fieldType != get.definingClass || get.proto != "()$DOWNLOAD_OBJECT") return@firstNotNullOfOrNull null
            provider to get
        }
    }.distinct().single()
    val serviceFactory = method("Music saved browse service component") {
        returns(DOWNLOAD_OBJECT)
        params()
        custom { AccessFlags.PRIVATE.isSet(info.accessFlags) && AccessFlags.FINAL.isSet(info.accessFlags) &&
            instructions.any { it.opcode == Opcode.INVOKE_DIRECT_RANGE && it.methodRef == init } }
    }
    val component = klass(serviceFactory.owner).classDef.instanceFields.single { it.fieldType == provider.definingClass }.ref
    val create = serviceFactory.points { where { methodRef == init } }.all.single()
    check(create.instruction.invokeRegisters!!.size > 1)
    val parserField = FieldRef(serviceClass.descriptor, "rvxSavedPageParserProvider", provider.fieldType)
    return {
        serviceClass.classDef.addField(NewField(parserField.name, provider.fieldType, AccessFlags.PUBLIC.toUInt()))
        val factory = serviceFactory.reserveLocal("savedBrowseServiceFactory", serviceFactory.owner)
        serviceFactory.before { local(factory).assign(thisObject) }
        create.captureArgumentAs("savedBrowseService", 0, service.fieldType).after {
            capture("savedBrowseService").set(parserField, local(factory).field(component).field(provider))
        }
        serviceClass.addMethod(BRIDGE, DESCRIPTOR) {
            val lazy = thisObject.field(parserField)
            whenNotNull(lazy) {
                val native = lazy.callInterface(get.definingClass, get.name, get.proto).cast(parser.owner)
                val parsed = native.call(parser, param(0), staticField(default).cast(PROTO))
                whenNotNull(parsed) {
                    returnValue(newInstance(constructor.definingClass, constructor.proto, parsed.cast(default.fieldType)))
                }
            }
            returnNull()
        }
        fragment.addMethod(BRIDGE, DESCRIPTOR) {
            returnValue(thisObject.field(service).callVirtual(service.fieldType, BRIDGE, DESCRIPTOR, param(0)))
        }
    }
}
