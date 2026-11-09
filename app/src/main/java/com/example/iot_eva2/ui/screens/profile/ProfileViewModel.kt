package com.example.iot_eva2.ui.screens.profile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.iot_eva2.data.local.entity.UserEntity
import com.example.iot_eva2.data.repository.TollRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProfileViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TollRepository.getInstance(application)

    val currentUser: StateFlow<UserEntity?> = repository.currentUser

    private val _fullName = MutableStateFlow("")
    val fullName = _fullName.asStateFlow()

    private val _email = MutableStateFlow("")
    val email = _email.asStateFlow()

    private val _phone = MutableStateFlow("")
    val phone = _phone.asStateFlow()

    private val _mfaEnabled = MutableStateFlow(true)
    val mfaEnabled = _mfaEnabled.asStateFlow()

    private val _showChangePasswordDialog = MutableStateFlow(false)
    val showChangePasswordDialog = _showChangePasswordDialog.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.loadActiveUser()
            currentUser.collect { user ->
                if (user != null) {
                    _fullName.value = user.fullName
                    _email.value = user.email
                    _phone.value = user.phone
                    _mfaEnabled.value = user.mfaEnabled
                }
            }
        }
    }

    fun onFullNameChange(value: String) {
        _fullName.value = value
    }

    fun onEmailChange(value: String) {
        _email.value = value
    }

    fun onPhoneChange(value: String) {
        _phone.value = value
    }

    fun onMfaToggle(enabled: Boolean) {
        _mfaEnabled.value = enabled
        viewModelScope.launch {
            val result = repository.updateMfa(enabled)
            if (result.isSuccess) {
                _statusMessage.value = if (enabled) {
                    "Autenticación multifactor (MFA) activada con éxito"
                } else {
                    "Autenticación multifactor (MFA) desactivada con éxito"
                }
            } else {
                _statusMessage.value = "Error al actualizar estado de MFA"
            }
        }
    }

    fun saveChanges() {
        viewModelScope.launch {
            val result = repository.updateProfile(_fullName.value, _email.value, _phone.value)
            if (result.isSuccess) {
                _statusMessage.value = "Datos personales guardados con éxito"
            } else {
                _statusMessage.value = result.exceptionOrNull()?.message ?: "Error al actualizar perfil"
            }
        }
    }

    fun openChangePasswordDialog() {
        _showChangePasswordDialog.value = true
    }

    fun dismissChangePasswordDialog() {
        _showChangePasswordDialog.value = false
    }

    fun onPasswordChanged(currentPass: String, newPass: String) {
        viewModelScope.launch {
            val result = repository.changePassword(currentPass, newPass)
            if (result.isSuccess) {
                _statusMessage.value = "Contraseña actualizada con éxito"
            } else {
                _statusMessage.value = result.exceptionOrNull()?.message ?: "Error al cambiar contraseña"
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun logout() {
        repository.authRepository.logout()
        repository.logout()
    }
}
