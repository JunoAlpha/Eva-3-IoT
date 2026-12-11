package com.example.iot_eva2.data.iot

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Telemetría tal como la entrega el sketch Arduino en GET /api/telemetry.
 */
data class ArduinoTelemetry(
    val irDetected: Boolean,
    val irFault: Boolean,
    val ldrPercent: Int,
    val ldrFault: Boolean,
    val barrierDeg: Int,
    val lightOn: Boolean,
    val vehicles: Int,
    val state: String,
    val impact: Boolean,
    val maintenance: Boolean,
    val semaphore: String,
    val manualOpens: Int
)

/**
 * Cliente HTTP del firmware del peaje (sketch_dec1b.ino, Arduino UNO R4 WiFi).
 */
class ArduinoApiClient {

    private val http = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .writeTimeout(3, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val emptyBody = ByteArray(0).toRequestBody("application/json".toMediaType())

    suspend fun getTelemetry(ip: String): Result<ArduinoTelemetry> = call(ip, "/api/telemetry", post = false) { json ->
        ArduinoTelemetry(
            irDetected = json.optBoolean("ir_detected", false),
            irFault = json.optBoolean("ir_fault", false),
            ldrPercent = json.optInt("ldr_percent", 0),
            ldrFault = json.optBoolean("ldr_fault", false),
            barrierDeg = json.optInt("barrier_deg", 0),
            lightOn = json.optBoolean("light_on", true),
            vehicles = json.optInt("vehicles", 0),
            state = json.optString("state", "REPOSO"),
            impact = json.optBoolean("impact", false),
            maintenance = json.optBoolean("maintenance", false),
            semaphore = json.optString("semaphore", "RED"),
            manualOpens = json.optInt("manual_opens", 0)
        )
    }

    suspend fun resetAlarm(ip: String): Result<Boolean> =
        call(ip, "/api/alarm/reset") { it.optBoolean("impact", false) }

    suspend fun testAlarm(ip: String): Result<Boolean> =
        call(ip, "/api/alarm/test") { it.optBoolean("impact", true) }

    suspend fun openBarrier(ip: String): Result<Int> =
        call(ip, "/api/barrier/open") { it.optInt("barrier_deg", 90) }

    suspend fun closeBarrier(ip: String): Result<Int> =
        call(ip, "/api/barrier/close") { it.optInt("barrier_deg", 0) }

    suspend fun setLights(ip: String, on: Boolean): Result<Boolean> =
        call(ip, if (on) "/api/lights/on" else "/api/lights/off") { it.optBoolean("light_on", on) }

    private suspend fun <T> call(
        ip: String,
        path: String,
        post: Boolean = true,
        parse: (JSONObject) -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        runCatching {
            val builder = Request.Builder().url("http://${ip.trim()}$path")
            if (post) builder.post(emptyBody) else builder.get()
            http.newCall(builder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.code == 409) {
                    val reason = runCatching { JSONObject(body).optString("reason") }.getOrDefault("")
                    throw IOException(
                        when (reason) {
                            "impact_alarm" -> "Barrera bloqueada por alarma de impacto"
                            "maintenance" -> "Caseta en modo mantenimiento"
                            "vehicle_in_lane" -> "Vehículo en la vía: la barrera no puede cerrarse"
                            else -> "Operación rechazada por el Arduino"
                        }
                    )
                }
                if (!response.isSuccessful) {
                    throw IOException("Arduino respondió HTTP ${response.code}")
                }
                parse(JSONObject(body))
            }
        }
    }
}
