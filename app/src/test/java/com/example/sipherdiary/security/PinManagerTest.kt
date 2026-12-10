package com.example.sipherdiary.security

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PinManagerTest {

    private class FakeStore : PinStore {
        var pinHash: String? = null
        var decoyHash: String? = null
        var failed = 0
        var lock = LockState()
        override suspend fun getPinHash() = pinHash
        override suspend fun setPinHash(hash: String) { pinHash = hash }
        override suspend fun getDecoyHash() = decoyHash
        override suspend fun setDecoyHash(hash: String?) { decoyHash = hash }
        override suspend fun getFailedAttempts() = failed
        override suspend fun setFailedAttempts(count: Int) { failed = count }
        override suspend fun getLockState() = lock
        override suspend fun setLockState(state: LockState) { lock = state }
    }

    private class FakeClock(var now: Long = 1_000_000L) : MonotonicClock {
        override fun nowMillis() = now
        fun advance(ms: Long) { now += ms }
    }

    private val min = 60_000L
    private val pin = "482915"
    private val decoy = "731406"
    private val wrong = "111222"

    private lateinit var store: FakeStore
    private lateinit var clock: FakeClock
    private lateinit var manager: PinManager

    @Before
    fun setUp() {
        store = FakeStore()
        clock = FakeClock()
        // cost 4 = bcrypt minimum, supaya test cepat. Aplikasi tetap memakai cost 12.
        manager = PinManager(store, clock, bcryptCost = 4)
        runBlocking {
            manager.setPin(pin)
            manager.setDecoyPin(decoy)
        }
    }

    private fun verify(p: String) = runBlocking { manager.verify(p) }

    private fun lockOut() {
        assertEquals(PinResult.Wrong(2), verify(wrong))
        assertEquals(PinResult.Wrong(1), verify(wrong))
        assertEquals(PinResult.Intruder, verify(wrong))
    }

    @Test
    fun weakPins_areRejected() {
        listOf("000000", "123456", "654321", "12345", "12a456").forEach { assertTrue(it, manager.isWeakPin(it)) }
        assertFalse(manager.isWeakPin(pin))
    }

    @Test
    fun pinIsStoredAsBcryptHash_notPlaintext() {
        val hash = store.pinHash!!
        assertTrue(hash.startsWith("\$2a\$") || hash.startsWith("\$2b\$") || hash.startsWith("\$2y\$"))
        assertFalse(hash.contains(pin))
    }

    @Test
    fun correctPin_unlocks_andDecoyPin_opensDecoy() {
        assertEquals(PinResult.Ok, verify(pin))
        assertEquals(PinResult.Decoy, verify(decoy))
    }

    @Test
    fun threeWrongPins_lockForFiveMinutes_evenForCorrectPin() {
        lockOut()
        assertEquals(PinResult.LockedOut(5 * min), verify(pin))

        clock.advance(4 * min)
        assertEquals(PinResult.LockedOut(1 * min), verify(pin))

        clock.advance(1 * min)
        assertEquals(PinResult.Ok, verify(pin))
    }

    @Test
    fun repeatedLockouts_escalate() {
        lockOut()                                   // ke-1: 5 menit
        clock.advance(5 * min)
        lockOut()                                   // ke-2: 15 menit
        assertEquals(PinResult.LockedOut(15 * min), verify(pin))
        clock.advance(15 * min)
        lockOut()                                   // ke-3: 1 jam
        assertEquals(PinResult.LockedOut(60 * min), verify(pin))
        clock.advance(60 * min)
        lockOut()                                   // ke-4: 24 jam
        assertEquals(PinResult.LockedOut(24 * 60 * min), verify(pin))
    }

    @Test
    fun successfulUnlock_resetsEscalation() {
        lockOut()
        clock.advance(5 * min)
        assertEquals(PinResult.Ok, verify(pin))
        lockOut()
        assertEquals(PinResult.LockedOut(5 * min), verify(pin)) // kembali ke 5 menit, bukan 15
    }

    @Test
    fun rebootDuringLockout_doesNotShortenIt() {
        lockOut()
        clock.advance(2 * min)
        clock.now = 10_000L                         // reboot: elapsedRealtime mulai dari kecil
        assertEquals(PinResult.LockedOut(5 * min), verify(pin))
        clock.advance(5 * min)
        assertEquals(PinResult.Ok, verify(pin))
    }

    @Test
    fun wrongPinsWhileLocked_doNotCountOrExtend() {
        lockOut()
        repeat(5) { assertTrue(verify(wrong) is PinResult.LockedOut) }
        clock.advance(5 * min)
        assertEquals(PinResult.Wrong(2), verify(wrong))
    }

    @Test
    fun lockRemaining_isExposedForCountdown() = runBlocking {
        assertEquals(0L, manager.lockRemainingMillis())
        lockOut()
        clock.advance(90_000)
        assertEquals(5 * min - 90_000, manager.lockRemainingMillis())
    }

    @Test
    fun settingNewPin_clearsLockout() = runBlocking {
        lockOut()
        manager.setPin("907351")
        assertEquals(0L, manager.lockRemainingMillis())
        assertEquals(PinResult.Ok, manager.verify("907351"))
    }
}