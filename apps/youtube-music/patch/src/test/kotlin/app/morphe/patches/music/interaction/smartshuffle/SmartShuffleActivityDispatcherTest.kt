/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.patches.music.interaction.smartshuffle

import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.types.FieldRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartShuffleActivityDispatcherTest {
    private val peer = "Lfixture/Peer;"
    private val dispatcher = "Lfixture/Dispatcher;"
    private val command = "Lfixture/Command;"
    private val provider = FieldRef(peer, "provider", "Lfixture/Provider;")
    private val shape = DispatchShape("dispatch", "V", listOf(command))

    private fun route(
        getter: String = "()Ljava/lang/Object;",
        getterReceiver: Int = 2,
        cast: String = dispatcher,
        dispatchReceiver: Int = 3,
        dispatchName: String = "dispatch",
    ) = buildInstructions {
        iget(2, 0, provider)
        invokeInterface("Lfixture/Provider;", "current", getter, getterReceiver)
        moveResult(3, "Ljava/lang/Object;")
        checkCast(3, cast)
        invokeInterface(dispatcher, dispatchName, "($command)V", dispatchReceiver, 4)
        returnVoid()
    }

    @Test
    fun findsTheProviderGetterCastAndDispatchOfTheCurrentDispatcher() {
        val match = activityDispatchMatchAt(route(), 0, shape)!!

        assertEquals(provider, match.provider)
        assertEquals("current", match.getter.name)
        assertEquals("dispatch", match.dispatch.name)
        assertEquals(3, match.castIndex)
        assertEquals(4, match.dispatchIndex)
        assertEquals(3, match.receiver)
    }

    @Test
    fun rejectsAGetterThatTakesArgumentsOrReadsAnotherRegister() {
        assertNull(activityDispatchMatchAt(route(getter = "(I)Ljava/lang/Object;"), 0, shape))
        assertNull(activityDispatchMatchAt(route(getterReceiver = 5), 0, shape))
    }

    @Test
    fun rejectsADispatchOnAnotherValueOrAnotherCommandShape() {
        assertNull(activityDispatchMatchAt(route(dispatchReceiver = 5), 0, shape))
        assertNull(activityDispatchMatchAt(route(dispatchName = "other"), 0, shape))
        assertNull(activityDispatchMatchAt(route(cast = "Lfixture/Unrelated;"), 0, shape))
        assertNull(activityDispatchMatchAt(route(), 0, DispatchShape("dispatch", "V", listOf("Lfixture/Other;"))))
    }

    @Test
    fun rejectsAProviderThatIsNotTheGetterOwner() {
        val code = buildInstructions {
            iget(2, 0, FieldRef(peer, "provider", "Lfixture/Unrelated;"))
            invokeInterface("Lfixture/Provider;", "current", "()Ljava/lang/Object;", 2)
            moveResult(3, "Ljava/lang/Object;")
            checkCast(3, dispatcher)
            invokeInterface(dispatcher, "dispatch", "($command)V", 3, 4)
            returnVoid()
        }

        assertNull(activityDispatchMatchAt(code, 0, shape))
    }
}
