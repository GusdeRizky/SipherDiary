package com.example.sipherdiary.security

import android.os.SystemClock
import at.favre.lib.crypto.bcrypt.BCrypt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class PinResult {
    data object Ok : PinResult()
    data object Decoy : PinResult()
    data class Wrong(val remainingAttempts: Int) : PinResult()
    data object Intruder : PinResult()
    /** Masih terkunci. [remainingMillis] = sisa waktu kunci (jam monotonic). */
    data class LockedOut(val remainingMillis: Long) : PinResult()
}

/**
 * Verifikasi PIN + penguncian bertahap.
 *
 * @param store  penyimpanan hash & status kunci (SecurePrefs di aplikasi, palsu di unit test)
 * @param clock  jam monotonic; default SystemClock.elapsedRealtime() (tidak terpengaruh ubah jam HP)
 * @param bcryptCost  cost bcrypt; 12 di aplikasi, boleh lebih kecil di unit test agar cepat
 */
class PinManager(
    private val store: PinStore,
    private val clock: MonotonicClock = MonotonicClock { SystemClock.elapsedRealtime() },
    private val bcryptCost: Int = 12
) {

    fun isWeakPin(pin: String): Boolean {
        if (pin.length != 6 || !pin.all { it.isDigit() }) return true
        // Tolak angka kembar semua (misal 000000, 111111)
        if (pin.toSet().size == 1) return true
        // Tolak urutan naik atau turun (misal 123456, 654321)
        val ascending = "0123456789"
        val descending = "9876543210"
        return ascending.contains(pin) || descending.contains(pin)
    }

    suspend fun setPin(pin: String): Unit = withContext(Dispatchers.Default) {
        store.setPinHash(hash(pin))
        store.setFailedAttempts(0)
        store.setLockState(LockState())
    }

    suspend fun setDecoyPin(pin: String?): Unit = withContext(Dispatchers.Default) {
        store.setDecoyHash(if (pin.isNullOrBlank()) null else hash(pin))
    }

    suspend fun hasPin(): Boolean = !store.getPinHash().isNullOrBlank()

    /** Sisa waktu kunci dalam milidetik (0 = tidak terkunci). Dipakai layar hitung mundur. */
    suspend fun lockRemainingMillis(): Long = withContext(Dispatchers.Default) { currentLockRemaining() }

    suspend fun verify(pin: String): PinResult = withContext(Dispatchers.Default) {
        val remaining = currentLockRemaining()
        if (remaining > 0) {
            // Percobaan saat terkunci tidak dicek sama sekali (tidak membocorkan benar/salah)
            return@withContext PinResult.LockedOut(remaining)
        }

        val storedHash = store.getPinHash() ?: return@withContext PinResult.Wrong(LockoutPolicy.MAX_ATTEMPTS)
        if (matches(pin, storedHash)) {
            resetAfterSuccess()
            return@withContext PinResult.Ok
        }

        val decoyHash = store.getDecoyHash()
        if (!decoyHash.isNullOrBlank() && matches(pin, decoyHash)) {
            resetAfterSuccess()
            return@withContext PinResult.Decoy
        }

        val failed = store.getFailedAttempts() + 1
        if (failed >= LockoutPolicy.MAX_ATTEMPTS) {
            val lockoutNumber = store.getLockState().lockoutCount + 1
            store.setFailedAttempts(0)
            store.setLockState(
                LockState(
                    lockedAtElapsed = clock.nowMillis(),
                    durationMs = LockoutPolicy.durationFor(lockoutNumber),
                    lockoutCount = lockoutNumber
                )
            )
            PinResult.Intruder
        } else {
            store.setFailedAttempts(failed)
            PinResult.Wrong(LockoutPolicy.MAX_ATTEMPTS - failed)
        }
    }

    private suspend fun currentLockRemaining(): Long {
        val lock = store.getLockState()
        if (lock.durationMs <= 0) return 0
        val now = clock.nowMillis()
        if (now < lock.lockedAtElapsed) {
            // HP reboot: jangkar ulang ke waktu sekarang supaya kunci tetap berakhir nanti
            store.setLockState(lock.copy(lockedAtElapsed = now))
        }
        return LockoutPolicy.remaining(lock.lockedAtElapsed, lock.durationMs, now)
    }

    private suspend fun resetAfterSuccess() {
        store.setFailedAttempts(0)
        store.setLockState(LockState())
    }

    private fun hash(pin: String): String = BCrypt.withDefaults().hashToString(bcryptCost, pin.toCharArray())

    private fun matches(pin: String, hash: String): Boolean = BCrypt.verifyer().verify(pin.toCharArray(), hash).verified
}