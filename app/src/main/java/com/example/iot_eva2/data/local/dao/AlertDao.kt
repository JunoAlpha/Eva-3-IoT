package com.example.iot_eva2.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.iot_eva2.data.local.entity.AlertEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AlertEntity): Long

    @Query("SELECT * FROM alerts WHERE resolved = 0 ORDER BY timestamp DESC")
    fun getUnresolvedAlerts(): Flow<List<AlertEntity>>

    @Query("UPDATE alerts SET resolved = 1 WHERE id = :id")
    suspend fun resolveAlert(id: Long)

    @Query("UPDATE alerts SET resolved = 1 WHERE sensorType = :sensorType")
    suspend fun resolveAllAlertsOfType(sensorType: String)

    @Query("SELECT * FROM alerts WHERE sensorType = :sensorType AND resolved = 0 ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestUnresolvedAlert(sensorType: String): AlertEntity?
}
