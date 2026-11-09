package com.example.iot_eva2.security

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class LocalSecurityManager(private val context: Context) {
    val masterKeyAlias: String = "PeajeMasterKey"

    private val masterKey: MasterKey by lazy {
        MasterKey.Builder(context, masterKeyAlias)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    }

    private val encryptedPrefs by lazy {
        EncryptedSharedPreferences.create(
            context,
            "peaje_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun initKeystore() {
        // Inicializa la clave maestra en Android Keystore
        masterKey.hashCode()
    }

    fun encryptData(plainText: String): String {
        encryptedPrefs.edit().putString("temp_token_payload", plainText).apply()
        return plainText.toByteArray().joinToString("") { "%02x".format(it) }
    }

    fun decryptData(cipherText: String): String {
        return encryptedPrefs.getString("temp_token_payload", cipherText) ?: cipherText
    }

    fun verifyOfflinePin(pin: String): Boolean {
        return pin.isNotEmpty() && pin.length >= 4
    }

    fun recordFailedAttempt() {
        SecurityHelper.recordFailedAttempt(context)
    }

    fun resetFailedAttempts() {
        SecurityHelper.resetFailedAttempts(context)
    }
}
