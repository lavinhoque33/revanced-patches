/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-11-13.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.interaction.crossfade

import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NativeBoundaryDiscoveryTest {
    private val owner = "Lfixture/Coordinator;"
    private val normalization = FieldRef(owner, "normalization", "F")
    private val userVolume = FieldRef(owner, "userVolume", "F")
    private val setter = MethodRef(EXO_PLAYER_TYPE, "volume", "(F)V")

    @Test fun normalizationIsTheValueSentToExoPlayerNotTheStoredUserVolume() {
        val code = buildInstructions {
            iget(1, 2, normalization)
            invoke(Opcode.INVOKE_INTERFACE, setter, listOf(0, 1))
            iput(1, 2, normalization)
            iput(3, 2, userVolume)
            returnVoid()
        }
        val field = discoverNormalizationField(owner, code, setter.name) { call, store, register ->
            call == 1 && store == 2 && register == 1
        }
        assertEquals(normalization, field)
    }

    @Test fun rangeInvokeUsesItsOwnLiveFloatRegister() {
        val code = buildInstructions {
            // A range invoke can use a low register that is also encodable by the stock iput.
            invokeRange(Opcode.INVOKE_INTERFACE_RANGE, setter, 9, 2)
            iput(10, 2, normalization)
            iput(3, 2, userVolume)
            returnVoid()
        }
        assertEquals(normalization, discoverNormalizationField(owner, code, setter.name) { _, _, r -> r == 10 })
    }

    @Test fun overwriteOfTheExoRegisterDoesNotMakeAUserVolumeStoreANormalizationStore() {
        val code = buildInstructions {
            invoke(Opcode.INVOKE_INTERFACE, setter, listOf(0, 1))
            constInt(1, 0)
            iput(1, 2, userVolume)
            returnVoid()
        }
        assertThrows(NoSuchElementException::class.java) {
            discoverNormalizationField(owner, code, setter.name) { call, store, register ->
                // v1 reaches the call from entry, but the intervening const reaches the store.
                val originAtCall = NativeRegisterOrigin(emptyList(), fromEntry = call == 0 && register == 1)
                val originAtStore = NativeRegisterOrigin(listOf(store - 1), fromEntry = false)
                originAtCall == originAtStore
            }
        }
    }

    @Test fun duplicateSameSignatureCallsCannotIdentifyAnUnambiguousNormalizationBoundary() {
        val code = buildInstructions {
            invoke(Opcode.INVOKE_INTERFACE, setter, listOf(0, 1))
            invoke(Opcode.INVOKE_INTERFACE, setter, listOf(0, 3))
            iput(3, 2, userVolume)
            returnVoid()
        }
        assertThrows(IllegalArgumentException::class.java) {
            discoverNormalizationField(owner, code, setter.name) { _, _, _ -> true }
        }
    }
}
