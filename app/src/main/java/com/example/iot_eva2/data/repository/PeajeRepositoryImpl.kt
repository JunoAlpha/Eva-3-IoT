package com.example.iot_eva2.data.repository

import com.example.iot_eva2.data.supabase.MqttManager
import com.example.iot_eva2.data.supabase.SupabaseAuditClient
import com.example.iot_eva2.data.supabase.SupabaseDatabase
import com.example.iot_eva2.data.iot.IotManager
import com.example.iot_eva2.domain.model.ComandoApertura
import com.example.iot_eva2.domain.model.EstadoBarrera
import com.example.iot_eva2.domain.model.RegistroAuditoria
import com.example.iot_eva2.domain.model.RegistroCruce
import com.example.iot_eva2.domain.model.Telemetria
import com.example.iot_eva2.domain.repository.IPeajeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class PeajeRepositoryImpl(
    private val iotManager: IotManager,
    private val auditClient: SupabaseAuditClient = SupabaseAuditClient.getInstance(),
    private val realtimeDb: SupabaseDatabase = SupabaseDatabase.getInstance(),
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
                vehiculosContados = state.vehicleCount,
                autoEnPista = state.irDetected,
                emisorHw489Activo = !state.irFault,
                receptorHw490HazRecibido = !state.irDetected,
                vehiculoEnMedio = state.irDetected,
                estadoBarrera = estadoBarrera,
                impactoDetectado = state.hasBarrierImpact,
                luxAmbiente = state.ldrPercent.toFloat()
            )
            // Sincronizar en Supabase Realtime / Edge Function
            realtimeDb.getReference("caseta/telemetria").setValue(telemetria)
            telemetria
        }
    }

    override fun enviarComandoApertura(cmd: ComandoApertura): Flow<Result<Boolean>> = flow {
        if (!cmd.esValido()) {
            emit(Result.failure(IllegalArgumentException("Comando de apertura inválido o expirado")))
            return@flow
        }
        val resultado = iotManager.openBarrier()
        if (resultado.isFailure) {
            emit(Result.failure(resultado.exceptionOrNull() ?: Exception("Arduino no respondió")))
            return@flow
        }
        mqttManager.publishMessage("peaje/comando", "OPEN:${cmd.comandoId}")
        realtimeDb.dispatchBarrierCommand(
            casetaId = "caseta-valdivia-01",
            commandId = cmd.comandoId.toString(),
            tipo = "OPEN_BARRIER",
            nonce = cmd.nonce,
            timestampUtc = cmd.timestampUtc
        )

        // Registro de auditoría en Supabase (audit_logs)
        val auditLog = RegistroAuditoria(
            logId = UUID.randomUUID().toString(),
            timestamp = System.currentTimeMillis(),
            usuarioId = cmd.autorId,
            accion = "APERTURA_BARRERA_IR",
            endpoint = "/functions/v1/dispatch-barrier-command",
            ipOrigen = iotManager.systemState.value.arduinoIp.ifBlank { "192.168.4.1" },
            payloadHash = cmd.nonce
        )
        auditClient.table("audit_logs").insert(auditLog)
        emit(Result.success(true))
    }

    override fun registrarCruce(cruce: RegistroCruce): Flow<Result<Boolean>> = flow {
        mqttManager.publishMessage("peaje/cruce", cruce.emitirComprobante())
        emit(Result.success(true))
    }

    override fun obtenerBitacoraAuditoria(): Flow<List<RegistroAuditoria>> = flow {
        emit(auditClient.table("audit_logs").selectAll())
    }
}
