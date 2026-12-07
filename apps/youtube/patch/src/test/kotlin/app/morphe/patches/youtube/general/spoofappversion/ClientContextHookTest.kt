/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04
 */

package app.morphe.patches.youtube.general.spoofappversion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClientContextHookTest {
    private val noEdit: ClientContextEdit = { _, _ -> }

    private fun hook(endpoint: Endpoint) = ClientContextHook(endpoint, noEdit)

    @Test
    fun feedHookSharesTheRequestBodyOfTheAdHookWithoutTouchingReelCreation() {
        val ad = hook(Endpoint.REEL)
        val feed = hook(Endpoint.REEL_FEED)

        val hooksByParent = requestBodyHooks(listOf(ad, feed))

        assertEquals(listOf(ad), hooksByParent[ReelCreateItemsEndpointConstructorFingerprint])
        assertEquals(listOf(ad, feed), hooksByParent[ReelItemWatchEndpointConstructorFingerprint])
        assertEquals(listOf(ad, feed), hooksByParent[ReelWatchSequenceEndpointConstructorFingerprint])
    }

    @Test
    fun feedHookAloneOnlyReachesTheFeedRequests() {
        val feed = hook(Endpoint.REEL_FEED)

        val hooksByParent = requestBodyHooks(listOf(feed))

        assertEquals(
            setOf(ReelItemWatchEndpointConstructorFingerprint, ReelWatchSequenceEndpointConstructorFingerprint),
            hooksByParent.keys,
        )
        assertTrue(hooksByParent.values.all { it == listOf(feed) })
    }

    @Test
    fun feedHookRunsAfterTheAdHookWhateverTheRegistrationOrder() {
        // The feed hook puts the device OS name back, so it has to read the OS name the ad hook wrote.
        val ad = hook(Endpoint.REEL)
        val feed = hook(Endpoint.REEL_FEED)

        val hooksByParent = requestBodyHooks(listOf(feed, ad))

        assertEquals(listOf(ad, feed), hooksByParent[ReelItemWatchEndpointConstructorFingerprint])
        assertEquals(listOf(ad, feed), hooksByParent[ReelWatchSequenceEndpointConstructorFingerprint])
    }

    @Test
    fun hooksOfOneEndpointKeepTheirRegistrationOrder() {
        val first = hook(Endpoint.REEL)
        val second = hook(Endpoint.REEL)

        val hooksByParent = requestBodyHooks(listOf(first, second))

        assertEquals(listOf(first, second), hooksByParent[ReelCreateItemsEndpointConstructorFingerprint])
    }
}
