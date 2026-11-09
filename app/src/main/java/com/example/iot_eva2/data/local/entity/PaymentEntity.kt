package com.example.iot_eva2.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "payments")
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val txCode: String = UUID.randomUUID().toString().take(8).uppercase(),
    val timestamp: String, // e.g. "16:04 - Hoy"
    val timestampMillis: Long = System.currentTimeMillis(),
    val period: String = "DIARIO", // "DIARIO", "SEMANAL", "MENSUAL"
    val method: String = "Pago Efectivo", // "Pago Efectivo" (Cobro físico en caseta)
    val amount: Double = 1500.0,
    val status: String = "Completado"
)
