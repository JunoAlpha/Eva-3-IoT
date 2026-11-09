package com.example.iot_eva2.domain.repository

import com.example.iot_eva2.domain.model.ComandoApertura
import com.example.iot_eva2.domain.model.RegistroAuditoria
import com.example.iot_eva2.domain.model.Telemetria
import com.example.iot_eva2.domain.model.TransaccionCobro
import kotlinx.coroutines.flow.Flow

interface IPeajeRepository {
    fun observarTelemetria(): Flow<Telemetria>
    fun enviarComandoApertura(cmd: ComandoApertura): Flow<Result<Boolean>>
    fun registrarCobro(transaccion: TransaccionCobro): Flow<Result<Boolean>>
    fun obtenerBitacoraAuditoria(): Flow<List<RegistroAuditoria>>
}
