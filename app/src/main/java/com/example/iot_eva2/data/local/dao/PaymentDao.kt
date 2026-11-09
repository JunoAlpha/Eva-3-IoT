package com.example.iot_eva2.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.iot_eva2.data.local.entity.PaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Query("SELECT * FROM payments ORDER BY id DESC")
    fun getAllPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE period = 'DIARIO' ORDER BY id DESC")
    fun getDailyPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE period IN ('DIARIO', 'SEMANAL') ORDER BY id DESC")
    fun getWeeklyPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY id DESC")
    fun getMonthlyPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM payments WHERE period = 'DIARIO'")
    fun getDailyTotal(): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM payments WHERE period IN ('DIARIO', 'SEMANAL')")
    fun getWeeklyTotal(): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM payments")
    fun getMonthlyTotal(): Flow<Double>

    @Query("SELECT * FROM payments WHERE timestampMillis >= :sinceMillis ORDER BY id DESC")
    fun getPaymentsSince(sinceMillis: Long): Flow<List<PaymentEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM payments WHERE timestampMillis >= :sinceMillis")
    fun getTotalAmountSince(sinceMillis: Long): Flow<Double>

    @Query("SELECT COUNT(*) FROM payments")
    fun countPayments(): Flow<Int>
}
