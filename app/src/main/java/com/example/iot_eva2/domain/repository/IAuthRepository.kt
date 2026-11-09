package com.example.iot_eva2.domain.repository

import com.example.iot_eva2.security.AuthSession
import kotlinx.coroutines.flow.Flow

interface IAuthRepository {
    fun loginOnline(rut: String, pass: String): Flow<Result<AuthSession>>
    fun verifyTotp(sessionId: String, code: String): Flow<Result<AuthSession>>
    fun loginOffline(pin: String): Flow<Result<AuthSession>>
    fun logout()
}
