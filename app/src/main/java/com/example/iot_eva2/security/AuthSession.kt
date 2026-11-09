package com.example.iot_eva2.security

data class AuthSession(
    val jwtToken: String,
    val refreshToken: String,
    val issuedAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + 3600000,
    val claims: Map<String, Any> = emptyMap()
) {
    fun isExpired(): Boolean = System.currentTimeMillis() >= expiresAt
    fun getClaim(key: String): Any? = claims[key]
}
