package com.example.iot_eva2.domain.model

import java.util.UUID

enum class RolUsuario {
    OPERADOR,
    ADMINISTRADOR
}

enum class EstadoBarrera {
    CERRADA_0_DEG,
    TRANSICION_45_DEG,
    ABIERTA_90_DEG,
    BLOQUEADA_COLISION
}

open class Usuario(
    open val uid: String,
    open val rut: String,
    open val nombre: String,
    open val email: String,
    open val rol: RolUsuario
) {
    @JvmName("fetchUid")
    fun getUid(): String = uid

    @JvmName("fetchRol")
    fun getRol(): RolUsuario = rol

    open fun tieneAccesoRemoto(): Boolean = false
}

class Operador(
    uid: String,
    rut: String,
    nombre: String,
    email: String,
    val turnoId: String = "TURNO-01",
    val casetaAsignada: Int = 1
) : Usuario(uid, rut, nombre, email, RolUsuario.OPERADOR) {
    override fun tieneAccesoRemoto(): Boolean = false
}

class Administrador(
    uid: String,
    rut: String,
    nombre: String,
    email: String,
    val totpSecretHash: String = "",
    val nivelAseguramiento: String = "AAL2"
) : Usuario(uid, rut, nombre, email, RolUsuario.ADMINISTRADOR) {
    override fun tieneAccesoRemoto(): Boolean = true
    fun validarSesionMfa(): Boolean = true
}

data class Telemetria(
    val timestamp: Long = System.currentTimeMillis(),
    val vehiculosContados: Int = 0,
    val autoEnPista: Boolean = false,
    val emisorHw489Activo: Boolean = true,
    val receptorHw490HazRecibido: Boolean = !autoEnPista,
    val vehiculoEnMedio: Boolean = emisorHw489Activo && !receptorHw490HazRecibido,
    val estadoBarrera: EstadoBarrera = EstadoBarrera.CERRADA_0_DEG,
    val impactoDetectado: Boolean = false,
    val luxAmbiente: Float = 85f
) {
    fun isAlarmaActiva(): Boolean = impactoDetectado || estadoBarrera == EstadoBarrera.BLOQUEADA_COLISION
}

/**
 * Registro de cruce vehicular sin cobros monetarios reales.
 */
data class RegistroCruce(
    val cruceId: String,
    val timestamp: Long,
    val metodoAutorizacion: String,
    val vehiculoDetectadoIr: Boolean,
    val operadorId: String,
    val estado: String
) {
    fun emitirComprobante(): String =
        "Cruce: $cruceId | Método: $metodoAutorizacion | IR: $vehiculoDetectadoIr ($estado)"
}

data class RegistroAuditoria(
    val logId: String,
    val timestamp: Long,
    val usuarioId: String,
    val accion: String,
    val endpoint: String,
    val ipOrigen: String,
    val payloadHash: String
)

data class ComandoApertura(
    val comandoId: UUID = UUID.randomUUID(),
    val timestampUtc: Long = System.currentTimeMillis(),
    val autorId: String,
    val nonce: String = UUID.randomUUID().toString(),
    val payloadSignature: String = ""
) {
    fun esValido(): Boolean =
        autorId.isNotBlank() && kotlin.math.abs(System.currentTimeMillis() - timestampUtc) <= 5000L
}
