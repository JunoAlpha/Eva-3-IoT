package com.example.iot_eva2.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

object SecurityHelper {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "SmartGatewayPeajeMasterKey"
    private const val AES_GCM_NO_PADDING = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH = 128
    private const val IV_LENGTH = 12

    private const val PREFS_FILE = "secure_peaje_prefs"
    private const val KEY_FAILED_ATTEMPTS = "auth_failed_attempts"
    private const val KEY_LOCKOUT_UNTIL = "auth_lockout_until"
    private const val MAX_ALLOWED_ATTEMPTS = 5

    // PBKDF2 parameters aligned with NIST SP 800-63B recommendations
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH = 256

    /**
     * Initializes or retrieves the AES-256 GCM Key from Android Keystore
     */
    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val keyGenParameterSpec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()

            keyGenerator.init(keyGenParameterSpec)
            return keyGenerator.generateKey()
        }
        val entry = keyStore.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry
        return entry.secretKey
    }

    /**
     * Encrypts plaintext using hardware-backed Android Keystore AES-256 GCM
     */
    fun encryptWithKeystore(plainText: String): String {
        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(AES_GCM_NO_PADDING)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val encryption = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))

        // Prepend IV to ciphertext
        val combined = ByteArray(iv.size + encryption.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(encryption, 0, combined, iv.size, encryption.size)

        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    /**
     * Decrypts ciphertext using Android Keystore AES-256 GCM
     */
    fun decryptWithKeystore(cipherTextBase64: String): String? {
        return try {
            val combined = Base64.decode(cipherTextBase64, Base64.NO_WRAP)
            if (combined.size < IV_LENGTH) return null

            val iv = ByteArray(IV_LENGTH)
            val cipherText = ByteArray(combined.size - IV_LENGTH)
            System.arraycopy(combined, 0, iv, 0, IV_LENGTH)
            System.arraycopy(combined, IV_LENGTH, cipherText, 0, cipherText.size)

            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(AES_GCM_NO_PADDING)
            val spec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)

            val decrypted = cipher.doFinal(cipherText)
            String(decrypted, Charsets.UTF_8)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Retrieves EncryptedSharedPreferences (AES-256 GCM)
     */
    fun getEncryptedPreferences(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            context,
            PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    /**
     * Cryptographic salt generation (16 bytes)
     */
    fun generateSalt(): String {
        val random = SecureRandom()
        val salt = ByteArray(16)
        random.nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    /**
     * PBKDF2-HMAC-SHA256 Password Hashing
     */
    fun hashPassword(password: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
        val hash = factory.generateSecret(spec).encoded
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    /**
     * Constant-time verification to prevent timing attacks
     */
    fun verifyPassword(password: String, saltBase64: String, expectedHash: String): Boolean {
        val computedHash = hashPassword(password, saltBase64)
        return MessageDigest.isEqual(
            computedHash.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }

    /**
     * NIST SP 800-63B: Exponential backoff lockout for brute-force protection
     */
    data class LockoutStatus(
        val isLocked: Boolean,
        val remainingSeconds: Long,
        val failedAttempts: Int
    )

    fun checkLockoutStatus(context: Context): LockoutStatus {
        val prefs = getEncryptedPreferences(context)
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        val failedAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0)
        val now = System.currentTimeMillis()

        return if (now < lockoutUntil) {
            val remainingSec = (lockoutUntil - now) / 1000
            LockoutStatus(isLocked = true, remainingSeconds = remainingSec, failedAttempts = failedAttempts)
        } else {
            LockoutStatus(isLocked = false, remainingSeconds = 0, failedAttempts = failedAttempts)
        }
    }

    fun recordFailedAttempt(context: Context): LockoutStatus {
        val prefs = getEncryptedPreferences(context)
        val currentFailed = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
        val now = System.currentTimeMillis()

        var lockoutUntil = 0L
        if (currentFailed >= MAX_ALLOWED_ATTEMPTS) {
            val multiplier = (currentFailed - MAX_ALLOWED_ATTEMPTS).coerceAtMost(4)
            val lockoutDurationMs = (30L * (1 shl multiplier)) * 1000L
            lockoutUntil = now + lockoutDurationMs
        }

        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, currentFailed)
            .putLong(KEY_LOCKOUT_UNTIL, lockoutUntil)
            .apply()

        val remainingSec = if (lockoutUntil > now) (lockoutUntil - now) / 1000 else 0
        return LockoutStatus(
            isLocked = lockoutUntil > now,
            remainingSeconds = remainingSec,
            failedAttempts = currentFailed
        )
    }

    fun resetFailedAttempts(context: Context) {
        val prefs = getEncryptedPreferences(context)
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
    }
}
