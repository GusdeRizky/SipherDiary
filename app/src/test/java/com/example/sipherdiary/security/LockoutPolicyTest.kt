package com.example.sipherdiary.security

import org.junit.Assert.assertEquals
import org.junit.Test

class LockoutPolicyTest {

    private val min = 60_000L

    @Test
    fun durations_escalate_thenStayAt24h() {
        assertEquals(5 * min, LockoutPolicy.durationFor(1))
        assertEquals(15 * min, LockoutPolicy.durationFor(2))
        assertEquals(60 * min, LockoutPolicy.durationFor(3))
        assertEquals(24 * 60 * min, LockoutPolicy.durationFor(4))
        assertEquals(24 * 60 * min, LockoutPolicy.durationFor(10))
        assertEquals(5 * min, LockoutPolicy.durationFor(0)) // input aneh tetap aman
    }

    @Test
    fun remaining_countsDownOnMonotonicClock() {
        assertEquals(5 * min, LockoutPolicy.remaining(1_000, 5 * min, 1_000))
        assertEquals(2 * min, LockoutPolicy.remaining(1_000, 5 * min, 1_000 + 3 * min))
        assertEquals(0, LockoutPolicy.remaining(1_000, 5 * min, 1_000 + 5 * min))
        assertEquals(0, LockoutPolicy.remaining(1_000, 5 * min, 1_000 + 99 * min))
    }

    @Test
    fun remaining_afterReboot_restartsFullDuration() {
        // Terkunci saat uptime 10 jam, lalu HP di-reboot (uptime kembali ke 30 detik)
        assertEquals(5 * min, LockoutPolicy.remaining(10 * 60 * min, 5 * min, 30_000))
    }

    @Test
    fun countdownText_roundsUp_andShowsHoursForLongLocks() {
        assertEquals("05:00", LockoutPolicy.formatRemaining(5 * min))
        assertEquals("04:59", LockoutPolicy.formatRemaining(5 * min - 1_000))
        assertEquals("00:01", LockoutPolicy.formatRemaining(1))      // 1 ms tersisa tetap "00:01", bukan "00:00"
        assertEquals("00:00", LockoutPolicy.formatRemaining(0))
        assertEquals("00:00", LockoutPolicy.formatRemaining(-5))
        assertEquals("01:00:00", LockoutPolicy.formatRemaining(60 * min))
        assertEquals("24:00:00", LockoutPolicy.formatRemaining(24 * 60 * min))
    }

    @Test
    fun noLock_meansZero() {
        assertEquals(0, LockoutPolicy.remaining(0, 0, 123_456))
    }
}