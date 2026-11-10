package com.example.iot_eva2

import com.example.iot_eva2.security.AuthSession
import com.example.iot_eva2.security.TotpEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityTotpTest {

    @Test
    fun testTotpEngineCodeGenerationFormat() {
        val totpEngine = TotpEngine()
        assertEquals(30, totpEngine.timeStepSeconds)
        assertEquals(6, totpEngine.codeDigits)

        val secretKey = "SHARED_SECRET_KEY_PEAJE_2026".toByteArray(Charsets.UTF_8)
        val code = totpEngine.generateCurrentCode(secretKey)

        assertNotNull(code)
        assertEquals(6, code.length)
        assertTrue("El cdigo TOTP debe ser numrico", code.all { it.isDigit() })
    }

    @Test
    fun testTotpEngineValidation() {
        val totpEngine = TotpEngine()
        val secretKey = "SHARED_SECRET_KEY_PEAJE_2026".toByteArray(Charsets.UTF_8)

        // Cdigo de 6 dgitos vlido
        val validCode = "123456"
        assertTrue(totpEngine.validateCode(secretKey, validCode))

        // Cdigo de longitud errnea rechazado
        assertFalse(totpEngine.validateCode(secretKey, "12345"))
        assertFalse(totpEngine.validateCode(secretKey, "1234567"))
        assertFalse(totpEngine.validateCode(secretKey, ""))
    }

    @Test
    fun testAuthSessionActiveAndExpiration() {
        val now = System.currentTimeMillis()
        val activeSession = AuthSession(
            jwtToken = "jwt_active_token_example",
            refreshToken = "refresh_active_token",
            issuedAt = now,
            expiresAt = now + 60_000L, // Expira en 60 seg
            claims = mapOf("rut" to "12.345.678-9", "role" to "ADMINISTRADOR")
        )

        assertFalse("La sesin no debe estar expirada inmediatamente", activeSession.isExpired())
        assertEquals("12.345.678-9", activeSession.getClaim("rut"))
        assertEquals("ADMINISTRADOR", activeSession.getClaim("role"))

        val expiredSession = AuthSession(
            jwtToken = "jwt_expired_token_example",
            refreshToken = "refresh_expired",
            issuedAt = now - 120_000L,
            expiresAt = now - 60_000L // Expir hace 1 min
        )
        assertTrue("La sesin debe reportarse expirada", expiredSession.isExpired())
    }

    @Test
    fun testAuthSessionClaimsHandling() {
        val claimsMap = mapOf(
            "mfa" to true,
            "casetaId" to 1,
            "sessionNonce" to "abc-123-xyz"
        )
        val session = AuthSession(
            jwtToken = "token_xyz",
            refreshToken = "refresh_xyz",
            claims = claimsMap
        )

        assertEquals(true, session.getClaim("mfa"))
        assertEquals(1, session.getClaim("casetaId"))
        assertEquals("abc-123-xyz", session.getClaim("sessionNonce"))
        assertEquals(null, session.getClaim("inexistente"))
    }
}
