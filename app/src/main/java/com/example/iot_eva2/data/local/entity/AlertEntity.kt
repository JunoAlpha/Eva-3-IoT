package com.example.iot_eva2.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val sensorType: String, // "LDR_LIGHT", "SW420_BARRIER"
    val description: String,
    val resolved: Boolean = false
)
