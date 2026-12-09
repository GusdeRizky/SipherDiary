package com.example.sipherdiary.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReauthPolicyTest {

    private val min = 60_000L

    @Test
    fun neverAuthenticatedInThisProcess_needsReauth() {
        assertFalse(ReauthPolicy.isRecent(lastAuthAtElapsed = -1, nowElapsed = 10 * min))
    }

    @Test
    fun withinFiveMinutes_isRecent() {
        assertTrue(ReauthPolicy.isRecent(lastAuthAtElapsed = 1_000, nowElapsed = 1_000))
        assertTrue(ReauthPolicy.isRecent(lastAuthAtElapsed = 1_000, nowElapsed = 1_000 + 5 * min))
    }

    @Test
    fun olderThanFiveMinutes_needsReauth() {
        assertFalse(ReauthPolicy.isRecent(lastAuthAtElapsed = 1_000, nowElapsed = 1_001 + 5 * min))
    }

    @Test
    fun clockGoingBackwards_isNotTrusted() {
        // Tidak seharusnya terjadi pada jam monotonic; jika terjadi, minta verifikasi ulang
        assertFalse(ReauthPolicy.isRecent(lastAuthAtElapsed = 10 * min, nowElapsed = 1 * min))
    }
}