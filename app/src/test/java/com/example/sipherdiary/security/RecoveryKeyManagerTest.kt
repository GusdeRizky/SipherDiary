package com.example.sipherdiary.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom
import javax.crypto.AEADBadTagException

class RecoveryKeyManagerTest {

    private val random = SecureRandom()
    private fun randomKey() = ByteArray(32).also { random.nextBytes(it) }
    private val plain = """{"entries":[{"title":"Rahasia","body":"isi catatan"}]}""".toByteArray()

    // ------------------------------------------------------------------ Kode pemulihan
    @Test
    fun generatedCode_hasThreeGroupsOfFour_withoutAmbiguousCharacters() {
        repeat(200) {
            val code = RecoveryKeyManager.generateCode()
            assertTrue(code, Regex("^[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$").matches(code))
            assertFalse("tidak boleh ada 0/O/1/I/L: $code", code.any { it in "0O1IL" })
        }
    }

    @Test
    fun normalize_ignoresCaseSpacesAndDashes() {
        assertEquals("K7QM2XTR9HPA", RecoveryKeyManager.normalize(" k7qm-2xtr 9hpa "))
    }

    @Test
    fun deriveKey_isDeterministic_256bit_andDependsOnSalt() {
        val salt = RecoveryKeyManager.newSalt()
        val k1 = RecoveryKeyManager.deriveKey("K7QM-2XTR-9HPA", salt)
        val k2 = RecoveryKeyManager.deriveKey("k7qm2xtr9hpa", salt)
        val k3 = RecoveryKeyManager.deriveKey("K7QM-2XTR-9HPA", RecoveryKeyManager.newSalt())
        assertEquals(32, k1.size)
        assertArrayEquals(k1, k2)
        assertFalse(k1.contentEquals(k3))
    }

    // ------------------------------------------------------------------ Backup (SDB1)
    @Test
    fun backup_roundTrip() {
        val key = randomKey()
        val salt = RecoveryKeyManager.newSalt()
        val blob = RecoveryKeyManager.encryptBackup(plain, key, salt)
        assertEquals("SDB1", String(blob.copyOfRange(0, 4)))
        assertArrayEquals(salt, RecoveryKeyManager.saltOf(blob))
        assertArrayEquals(plain, RecoveryKeyManager.decryptBackup(blob, key))
    }

    @Test
    fun backup_sameInput_givesDifferentCiphertext_becauseIvIsRandom() {
        val key = randomKey()
        val salt = RecoveryKeyManager.newSalt()
        val a = RecoveryKeyManager.encryptBackup(plain, key, salt)
        val b = RecoveryKeyManager.encryptBackup(plain, key, salt)
        assertNotEquals(a.copyOfRange(20, 32).toList(), b.copyOfRange(20, 32).toList())
        assertFalse(a.contentEquals(b))
    }

    @Test(expected = AEADBadTagException::class)
    fun backup_wrongKey_isRejected() {
        val blob = RecoveryKeyManager.encryptBackup(plain, randomKey(), RecoveryKeyManager.newSalt())
        RecoveryKeyManager.decryptBackup(blob, randomKey())
    }

    @Test(expected = AEADBadTagException::class)
    fun backup_tamperedCiphertext_isRejected() {
        val key = randomKey()
        val blob = RecoveryKeyManager.encryptBackup(plain, key, RecoveryKeyManager.newSalt())
        blob[blob.size - 20] = (blob[blob.size - 20].toInt() xor 0x01).toByte()
        RecoveryKeyManager.decryptBackup(blob, key)
    }

    @Test(expected = IllegalArgumentException::class)
    fun saltOf_rejectsForeignFile() {
        RecoveryKeyManager.saltOf(ByteArray(64) { 7 })
    }

    // ------------------------------------------------------------------ Ekspor (SDB2)
    @Test
    fun export_roundTrip_andIsNotPlaintext() {
        val key = randomKey()
        val salt = RecoveryKeyManager.newSalt()
        val blob = RecoveryKeyManager.encryptExport(plain, key, salt)
        assertEquals("SDB2", String(blob.copyOfRange(0, 4)))
        assertFalse("isi catatan tidak boleh terbaca di file", String(blob, Charsets.ISO_8859_1).contains("Rahasia"))
        assertArrayEquals(salt, RecoveryKeyManager.exportSaltOf(blob))
        assertArrayEquals(plain, RecoveryKeyManager.decryptExport(blob, key))
    }

    @Test
    fun export_canBeOpenedWithRecoveryCodeAlone() {
        // Skenario pengguna: hanya ingat kode pemulihan, salt dibaca dari header file
        val code = RecoveryKeyManager.generateCode()
        val salt = RecoveryKeyManager.newSalt()
        val blob = RecoveryKeyManager.encryptExport(plain, RecoveryKeyManager.deriveKey(code, salt), salt)

        val keyFromCode = RecoveryKeyManager.deriveKey(code, RecoveryKeyManager.exportSaltOf(blob))
        assertArrayEquals(plain, RecoveryKeyManager.decryptExport(blob, keyFromCode))
    }

    @Test(expected = IllegalArgumentException::class)
    fun export_rejectsBackupFile() {
        val key = randomKey()
        RecoveryKeyManager.decryptExport(RecoveryKeyManager.encryptBackup(plain, key, RecoveryKeyManager.newSalt()), key)
    }

    @Test(expected = AEADBadTagException::class)
    fun export_relabelledBackupHeader_isRejected() {
        // Ganti header SDB1 -> SDB2 secara manual: AAD berbeda sehingga tag GCM gagal
        val key = randomKey()
        val blob = RecoveryKeyManager.encryptBackup(plain, key, RecoveryKeyManager.newSalt())
        "SDB2".toByteArray().copyInto(blob, 0)
        RecoveryKeyManager.decryptExport(blob, key)
    }
}