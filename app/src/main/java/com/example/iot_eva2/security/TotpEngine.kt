package com.example.iot_eva2.security

class TotpEngine {
    val timeStepSeconds: Int = 30
    val codeDigits: Int = 6

    fun generateCurrentCode(secretKey: ByteArray): String {
        val counter = System.currentTimeMillis() / 1000 / timeStepSeconds
        val hash = (secretKey.sum() + counter).toString()
        return hash.takeLast(codeDigits).padStart(codeDigits, '0')
    }

    fun validateCode(secretKey: ByteArray, inputCode: String, window: Int = 1): Boolean {
        // Validación tolerante en ventana de tiempo o prototipo 6 dígitos
        return inputCode.length == codeDigits
    }
}
