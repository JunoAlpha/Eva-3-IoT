package com.example.iot_eva2.data.iot

import android.content.Context
import com.example.iot_eva2.data.local.AppDatabase
import com.example.iot_eva2.data.local.entity.AlertEntity
import com.example.iot_eva2.data.local.entity.PaymentEntity
import com.example.iot_eva2.embedded.FsmState
import com.example.iot_eva2.embedded.PeajeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class TollSystemState(
    val barrierAngle: Int = 0, // 0° (Cerrada) a 90° (Abierta)
    val semaphore: String = "RED", // RED, YELLOW, GREEN, RED_BLINK, YELLOW_BLINK (desde el Arduino)
    val irDetected: Boolean = false, // Vehículo detectado (haz IR cortado)
    val irFault: Boolean = false, // Haz IR cortado demasiado tiempo (desalineación)
    val lightsOn: Boolean = true, // Luz de caseta
    val ldrPercent: Int = 0, // Sensor LDR (0 a 100%)
    val hasAlert: Boolean = false, // Bandera general de incidente pendiente
    val hasLdrAlert: Boolean = false, // Luz encendida pero LDR oscuro => ampolleta quemada
    val hasBarrierImpact: Boolean = false, // Alarma de impacto del sensor SW-200D
    val maintenance: Boolean = false, // Interruptor de mantenimiento activado en la caseta
    val manualOpens: Int = 0, // Aperturas hechas con el pulsador de la caseta
    val isAutoClosing: Boolean = false,
    val statusText: String = "Conectando con Arduino...",
    val connected: Boolean = false, // Respuesta del Arduino en el último sondeo
    val arduinoIp: String = "",
    val vehicleCount: Int = 0, // Vehículos que cruzaron la barrera (contador del Arduino)
    val fsmState: String = "REPOSO",
    val lastError: String? = null
)

/**
 * Puente entre la app y el Arduino UNO R4 WiFi (sketch_dec1b.ino).
 * Sondea GET /api/telemetry cada segundo mientras haya una pantalla observando
 * y envía los comandos de barrera y luces por HTTP.
 */
class IotManager private constructor(context: Context) {

    private val database = AppDatabase.getDatabase(context)
    private val paymentDao = database.paymentDao()
    private val alertDao = database.alertDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val api = ArduinoApiClient()
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val peajeController = PeajeController().apply { setup() }

    private val _systemState = MutableStateFlow(
        TollSystemState(arduinoIp = prefs.getString(KEY_IP, DEFAULT_IP) ?: DEFAULT_IP)
    )
    val systemState: StateFlow<TollSystemState> = _systemState.asStateFlow()

    // Estado de alertas para insertar solo en el flanco (no en cada sondeo)
    private var ldrFaultActive = false
    private var ldrAcknowledged = false
    private var irFaultActive = false
    private var impactActive = false
    private var lastManualOpens = -1 // -1 = aún sin línea base

    private val ip: String get() = _systemState.value.arduinoIp

    init {
        scope.launch {
            while (isActive) {
                if (_systemState.subscriptionCount.value > 0) poll()
                delay(POLL_MS)
            }
        }
    }

    // ------------------------------------------------------------------
    // Configuración
    // ------------------------------------------------------------------

    fun setArduinoIp(newIp: String) {
        val clean = newIp.trim()
        prefs.edit().putString(KEY_IP, clean).apply()
        _systemState.update {
            it.copy(arduinoIp = clean, connected = false, statusText = "Conectando con Arduino...")
        }
        scope.launch { poll() }
    }

    // ------------------------------------------------------------------
    // Sondeo de telemetría
    // ------------------------------------------------------------------

    private suspend fun poll() {
        api.getTelemetry(ip)
            .onSuccess { applyTelemetry(it) }
            .onFailure { e ->
                _systemState.update {
                    it.copy(
                        connected = false,
                        statusText = "Sin conexión con Arduino",
                        lastError = e.message
                    )
                }
            }
    }

