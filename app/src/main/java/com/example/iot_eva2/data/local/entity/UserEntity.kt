package com.example.iot_eva2.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val fullName: String,
    val email: String,
    val passwordHash: String,
    val salt: String,
    val phone: String,
    val role: String = "OPERADOR", // "OPERADOR" or "ADMIN"
    val mfaEnabled: Boolean = true
)
