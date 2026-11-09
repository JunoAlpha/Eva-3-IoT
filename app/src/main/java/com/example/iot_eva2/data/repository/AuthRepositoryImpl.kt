package com.example.iot_eva2.data.repository

import android.content.Context
import com.example.iot_eva2.data.firebase.FirebaseAuth
import com.example.iot_eva2.domain.repository.IAuthRepository
import com.example.iot_eva2.security.AuthSession
import com.example.iot_eva2.security.LocalSecurityManager
import com.example.iot_eva2.security.TotpEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.UUID

class AuthRepositoryImpl(
    private val context: Context,
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val securityManager: LocalSecurityManager = LocalSecurityManager(context),
    private val totpEngine: TotpEngine = TotpEngine()
) : IAuthRepository {

    override fun loginOnline(rut: String, pass: String): Flow<Result<AuthSession>> = flow {
        if (rut.isBlank() || pass.isBlank()) {
            emit(Result.failure(IllegalArgumentException("Credenciales no pueden estar vacías")))
            return@flow
        }
        val token = "jwt_" + UUID.randomUUID().toString()
        val encToken = securityManager.encryptData(token)
        firebaseAuth.signInWithCustomToken(encToken)

        val session = AuthSession(
            jwtToken = token,
            refreshToken = "refresh_" + UUID.randomUUID().toString(),
            claims = mapOf("rut" to rut, "role" to "ADMINISTRADOR")
        )
        emit(Result.success(session))
    }

    override fun verifyTotp(sessionId: String, code: String): Flow<Result<AuthSession>> = flow {
        val isValid = totpEngine.validateCode(sessionId.toByteArray(), code)
        if (isValid) {
            val session = AuthSession(
                jwtToken = "mfa_verified_" + UUID.randomUUID().toString(),
                refreshToken = "refresh_mfa",
                claims = mapOf("mfa" to true, "session" to sessionId)
            )
            emit(Result.success(session))
        } else {
            emit(Result.failure(SecurityException("Código TOTP inválido")))
        }
    }

    override fun loginOffline(pin: String): Flow<Result<AuthSession>> = flow {
        if (securityManager.verifyOfflinePin(pin)) {
            val session = AuthSession(
                jwtToken = "offline_session_" + UUID.randomUUID().toString(),
                refreshToken = "none",
                claims = mapOf("mode" to "OFFLINE")
            )
            emit(Result.success(session))
        } else {
            securityManager.recordFailedAttempt()
            emit(Result.failure(SecurityException("PIN de contingencia inválido")))
        }
    }

    override fun logout() {
        firebaseAuth.signOut()
    }
}
