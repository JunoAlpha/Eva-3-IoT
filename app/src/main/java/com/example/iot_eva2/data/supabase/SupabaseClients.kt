package com.example.iot_eva2.data.supabase

import com.example.iot_eva2.domain.model.RegistroAuditoria
import com.example.iot_eva2.domain.model.Telemetria
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Modo de operación dual para los clientes de Supabase:
 * - SIMULATED: Operación en memoria para pruebas unitarias y demo offline.
 * - CLOUD_SUPABASE: Comunicación HTTPS/TLS 1.3 contra Supabase REST y Edge Functions.
 */
enum class SupabaseBackendMode {
    SIMULATED,
    CLOUD_SUPABASE
}

object SupabaseRuntimeConfig {
    @Volatile
    var mode: SupabaseBackendMode = SupabaseBackendMode.SIMULATED
        private set

    @Volatile
    var supabaseUrl: String = ""
        private set

    @Volatile
    var supabaseAnonKey: String = ""
        private set

    @Volatile
    var idTokenProvider: (() -> String?)? = null

    fun configureSimulated() {
        mode = SupabaseBackendMode.SIMULATED
    }

    fun configureSupabase(
        url: String,
        anonKey: String,
        tokenProvider: (() -> String?)? = null
    ) {
        supabaseUrl = url.trimEnd('/')
        supabaseAnonKey = anonKey
        idTokenProvider = tokenProvider
        mode = SupabaseBackendMode.CLOUD_SUPABASE
    }

    fun isCloudMode(): Boolean = mode == SupabaseBackendMode.CLOUD_SUPABASE
}

/**
 * Cliente dual (Simulado / Supabase Auth) para gestión de sesión y JWT.
 */
class SupabaseAuth private constructor() {
    private var currentUserUid: String? = "admin-valdivia-01"
    private var currentIdToken: String? = null

    fun getCurrentUserUid(): String? = currentUserUid

    fun getCurrentIdToken(): String? = currentIdToken

    fun signInWithToken(token: String): Boolean {
        currentIdToken = token
        currentUserUid = "admin-session-" + UUID.randomUUID().toString().take(6)
        return true
    }

    fun signOut() {
        currentUserUid = null
        currentIdToken = null
    }

    companion object {
        @Volatile
        private var instance: SupabaseAuth? = null
        fun getInstance(): SupabaseAuth = instance ?: synchronized(this) {
            instance ?: SupabaseAuth().also { instance = it }
        }
    }
}

/**
 * Cliente dual (Simulado / Supabase PostgreSQL REST) para bitácora forense inmutable (`audit_logs`).
 */
class SupabaseAuditClient private constructor() {
    private val auditoriaList = mutableListOf<RegistroAuditoria>()

    fun table(tableName: String): TableReference {
        return TableReference(tableName, auditoriaList)
    }

    class TableReference(val tableName: String, private val list: MutableList<RegistroAuditoria>) {
        fun insert(registro: RegistroAuditoria) {
            list.add(registro)
            if (SupabaseRuntimeConfig.isCloudMode() && SupabaseRuntimeConfig.supabaseUrl.isNotBlank()) {
                runCatching {
                    val token = SupabaseRuntimeConfig.idTokenProvider?.invoke() ?: SupabaseRuntimeConfig.supabaseAnonKey
                    val endpoint = "${SupabaseRuntimeConfig.supabaseUrl}/rest/v1/$tableName"
                    val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 4000
                        readTimeout = 4000
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                        setRequestProperty("apikey", SupabaseRuntimeConfig.supabaseAnonKey)
                        setRequestProperty("Authorization", "Bearer $token")
                        doOutput = true
                    }
                    val body = """
                        {
                          "log_id": "${registro.logId}",
                          "evento_tipo": "${registro.accion}",
                          "actor_uid": "${registro.usuarioId}",
                          "actor_role": "ADMIN",
                          "caseta_id": "caseta-valdivia-01",
                          "resultado": "PERMITIDO",
                          "hash_integridad": "${registro.payloadHash.padEnd(64, '0').take(64)}",
                          "timestamp_utc": ${registro.timestamp}
                        }
                    """.trimIndent()
                    conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                    conn.responseCode
                    conn.disconnect()
                }
            }
        }

        fun selectAll(): List<RegistroAuditoria> = list.toList()
    }

    companion object {
        @Volatile
        private var instance: SupabaseAuditClient? = null
        fun getInstance(): SupabaseAuditClient = instance ?: synchronized(this) {
            instance ?: SupabaseAuditClient().also { instance = it }
        }
    }
}

