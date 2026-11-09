package com.example.iot_eva2.data.iot

import android.content.Context
import com.example.iot_eva2.data.local.AppDatabase
import com.example.iot_eva2.data.local.entity.AlertEntity
import com.example.iot_eva2.data.local.entity.PaymentEntity
import com.example.iot_eva2.embedded.PeajeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class TollSystemState(
    val barrierAngle: Int = 0, // 0° (Cerrada) a 90° (Abierta)
    val semaphore: String = "RED", // "RED" or "GREEN"
    val irDetected: Boolean = true, // Vehículo detectado
    val lightsOn: Boolean = true, // Relé de cabina
    val ldrPercent: Int = 85, // Sensor LDR (0 a 100%)
    val hasAlert: Boolean = true, // Bandera general de incidente pendiente
    val hasLdrAlert: Boolean = true, // Alerta LDR: Luz de caseta apagada o quemada (Figma imagen 5)
    val hasBarrierImpact: Boolean = false, // Alerta SW-420 impacto / obstrucción
    val isAutoClosing: Boolean = false,
    val statusText: String = "Control de acceso activo"
)

class MockIotManager private constructor(context: Context) {

    private val database = AppDatabase.getDatabase(context)
    private val paymentDao = database.paymentDao()
    private val alertDao = database.alertDao()
    private val scope = CoroutineScope(Dispatchers.IO)

    val peajeController = PeajeController().apply { setup() }

    private val _systemState = MutableStateFlow(
        TollSystemState(
            barrierAngle = 0,
            semaphore = "RED",
            irDetected = true,
            lightsOn = true,
            ldrPercent = 85,
            hasAlert = true,
            hasLdrAlert = true,
            hasBarrierImpact = false,
            statusText = "Control de acceso activo"
        )
    )
    val systemState: StateFlow<TollSystemState> = _systemState.asStateFlow()

    private var autoCloseJob: Job? = null

    /**
     * Apertura de barrera por emergencia (Botón central de control administrativo):
     * 1. Conmuta a 90° y semáforo GREEN ("Semáforo Verde • Paso autorizado")
     * 2. Inserta el registro administrativo (Paso Peaje #403 - 18:31 - Pago Efectivo, $1.500)
     * 3. Mantiene la barrera abierta temporalmente (3.5s) y luego retorna a 0° y RED
     */
    fun triggerEmergencyBarrierOpen(): Job {
        return scope.launch {
            val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
            val formattedTime = "${timeFormat.format(Date())} - Hoy"

            // Insertar paso autorizado #403 en efectivo en caseta para actualizar el acumulado a $25.500
            val newPayment = PaymentEntity(
                id = 403,
                txCode = "TX-" + UUID.randomUUID().toString().take(5).uppercase(),
                timestamp = formattedTime,
                timestampMillis = System.currentTimeMillis(),
                period = "DIARIO",
                method = "Pago Efectivo",
                amount = 1500.0,
                status = "Completado"
            )
            paymentDao.insertPayment(newPayment)

            // Conmutar hardware simulado a Verde y 90°
            peajeController.abrirPluma()
            autoCloseJob?.cancel()
            _systemState.value = _systemState.value.copy(
                barrierAngle = 90,
                semaphore = "GREEN",
                isAutoClosing = true,
                statusText = "Paso autorizado"
            )

            // Retorno temporizado de 3.5 segundos
            delay(3500L)

            peajeController.cerrarPluma()
            _systemState.value = _systemState.value.copy(
                barrierAngle = 0,
                semaphore = "RED",
                isAutoClosing = false,
                statusText = "Control de acceso activo"
            )
        }
    }

    /**
     * Alterna la iluminación de cabina.
     */
    fun toggleLights() {
        scope.launch {
            val current = _systemState.value
            val nextLightOn = !current.lightsOn
            val nextLdr = if (nextLightOn) 85 else 12
            val hasLdrFault = !nextLightOn || nextLdr < 20

            if (hasLdrFault) {
                alertDao.insertAlert(
                    AlertEntity(
                        sensorType = "LDR_LIGHT",
                        description = "Alerta LDR: Luz de caseta apagada o quemada",
                        resolved = false
                    )
                )
            } else {
                alertDao.resolveAllAlertsOfType("LDR_LIGHT")
            }

            _systemState.value = current.copy(
                lightsOn = nextLightOn,
                ldrPercent = nextLdr,
                hasLdrAlert = hasLdrFault,
                hasAlert = hasLdrFault || current.hasBarrierImpact
            )
        }
    }

    /**
     * Forzar reinicio de luces (Botón del diálogo de diagnóstico LDR)
     */
    fun forceRestartLights() {
        scope.launch {
            delay(300L)
            alertDao.resolveAllAlertsOfType("LDR_LIGHT")
            _systemState.value = _systemState.value.copy(
                lightsOn = true,
                ldrPercent = 85,
                hasLdrAlert = false,
                hasAlert = _systemState.value.hasBarrierImpact
            )
        }
    }

    /**
     * Marcar incidente LDR resuelto
     */
    fun resolveLdrIncident() {
        scope.launch {
            alertDao.resolveAllAlertsOfType("LDR_LIGHT")
            _systemState.value = _systemState.value.copy(
                hasLdrAlert = false,
                hasAlert = _systemState.value.hasBarrierImpact
            )
        }
    }

    /**
     * Dispara simulación de sensor de impacto SW-420 (Imagen 8):
     * Aborta descenso, servo revertido, alarma activa en tarjeta superior.
     */
    fun triggerSimulatedImpact() {
        scope.launch {
            peajeController.activarProtocoloAlarma()
            autoCloseJob?.cancel()
            alertDao.insertAlert(
                AlertEntity(
                    sensorType = "SW420_BARRIER",
                    description = "Alerta Crítica: Impacto u Obstrucción en Barrera",
                    resolved = false
                )
            )

            _systemState.value = _systemState.value.copy(
                barrierAngle = 0,
                semaphore = "RED",
                hasBarrierImpact = true,
                hasAlert = true,
                isAutoClosing = false,
                statusText = "Descenso abortado • Servo revertido"
            )
        }
    }

    /**
     * Desbloquear y calibrar barrera tras impacto SW-420 (Imagen 8)
     */
    fun calibrateAndUnlockBarrier() {
        scope.launch {
            peajeController.setup()
            alertDao.resolveAllAlertsOfType("SW420_BARRIER")
            _systemState.value = _systemState.value.copy(
                hasBarrierImpact = false,
                hasAlert = _systemState.value.hasLdrAlert,
                barrierAngle = 0,
                semaphore = "RED",
                statusText = "Control de acceso activo"
            )
        }
    }

    /**
     * Alterna la detección de vehículo por sensor IR
     */
    fun toggleIrVehicle() {
        _systemState.value = _systemState.value.copy(
            irDetected = !_systemState.value.irDetected
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: MockIotManager? = null

        fun getInstance(context: Context): MockIotManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: MockIotManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
