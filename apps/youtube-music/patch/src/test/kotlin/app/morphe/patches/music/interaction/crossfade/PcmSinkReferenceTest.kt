/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-11-13.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.interaction.crossfade

import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.regA
import app.reseam.patch.types.FieldRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PcmSinkReferenceTest {
    private val format = "Lfixture/AudioFormat;"
    private val source = FieldRef("Lfixture/PendingConfiguration;", "source", format)
    private val sinkFormat = FieldRef("Lfixture/AudioSink;", "lastFormat", format)

    @Test
    fun parameterReusedForBooleanDoesNotReplaceSourceFormatReference() {
        val code = buildInstructions {
            iget(1, 3, sinkFormat)
            iget(2, 4, source)
            constString(0, "audio/raw")
            constInt(4, 1)
            returnVoid()
        }
        val read = checkNotNull(pcmSourceFormatRead(code, 2, 4, format))
        assertEquals(2, code[read].regA)
    }

    @Test
    fun rejectsAFormatReadFromTheSinkInsteadOfThePendingConfiguration() {
        val code = buildInstructions {
            iget(2, 3, sinkFormat)
            constString(0, "audio/raw")
            returnVoid()
        }
        assertNull(pcmSourceFormatRead(code, 1, 4, format))
    }

    @Test
    fun rejectsMultipleFormatsWithTheSameTypeOnThePendingConfiguration() {
        val code = buildInstructions {
            iget(2, 4, source)
            iget(1, 4, source.copy(name = "output"))
            constString(0, "audio/raw")
            returnVoid()
        }
        assertNull(pcmSourceFormatRead(code, 2, 4, format))
    }

    @Test
    fun rejectsAnOutputFormatReadOnlyAfterNegotiation() {
        val code = buildInstructions {
            constString(0, "audio/raw")
            iget(2, 4, source)
            returnVoid()
        }
        assertNull(pcmSourceFormatRead(code, 0, 4, format))
    }
}
