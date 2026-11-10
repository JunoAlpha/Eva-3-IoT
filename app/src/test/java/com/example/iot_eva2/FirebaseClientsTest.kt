package com.example.iot_eva2

import com.example.iot_eva2.data.firebase.FirebaseAuth
import com.example.iot_eva2.data.firebase.FirebaseDatabase
import com.example.iot_eva2.data.firebase.FirebaseFirestore
import com.example.iot_eva2.data.firebase.MqttManager
import com.example.iot_eva2.domain.model.EstadoBarrera
import com.example.iot_eva2.domain.model.RegistroAuditoria
import com.example.iot_eva2.domain.model.Telemetria
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class FirebaseClientsTest {

    @Test
    fun testFirebaseAuthLifecycle() {
        val auth = FirebaseAuth.getInstance()
        assertNotNull(auth.getCurrentUserUid())

        val signedIn = auth.signInWithCustomToken("custom_token_123")
        assertTrue(signedIn)
        assertNotNull(auth.getCurrentUserUid())

        auth.signOut()
        assertNull(auth.getCurrentUserUid())
    }

    @Test
    fun testFirebaseFirestoreAuditCollection() {
        val firestore = FirebaseFirestore.getInstance()
        val auditCollection = firestore.collection("auditoria")

        val initialCount = auditCollection.get().size

        val record = RegistroAuditoria(
            logId = UUID.randomUUID().toString(),
            timestamp = System.currentTimeMillis(),
            usuarioId = "admin-valdivia",
            accion = "CALIBRAR_BARRERA",
            endpoint = "/api/v1/barrier/calibrate",
            ipOrigen = "10.0.0.1",
            payloadHash = "hash123"
        )
        auditCollection.add(record)

        val updatedList = auditCollection.get()
        assertEquals(initialCount + 1, updatedList.size)
        assertTrue(updatedList.any { it.accion == "CALIBRAR_BARRERA" && it.usuarioId == "admin-valdivia" })
    }

    @Test
    fun testFirebaseDatabaseTelemetriaSync() {
        val db = FirebaseDatabase.getInstance()
        val ref = db.getReference("caseta/telemetria")

        val telemetria = Telemetria(
            timestamp = 1700000000000L,
            vehiculosContados = 405,
            autoEnPista = true,
            estadoBarrera = EstadoBarrera.ABIERTA_90_DEG,
            impactoDetectado = false,
            luxAmbiente = 92.5f,
            ventiladorActivo = true
        )

        ref.setValue(telemetria)
        assertNotNull(ref)
    }

    @Test
    fun testMqttManagerProtocol() {
        val mqtt = MqttManager(brokerUri = "ssl://broker.hivemq.com:8883")
        assertEquals("ssl://broker.hivemq.com:8883", mqtt.brokerUri)

        val connected = mqtt.connect()
        assertTrue(connected)

        val subscribed = mqtt.subscribeTopic("peaje/telemetria")
        assertTrue(subscribed)

        val published = mqtt.publishMessage("peaje/comando", "OPEN:test-uuid")
        assertTrue(published)
    }
}
