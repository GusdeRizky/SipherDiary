package com.example.sipherdiary.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Kunci backup yang bisa dipindah antar-HP.
 *
 * Kunci Android Keystore terikat ke satu HP, jadi file backup dienkripsi dengan kunci lain
 * yang diturunkan dari KODE PEMULIHAN (12 karakter) memakai PBKDF2-HMAC-SHA256.
 * PIN 6 digit sengaja TIDAK dipakai: hanya 1 juta kemungkinan, mudah di-brute-force offline.
 *
 * Dua format file dengan struktur sama, dibedakan oleh "magic" di header:
 *   - SDB1 = backup ke cloud
 *   - SDB2 = ekspor "Unduh data saya" (requirement C7 / TC-23: ekspor tidak boleh polos)
 *
 *   MAGIC (4) ‖ salt (16) ‖ IV (12) ‖ ciphertext+tag GCM
 *
 * MAGIC juga dipakai sebagai AAD GCM, sehingga file SDB1 yang header-nya diganti menjadi SDB2
 * (atau sebaliknya) akan ditolak (pemisahan domain).
 */
object RecoveryKeyManager {
    private const val ITERATIONS = 310_000
    private const val KEY_BITS = 256
    private val MAGIC_BACKUP = "SDB1".toByteArray(Charsets.US_ASCII)
    private val MAGIC_EXPORT = "SDB2".toByteArray(Charsets.US_ASCII)
    private const val HEADER_SIZE = 32 // magic 4 + salt 16 + IV 12

    // Tanpa huruf/angka yang mirip (0/O, 1/I/L) agar mudah disalin
    private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    /** Contoh: "K7QM-2XTR-9HPA" (12 karakter acak ≈ 59 bit entropi). */
    fun generateCode(): String = (1..12)
        .map { ALPHABET[random.nextInt(ALPHABET.length)] }
        .chunked(4) { it.joinToString("") }
        .joinToString("-")

    fun normalize(code: String): String = code.uppercase().filter { it in ALPHABET }

    fun newSalt(): ByteArray = ByteArray(16).also { random.nextBytes(it) }

    fun deriveKey(code: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(normalize(code).toCharArray(), salt, ITERATIONS, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    // ---------------------------------------------------------------- Backup cloud (SDB1)
    fun encryptBackup(plain: ByteArray, key: ByteArray, salt: ByteArray): ByteArray =
        seal(MAGIC_BACKUP, plain, key, salt)

    /** Ambil salt dari header file backup (dibutuhkan untuk menurunkan kunci saat restore). */
    fun saltOf(blob: ByteArray): ByteArray = saltOf(MAGIC_BACKUP, blob)

    /** Melempar AEADBadTagException jika kode salah atau file diubah. */
    fun decryptBackup(blob: ByteArray, key: ByteArray): ByteArray = open(MAGIC_BACKUP, blob, key)

    // ---------------------------------------------------------------- Ekspor pengguna (SDB2)
    fun encryptExport(plain: ByteArray, key: ByteArray, salt: ByteArray): ByteArray =
        seal(MAGIC_EXPORT, plain, key, salt)

    fun exportSaltOf(blob: ByteArray): ByteArray = saltOf(MAGIC_EXPORT, blob)

    /** Melempar AEADBadTagException jika kode salah atau file diubah. */
    fun decryptExport(blob: ByteArray, key: ByteArray): ByteArray = open(MAGIC_EXPORT, blob, key)

    // ---------------------------------------------------------------- Inti AES-256-GCM
    private fun seal(magic: ByteArray, plain: ByteArray, key: ByteArray, salt: ByteArray): ByteArray {
        require(salt.size == 16) { "Salt harus 16 byte" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val iv = ByteArray(12).also { random.nextBytes(it) }
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(magic)
        return magic + salt + iv + cipher.doFinal(plain)
    }

    private fun saltOf(magic: ByteArray, blob: ByteArray): ByteArray {
        require(blob.size > HEADER_SIZE && blob.copyOfRange(0, 4).contentEquals(magic)) {
            "Bukan file ${String(magic, Charsets.US_ASCII)} SipherDiary"
        }
        return blob.copyOfRange(4, 20)
    }

    private fun open(magic: ByteArray, blob: ByteArray, key: ByteArray): ByteArray {
        saltOf(magic, blob)
        val iv = blob.copyOfRange(20, HEADER_SIZE)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(magic)
        return cipher.doFinal(blob.copyOfRange(HEADER_SIZE, blob.size))
    }

    fun sha256Hex(data: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
}