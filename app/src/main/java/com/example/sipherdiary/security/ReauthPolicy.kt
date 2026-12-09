package com.example.sipherdiary.security

/**
 * Aturan verifikasi ulang akun sebelum aksi yang tidak bisa dibatalkan (requirement AU10),
 * misalnya menghapus akun beserta seluruh backup cloud.
 *
 * Login/verifikasi dianggap "baru" jika terjadi paling lama [MAX_AGE_MS] yang lalu, diukur
 * dengan jam monotonic. Batas 5 menit mengikuti Firebase, yang menolak user.delete()
 * jika login terakhir sudah terlalu lama (FirebaseAuthRecentLoginRequiredException).
 */
object ReauthPolicy {
    const val MAX_AGE_MS = 5 * 60_000L

    /** @param lastAuthAtElapsed waktu login/verifikasi terakhir, atau nilai negatif jika belum pernah. */
    fun isRecent(lastAuthAtElapsed: Long, nowElapsed: Long, maxAgeMs: Long = MAX_AGE_MS): Boolean =
        lastAuthAtElapsed >= 0 && nowElapsed >= lastAuthAtElapsed && nowElapsed - lastAuthAtElapsed <= maxAgeMs
}