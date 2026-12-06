/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3075
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-12-05.
 */

package app.morphe.patches.music.interaction.scrobbling

import app.morphe.patches.shared.ANYWHERE
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.returnsLike
import app.reseam.patch.FieldTarget
import app.reseam.patch.MethodTarget
import app.reseam.patch.PointTarget
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.stringValue
import app.reseam.patch.method
import app.reseam.patch.point

private const val STRING_TYPE = "Ljava/lang/String;"

private const val LIKE_ENDPOINT_PATH = "like/dislike"

private const val SERVICE_NAME = "serviceName"

/** The request class of the dislike endpoint, whose superclass parses every like endpoint. */
private val dislike = method("Dislike endpoint request") {
    returns("V")
    strings(LIKE_ENDPOINT_PATH)
}

private val likeEndpointParserClass = classTarget("Like endpoint parser class") {
    val parser = requireNotNull(dislike.method.classDef.superclass) { "Dislike endpoint has no superclass" }
    requireNotNull(bytecode.findClass(parser)) { "Like endpoint parser $parser not found" }
}

/** The parser and the classes it inherits from, where the endpoint keeps its service name. */
private fun likeEndpointClassChain(): Set<String> =
    likeEndpointParserClass.classDef.superclassChain.map { it.descriptor }.toSet() + likeEndpointParserClass.descriptor

private val endpointServiceName = method("Endpoint service name") {
    exactFlags(AccessFlags.PROTECTED or AccessFlags.FINAL)
    params()
    returnsLike("L")
    strings(SERVICE_NAME)
    custom { classDef.descriptor in likeEndpointClassChain() }
}

/** The service name field the endpoint reads right after its label, as YouTube Music 7.25 and newer do. */
internal val serviceNameField: FieldTarget = endpointServiceName.point {
    string(SERVICE_NAME)
    then(within = ANYWHERE) {
        opcode(Opcode.IGET_OBJECT)
        field { owner(endpointServiceName.owner); type(STRING_TYPE) }
    }
}.field()

/** The service name field the endpoint reads right before its label, as YouTube Music 6.20 does. */
internal val legacyServiceNameField: FieldTarget = endpointServiceName.point {
    string(SERVICE_NAME)
}.previous {
    opcode(Opcode.IGET_OBJECT)
    field { owner(endpointServiceName.owner); type(STRING_TYPE) }
}.field()

private val requestParameterCheck = method("Like endpoint request parameter check") {
    inClass(likeEndpointParserClass)
    exactFlags(AccessFlags.PROTECTED or AccessFlags.FINAL)
    params()
}

/** The video id the parser reads after it checked that the playlist id is empty. */
internal val videoIdField: FieldTarget = requestParameterCheck.point {
    opcode(Opcode.IGET_OBJECT)
    field { type(STRING_TYPE) }
    then(within = ANYWHERE) { invokeVirtual { owner(STRING_TYPE); name("isEmpty"); params(); returns("Z") } }
    then(within = ANYWHERE) {
        opcode(Opcode.IGET_OBJECT)
        field { type(STRING_TYPE) }
    }
}.field()

internal val likeEndpointParser: MethodTarget = method("Like endpoint parser") {
    inClass(likeEndpointParserClass)
    returns("V")
    custom {
        instructions.firstOrNull()?.opcode == Opcode.SGET_OBJECT && instructions.any { it.stringValue == "" }
    }
}

/**
 * The write of the parsed like target into the parser, which every parse path runs before it
 * reads the target's video id. The target is the value stored, the parser the object stored into.
 */
internal val likeEndpointTargetWrite: PointTarget = likeEndpointParser.point {
    opcode(Opcode.IPUT_OBJECT)
    field { owner(likeEndpointParser.owner) }
    then(within = ANYWHERE) { string("") }
}.previous {
    opcode(Opcode.IPUT_OBJECT)
    field { owner(likeEndpointParser.owner) }
}
