package com.example.iot_eva2.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.iot_eva2.data.local.dao.AlertDao
import com.example.iot_eva2.data.local.dao.PaymentDao
import com.example.iot_eva2.data.local.dao.UserDao
import com.example.iot_eva2.data.local.entity.AlertEntity
import com.example.iot_eva2.data.local.entity.PaymentEntity
import com.example.iot_eva2.data.local.entity.UserEntity
import com.example.iot_eva2.security.SecurityHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

@Database(
    entities = [UserEntity::class, PaymentEntity::class, AlertEntity::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun paymentDao(): PaymentDao
    abstract fun alertDao(): AlertDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "smart_gateway_peaje_v4.db"
                )
                    .fallbackToDestructiveMigration()
                    .addCallback(DatabaseCallback(context.applicationContext))
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback(private val context: Context) : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                CoroutineScope(Dispatchers.IO).launch {
                    val database = getDatabase(context)
                    seedInitialData(database)
                }
            }

            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                CoroutineScope(Dispatchers.IO).launch {
                    val database = getDatabase(context)
                    seedInitialData(database)
                }
            }
        }

        private suspend fun seedInitialData(database: AppDatabase) {
            val userDao = database.userDao()
            val paymentDao = database.paymentDao()
            val alertDao = database.alertDao()

            if (userDao.countUsers() == 0) {
                // Usuario Administrador principal
                val salt = SecurityHelper.generateSalt()
                val passwordHash = SecurityHelper.hashPassword("Peaje2026*", salt)
                val defaultAdmin = UserEntity(
                    fullName = "Cristóbal Ruiz González",
                    email = "cristobal.ruiz@peaje.cl",
                    passwordHash = passwordHash,
                    salt = salt,
                    phone = "+56 9 9876 5432",
                    role = "ADMIN",
                    mfaEnabled = true
                )
                userDao.insertUser(defaultAdmin)

                // Usuario Administrador secundario (para login alternativo)
                val adminSalt = SecurityHelper.generateSalt()
                val adminHash = SecurityHelper.hashPassword("Admin2026*", adminSalt)
                val adminUser = UserEntity(
                    fullName = "Camila Rojas Soto",
                    email = "camila.rojas@peaje.cl",
                    passwordHash = adminHash,
                    salt = adminSalt,
                    phone = "+56 9 8765 4321",
                    role = "ADMIN",
                    mfaEnabled = true
                )
                userDao.insertUser(adminUser)
            }

            // Solo sembrar si no hay pagos aún
            val now = System.currentTimeMillis()
            val oneHour = 3600_000L

            // 1. Pagos DIARIOS (Hoy: 2 pagos = $3.000)
            paymentDao.insertPayment(
                PaymentEntity(
                    id = 402,
                    txCode = "TX-8F42A",
                    timestamp = "16:04 - Hoy",
                    timestampMillis = now - (2 * oneHour),
                    period = "DIARIO",
                    method = "Pago Efectivo",
                    amount = 1500.0,
                    status = "Completado"
                )
            )

            paymentDao.insertPayment(
                PaymentEntity(
                    id = 401,
                    txCode = "TX-3B91C",
                    timestamp = "14:20 - Hoy",
                    timestampMillis = now - (4 * oneHour),
                    period = "DIARIO",
                    method = "Pago Efectivo",
                    amount = 1500.0,
                    status = "Completado"
                )
            )

            // 2. Pagos SEMANALES (Esta semana: 5 pagos adicionales = 7 pagos en total = $10.500)
            val weeklySeeds = listOf(
                Pair(400L, "Ayer, 18:30"),
                Pair(399L, "Ayer, 11:15"),
                Pair(398L, "Hace 2 días"),
                Pair(397L, "Hace 3 días"),
                Pair(396L, "Hace 4 días")
            )
            weeklySeeds.forEach { (id, time) ->
                paymentDao.insertPayment(
                    PaymentEntity(
                        id = id,
                        txCode = "TX-" + UUID.randomUUID().toString().take(5).uppercase(),
                        timestamp = time,
                        timestampMillis = now - ((403 - id) * 12 * oneHour),
                        period = "SEMANAL",
                        method = "Pago Efectivo",
                        amount = 1500.0,
                        status = "Completado"
                    )
                )
            }

            // 3. Pagos MENSUALES (Este mes: 9 pagos adicionales = 16 pagos en total = $24.000)
            for (i in 387..395) {
                paymentDao.insertPayment(
                    PaymentEntity(
                        id = i.toLong(),
                        txCode = "TX-" + UUID.randomUUID().toString().take(5).uppercase(),
                        timestamp = "Hace ${(396 - i) * 3} días",
                        timestampMillis = now - ((403 - i) * 24 * oneHour),
                        period = "MENSUAL",
                        method = "Pago Efectivo",
                        amount = 1500.0,
                        status = "Completado"
                    )
                )
            }

            // Alerta inicial
            alertDao.insertAlert(
                AlertEntity(
                    id = 1,
                    timestamp = now - (5 * oneHour),
                    sensorType = "SW420_BARRIER",
                    description = "Alerta Interrupción Barra",
                    resolved = false
                )
            )
        }
    }
}
