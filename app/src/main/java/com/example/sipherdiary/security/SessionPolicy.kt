package com.example.sipherdiary.security

/** Hal-hal sensitif yang aksesnya bergantung pada status sesi. */
enum class Capability {
    READ_ENTRIES,
    WRITE_ENTRIES,
    EXPORT,
    MANUAL_BACKUP,
    RESTORE,
    VIEW_INTRUDER_LOG,
    CHANGE_SECURITY_SETTINGS
}

object SessionPolicy {
    fun allows(state: SessionState, capability: Capability): Boolean = when (state) {
        SessionState.Unlocked -> true
        SessionState.DecoyUnlocked -> false
        SessionState.Locked -> capability == Capability.WRITE_ENTRIES
    }
}