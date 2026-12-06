/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04
 */

package app.morphe.patches.youtube.general.spoofappversion

import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22t
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableFieldReference
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClientContextHookTest {
    private val hook = "LExtension;->overrideIncognito(Z)Z"
    private val fields = UserIncognitoFields(
        incognito = ImmutableFieldReference("LUserInfo;", "incognito", "Z"),
        userInfo = ImmutableFieldReference("LContext;", "userInfo", "LUserInfo;"),
    )
    private val builderInstance = ImmutableFieldReference("LBuilder;", "instance", "LMessage;")

    @After
    fun resetEndpoints() {
        Endpoint.entries.forEach { it.smaliInstructions = "" }
    }

    /** Assembles the hook like the request body hook method does, with its context in `v0`. */
    private fun assembledHook(): List<Instruction> {
        val method = ImmutableMethod(
            "LTest;", "patch_setClientContext", emptyList(), "V",
            AccessFlags.PRIVATE.value or AccessFlags.FINAL.value, null, null, MutableMethodImplementation(6),
        ).toMutable()

        method.addInstructionsWithLabels(
            0,
            """
                iget-object v1, v0, LContext;->clientInfo:LClientInfo;
                if-eqz v1, :ignore
                ${userIncognitoHookSmali(fields, builderInstance, hook)}
                :ignore
                return-void
            """,
        )

        return method.implementation!!.instructions.toList()
    }

    private fun List<Instruction>.indexOfReference(opcode: Opcode, reference: String) = indexOfFirst {
        it.opcode == opcode && (it as ReferenceInstruction).reference.toString() == reference
    }

    @Test
    fun userInfoIsCopiedBeforeItsIncognitoFlagChanges() {
        val instructions = assembledHook()

        val toBuilder = instructions.indexOfReference(Opcode.INVOKE_VIRTUAL, "LMessage;->toBuilder()LBuilder;")
        val copyOnWrite = instructions.indexOfReference(Opcode.INVOKE_VIRTUAL, "LBuilder;->copyOnWrite()V")
        val flagWrite = instructions.indexOfReference(Opcode.IPUT_BOOLEAN, "LUserInfo;->incognito:Z")
        val build = instructions.indexOfReference(Opcode.INVOKE_VIRTUAL, "LBuilder;->build()LMessage;")
        val userInfoWrite = instructions.indexOfReference(Opcode.IPUT_OBJECT, "LContext;->userInfo:LUserInfo;")

        assertTrue(toBuilder >= 0)
        assertTrue("copy first", toBuilder < copyOnWrite)
        assertTrue("then change the copy", copyOnWrite < flagWrite)
        assertTrue("then build it", flagWrite < build)
        assertTrue("then replace the context user info", build < userInfoWrite)
        assertEquals(1, instructions.count { it.opcode == Opcode.IPUT_BOOLEAN })
    }

    @Test
    fun requestWithUnchangedIncognitoFlagKeepsItsUserInfo() {
        val instructions = assembledHook()

        val userInfoWrite = instructions.indexOfReference(Opcode.IPUT_OBJECT, "LContext;->userInfo:LUserInfo;")
        val missingUserInfoBranch = instructions.filterIsInstance<BuilderInstruction21t>().last()
        val equalFlagsBranch = instructions.filterIsInstance<BuilderInstruction22t>().single()

        // Without a user info, or with the flag the request already has, the replacement is jumped over.
        assertEquals(userInfoWrite + 1, missingUserInfoBranch.target.location.index)
        assertEquals(userInfoWrite + 1, equalFlagsBranch.target.location.index)
    }

    @Test
    fun feedHookSharesTheRequestBodyOfTheAdHookWithoutTouchingReelCreation() {
        Endpoint.REEL.smaliInstructions = "ad;"
        Endpoint.REEL_FEED.smaliInstructions = "incognito;"

        val smaliByParent = smaliByParentFingerprint()

        assertEquals("ad;", smaliByParent[ReelCreateItemsEndpointConstructorFingerprint])
        assertEquals("ad;incognito;", smaliByParent[ReelItemWatchEndpointConstructorFingerprint])
        assertEquals("ad;incognito;", smaliByParent[ReelWatchSequenceEndpointConstructorFingerprint])
    }

    @Test
    fun feedHookAloneOnlyReachesTheFeedRequests() {
        Endpoint.REEL_FEED.smaliInstructions = "incognito;"

        val smaliByParent = smaliByParentFingerprint()

        assertEquals(
            setOf(ReelItemWatchEndpointConstructorFingerprint, ReelWatchSequenceEndpointConstructorFingerprint),
            smaliByParent.keys,
        )
    }
}
