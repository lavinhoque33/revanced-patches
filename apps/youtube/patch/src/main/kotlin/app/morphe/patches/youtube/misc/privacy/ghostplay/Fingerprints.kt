/*
 * Copyright 2026 Morphe.
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.misc.privacy.ghostplay

import app.morphe.patches.shared.exactFlags
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.method
import app.reseam.patch.point

internal val stats2Ping = method("VSS2 send ping") {
    returns("V")
    stringsContaining("Final ping for playback")
}
private val stats2Client = classTarget("VSS2 client") { stats2Ping.method.classDef }
private val stats2Parameters = method("VSS2 common ping parameters") {
    inClass(stats2Client)
    returns("V")
    strings("cpn", "ns", "yt", "docid", "ver")
}
internal val stats2DocId = stats2Parameters.point {
    string("cpn")
    then(within = 6) { string("ns") }
    then(within = 3) { string("yt") }
    then(within = 6) { opcode(Opcode.IGET_OBJECT); field { type("Ljava/lang/String;") } }
    then(within = 3) { string("docid") }
    then(within = 6) { string("ver") }
}.previous { string("docid") }.previous { opcode(Opcode.IGET_OBJECT); field { type("Ljava/lang/String;") } }

internal val stats2LogEvent = method("VSS2 watchtime log event") {
    inClass(stats2Client)
    returns("V")
    literals(0x1eb)
    calls { name("createBuilder") }
}

internal val stats3Segment = method("VSS3 finish watchtime segment") {
    returns("V")
    params("Z", "J")
    strings("finishWatchTimeSegment called after client was already released.",
        "Attempting to finish a WatchTimeSegment with an unset start time")
}
private val stats3Client = classTarget("VSS3 client") { stats3Segment.method.classDef }
private val stats3SegmentIds = method("VSS3 watchtime segment IDs") {
    inClass(stats3Client)
    exactFlags(AccessFlags.PRIVATE or AccessFlags.FINAL)
    returns("V")
    params()
    calls { owner("Ljava/lang/Object;"); name("getClass") }
}
internal val stats3VideoId = stats3SegmentIds.point {
    opcode(Opcode.IGET_OBJECT)
    field { type("Ljava/lang/String;") }
    then { invoke { owner("Ljava/lang/Object;"); name("getClass") } }
    then(within = 15) { opcode(Opcode.IGET_OBJECT); field { type("Ljava/lang/String;") } }
    then { invoke { owner("Ljava/lang/Object;"); name("getClass") } }
}.previous { opcode(Opcode.IGET_OBJECT); field { type("Ljava/lang/String;") } }

private val ptracking = method("Ptracking send ping") {
    returns("V")
    paramCount(2)
    param(1, "J")
    strings("cmt", "conn", "cpn", "remarketing")
    calls { returns("Landroid/net/Uri;") }
}
internal val ptrackingUri = ptracking.point {
    invokeVirtual { returns("Landroid/net/Uri;") }
    then { opcode(Opcode.MOVE_RESULT_OBJECT) }
}
