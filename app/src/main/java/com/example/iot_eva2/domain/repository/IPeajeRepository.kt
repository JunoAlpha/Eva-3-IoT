package com.example.iot_eva2.domain.repository

import com.example.iot_eva2.domain.model.ComandoApertura
import com.example.iot_eva2.domain.model.RegistroAuditoria
import com.example.iot_eva2.domain.model.RegistroCruce
import com.example.iot_eva2.domain.model.Telemetria
import kotlinx.coroutines.flow.Flow

interface IPeajeRepository {
    fun observarTelemetria(): Flow<Telemetria>
    fun enviarComandoApertura(cmd: ComandoApertura): Flow<Result<Boolean>>
    fun registrarCruce(cruce: RegistroCruce): Flow<Result<Boolean>>
    fun obtenerBitacoraAuditoria(): Flow<List<RegistroAuditoria>>
}
