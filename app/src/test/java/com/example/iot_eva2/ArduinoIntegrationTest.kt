package com.example.iot_eva2

import com.example.iot_eva2.data.iot.ArduinoTelemetry
import com.example.iot_eva2.data.iot.IotManager
import com.example.iot_eva2.data.iot.TollSystemState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArduinoIntegrationTest {

    @Test
    fun testIotManagerDefaultIpMatchesApMode() {
        assertEquals("192.168.43.100", IotManager.DEFAULT_IP)
    }

    @Test
    fun testTollSystemStateDefaults() {
        val state = TollSystemState()
        assertEquals(0, state.barrierAngle)
        assertEquals("RED", state.semaphore)
        assertFalse(state.irDetected)
        assertFalse(state.irFault)
        assertTrue(state.lightsOn)
        assertEquals(0, state.ldrPercent)
        assertFalse(state.hasAlert)
        assertFalse(state.hasLdrAlert)
        assertFalse(state.hasBarrierImpact)
        assertFalse(state.maintenance)
        assertEquals(0, state.manualOpens)
        assertFalse(state.isAutoClosing)
        assertFalse(state.connected)
        assertEquals("", state.arduinoIp)
        assertEquals(0, state.vehicleCount)
        assertEquals("REPOSO", state.fsmState)
        assertNull(state.lastError)
    }

    @Test
    fun testArduinoTelemetryModelValues() {
        val telemetry = ArduinoTelemetry(
            irDetected = true,
            irFault = false,
            ldrPercent = 78,
            ldrFault = false,
            barrierDeg = 90,
            lightOn = true,
            vehicles = 14,
            state = "PASO_AUTORIZADO",
            impact = false,
            maintenance = false,
            semaphore = "GREEN",
            manualOpens = 2
        )

        assertTrue(telemetry.irDetected)
        assertFalse(telemetry.irFault)
        assertEquals(78, telemetry.ldrPercent)
        assertFalse(telemetry.ldrFault)
        assertEquals(90, telemetry.barrierDeg)
        assertTrue(telemetry.lightOn)
        assertEquals(14, telemetry.vehicles)
        assertEquals("PASO_AUTORIZADO", telemetry.state)
        assertFalse(telemetry.impact)
        assertFalse(telemetry.maintenance)
        assertEquals("GREEN", telemetry.semaphore)
        assertEquals(2, telemetry.manualOpens)
    }
}