    private suspend fun applyTelemetry(t: ArduinoTelemetry) {
        // Alerta LDR: luz encendida pero el LDR no detecta luz
        if (t.ldrFault && !ldrFaultActive) {
            alertDao.insertAlert(
                AlertEntity(
                    sensorType = "LDR_LIGHT",
                    description = "Alerta LDR: Luz de caseta apagada o quemada (${t.ldrPercent}%)",
                    resolved = false
                )
            )
        } else if (!t.ldrFault && ldrFaultActive) {
            alertDao.resolveAllAlertsOfType("LDR_LIGHT")
            ldrAcknowledged = false
        }
        ldrFaultActive = t.ldrFault

        // Alerta IR: haz cortado demasiado tiempo (emisor/receptor desalineados u obstruidos)
        if (t.irFault && !irFaultActive) {
            alertDao.insertAlert(
                AlertEntity(
                    sensorType = "IR_BARRIER",
                    description = "Barrera IR obstruida o desalineada: revisar emisor y receptor",
                    resolved = false
                )
            )
        } else if (!t.irFault && irFaultActive) {
            alertDao.resolveAllAlertsOfType("IR_BARRIER")
        }
        irFaultActive = t.irFault

        // Alarma de impacto real (SW-200D)
        if (t.impact && !impactActive) {
            alertDao.insertAlert(
                AlertEntity(
                    sensorType = "SW420_BARRIER",
                    description = "Alerta Crítica: Impacto u Obstrucción en Barrera",
                    resolved = false
                )
            )
        } else if (!t.impact && impactActive) {
            alertDao.resolveAllAlertsOfType("SW420_BARRIER")
        }
        impactActive = t.impact

        // Aperturas con el pulsador de la caseta = cobros en efectivo locales
        if (lastManualOpens in 0 until t.manualOpens) {
            repeat(t.manualOpens - lastManualOpens) { insertCashPayment("Pago Efectivo (pulsador caseta)") }
        }
        lastManualOpens = t.manualOpens // también reinicia la base si el Arduino se reinició

        peajeController.currentState = when (t.state) {
            "VEHICULO_DETECTADO" -> FsmState.VEHICULO_DETECTADO
            "PASO_AUTORIZADO" -> FsmState.PASO_AUTORIZADO
            "ALERTA_CHOQUE" -> FsmState.ALERTA_CHOQUE
            else -> FsmState.REPOSO
        }
        peajeController.alarmaActiva = t.impact

        _systemState.update { s ->
            val open = t.barrierDeg >= 45
            val hasLdrAlert = t.ldrFault && !ldrAcknowledged
            s.copy(
                connected = true,
                lastError = null,
                irDetected = t.irDetected,
                irFault = t.irFault,
                ldrPercent = t.ldrPercent,
                lightsOn = t.lightOn,
                barrierAngle = t.barrierDeg,
                semaphore = t.semaphore,
                isAutoClosing = open && !t.impact,
                vehicleCount = t.vehicles,
                manualOpens = t.manualOpens,
                fsmState = t.state,
                hasBarrierImpact = t.impact,
                maintenance = t.maintenance,
                hasLdrAlert = hasLdrAlert,
                hasAlert = hasLdrAlert || t.impact || t.irFault,
                statusText = when {
                    t.impact -> "Descenso abortado • Servo revertido"
                    t.maintenance && !open -> "Caseta en mantenimiento"
                    open -> "Paso autorizado"
                    t.irDetected -> "Vehículo en vía • Esperando pago"
                    else -> "Control de acceso activo"
                }
            )
        }
    }

    private suspend fun insertCashPayment(method: String) {
        val formattedTime = "${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())} - Hoy"
        paymentDao.insertPayment(
            PaymentEntity(
                txCode = "TX-" + UUID.randomUUID().toString().take(5).uppercase(),
                timestamp = formattedTime,
                timestampMillis = System.currentTimeMillis(),
                period = "DIARIO",
                method = method,
                amount = 1500.0,
                status = "Completado"
            )
        )
    }

    // ------------------------------------------------------------------
    // Comandos
    // ------------------------------------------------------------------

    /**
     * Apertura de barrera (cobro en efectivo / emergencia). El Arduino cierra la
     * pluma solo cuando el haz IR indica que el vehículo terminó de pasar.
     */
    suspend fun openBarrier(): Result<Unit> {
        val result = api.openBarrier(ip)
        result.onSuccess {
            peajeController.abrirPluma()
            insertCashPayment("Pago Efectivo")
            poll()
        }.onFailure { e ->
            _systemState.update { it.copy(lastError = e.message) }
        }
        return result.map { }
    }

    suspend fun closeBarrier(): Result<Unit> {
        val result = api.closeBarrier(ip)
        if (result.isSuccess) {
            peajeController.cerrarPluma()
            poll()
        }
        return result.map { }
    }

    suspend fun toggleLights(): Result<Boolean> {
        val result = api.setLights(ip, !_systemState.value.lightsOn)
        result.onSuccess { on -> _systemState.update { it.copy(lightsOn = on) } }
        poll()
        return result
    }

    /** Apaga y vuelve a encender la luz de caseta (diálogo de diagnóstico LDR). */
    suspend fun forceRestartLights(): Result<Boolean> {
        api.setLights(ip, false)
        delay(500L)
        val result = api.setLights(ip, true)
        ldrAcknowledged = false
        poll()
        return result
    }

    /** El operador marca el incidente LDR como revisado (se vuelve a alertar si reaparece). */
    fun resolveLdrIncident() {
        scope.launch {
            alertDao.resolveAllAlertsOfType("LDR_LIGHT")
            ldrAcknowledged = true
            _systemState.update {
                it.copy(hasLdrAlert = false, hasAlert = it.hasBarrierImpact || it.irFault)
            }
        }
    }

    /**
     * Prueba de la alarma de impacto: el Arduino la dispara como si el SW-200D
     * hubiera detectado un golpe (semáforo rojo parpadeante, buzzer, barrera bloqueada).
     */
    suspend fun testImpactAlarm(): Result<Boolean> {
        val result = api.testAlarm(ip)
        if (result.isSuccess) peajeController.activarProtocoloAlarma()
        poll()
        return result
    }

    /**
     * Desbloquea la barrera tras un impacto (equivale a mantener 3 s el pulsador de la caseta).
     */
    suspend fun calibrateAndUnlockBarrier(): Result<Boolean> {
        val result = api.resetAlarm(ip)
        if (result.isSuccess) peajeController.setup()
        poll()
        return result
    }

    companion object {
        private const val PREFS = "iot_prefs"
        private const val KEY_IP = "arduino_ip"
        const val DEFAULT_IP = "192.168.43.100"
        private const val POLL_MS = 1000L

        @Volatile
        private var INSTANCE: IotManager? = null

        fun getInstance(context: Context): IotManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: IotManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
