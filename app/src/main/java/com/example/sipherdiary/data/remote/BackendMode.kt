package com.example.sipherdiary.data.remote

/**
 * Mode backend aplikasi (requirement RS4: gagal aman / fail-closed).
 *
 * - FIREBASE      : Firebase berhasil dimuat, login & backup sungguhan.
 * - DEMO          : hanya untuk build DEBUG yang memang tidak punya google-services.json.
 *                   OTP 123456 diterima dan backup disimulasikan di folder lokal.
 * - MISCONFIGURED : selain dua kondisi di atas. Login dan backup DITOLAK.
 *
 * Sebelumnya, jika Firebase gagal dimuat karena alasan apa pun, aplikasi otomatis jatuh ke
 * mode demo dan menerima OTP 123456 (fail-open). Sekarang build rilis tidak pernah masuk mode demo.
 */
enum class BackendMode {
    FIREBASE, DEMO, MISCONFIGURED;

    companion object {
        const val MISCONFIGURED_MESSAGE =
            "Server aplikasi belum terhubung. Hubungi pengembang (konfigurasi Firebase tidak valid)."

        fun resolve(hasFirebaseConfig: Boolean, firebaseReady: Boolean, isDebugBuild: Boolean): BackendMode = when {
            firebaseReady -> FIREBASE
            !hasFirebaseConfig && isDebugBuild -> DEMO
            else -> MISCONFIGURED
        }
    }
}