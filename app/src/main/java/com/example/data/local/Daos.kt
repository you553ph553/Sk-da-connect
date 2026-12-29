package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {
    @Query("SELECT * FROM trips ORDER BY startTimeMillis DESC")
    fun observeAll(): Flow<List<TripEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(trip: TripEntity): Long

    @Query("DELETE FROM trips WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM trips")
    suspend fun deleteAll()
}

@Dao
interface RefuelDao {
    @Query("SELECT * FROM refuels ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<RefuelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(refuel: RefuelEntity): Long

    @Query("DELETE FROM refuels WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM refuels")
    suspend fun deleteAll()
}

@Dao
interface DiagnosticDao {
    @Query("SELECT * FROM diagnostic_logs ORDER BY timestampMillis DESC LIMIT 250")
    fun observeRecent(): Flow<List<DiagnosticLogEntity>>

    @Query("SELECT * FROM diagnostic_logs ORDER BY timestampMillis DESC")
    suspend fun getAll(): List<DiagnosticLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: DiagnosticLogEntity): Long

    @Query("DELETE FROM diagnostic_logs")
    suspend fun deleteAll()
}
