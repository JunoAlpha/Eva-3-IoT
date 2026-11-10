package com.example.iot_eva2

import com.example.iot_eva2.embedded.ActiveBuzzer
import com.example.iot_eva2.embedded.CabinFan
import com.example.iot_eva2.embedded.Esp32NetworkBridge
import com.example.iot_eva2.embedded.FsmState
import com.example.iot_eva2.embedded.KeyesTrafficLight
import com.example.iot_eva2.embedded.Lcd16x2I2C
import com.example.iot_eva2.embedded.LdrSensor
import com.example.iot_eva2.embedded.MatrixLed12x8
import com.example.iot_eva2.embedded.PeajeController
import com.example.iot_eva2.embedded.SG90ServoBarrier
import com.example.iot_eva2.embedded.SW420VibrationSensor
import com.example.iot_eva2.embedded.TCRT5000Sensor
import com.example.iot_eva2.embedded.TTP223TouchSensor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FirmwareAndFsmTest {

    private lateinit var controller: PeajeController

    @Before
    fun setup() {
        controller = PeajeController()
        controller.setup()
    }

    @Test
    fun testInitialFsmStateIsReposo() {
        assertEquals(FsmState.REPOSO, controller.currentState)
        assertEquals(403, controller.contadorAutos)
        assertFalse("Alarma no debe estar activa inicialmente", controller.alarmaActiva)
    }

    @Test
    fun testFsmVehicleDetectionTransition() {
        // Vehculo detectado en pista (TCRT5000)
        controller.currentState = FsmState.VEHICULO_DETECTADO
        controller.procesarTransicion()
        assertEquals(FsmState.ESPERANDO_PAGO, controller.currentState)
    }

    @Test
    fun testFsmBarrierOpenFlow() {
        controller.abrirPluma()
        assertEquals(FsmState.PASO_AUTORIZADO, controller.currentState)
        assertTrue(controller.tiempoApertura > 0)
    }

    @Test
    fun testFsmBarrierCloseFlow() {
        controller.abrirPluma()
        assertEquals(FsmState.PASO_AUTORIZADO, controller.currentState)

        controller.cerrarPluma()
        assertEquals(FsmState.REPOSO, controller.currentState)
    }

    @Test
    fun testFsmCollisionAlarmProtocol() {
        // Sensor de vibracin/impacto SW-420 detecta impacto fsico
        controller.activarProtocoloAlarma()
        assertEquals(FsmState.ALERTA_CHOQUE, controller.currentState)
        assertTrue("La bandera de alarma debe encenderse", controller.alarmaActiva)

        // Loop en estado de alarma debe mantener el protocolo
        controller.loop()
        assertTrue(controller.alarmaActiva)
        assertEquals(FsmState.ALERTA_CHOQUE, controller.currentState)
    }

    @Test
    fun testFsmResetRestoresNormalState() {
        controller.activarProtocoloAlarma()
        assertTrue(controller.alarmaActiva)

        controller.setup()
        assertEquals(FsmState.REPOSO, controller.currentState)
        assertFalse(controller.alarmaActiva)
    }

    @Test
    fun testSensorsReading() {
        val irSensor = TCRT5000Sensor(pin = 2)
        assertEquals(2, irSensor.pin)
        assertTrue(irSensor.leer() as Boolean)

        val touchSensor = TTP223TouchSensor(pin = 4)
        assertEquals(4, touchSensor.pin)
        assertFalse(touchSensor.leer() as Boolean)

        val vibSensor = SW420VibrationSensor(pin = 7)
        assertEquals(7, vibSensor.pin)
        assertFalse(vibSensor.leer() as Boolean)

        val ldr = LdrSensor(pinAnalogico = 0)
        assertEquals(0, ldr.pinAnalogico)
        assertEquals(85.0f, ldr.leer() as Float, 0.01f)
    }

    @Test
    fun testActuatorsOperation() {
        val servo = SG90ServoBarrier(pinPwm = 9)
        assertEquals(9, servo.pinPwm)
        assertFalse(servo.getEstado())
        servo.activar()
        assertTrue(servo.getEstado())
        servo.desactivar()
        assertFalse(servo.getEstado())

        val semaforo = KeyesTrafficLight(pinRojo = 5, pinVerde = 6)
        assertEquals(5, semaforo.pinRojo)
        assertEquals(6, semaforo.pinVerde)
        assertFalse(semaforo.getEstado())
        semaforo.activar()
        assertTrue(semaforo.getEstado())
        semaforo.desactivar()
        assertFalse(semaforo.getEstado())

        val buzzer = ActiveBuzzer(pin = 8)
        assertFalse(buzzer.getEstado())
        buzzer.activar()
        assertTrue(buzzer.getEstado())
        buzzer.desactivar()
        assertFalse(buzzer.getEstado())

        val ventilador = CabinFan(pinRele = 10)
        assertFalse(ventilador.getEstado())
        ventilador.activar()
        assertTrue(ventilador.getEstado())
        ventilador.desactivar()
        assertFalse(ventilador.getEstado())
    }

    @Test
    fun testPeripheralInterfacesInitialization() {
        val lcd = Lcd16x2I2C("0x27")
        assertEquals("0x27", lcd.i2cAddress)
        lcd.mostrarMensaje("PEAJE", "PASO OK")

        val matrix = MatrixLed12x8()
        matrix.mostrarIcono("FLECHA_VERDE")

        val esp32Bridge = Esp32NetworkBridge(ssid = "Peaje_AP_Caseta", pass = "SecurePass2026")
        assertEquals("Peaje_AP_Caseta", esp32Bridge.ssid)
        assertEquals("SecurePass2026", esp32Bridge.pass)
        esp32Bridge.iniciarAP()
    }
}
