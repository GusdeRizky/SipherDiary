package com.example.sipherdiary.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionPolicyTest {

    @Test
    fun ownerSession_canDoEverything() {
        Capability.entries.forEach {
            assertTrue("Unlocked harus boleh $it", SessionPolicy.allows(SessionState.Unlocked, it))
        }
    }

    @Test
    fun decoySession_cannotTouchRealData() {
        Capability.entries.forEach {
            assertFalse("Decoy tidak boleh $it", SessionPolicy.allows(SessionState.DecoyUnlocked, it))
        }
    }

    @Test
    fun decoySession_cannotExportOrBackup() {
        // Regresi temuan review: export & backup manual sebelumnya membocorkan data asli
        assertFalse(SessionPolicy.allows(SessionState.DecoyUnlocked, Capability.EXPORT))
        assertFalse(SessionPolicy.allows(SessionState.DecoyUnlocked, Capability.MANUAL_BACKUP))
        assertFalse(SessionPolicy.allows(SessionState.DecoyUnlocked, Capability.VIEW_INTRUDER_LOG))
    }

    @Test
    fun lockedSession_canOnlyFinishPendingSave() {
        Capability.entries.forEach {
            val expected = it == Capability.WRITE_ENTRIES
            assertTrue(
                "Locked + $it seharusnya $expected",
                SessionPolicy.allows(SessionState.Locked, it) == expected
            )
        }
    }
}