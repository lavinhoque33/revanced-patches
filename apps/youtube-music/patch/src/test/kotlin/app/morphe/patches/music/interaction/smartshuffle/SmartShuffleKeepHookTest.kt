/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-04.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.patches.music.interaction.smartshuffle

import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.types.FieldRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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

    private val callback = "Lfixture/Callback;"

    private fun delivery(
        definingClass: String = callback,
        proto: String = "(Ljava/lang/Object;)V",
        interfaceCall: Boolean = true,
    ) = buildInstructions {
        if (interfaceCall) invokeInterface(definingClass, "a", proto, 1, 2)
        else invokeVirtual(definingClass, "a", proto, 1, 2)
        returnVoid()
    }

    @Test
    fun aDeliveryHandsTheParsedResponseToTheSuccessMethodOfItsCallback() {
        assertTrue(forwardsToCallback(delivery(), callback))
    }

    @Test
    fun aFailureOrForeignCallbackIsNotAResponseDelivery() {
        assertFalse(forwardsToCallback(delivery(proto = "(Ljava/lang/Throwable;)V"), callback))
        assertFalse(forwardsToCallback(delivery(proto = "(Ljava/lang/Object;)Ljava/lang/Object;"), callback))
        assertFalse(forwardsToCallback(delivery(definingClass = "Lfixture/Other;"), callback))
        assertFalse(forwardsToCallback(delivery(interfaceCall = false), callback))
        assertFalse(forwardsToCallback(buildInstructions { returnVoid() }, callback))
    }

    private val service = "Lfixture/Service;"
    private val response = "Lfixture/Response;"
    private val dispatcher = FieldRef(service, "h", "Lfixture/Dispatcher;")
    private val sibling = FieldRef(service, "e", "Lfixture/Dispatcher;")

    private fun defaultInstance(type: String) = FieldRef(type, "a", type)

    private fun constructor(vararg stores: Pair<FieldRef, FieldRef>) = buildInstructions {
        stores.forEach { (loaded, stored) ->
            sget(1, loaded)
            iput(1, 0, stored)
        }
        returnVoid()
    }

    @Test
    fun theDispatcherIsBuiltAroundTheDefaultInstanceLoadedForIt() {
        val code = constructor(
            defaultInstance("Lfixture/Other;") to sibling,
            defaultInstance(response) to dispatcher,
        )

        assertEquals(response, defaultInstanceStoredInto(code, dispatcher))
        assertEquals("Lfixture/Other;", defaultInstanceStoredInto(code, sibling))
    }

    @Test
    fun aDispatcherThatIsNeverStoredOrStoredWithoutADefaultInstanceHasNoResponse() {
        val holder = FieldRef("Lfixture/Holder;", "a", response)

        assertNull(defaultInstanceStoredInto(constructor(defaultInstance(response) to sibling), dispatcher))
        assertNull(defaultInstanceStoredInto(constructor(holder to dispatcher), dispatcher))
        assertNull(defaultInstanceStoredInto(buildInstructions { returnVoid() }, dispatcher))
    }
}
