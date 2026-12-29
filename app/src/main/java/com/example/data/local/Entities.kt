package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationMillis: Long,
    val startOdometerKm: Double?,
    val endOdometerKm: Double?,
    val distanceKm: Double?,
    val averageSpeedKmh: Double?,
    val startFuelPercent: Double?,
    val endFuelPercent: Double?,
    val fuelDeltaPercent: Double?,
    val source: String,
    val notes: String = "",
)

@Entity(tableName = "refuels")
data class RefuelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val liters: Double,
    val totalPriceMad: Double,
    val odometerKm: Double,
    val isFullTank: Boolean = true,
    val station: String = "",
    val notes: String = "",
)

@Entity(tableName = "diagnostic_logs")
data class DiagnosticLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val source: String,
    val metricKey: String,
    val status: String,
    val rawStatusCode: Int?,
    val message: String,
)
