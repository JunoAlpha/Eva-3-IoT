package com.example.iot_eva2.ui.screens.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.iot_eva2.data.iot.TollSystemState
import com.example.iot_eva2.data.local.entity.AlertEntity
import com.example.iot_eva2.data.local.entity.PaymentEntity
import com.example.iot_eva2.data.local.entity.UserEntity
import com.example.iot_eva2.data.repository.TollRepository
import com.example.iot_eva2.domain.model.ComandoApertura
import com.example.iot_eva2.domain.model.Telemetria
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TollRepository.getInstance(application)

    val currentUser: StateFlow<UserEntity?> = repository.currentUser

    val systemState: StateFlow<TollSystemState> = repository.systemState

    val telemetria: StateFlow<Telemetria> = repository.peajeRepository.observarTelemetria()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Telemetria())

    // Filtros de movimientos: "DIARIO", "SEMANAL", "MENSUAL"
    private val _selectedFilter = MutableStateFlow("DIARIO")
    val selectedFilter = _selectedFilter.asStateFlow()

    val paymentsList: StateFlow<List<PaymentEntity>> = _selectedFilter.flatMapLatest { filter ->
        when (filter) {
            "DIARIO" -> repository.getDailyPayments()
            "SEMANAL" -> repository.getWeeklyPayments()
            else -> repository.getMonthlyPayments()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val periodTotalAmount: StateFlow<Double> = _selectedFilter.flatMapLatest { filter ->
        when (filter) {
            "DIARIO" -> repository.getDailyTotal()
            "SEMANAL" -> repository.getWeeklyTotal()
            else -> repository.getMonthlyTotal()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 3000.0)

    val totalMonthAmount: StateFlow<Double> = repository.getMonthlyTotal()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 24000.0)

    val unresolvedAlerts: StateFlow<List<AlertEntity>> = repository.unresolvedAlerts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Diálogos modales
    private val _showLdrDialog = MutableStateFlow(false)
    val showLdrDialog = _showLdrDialog.asStateFlow()

    private val _showBarrierEmergencyDialog = MutableStateFlow(false)
    val showBarrierEmergencyDialog = _showBarrierEmergencyDialog.asStateFlow()

    private val _showNotificationsDialog = MutableStateFlow(false)
    val showNotificationsDialog = _showNotificationsDialog.asStateFlow()

    private val _selectedPaymentForReceipt = MutableStateFlow<PaymentEntity?>(null)
    val selectedPaymentForReceipt = _selectedPaymentForReceipt.asStateFlow()

    // Mensaje de éxito para retroalimentación al operador / administrador
    private val _successMessage = MutableStateFlow<String?>(null)
    val successMessage = _successMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.loadActiveUser()
        }
    }

    fun setFilter(filter: String) {
        _selectedFilter.value = filter
        val label = when (filter) {
            "DIARIO" -> "Diario"
            "SEMANAL" -> "Semanal"
            else -> "Mensual"
        }
        _successMessage.value = "Filtro actualizado: Historial ($label)"
    }

    fun resolveAlert() {
        repository.resolveLdrIncident()
        _showLdrDialog.value = false
        _showBarrierEmergencyDialog.value = false
        viewModelScope.launch {
            _successMessage.value = repository.calibrateAndUnlockBarrier().fold(
                onSuccess = { "Incidente resuelto y sistema calibrado con éxito" },
                onFailure = { "No se pudo desbloquear la barrera: ${it.message ?: "Arduino sin respuesta"}" }
            )
        }
    }

    /**
     * Apertura de barrera por emergencia (Botón central de control en caseta)
     * Despacha comando criptográfico a través de IPeajeRepository (MQTT y auditoría en Firestore)
     */
    fun openEmergencyBarrier() {
        viewModelScope.launch {
            val cmd = ComandoApertura(
                autorId = currentUser.value?.email ?: "cristobal.ruiz@peaje.cl"
            )
            repository.peajeRepository.enviarComandoApertura(cmd).collect { result ->
                _successMessage.value = result.fold(
                    onSuccess = { "Barrera abierta: se cerrará cuando el vehículo cruce el sensor IR" },
                    onFailure = { "No se pudo abrir la barrera: ${it.message ?: "Arduino sin respuesta"}" }
                )
            }
        }
    }

    /**
     * Cerrar barrera manualmente (el Arduino lo rechaza si hay un vehículo bajo la pluma)
     */
    fun closeBarrier() {
        viewModelScope.launch {
            _successMessage.value = repository.closeBarrier().fold(
                onSuccess = { "Barrera cerrada" },
                onFailure = { "No se pudo cerrar la barrera: ${it.message}" }
            )
        }
    }

    /**
     * Alternar luces de cabina
     */
    fun toggleLights() {
        viewModelScope.launch {
            _successMessage.value = repository.toggleLights().fold(
                onSuccess = { on -> if (on) "Luz de caseta encendida" else "Luz de caseta apagada" },
                onFailure = { "Error al conmutar luces: ${it.message ?: "Arduino sin respuesta"}" }
            )
        }
    }

    /**
     * Forzar reinicio de luces (Diálogo LDR)
     */
    fun forceRestartLights() {
        _showLdrDialog.value = false
        viewModelScope.launch {
            _successMessage.value = repository.forceRestartLights().fold(
                onSuccess = { "Reinicio forzado de luces de caseta ejecutado" },
                onFailure = { "Error al reiniciar luces: ${it.message ?: "Arduino sin respuesta"}" }
            )
        }
    }

    // Configuración de IP del Arduino
    private val _showIpDialog = MutableStateFlow(false)
    val showIpDialog = _showIpDialog.asStateFlow()

    fun openIpDialog() {
        _showIpDialog.value = true
    }

    fun dismissIpDialog() {
        _showIpDialog.value = false
    }

    fun saveArduinoIp(ip: String) {
        repository.setArduinoIp(ip)
        _showIpDialog.value = false
        _successMessage.value = "IP del Arduino guardada: ${ip.trim()}"
    }

    /**
     * Marcar incidente LDR resuelto
     */
    fun resolveLdrIncident() {
        repository.resolveLdrIncident()
        _showLdrDialog.value = false
        _successMessage.value = "Incidente de iluminación marcado como resuelto con éxito"
    }

    /**
     * Prueba de la alarma de impacto en el Arduino (sensor SW-200D)
     */
    fun triggerSimulatedImpact() {
        viewModelScope.launch {
            _successMessage.value = repository.testImpactAlarm().fold(
                onSuccess = { "¡Alerta Crítica! Prueba de alarma de impacto activada" },
                onFailure = { "No se pudo probar la alarma: ${it.message ?: "Arduino sin respuesta"}" }
            )
        }
    }

    /**
     * Desbloquear y calibrar barrera tras impacto
     */
    fun calibrateAndUnlockBarrier() {
        _showBarrierEmergencyDialog.value = false
        viewModelScope.launch {
            _successMessage.value = repository.calibrateAndUnlockBarrier().fold(
                onSuccess = { "Barrera desbloqueada y calibrada exitosamente" },
                onFailure = { "No se pudo desbloquear la barrera: ${it.message ?: "Arduino sin respuesta"}" }
            )
        }
    }

    fun openLdrDialog() {
        _showLdrDialog.value = true
    }

    fun dismissLdrDialog() {
        _showLdrDialog.value = false
    }

    fun openBarrierEmergencyDialog() {
        _showBarrierEmergencyDialog.value = true
    }

    fun dismissBarrierEmergencyDialog() {
        _showBarrierEmergencyDialog.value = false
    }

    fun openNotifications() {
        _showNotificationsDialog.value = true
    }

    fun dismissNotifications() {
        _showNotificationsDialog.value = false
    }

    fun showReceipt(payment: PaymentEntity) {
        _selectedPaymentForReceipt.value = payment
    }

    fun dismissReceipt() {
        _selectedPaymentForReceipt.value = null
    }

    fun clearSuccessMessage() {
        _successMessage.value = null
    }
}
