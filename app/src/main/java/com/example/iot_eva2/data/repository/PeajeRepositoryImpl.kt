package com.example.iot_eva2.data.repository

import com.example.iot_eva2.data.firebase.FirebaseDatabase
import com.example.iot_eva2.data.firebase.FirebaseFirestore
import com.example.iot_eva2.data.firebase.MqttManager
import com.example.iot_eva2.data.iot.MockIotManager
import com.example.iot_eva2.domain.model.ComandoApertura
import com.example.iot_eva2.domain.model.EstadoBarrera
import com.example.iot_eva2.domain.model.RegistroAuditoria
import com.example.iot_eva2.domain.model.Telemetria
import com.example.iot_eva2.domain.model.TransaccionCobro
import com.example.iot_eva2.domain.repository.IPeajeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class PeajeRepositoryImpl(
    private val iotManager: MockIotManager,
    private val firestoreDb: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val realtimeDb: FirebaseDatabase = FirebaseDatabase.getInstance(),
    private val mqttManager: MqttManager = MqttManager()
) : IPeajeRepository {

    init {
        mqttManager.connect()
        mqttManager.subscribeTopic("peaje/telemetria")
    }

    override fun observarTelemetria(): Flow<Telemetria> {
        return iotManager.systemState.map { state ->
            val estadoBarrera = when {
                state.hasBarrierImpact -> EstadoBarrera.BLOQUEADA_COLISION
                state.barrierAngle >= 90 -> EstadoBarrera.ABIERTA_90_DEG
                state.barrierAngle > 0 -> EstadoBarrera.TRANSICION_45_DEG
                else -> EstadoBarrera.CERRADA_0_DEG
            }

            val telemetria = Telemetria(
                timestamp = System.currentTimeMillis(),
                vehiculosContados = 403,
                autoEnPista = state.irDetected,
                estadoBarrera = estadoBarrera,
                impactoDetectado = state.hasBarrierImpact,
                luxAmbiente = state.ldrPercent.toFloat(),
                ventiladorActivo = state.lightsOn
            )
            // Sincronizar en Firebase Realtime Database
            realtimeDb.getReference("caseta/telemetria").setValue(telemetria)
            telemetria
        }
    }

    override fun enviarComandoApertura(cmd: ComandoApertura): Flow<Result<Boolean>> = flow {
        if (!cmd.esValido()) {
            emit(Result.failure(IllegalArgumentException("Comando de apertura inválido o expirado")))
            return@flow
        }
        mqttManager.publishMessage("peaje/comando", "OPEN:${cmd.comandoId}")
        iotManager.triggerEmergencyBarrierOpen()

        // Registro de auditoría en Cloud Firestore
        val auditLog = RegistroAuditoria(
            logId = UUID.randomUUID().toString(),
            timestamp = System.currentTimeMillis(),
            usuarioId = cmd.autorId,
            accion = "APERTURA_EMERGENCIA",
            endpoint = "/api/v1/barrier/open",
            ipOrigen = "192.168.4.1",
            payloadHash = cmd.nonce
        )
        firestoreDb.collection("auditoria").add(auditLog)
        emit(Result.success(true))
    }

    override fun registrarCobro(transaccion: TransaccionCobro): Flow<Result<Boolean>> = flow {
        mqttManager.publishMessage("peaje/cobro", transaccion.emitirRecibo())
        emit(Result.success(true))
    }

    override fun obtenerBitacoraAuditoria(): Flow<List<RegistroAuditoria>> = flow {
        emit(firestoreDb.collection("auditoria").get())
    }
}
