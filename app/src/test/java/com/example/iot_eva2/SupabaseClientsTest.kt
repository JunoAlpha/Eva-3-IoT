package com.example.iot_eva2

import com.example.iot_eva2.data.supabase.MqttManager
import com.example.iot_eva2.data.supabase.SupabaseAuditClient
import com.example.iot_eva2.data.supabase.SupabaseAuth
import com.example.iot_eva2.data.supabase.SupabaseDatabase
import com.example.iot_eva2.domain.model.EstadoBarrera
import com.example.iot_eva2.domain.model.RegistroAuditoria
import com.example.iot_eva2.domain.model.Telemetria
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class SupabaseClientsTest {

    @Test
    fun testSupabaseAuthLifecycle() {
        val auth = SupabaseAuth.getInstance()
        assertNotNull(auth.getCurrentUserUid())

        val signedIn = auth.signInWithToken("custom_jwt_123")
        assertTrue(signedIn)
        assertNotNull(auth.getCurrentUserUid())

        auth.signOut()
        assertNull(auth.getCurrentUserUid())
    }

    @Test
    fun testSupabaseAuditLogsTable() {
        val auditClient = SupabaseAuditClient.getInstance()
        val auditTable = auditClient.table("audit_logs")

        val initialCount = auditTable.selectAll().size

        val record = RegistroAuditoria(
            logId = UUID.randomUUID().toString(),
            timestamp = System.currentTimeMillis(),
            usuarioId = "admin-valdivia",
            accion = "CALIBRAR_BARRERA",
            endpoint = "/functions/v1/dispatch-barrier-command",
            ipOrigen = "10.0.0.1",
            payloadHash = "hash123"
        )
        auditTable.insert(record)

        val updatedList = auditTable.selectAll()
        assertEquals(initialCount + 1, updatedList.size)
        assertTrue(updatedList.any { it.accion == "CALIBRAR_BARRERA" && it.usuarioId == "admin-valdivia" })
    }

    @Test
    fun testSupabaseDatabaseTelemetriaSync() {
        val db = SupabaseDatabase.getInstance()
        val channel = db.getReference("caseta/telemetria")

        val telemetria = Telemetria(
            timestamp = 1700000000000L,
            vehiculosContados = 405,
            autoEnPista = true,
            emisorHw489Activo = true,
            receptorHw490HazRecibido = false,
            vehiculoEnMedio = true,
            estadoBarrera = EstadoBarrera.ABIERTA_90_DEG,
            impactoDetectado = false,
            luxAmbiente = 92.5f
        )

        channel.setValue(telemetria)
        assertNotNull(channel)
    }

    @Test
    fun testMqttManagerProtocol() {
        val mqtt = MqttManager(brokerUri = "ssl://broker.hivemq.com:8883")
        assertEquals("ssl://broker.hivemq.com:8883", mqtt.brokerUri)

        assertTrue(mqtt.connect())
        assertTrue(mqtt.subscribeTopic("peaje/telemetria"))
        assertTrue(mqtt.publishMessage("peaje/comando", "OPEN:test-uuid"))
    }
}
