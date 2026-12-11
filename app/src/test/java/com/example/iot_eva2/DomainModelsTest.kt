package com.example.iot_eva2

import com.example.iot_eva2.domain.model.Administrador
import com.example.iot_eva2.domain.model.ComandoApertura
import com.example.iot_eva2.domain.model.EstadoBarrera
import com.example.iot_eva2.domain.model.Operador
import com.example.iot_eva2.domain.model.RegistroAuditoria
import com.example.iot_eva2.domain.model.RegistroCruce
import com.example.iot_eva2.domain.model.RolUsuario
import com.example.iot_eva2.domain.model.Telemetria
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class DomainModelsTest {

    @Test
    fun testRbacOperadorAccessRestrictions() {
        val operador = Operador(
            uid = "op-101",
            rut = "18.123.456-7",
            nombre = "Juan Prez",
            email = "juan.perez@peaje.cl",
            turnoId = "TURNO-NOCHE",
            casetaAsignada = 2
        )

        assertEquals("op-101", operador.getUid())
        assertEquals(RolUsuario.OPERADOR, operador.getRol())
        assertEquals("TURNO-NOCHE", operador.turnoId)
        assertEquals(2, operador.casetaAsignada)
        assertFalse("El Operador NO debe tener permisos de acceso remoto", operador.tieneAccesoRemoto())
    }

    @Test
    fun testRbacAdministradorPrivileges() {
        val admin = Administrador(
            uid = "adm-201",
            rut = "15.987.654-3",
            nombre = "Cristbal Ruiz",
            email = "cristobal.ruiz@peaje.cl",
            totpSecretHash = "SECRET_HASH_MFA",
            nivelAseguramiento = "AAL2"
        )

        assertEquals("adm-201", admin.getUid())
        assertEquals(RolUsuario.ADMINISTRADOR, admin.getRol())
        assertTrue("El Administrador DEBE tener permisos de acceso remoto", admin.tieneAccesoRemoto())
        assertTrue("La sesin MFA debe ser validada", admin.validarSesionMfa())
        assertEquals("AAL2", admin.nivelAseguramiento)
    }

    @Test
    fun testComandoAperturaFreshCommandIsValid() {
        val cmd = ComandoApertura(
            autorId = "adm-201",
            timestampUtc = System.currentTimeMillis()
        )

        assertTrue("Un comando reciente con autor vlido debe ser vlido", cmd.esValido())
        assertNotNull(cmd.comandoId)
        assertNotNull(cmd.nonce)
    }

    @Test
    fun testComandoAperturaReplayAttackExpiredRejected() {
        // Comando emitido hace 6 minutos (lmite 5 minutos / 300_000 ms)
        val sixMinutesAgo = System.currentTimeMillis() - 360_000L
        val expiredCmd = ComandoApertura(
            autorId = "adm-201",
            timestampUtc = sixMinutesAgo
        )

        assertFalse("Un comando expirado debe ser rechazado por proteccin anti-replay", expiredCmd.esValido())
    }

    @Test
    fun testComandoAperturaEmptyAuthorRejected() {
        val invalidCmd = ComandoApertura(
            autorId = "   ",
            timestampUtc = System.currentTimeMillis()
        )

        assertFalse("Un comando con autor vaco debe ser rechazado", invalidCmd.esValido())
    }

    @Test
    fun testTelemetriaAlarmaActivaPorImpacto() {
        val normalState = Telemetria(
            impactoDetectado = false,
            estadoBarrera = EstadoBarrera.CERRADA_0_DEG
        )
        assertFalse(normalState.isAlarmaActiva())

        val impactState = Telemetria(
            impactoDetectado = true,
            estadoBarrera = EstadoBarrera.TRANSICION_45_DEG
        )
        assertTrue("Si se detecta impacto, la alarma debe activarse", impactState.isAlarmaActiva())
    }

    @Test
    fun testTelemetriaAlarmaActivaPorBarreraBloqueada() {
        val blockedState = Telemetria(
            impactoDetectado = false,
            estadoBarrera = EstadoBarrera.BLOQUEADA_COLISION
        )
        assertTrue("Si la barrera est bloqueada por colisin, la alarma debe activarse", blockedState.isAlarmaActiva())
    }

    @Test
    fun testRegistroCruceSinCobrosReales() {
        val cruce = RegistroCruce(
            cruceId = "CRUCE-403",
            timestamp = 1700000000000L,
            metodoAutorizacion = "PULSADOR_TTP223",
            vehiculoDetectadoIr = true,
            operadorId = "op-101",
            estado = "Completado"
        )

        val comprobante = cruce.emitirComprobante()
        assertTrue(comprobante.contains("CRUCE-403"))
        assertTrue(comprobante.contains("PULSADOR_TTP223"))
        assertTrue(comprobante.contains("Completado"))
    }

    @Test
    fun testRegistroAuditoriaHashIntegrity() {
        val logId = UUID.randomUUID().toString()
        val audit = RegistroAuditoria(
            logId = logId,
            timestamp = System.currentTimeMillis(),
            usuarioId = "adm-201",
            accion = "APERTURA_EMERGENCIA",
            endpoint = "/api/v1/barrier/open",
            ipOrigen = "192.168.4.1",
            payloadHash = "nonce-hash-xyz"
        )

        assertEquals(logId, audit.logId)
        assertEquals("adm-201", audit.usuarioId)
        assertEquals("APERTURA_EMERGENCIA", audit.accion)
        assertEquals("nonce-hash-xyz", audit.payloadHash)
    }
}
