package com.example.sipherdiary.security

import java.util.Locale

/**
 * Aturan penguncian setelah PIN salah (requirement AU6 / TC-08).
 *
 * - 3 kali salah → terkunci. Lama kunci naik bertahap: 5 menit, 15 menit, 1 jam, lalu 24 jam.
 * - Waktu dihitung dengan jam MONOTONIC (SystemClock.elapsedRealtime), bukan jam dinding,
 *   sehingga memundurkan jam/tanggal di Pengaturan HP tidak membuka kunci lebih cepat.
 */
object LockoutPolicy {
    const val MAX_ATTEMPTS = 3

    private const val MINUTE = 60_000L
    private val DURATIONS = longArrayOf(5 * MINUTE, 15 * MINUTE, 60 * MINUTE, 24 * 60 * MINUTE)

    /** @param lockoutNumber penguncian ke-berapa secara berturut-turut (mulai dari 1). */
    fun durationFor(lockoutNumber: Int): Long =
        DURATIONS[(lockoutNumber - 1).coerceIn(0, DURATIONS.lastIndex)]

    /**
     * Sisa waktu kunci. Jika [nowElapsed] < [lockedAtElapsed], HP baru saja reboot
     * (elapsedRealtime mulai lagi dari 0) sehingga kunci dihitung ulang penuh.
     * Hasilnya tidak pernah lebih pendek dari sisa waktu sebenarnya.
     */
    fun remaining(lockedAtElapsed: Long, durationMs: Long, nowElapsed: Long): Long {
        if (durationMs <= 0) return 0
        if (nowElapsed < lockedAtElapsed) return durationMs
        return (lockedAtElapsed + durationMs - nowElapsed).coerceAtLeast(0)
    }

    /** Teks hitung mundur: "04:59" di bawah 1 jam, "23:59:59" untuk kunci panjang. Dibulatkan ke atas. */
    fun formatRemaining(remainingMs: Long): String {
        val totalSec = (remainingMs.coerceAtLeast(0) + 999) / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%02d:%02d:%02d".format(Locale.ROOT, h, m, s) else "%02d:%02d".format(Locale.ROOT, m, s)
    }
}

/** Status penguncian yang disimpan (terenkripsi) di SecurePrefs. */
data class LockState(
    val lockedAtElapsed: Long = 0L,
    val durationMs: Long = 0L,
    /** Jumlah penguncian berturut-turut sejak buka kunci terakhir yang berhasil. */
    val lockoutCount: Int = 0
)

/** Penyimpanan yang dibutuhkan PinManager. Dipisah agar PinManager bisa diuji tanpa Android. */
interface PinStore {
    suspend fun getPinHash(): String?
    suspend fun setPinHash(hash: String)
    suspend fun getDecoyHash(): String?
    suspend fun setDecoyHash(hash: String?)
    suspend fun getFailedAttempts(): Int
    suspend fun setFailedAttempts(count: Int)
    suspend fun getLockState(): LockState
    suspend fun setLockState(state: LockState)
}

/** Jam monotonic. Di aplikasi: SystemClock.elapsedRealtime(); di unit test: jam palsu. */
fun interface MonotonicClock {
    fun nowMillis(): Long
}