/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3471
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.interaction.playlisttracktap

import app.morphe.patches.shared.exactFlags
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.method

private const val STRING = "Ljava/lang/String;"

internal val CommandResolverFingerprint = method("CommandResolverFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    paramCount(2)
    param(1, "Ljava/util/Map;")
    calls { owner("Ljava/util/concurrent/Executor;"); name("execute") }
    stringsContaining("Unknown command not resolved")
    custom { parameterTypes.first().startsWith("L") }
}

internal fun watchEndpointBuilder(modern: Boolean) = method("WatchEndpointCommandBuilder ($modern)") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC or AccessFlags.FINAL)
    val common = listOf(STRING, STRING, "I", "F", STRING, STRING)
    params(*(if (modern) common + "Z" else common).toTypedArray())
    calls { name("createBuilder") }
    opcode(Opcode.IPUT_OBJECT)
    if (modern) opcode(Opcode.IPUT_BOOLEAN)
    custom { returnType.startsWith("L") }
}

internal val QueueAddEndpointCommandFingerprint = method("QueueAddEndpointCommandFingerprint") {
    returns("V")
    paramCount(2)
    param(1, "Ljava/util/Map;")
    strings("Move performed instead of add while casting.")
    custom { parameterTypes.first().startsWith("L") }
}

internal val LegacyQueueAddEndpointCommandFingerprint = method("LegacyQueueAddEndpointCommandFingerprint") {
    returns("V")
    paramCount(2)
    param(1, "Ljava/util/Map;")
    accesses { name("queueAddEndpoint") }
    custom { parameterTypes.first().startsWith("L") }
}
