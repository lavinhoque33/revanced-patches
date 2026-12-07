/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.general.spoofappversion

import app.morphe.patches.shared.CLIENT_INFO_CLASS_DESCRIPTOR
import app.morphe.patches.shared.ANYWHERE
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.paramsLike
import app.morphe.patches.youtube.utils.seekbarFingerprint
import app.reseam.patch.MethodTarget
import app.reseam.patch.PointMatch
import app.reseam.patch.PointTarget
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.opcode
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.point
import app.reseam.patch.points

/** Matches both seekbar touch-target registration methods, without relying on obfuscated names. */
internal val SeekbarTouchTargetRegistrationFingerprint = methods("SeekbarTouchTargetRegistrationFingerprint") {
    inClass(classTarget("seekbarFingerprint class") { seekbarFingerprint.method.classDef })
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    params("Landroid/view/View;")
    calls { owner("Ljava/util/IdentityHashMap;"); name("containsKey") }
    calls { owner("Ljava/util/IdentityHashMap;"); name("put") }
}

internal val ShortsBoldIconsPrimaryFeatureFlagFingerprint = method("ShortsBoldIconsPrimaryFeatureFlagFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("Z")
    params()
    literals(45632000L)
}

internal val ShortsBoldIconsPrimaryFeatureFlagFingerprintMatch0 =
    ShortsBoldIconsPrimaryFeatureFlagFingerprint.point { literal(45632000L) }

internal val ShortsBoldIconsSecondaryFeatureFlagFingerprint = method("ShortsBoldIconsSecondaryFeatureFlagFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("Z")
    params()
    literals(45632045L)
}

internal val ShortsBoldIconsSecondaryFeatureFlagFingerprintMatch0 =
    ShortsBoldIconsSecondaryFeatureFlagFingerprint.point { literal(45632045L) }

internal val BuildDummyClientContextBodyFingerprint = method("BuildDummyClientContextBodyFingerprint") {
    accesses { name("instance") }
    strings("10.29")
    accesses { owner(CLIENT_INFO_CLASS_DESCRIPTOR); type("Ljava/lang/String;") }
    accesses { type(CLIENT_INFO_CLASS_DESCRIPTOR) }
    opcode(Opcode.IGET_OBJECT, Opcode.IPUT_OBJECT)
}

internal val BuildDummyClientContextBodyFingerprintMatch2 = BuildDummyClientContextBodyFingerprint.point {
    opcode(Opcode.IGET_OBJECT)
    field { name("instance") }
    then(within = 11) { string("10.29") }
    then {
        opcode(Opcode.IPUT_OBJECT)
        field { owner(CLIENT_INFO_CLASS_DESCRIPTOR); type("Ljava/lang/String;") }
    }
}

internal val BuildDummyClientContextBodyFingerprintMatch0 = BuildDummyClientContextBodyFingerprintMatch2
    .previous { string("10.29") }
    .previous {
        opcode(Opcode.IGET_OBJECT)
        field { name("instance") }
    }

internal val BuildDummyClientContextBodyFingerprintMatch3 = BuildDummyClientContextBodyFingerprint.point {
    opcode(Opcode.IGET_OBJECT)
    field { name("instance") }
    then(within = 11) { string("10.29") }
    then {
        opcode(Opcode.IPUT_OBJECT)
        field { owner(CLIENT_INFO_CLASS_DESCRIPTOR); type("Ljava/lang/String;") }
    }
    then(within = ANYWHERE) {
        opcode(Opcode.IPUT_OBJECT)
        field { type(CLIENT_INFO_CLASS_DESCRIPTOR) }
    }
}

/**
 * The method that builds the user info of the context with the incognito flag of the identity.
 * The chain starts with the call that reads the incognito flag of the identity, followed by the write that puts
 * the flag in the user info, and then by the write that puts the user info in the context.
 *
 * @param contextClass Context class, which is obfuscated in older versions.
 */
private fun userInfoBuilders(contextClass: String) = methods("BuildIncognitoUserInfoFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns(contextClass)
    paramsLike("L")
}

/** The distance of Morphe's `MatchAfterWithin(12)`, which allows 12 instructions in between. */
private const val FLAG_WRITE_WITHIN = 13

/** The distance of Morphe's `MatchAfterWithin(14)`, which allows 14 instructions in between. */
private const val USER_INFO_WRITE_WITHIN = 15

private fun PointMatch.readIncognitoFlagOfIdentity() {
    invokeInterface { returns("Z"); params() }
}

/**
 * The write that puts the user info in the context, last in the chain of [userInfoBuilders].
 *
 * @return The matches of the method that builds the user info, which are one only when the app code is as expected.
 */
internal fun userInfoWrites(contextClass: String): List<PointTarget> =
    userInfoBuilders(contextClass).points("BuildIncognitoUserInfoFingerprint user info write") {
        readIncognitoFlagOfIdentity()
        then(within = FLAG_WRITE_WITHIN) { opcode(Opcode.IPUT_BOOLEAN) }
        then(within = USER_INFO_WRITE_WITHIN) {
            opcode(Opcode.IPUT_OBJECT)
            field { owner(contextClass) }
        }
    }.all.distinctBy { it.method.descriptor }

/** The write that puts the incognito flag in the user info, in the method that has the [userInfoWrites] match. */
internal fun MethodTarget.incognitoFlagWrite(): PointTarget =
    point("BuildIncognitoUserInfoFingerprint incognito flag write") {
        readIncognitoFlagOfIdentity()
        then(within = FLAG_WRITE_WITHIN) { opcode(Opcode.IPUT_BOOLEAN) }
    }

internal val ReelCreateItemsEndpointConstructorFingerprint = methods("ReelCreateItemsEndpointConstructorFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.CONSTRUCTOR)
    returns("V")
    strings("reel/create_reel_items")
}

internal val ReelItemWatchEndpointConstructorFingerprint = methods("ReelItemWatchEndpointConstructorFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.CONSTRUCTOR)
    returns("V")
    strings("reel/reel_item_watch")
}

internal val ReelWatchSequenceEndpointConstructorFingerprint = methods("ReelWatchSequenceEndpointConstructorFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.CONSTRUCTOR)
    returns("V")
    strings("reel/reel_watch_sequence")
}

internal val GetWatchEndpointConstructorPrimaryFingerprint = methods("GetWatchEndpointConstructorPrimaryFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.CONSTRUCTOR)
    returns("V")
    strings("get_watch")
    custom { classDef.fields.any { it.fieldType == "Ljava/util/function/Consumer;" } }
}

internal val GetWatchEndpointConstructorSecondaryFingerprint = methods("GetWatchEndpointConstructorSecondaryFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.CONSTRUCTOR)
    returns("V")
    strings("get_watch")
    custom { classDef.fields.none { it.fieldType == "Ljava/util/function/Consumer;" } }
}

internal val NextEndpointParentFingerprint = methods("NextEndpointParentFingerprint") {
    returns("Ljava/lang/String;")
    strings("watchNextType")
}
