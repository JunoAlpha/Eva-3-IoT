package com.example.iot_eva2

import com.example.iot_eva2.domain.model.*
import com.example.iot_eva2.embedded.*
import org.junit.Test
import org.junit.Assert.*

class QuickSanityTest {
    @Test
    fun testDomainUserRbac() {
        val admin = Administrador("1", "12.345.678-9", "Admin", "admin@peaje.cl")
        val operador = Operador("2", "98.765.432-1", "Operador", "op@peaje.cl")

        assertTrue(admin.tieneAccesoRemoto())
        assertFalse(operador.tieneAccesoRemoto())
        assertEquals(RolUsuario.ADMINISTRADOR, admin.rol)
        assertEquals(RolUsuario.OPERADOR, operador.rol)
        assertEquals(RolUsuario.ADMINISTRADOR, admin.getRol())
        assertEquals(RolUsuario.OPERADOR, operador.getRol())
    }

    @Test
    fun testFsmTransitions() {
        val controller = PeajeController()
        controller.setup()
        assertEquals(FsmState.REPOSO, controller.currentState)

        controller.currentState = FsmState.VEHICULO_DETECTADO
        controller.procesarTransicion()
        assertEquals(FsmState.ESPERANDO_PAGO, controller.currentState)

        controller.abrirPluma()
        assertEquals(FsmState.PASO_AUTORIZADO, controller.currentState)

        controller.activarProtocoloAlarma()
        assertEquals(FsmState.ALERTA_CHOQUE, controller.currentState)
        assertTrue(controller.alarmaActiva)
    }
}
