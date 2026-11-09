package com.example.iot_eva2.data.firebase

import com.example.iot_eva2.domain.model.RegistroAuditoria
import com.example.iot_eva2.domain.model.Telemetria
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Representación e integración con Firebase Authentication según el Diagrama de Clases.
 */
class FirebaseAuth private constructor() {
    private var currentUserUid: String? = "admin-valdivia-01"

    fun getCurrentUserUid(): String? = currentUserUid

    fun signInWithCustomToken(token: String): Boolean {
        currentUserUid = "admin-session-" + UUID.randomUUID().toString().take(6)
        return true
    }

    fun signOut() {
        currentUserUid = null
    }

    companion object {
        @Volatile
        private var instance: FirebaseAuth? = null
        fun getInstance(): FirebaseAuth = instance ?: synchronized(this) {
            instance ?: FirebaseAuth().also { instance = it }
        }
    }
}

/**
 * Representación e integración con Cloud Firestore para bitácora y auditoría según el Diagrama de Clases.
 */
class FirebaseFirestore private constructor() {
    private val auditoriaList = mutableListOf<RegistroAuditoria>()

    fun collection(collectionPath: String): CollectionReference {
        return CollectionReference(collectionPath, auditoriaList)
    }

    class CollectionReference(val path: String, private val list: MutableList<RegistroAuditoria>) {
        fun add(registro: RegistroAuditoria) {
            list.add(registro)
        }

        fun get(): List<RegistroAuditoria> = list.toList()
    }

    companion object {
        @Volatile
        private var instance: FirebaseFirestore? = null
        fun getInstance(): FirebaseFirestore = instance ?: synchronized(this) {
            instance ?: FirebaseFirestore().also { instance = it }
        }
    }
}

/**
 * Representación e integración con Firebase Realtime Database para sincronización IoT y telemetría según el Diagrama de Clases.
 */
class FirebaseDatabase private constructor() {
    private val _telemetriaFlow = MutableStateFlow(Telemetria())

    fun getReference(path: String): DatabaseReference {
        return DatabaseReference(path, _telemetriaFlow)
    }

    class DatabaseReference(val path: String, private val flow: MutableStateFlow<Telemetria>) {
        fun setValue(telemetria: Telemetria) {
            flow.value = telemetria
        }

        fun observe(): Flow<Telemetria> = flow.asStateFlow()
    }

    companion object {
        @Volatile
        private var instance: FirebaseDatabase? = null
        fun getInstance(): FirebaseDatabase = instance ?: synchronized(this) {
            instance ?: FirebaseDatabase().also { instance = it }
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