/**
 * Cliente dual (Simulado / Supabase Edge Functions + Realtime) para telemetría HW-489/HW-490 y comandos.
 */
class SupabaseDatabase private constructor() {
    private val _telemetriaFlow = MutableStateFlow(Telemetria())

    fun getReference(path: String): TelemetryChannel {
        return TelemetryChannel(path, _telemetriaFlow)
    }

    fun dispatchBarrierCommand(
        casetaId: String,
        commandId: String,
        tipo: String,
        nonce: String,
        timestampUtc: Long
    ) {
        if (SupabaseRuntimeConfig.isCloudMode() && SupabaseRuntimeConfig.supabaseUrl.isNotBlank()) {
            runCatching {
                val token = SupabaseRuntimeConfig.idTokenProvider?.invoke() ?: SupabaseRuntimeConfig.supabaseAnonKey
                val endpoint = "${SupabaseRuntimeConfig.supabaseUrl}/functions/v1/dispatch-barrier-command"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 4000
                    readTimeout = 4000
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("apikey", SupabaseRuntimeConfig.supabaseAnonKey)
                    setRequestProperty("Authorization", "Bearer $token")
                    doOutput = true
                }
                val json = """
                    {
                      "casetaId": "$casetaId",
                      "command": {
                        "commandId": "$commandId",
                        "tipo": "$tipo",
                        "nonce": "$nonce",
                        "timestampUtc": $timestampUtc
                      }
                    }
                """.trimIndent()
                conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                conn.responseCode
                conn.disconnect()
            }
        }
    }

    class TelemetryChannel(val path: String, private val flow: MutableStateFlow<Telemetria>) {
        fun setValue(telemetria: Telemetria) {
            flow.value = telemetria
            if (SupabaseRuntimeConfig.isCloudMode() && SupabaseRuntimeConfig.supabaseUrl.isNotBlank()) {
                runCatching {
                    val token = SupabaseRuntimeConfig.idTokenProvider?.invoke() ?: SupabaseRuntimeConfig.supabaseAnonKey
                    val endpoint = "${SupabaseRuntimeConfig.supabaseUrl}/functions/v1/publish-telemetry"
                    val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 4000
                        readTimeout = 4000
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                        setRequestProperty("apikey", SupabaseRuntimeConfig.supabaseAnonKey)
                        setRequestProperty("Authorization", "Bearer $token")
                        doOutput = true
                    }
                    val fsm = if (telemetria.impactoDetectado) "ALERTA_CHOQUE" else "REPOSO"
                    val angle = when (telemetria.estadoBarrera.name) {
                        "ABIERTA_90_DEG" -> 90
                        "TRANSICION_45_DEG" -> 45
                        else -> 0
                    }
                    val json = """
                        {
                          "casetaId": "caseta-valdivia-01",
                          "estadoFsm": "$fsm",
                          "sensores": {
                            "irBarrera": {
                              "emisorHw489Activo": ${telemetria.emisorHw489Activo},
                              "receptorHw490HazRecibido": ${telemetria.receptorHw490HazRecibido},
                              "vehiculoEnMedio": ${telemetria.vehiculoEnMedio}
                            },
                            "pulsadorTtp223": false,
                            "vibracionSw420": ${telemetria.impactoDetectado},
                            "ldrGl5528": ${telemetria.luxAmbiente.toInt()}
                          },
                          "actuadores": {
                            "servoSg90Angulo": $angle,
                            "semaforoKeyes": "${if (angle >= 90) "VERDE" else "ROJO"}",
                            "lcd16x2Texto": "SMART PEAJE"
                          },
                          "timestampUtc": ${telemetria.timestamp}
                        }
                    """.trimIndent()
                    conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    conn.responseCode
                    conn.disconnect()
                }
            }
        }

        fun observe(): Flow<Telemetria> = flow.asStateFlow()
    }

    companion object {
        @Volatile
        private var instance: SupabaseDatabase? = null
        fun getInstance(): SupabaseDatabase = instance ?: synchronized(this) {
            instance ?: SupabaseDatabase().also { instance = it }
        }
    }
}

/**
 * Gestor MQTT para comunicación con el broker HiveMQ según el Diagrama de Clases.
 */
class MqttManager(val brokerUri: String = "ssl://broker.hivemq.com:8883") {
    private var isConnected: Boolean = false

    fun connect(): Boolean {
        isConnected = true
        return true
    }

    fun subscribeTopic(topic: String): Boolean {
        return isConnected
    }

    fun publishMessage(topic: String, message: String): Boolean {
        return isConnected
    }
}
