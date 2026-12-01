package com.example

import com.example.data.crypto.InventoryCrypto
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun testAesEncryptionAndDecryption() {
        val originalCode = "GPLY-8849-2910-KL90"
        val encrypted = InventoryCrypto.encryptCode(originalCode)
        assertTrue("Expected ENC prefix but was $encrypted", encrypted.startsWith("ENC:"))

        val decrypted = InventoryCrypto.decryptCode(encrypted)
        assertEquals(originalCode, decrypted)
    }

    @Test
    fun testHmacFingerprintDeterministic() {
        val code1 = "AMZN-1234-5678-ABCD"
        val code2 = "AMZN-1234-5678-ABCD"
        val code3 = "AMZN-9999-0000-ZZZZ"

        val fp1 = InventoryCrypto.generateFingerprint(code1)
        val fp2 = InventoryCrypto.generateFingerprint(code2)
        val fp3 = InventoryCrypto.generateFingerprint(code3)

        assertEquals(fp1, fp2)
        assertNotEquals(fp1, fp3)
    }

    @Test
    fun testRandomVoucherCodeGeneration() {
        val voucher = InventoryCrypto.generateRandomVoucherCode("STEAM")
        assertTrue(voucher.startsWith("STEAM-"))
        assertEquals(4, voucher.split("-").size)
    }
}
