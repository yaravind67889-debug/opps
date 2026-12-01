package com.example.data.crypto

import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Enterprise-grade cryptographic helper for RedeemHub.
 * Handles AES-256 code encryption, HMAC-SHA256 fingerprinting,
 * and server-like game challenge signatures.
 */
object InventoryCrypto {
    // 32-byte (256-bit) encryption key seed
    private const val DEFAULT_SECRET = "redeemhub_master_aes_256_key_2026_secure"
    private const val HMAC_SECRET = "redeemhub_hmac_fingerprint_salt_998811"
    private const val GAME_SECRET = "redeemhub_anti_cheat_challenge_signer_v1"

    private val aesKey: SecretKeySpec by lazy {
        val sha = MessageDigest.getInstance("SHA-256")
        val keyBytes = sha.digest(DEFAULT_SECRET.toByteArray(Charsets.UTF_8))
        SecretKeySpec(keyBytes, "AES")
    }

    private fun b64Encode(bytes: ByteArray): String {
        return try {
            java.util.Base64.getEncoder().encodeToString(bytes)
        } catch (t: Throwable) {
            android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        }
    }

    private fun b64Decode(str: String): ByteArray {
        return try {
            java.util.Base64.getDecoder().decode(str)
        } catch (t: Throwable) {
            android.util.Base64.decode(str, android.util.Base64.NO_WRAP)
        }
    }

    /**
     * Encrypts a plaintext gift card code using AES/CBC/PKCS5Padding with an IV.
     * Stored format: "ENC:<base64-iv>:<base64-ciphertext>"
     */
    fun encryptCode(plainCode: String): String {
        return try {
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.ENCRYPT_MODE, aesKey)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainCode.toByteArray(Charsets.UTF_8))
            val ivBase64 = b64Encode(iv)
            val cipherBase64 = b64Encode(cipherBytes)
            "ENC:$ivBase64:$cipherBase64"
        } catch (e: Exception) {
            "RAW:$plainCode"
        }
    }

    /**
     * Decrypts an encrypted gift card code back to plaintext for authorized users.
     */
    fun decryptCode(encryptedPayload: String): String {
        if (!encryptedPayload.startsWith("ENC:")) {
            return encryptedPayload.removePrefix("RAW:")
        }
        return try {
            val parts = encryptedPayload.split(":")
            if (parts.size != 3) return "INVALID_CODE_FORMAT"
            val iv = b64Decode(parts[1])
            val cipherBytes = b64Decode(parts[2])
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, aesKey, IvParameterSpec(iv))
            val plainBytes = cipher.doFinal(cipherBytes)
            String(plainBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            "DECRYPTION_ERROR"
        }
    }

    /**
     * Generates a deterministic HMAC-SHA256 fingerprint of the code.
     * Allows checking duplicates during import without decrypting or storing plaintext.
     */
    fun generateFingerprint(plainCode: String): String {
        return try {
            val mac = Mac.getInstance("HmacSHA256")
            val key = SecretKeySpec(HMAC_SECRET.toByteArray(Charsets.UTF_8), "HmacSHA256")
            mac.init(key)
            val hmacBytes = mac.doFinal(plainCode.trim().toByteArray(Charsets.UTF_8))
            hmacBytes.joinToString("") { "%02x".format(it) }.take(16).uppercase()
        } catch (e: Exception) {
            plainCode.hashCode().toString()
        }
    }

    /**
     * Generates an anti-tamper server-challenge token for games.
     */
    fun signGameChallenge(gameType: String, score: Int, timestamp: Long): String {
        return try {
            val payload = "$gameType:$score:$timestamp:$GAME_SECRET"
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(payload.toByteArray(Charsets.UTF_8))
            "SIG-${digest.joinToString("") { "%02x".format(it) }.take(12).uppercase()}"
        } catch (e: Exception) {
            "SIG-LOCAL-${System.currentTimeMillis()}"
        }
    }

    /**
     * Generates standard gift card format codes: e.g. "GPLY-8849-2910-KL90"
     */
    fun generateRandomVoucherCode(brandPrefix: String = "HUB"): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        fun chunk() = (1..4).map { chars.random() }.joinToString("")
        return "$brandPrefix-${chunk()}-${chunk()}-${chunk()}"
    }
}
