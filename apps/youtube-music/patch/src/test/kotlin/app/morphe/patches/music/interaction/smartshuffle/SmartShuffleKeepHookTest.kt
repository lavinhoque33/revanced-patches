/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.patches.music.interaction.smartshuffle

import app.reseam.patch.dex.buildInstructions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class SmartShuffleKeepHookTest {
    private val owner = "Lfixture/Shared;"
    private val network = "Lfixture/Network;"
    private val base = "Lfixture/Request;"
    private val future = "Lcom/google/common/util/concurrent/ListenableFuture;"
    private val send = "($base" + "Ljava/lang/Object;Ljava/lang/Object;)$future"

    private fun submission(requestRegister: Int = 5, closure: Boolean = true, twice: Boolean = false) =
        buildInstructions {
            if (closure) invokeDirect("Lfixture/Closure;", "<init>", "($owner$base)V", 4, 0, 5)
            invokeVirtual(network, "send", send, 1, requestRegister, 2, 3)
            if (twice) invokeVirtual(network, "send", send, 1, requestRegister, 2, 3)
            returnVoid()
        }

    @Test
    fun hooksTheCallThatSubmitsTheOriginalRequestRegister() {
        assertEquals(1, keepSubmissionIndex(submission(), 5, owner, future, base, network))
    }

    @Test
    fun ignoresMethodsThatNeverReachTheNetworkOwner() {
        val code = buildInstructions { returnVoid() }

        assertNull(keepSubmissionIndex(code, 5, owner, future, base, network))
        assertNull(keepSubmissionIndex(submission(), 5, owner, "V", base, network))
    }

    @Test
    fun failsWhenTheSubmittedRegisterIsNotTheOriginalRequest() {
        assertThrows(IllegalStateException::class.java) {
            keepSubmissionIndex(submission(requestRegister = 6), 5, owner, future, base, network)
        }
    }

    @Test
    fun failsWhenNoCompletionClosureCapturesTheRequest() {
        assertThrows(IllegalStateException::class.java) {
            keepSubmissionIndex(submission(closure = false), 5, owner, future, base, network)
        }
    }

    @Test
    fun failsOnAmbiguousSubmissionInsteadOfGuessing() {
        assertThrows(IllegalArgumentException::class.java) {
            keepSubmissionIndex(submission(twice = true), 5, owner, future, base, network)
        }
    }
}
