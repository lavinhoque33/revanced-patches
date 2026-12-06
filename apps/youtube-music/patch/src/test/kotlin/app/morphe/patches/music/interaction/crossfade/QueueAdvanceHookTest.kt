/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-11-13.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.music.interaction.crossfade

import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.types.MethodRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class QueueAdvanceHookTest {
    private val filter = MethodRef("Lfixture/Notification;", "filter", "($PLAYBACK_STATE)$PLAYBACK_STATE")
    private val dispatch = MethodRef("Lfixture/Queue;", "navigate", "(Lfixture/Command;)V")
    private val direction = "Lfixture/Direction;"
    private val builder = MethodRef("Lfixture/Commands;", "build", "(${direction}ZLjava/util/Map;)Lfixture/Command;")
    private val entry = NativeRegisterOrigin(emptyList(), fromEntry = true)

    @Test fun nativeBranchCanPublishEitherActualInvocationEncoding() {
        val narrow = buildInstructions {
            ifEqz(0, 3)
            nop()
            invoke(Opcode.INVOKE_VIRTUAL, PUBLISH_PLAYBACK_STATE, listOf(9, 3))
            returnVoid()
        }
        val range = buildInstructions {
            invokeRange(Opcode.INVOKE_VIRTUAL_RANGE, PUBLISH_PLAYBACK_STATE, 30, 2)
            returnVoid()
        }
        assertEquals(NativePublication(9, 3, null), nativePublicationAt(narrow, 2, filter) { _, _ -> entry })
        assertEquals(NativePublication(30, 31, null), nativePublicationAt(range, 0, filter) { _, _ -> entry })
    }

    @Test fun notificationFilterInstalledFirstDoesNotHideNextWithInterleavedPlaybackObservers() {
        val code = buildInstructions {
            ifEqz(0, 3)
            nop()
            invoke(Opcode.INVOKE_STATIC, filter, listOf(3))
            moveResult(14, PLAYBACK_STATE)
            move(3, 14, PLAYBACK_STATE)
            invokeStatic("Lfixture/Lyrics;", "onState", "($PLAYBACK_STATE)V", 3)
            invokeStatic("Lfixture/Scrobbling;", "onState", "($PLAYBACK_STATE)V", 3)
            invoke(Opcode.INVOKE_VIRTUAL, PUBLISH_PLAYBACK_STATE, listOf(9, 3))
            returnVoid()
        }
        val plan = nativePublicationAt(code, 7, filter) { index, register ->
            when {
                register == 9 -> entry
                index == 7 && register == 3 -> NativeRegisterOrigin(listOf(4), fromEntry = false)
                index == 4 && register == 14 -> NativeRegisterOrigin(listOf(3), fromEntry = false)
                else -> null
            }
        }
        assertEquals(NativePublication(9, 3, 2), plan)
    }

    @Test fun rejectsDirectBranchThatBypassesFilterAndJoinsItsPublication() {
        val code = buildInstructions {
            ifEqz(0, 6)
            invoke(Opcode.INVOKE_STATIC, filter, listOf(3))
            moveResult(3, PLAYBACK_STATE)
            invoke(Opcode.INVOKE_VIRTUAL, PUBLISH_PLAYBACK_STATE, listOf(9, 3))
            returnVoid()
        }
        assertThrows(IllegalStateException::class.java) {
            nativePublicationAt(code, 3, filter) { _, register ->
                if (register == 3) NativeRegisterOrigin(listOf(2), fromEntry = true) else entry
            }
        }
    }

    @Test fun publicationOwnerOverwriteCannotAssociateNativeStateWithAnotherSession() {
        val code = buildInstructions {
            invoke(Opcode.INVOKE_STATIC, filter, listOf(3))
            moveResult(3, PLAYBACK_STATE)
            move(9, 6, MEDIA_SESSION)
            invoke(Opcode.INVOKE_VIRTUAL, PUBLISH_PLAYBACK_STATE, listOf(9, 3))
            returnVoid()
        }
        assertThrows(IllegalStateException::class.java) {
            nativePublicationAt(code, 3, filter) { index, register ->
                when {
                    register == 3 -> NativeRegisterOrigin(listOf(1), fromEntry = false)
                    index == 3 && register == 9 -> NativeRegisterOrigin(listOf(2), fromEntry = false)
                    else -> entry
                }
            }
        }
    }

    @Test fun nextDispatchMatchesTheProducedQueueCommandNotAnotherObjectWithTheSameType() {
        val code = buildInstructions {
            invokeRange(Opcode.INVOKE_VIRTUAL_RANGE, builder, 18, 4)
            moveResult(22, "Lfixture/Command;")
            invokeRange(Opcode.INVOKE_INTERFACE_RANGE, dispatch, 21, 2)
            invoke(Opcode.INVOKE_VIRTUAL, builder, listOf(0, 1, 2, 3))
            moveResult(4, "Lfixture/Command;")
            invokeInterface("Lfixture/Unrelated;", dispatch.name, dispatch.proto, 8, 5)
            returnVoid()
        }
        assertEquals(setOf(dispatch), nativeQueueCommandReferences(code, setOf(direction)))
        assertEquals(emptySet<MethodRef>(), nativeQueueCommandReferences(code, setOf("Lfixture/DifferentDirection;")))
    }
}
