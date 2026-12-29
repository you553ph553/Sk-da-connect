package com.example

import com.example.data.export.CsvExporter
import com.example.data.local.TripEntity
import com.example.domain.model.RefuelRecordInput
import com.example.domain.model.VehicleCalculations
import com.example.data.local.RefuelEntity
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {

    @Test
    fun buildTripsCsv_containsBomHeaderAndNonDisponibleForMissingValues() {
        val trip = TripEntity(
            id = 1,
            startTimeMillis = 1_700_000_000_000L,
            endTimeMillis = 1_700_000_600_000L,
            durationMillis = 600_000L,
            startOdometerKm = null,
            endOdometerKm = null,
            distanceKm = null,
            averageSpeedKmh = null,
            startFuelPercent = 65.0,
            endFuelPercent = null,
            fuelDeltaPercent = null,
            source = "Android Auto",
            notes = "Test; \"virgule\"",
        )
        val csv = CsvExporter.buildTripsCsv(listOf(trip))
        assertTrue(csv.startsWith("\uFEFFID;Debut;Fin;"))
        assertTrue(csv.contains("Non disponible"))
        assertTrue(csv.contains("\"Test; \"\"virgule\"\"\""))
    }

    @Test
    fun buildRefuelsCsv_includesComputedStatsInMad() {
        val refuels = listOf(
            RefuelEntity(id = 1, timestampMillis = 1_000L, liters = 40.0, totalPriceMad = 500.0, odometerKm = 10_000.0, isFullTank = true),
            RefuelEntity(id = 2, timestampMillis = 2_000L, liters = 30.0, totalPriceMad = 375.0, odometerKm = 10_500.0, isFullTank = true),
        )
        val stats = VehicleCalculations.computeRefuelStats(
            refuels.map {
                RefuelRecordInput(it.id, it.timestampMillis, it.liters, it.totalPriceMad, it.odometerKm, it.isFullTank)
            },
        ).associateBy { it.id }

        val csv = CsvExporter.buildRefuelsCsv(refuels, stats)
        assertTrue(csv.contains("Prix_Total_MAD"))
        assertTrue(csv.contains("Conso_L_100km"))
        assertTrue(csv.contains("Cout_MAD_km"))
        assertTrue(csv.contains("6,00"))
        assertTrue(csv.contains("0,75"))
    }
}
