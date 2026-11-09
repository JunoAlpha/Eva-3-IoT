package com.example.iot_eva2.ui.screens.login

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.iot_eva2.data.repository.TollRepository
import com.example.iot_eva2.security.SecurityHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LoginViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TollRepository.getInstance(application)

    private val _email = MutableStateFlow("")
    val email = _email.asStateFlow()

    private val _password = MutableStateFlow("")
    val password = _password.asStateFlow()

    private val _isPasswordVisible = MutableStateFlow(false)
    val isPasswordVisible = _isPasswordVisible.asStateFlow()

    private val _lockoutSeconds = MutableStateFlow(0L)
    val lockoutSeconds = _lockoutSeconds.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage = _errorMessage.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _showMfaDialog = MutableStateFlow(false)
    val showMfaDialog = _showMfaDialog.asStateFlow()

    private val _loginSuccess = MutableStateFlow(false)
    val loginSuccess = _loginSuccess.asStateFlow()

    private var countdownJob: Job? = null

    init {
        checkLockout()
    }

    private fun checkLockout() {
        val status = SecurityHelper.checkLockoutStatus(getApplication())
        if (status.isLocked) {
            startCountdown(status.remainingSeconds)
        }
    }

    private fun startCountdown(seconds: Long) {
        countdownJob?.cancel()
        _lockoutSeconds.value = seconds
        countdownJob = viewModelScope.launch {
            var current = seconds
            while (current > 0) {
                delay(1000L)
                current--
                _lockoutSeconds.value = current
            }
            _lockoutSeconds.value = 0L
            _errorMessage.value = null
        }
    }

    fun onEmailChanged(value: String) {
        _email.value = value
        _errorMessage.value = null
    }

    fun onPasswordChanged(value: String) {
        _password.value = value
        _errorMessage.value = null
    }

    fun togglePasswordVisibility() {
        _isPasswordVisible.value = !_isPasswordVisible.value
    }

    fun onLoginClick() {
        if (_email.value.isBlank() || _password.value.isBlank()) {
            _errorMessage.value = "Por favor ingresa tu correo y contraseña"
            return
        }

        if (_lockoutSeconds.value > 0) {
            _errorMessage.value = "Sistema bloqueado temporalmente por seguridad. Espera ${_lockoutSeconds.value}s"
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            android.util.Log.d("LoginVM", "Attempting login for: '${_email.value}' with pass length: ${_password.value.length}")
            val result = repository.login(_email.value, _password.value)
            _isLoading.value = false
            android.util.Log.d("LoginVM", "Login result: $result")

            when (result) {
                is TollRepository.AuthResult.Success -> {
                    // Verificación de seguridad en dos pasos
                    android.util.Log.d("LoginVM", "Login success, opening MFA")
                    _showMfaDialog.value = true
                }
                is TollRepository.AuthResult.Locked -> {
                    startCountdown(result.remainingSeconds)
                    _errorMessage.value = "Bloqueo por seguridad. Reintente en ${result.remainingSeconds}s"
                }
                is TollRepository.AuthResult.Failed -> {
                    _errorMessage.value = "${result.message}. Intentos restantes antes de bloqueo: ${result.attemptsLeft}"
                }
            }
        }
    }

    fun onMfaVerified(code: String = "123456") {
        viewModelScope.launch {
            repository.authRepository.verifyTotp(_email.value, code).collect {
                _showMfaDialog.value = false
                _loginSuccess.value = true
            }
        }
    }

    fun dismissMfa() {
        _showMfaDialog.value = false
    }

    fun resetLoginSuccess() {
        _loginSuccess.value = false
    }
}
