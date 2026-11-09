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
        repository.calibrateAndUnlockBarrier()
        _showLdrDialog.value = false
        _showBarrierEmergencyDialog.value = false
        _successMessage.value = "Incidente resuelto y sistema calibrado con éxito"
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
            repository.peajeRepository.enviarComandoApertura(cmd).collect {
                _successMessage.value = "Apertura de barrera por emergencia realizada con éxito"
            }
        }
    }

    /**
     * Alternar luces de cabina
     */
    fun toggleLights() {
        repository.toggleLights()
        _successMessage.value = "Interruptor de luces de caseta conmutado con éxito"
    }

    /**
     * Forzar reinicio de luces (Diálogo LDR)
     */
    fun forceRestartLights() {
        repository.forceRestartLights()
        _showLdrDialog.value = false
        _successMessage.value = "Reinicio forzado de luces de caseta ejecutado con éxito"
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
     * Simulación de impacto en barrera
     */
    fun triggerSimulatedImpact() {
        repository.triggerSimulatedImpact()
        _successMessage.value = "¡Alerta Crítica! Simulación de impacto activada"
    }

    /**
     * Desbloquear y calibrar barrera tras impacto
     */
    fun calibrateAndUnlockBarrier() {
        repository.calibrateAndUnlockBarrier()
        _showBarrierEmergencyDialog.value = false
        _successMessage.value = "Barrera desbloqueada y calibrada exitosamente"
    }

    /**
     * Alternar presencia de vehículo (Sensor IR)
     */
    fun toggleIrVehicle() {
        repository.toggleIrVehicle()
        val detected = repository.systemState.value.irDetected
        _successMessage.value = if (detected) "Sensor IR: Vehículo detectado en caseta" else "Sensor IR: Vía despejada"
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
