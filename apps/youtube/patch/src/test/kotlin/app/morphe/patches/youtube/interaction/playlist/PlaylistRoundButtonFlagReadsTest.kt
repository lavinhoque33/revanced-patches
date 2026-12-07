/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.youtube.interaction.playlist

import app.morphe.patches.youtube.general.navigation.readsFlag
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.regA
import app.reseam.patch.types.Instruction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shapes of the reads of the flag in YouTube 21.39 and 21.45: a getter taking the flag as its second
 * argument, and a literal that the app keeps in a register pair for several reads of a method.
 */
class PlaylistRoundButtonFlagReadsTest {
    private val flag = 45798642L
    private val getter = "LTest;"

    /** The writer of a register in a method without branches: the closest constant before the call that sets it. */
    private fun closestWriter(code: List<Instruction>, callIndex: Int, register: Int): List<Int>? =
        (callIndex - 1 downTo 0).firstOrNull { sets(code[it], register) }?.let { listOf(it) }

    private fun sets(instruction: Instruction, register: Int): Boolean {
        if (instruction.literal == null) return false
        val target = instruction.regA ?: return false
        val wide = instruction.opcode?.name?.startsWith("CONST_WIDE") == true
        return target == register || (wide && target + 1 == register)
    }

    /** The indices of the calls of the method that read the flag. */
    private fun flagReads(code: List<Instruction>): List<Int> = code.indices.filter { index ->
        code[index].methodRef != null &&
            readsFlag(code, index, flag) { callIndex, register -> closestWriter(code, callIndex, register) }
    }

    @Test
    fun literalKeptInARegisterPairIsReadAtEveryCallAndNotAtOtherCalls() {
        val code = buildInstructions {
            constLong(2, flag)
            invokeStatic(getter, "count", "()I")
            moveResult(0, "I")
            constInt(1, 0x17)
            invokeVirtual(getter, "read", "(IJZ)Z", 5, 1, 2, 3, 4)
            moveResult(6, "Z")
            invokeVirtual(getter, "read", "(IJZ)Z", 5, 1, 2, 3, 4)
            moveResult(6, "Z")
            invokeVirtual(getter, "read", "(IJZ)Z", 5, 1, 2, 3, 4)
            moveResult(7, "Z")
            returnVoid()
        }

        assertEquals(listOf(4, 6, 8), flagReads(code))
    }

    @Test
    fun readOfAnotherFlagThroughTheSameGetterKeepsTheAppValue() {
        val code = buildInstructions {
            constLong(2, flag)
            invokeVirtual(getter, "read", "(IJZ)Z", 5, 1, 2, 3, 4)
            moveResult(6, "Z")
            constLong(2, flag + 1)
            invokeVirtual(getter, "read", "(IJZ)Z", 5, 1, 2, 3, 4)
            moveResult(7, "Z")
            returnVoid()
        }

        assertEquals(listOf(1), flagReads(code))
    }

    @Test
    fun staticGetterTakesTheFlagFromItsFirstArgument() {
        val code = buildInstructions {
            constLong(2, flag)
            invokeStatic(getter, "read", "(JZ)Z", 2, 3, 4)
            moveResult(6, "Z")
            returnVoid()
        }

        assertEquals(listOf(1), flagReads(code))
    }

    @Test
    fun valueEqualToTheFlagInAnArgumentThatIsNotALongIsNotTheFlag() {
        val code = buildInstructions {
            constInt(1, flag.toInt())
            invokeVirtual(getter, "read", "(IJZ)Z", 5, 1, 2, 3, 4)
            moveResult(6, "Z")
            returnVoid()
        }

        assertTrue(flagReads(code).isEmpty())
    }

    @Test
    fun literalThatIsNotTheOnlyOneReachingTheCallKeepsTheAppValue() {
        val code = buildInstructions {
            constLong(2, flag)
            constLong(2, flag + 1)
            invokeVirtual(getter, "read", "(IJZ)Z", 5, 1, 2, 3, 4)
            moveResult(6, "Z")
            returnVoid()
        }
        val call = 2

        assertTrue(readsFlag(code, call, flag) { _, _ -> listOf(0) })
        assertFalse(readsFlag(code, call, flag) { _, _ -> listOf(0, 1) })
        assertFalse(readsFlag(code, call, flag) { _, _ -> listOf(1) })
    }

    @Test
    fun argumentWithUnknownOrNoWritersKeepsTheAppValue() {
        val code = buildInstructions {
            constLong(2, flag)
            invokeVirtual(getter, "read", "(IJZ)Z", 5, 1, 2, 3, 4)
            moveResult(6, "Z")
            returnVoid()
        }

        assertFalse(readsFlag(code, 1, flag) { _, _ -> null })
        assertFalse(readsFlag(code, 1, flag) { _, _ -> emptyList() })
    }

    @Test
    fun callWithoutAnyLongArgumentReadsNoFlag() {
        val code = buildInstructions {
            constLong(2, flag)
            invokeVirtual(getter, "read", "(IZ)Z", 5, 1, 4)
            moveResult(6, "Z")
            returnVoid()
        }

        assertFalse(readsFlag(code, 1, flag) { _, _ -> listOf(0) })
    }
}
