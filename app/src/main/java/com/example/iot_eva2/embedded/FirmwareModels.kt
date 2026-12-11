package com.example.iot_eva2.embedded

enum class FsmState {
    REPOSO,
    VEHICULO_DETECTADO,
    ESPERANDO_PAGO,
    PASO_AUTORIZADO,
    ALERTA_CHOQUE
}

interface ISensor {
    fun leer(): Any
    fun calibrar()
}

interface IActuator {
    fun activar()
    fun desactivar()
    fun getEstado(): Boolean
}

/**
 * Emisor infrarrojo HW-489 (parte 1 de la barrera IR).
 */
class HW489Emitter(val pin: Int = 2) : ISensor {
    private var activo: Boolean = true
    override fun leer(): Boolean = activo
    override fun calibrar() { activo = true }
}

/**
 * Receptor infrarrojo HW-490 (parte 2 de la barrera IR).
 * Retorna true cuando el haz llega sin obstrucción; false cuando un vehículo está al medio.
 */
class HW490Receiver(val pin: Int = 3) : ISensor {
    var hazRecibido: Boolean = false
    override fun leer(): Boolean = hazRecibido
    override fun calibrar() { hazRecibido = true }
}

/**
 * Par infrarrojo HW-489 + HW-490: detecta vehículo cuando está al medio interrumpiendo el haz.
 */
class IRBarrierPair(
    val emitter: HW489Emitter = HW489Emitter(),
    val receiver: HW490Receiver = HW490Receiver()
) {
    fun vehiculoEnMedio(): Boolean = emitter.leer() && !receiver.leer()
}

class TTP223TouchSensor(val pin: Int = 4) : ISensor {
    override fun leer(): Boolean = false
    override fun calibrar() {}
}

class SW420VibrationSensor(val pin: Int = 7) : ISensor {
    override fun leer(): Boolean = false
    override fun calibrar() {}
}

class LdrSensor(val pinAnalogico: Int = 0) : ISensor {
    override fun leer(): Float = 85.0f
    override fun calibrar() {}
}

class SG90ServoBarrier(val pinPwm: Int = 9) : IActuator {
    private var abierto: Boolean = false
    override fun activar() { abierto = true }
    override fun desactivar() { abierto = false }
    override fun getEstado(): Boolean = abierto
}

class KeyesTrafficLight(val pinRojo: Int = 5, val pinVerde: Int = 6) : IActuator {
    private var verde: Boolean = false
    override fun activar() { verde = true }
    override fun desactivar() { verde = false }
    override fun getEstado(): Boolean = verde
}

class Lcd16x2I2C(val i2cAddress: String = "0x27") {
    fun mostrarMensaje(linea1: String, linea2: String) {}
}

class MatrixLed12x8 {
    fun mostrarIcono(icono: String) {}
}

class Esp32NetworkBridge(val ssid: String = "Peaje_AP", val pass: String = "Peaje2026*") {
    fun iniciarAP() {}
}

class PeajeController {
    var currentState: FsmState = FsmState.REPOSO
    var contadorAutos: Int = 403
    var tiempoApertura: Long = 0L
    var tiempoTelemetria: Long = 0L
    var alarmaActiva: Boolean = false

    fun setup() {
        currentState = FsmState.REPOSO
        contadorAutos = 403
        alarmaActiva = false
    }

    fun loop() {
        procesarTransicion()
    }

    fun procesarTransicion() {
        when (currentState) {
            FsmState.REPOSO -> {}
            FsmState.VEHICULO_DETECTADO -> currentState = FsmState.ESPERANDO_PAGO
            FsmState.ESPERANDO_PAGO -> {}
            FsmState.PASO_AUTORIZADO -> {}
            FsmState.ALERTA_CHOQUE -> activarProtocoloAlarma()
        }
    }

    fun abrirPluma() {
        currentState = FsmState.PASO_AUTORIZADO
        tiempoApertura = System.currentTimeMillis()
    }

    fun cerrarPluma() {
        currentState = FsmState.REPOSO
    }

    fun activarProtocoloAlarma() {
        alarmaActiva = true
        currentState = FsmState.ALERTA_CHOQUE
    }
}
