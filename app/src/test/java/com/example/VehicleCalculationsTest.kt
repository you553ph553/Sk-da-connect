package com.example

import com.example.domain.model.DataAvailabilityStatus
import com.example.domain.model.RefuelRecordInput
import com.example.domain.model.TelemetryValue
import com.example.domain.model.TripSummaryInput
import com.example.domain.model.VehicleCalculations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class VehicleCalculationsTest {

    @Test
    fun metersPerSecondToKmh_convertsCorrectlyAndRejectsInvalid() {
        assertEquals(90.0, VehicleCalculations.metersPerSecondToKmh(25.0)!!, 0.001)
        assertEquals(0.0, VehicleCalculations.metersPerSecondToKmh(0.0)!!, 0.001)
        assertNull(VehicleCalculations.metersPerSecondToKmh(-1.0))
        assertNull(VehicleCalculations.metersPerSecondToKmh(Double.NaN))
        assertNull(VehicleCalculations.metersPerSecondToKmh(null))
    }

    @Test
    fun metersToKm_convertsCorrectlyAndRejectsNegative() {
        assertEquals(84.5, VehicleCalculations.metersToKm(84_500.0)!!, 0.001)
        assertNull(VehicleCalculations.metersToKm(-10.0))
        assertNull(VehicleCalculations.metersToKm(null))
    }

    @Test
    fun tripDistanceAndAverageSpeed_neverInventValues() {
        assertEquals(42.5, VehicleCalculations.computeTripDistanceKm(1000.0, 1042.5)!!, 0.001)
        assertNull(VehicleCalculations.computeTripDistanceKm(null, 1042.5))
        assertNull(VehicleCalculations.computeTripDistanceKm(1050.0, 1042.5))

        // 42.5 km in 30 min = 85.0 km/h
        assertEquals(85.0, VehicleCalculations.computeAverageSpeedKmh(42.5, 30 * 60 * 1000L)!!, 0.001)
        assertNull(VehicleCalculations.computeAverageSpeedKmh(42.5, 0L))
        assertNull(VehicleCalculations.computeAverageSpeedKmh(null, 10_000L))
    }

    @Test
    fun fuelDeltaPercent_computesVariationAndValidatesBounds() {
        assertEquals(-5.5, VehicleCalculations.computeFuelDeltaPercent(70.0, 64.5)!!, 0.001)
        assertEquals(40.0, VehicleCalculations.computeFuelDeltaPercent(20.0, 60.0)!!, 0.001)
        assertNull(VehicleCalculations.computeFuelDeltaPercent(105.0, 50.0))
        assertNull(VehicleCalculations.computeFuelDeltaPercent(null, 50.0))
    }

    @Test
    fun consumptionAndCostPerKmMad_computeAccurately() {
        val conso = VehicleCalculations.computeConsumptionLPer100Km(liters = 35.0, distanceKm = 600.0)
        assertEquals(5.833, conso!!, 0.001)

        val costPerKm = VehicleCalculations.computeCostPerKmMad(totalPriceMad = 450.0, distanceKm = 600.0)
        assertEquals(0.75, costPerKm!!, 0.001)

        val pricePerLiter = VehicleCalculations.computePricePerLiterMad(totalPriceMad = 450.0, liters = 36.0)
        assertEquals(12.5, pricePerLiter!!, 0.001)

        assertNull(VehicleCalculations.computeConsumptionLPer100Km(35.0, 0.0))
        assertNull(VehicleCalculations.computeCostPerKmMad(450.0, null))
    }

    @Test
    fun computeRefuelStats_accumulatesPartialRefuelsUntilNextFullTank() {
        val records = listOf(
            RefuelRecordInput(id = 1, timestampMillis = 1_000L, liters = 40.0, totalPriceMad = 500.0, odometerKm = 10_000.0, isFullTank = true),
            RefuelRecordInput(id = 2, timestampMillis = 2_000L, liters = 10.0, totalPriceMad = 130.0, odometerKm = 10_200.0, isFullTank = false),
            RefuelRecordInput(id = 3, timestampMillis = 3_000L, liters = 20.0, totalPriceMad = 250.0, odometerKm = 10_500.0, isFullTank = true),
        )

        val stats = VehicleCalculations.computeRefuelStats(records).associateBy { it.id }

        // Premier plein : pas de base précédente
        assertNull(stats[1]?.consumptionLPer100Km)
        // Plein partiel : pas de calcul L/100 prématuré
        assertNull(stats[2]?.consumptionLPer100Km)
        // Second plein complet : (10 + 20) L sur 500 km = 6.0 L/100 km, coût (130 + 250) / 500 = 0.76 MAD/km
        assertEquals(500.0, stats[3]?.distanceSincePreviousKm!!, 0.001)
        assertEquals(6.0, stats[3]?.consumptionLPer100Km!!, 0.001)
        assertEquals(0.76, stats[3]?.costPerKmMad!!, 0.001)
    }

    @Test
    fun computeMonthlySummaries_aggregatesDistanceAndSpending() {
        val jan = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 15, 10, 0) }.timeInMillis
        val feb = Calendar.getInstance().apply { set(2026, Calendar.FEBRUARY, 10, 12, 0) }.timeInMillis

        val trips = listOf(
            TripSummaryInput(jan, 120.0),
            TripSummaryInput(jan, 80.0),
            TripSummaryInput(feb, null),
        )
        val refuels = listOf(
            RefuelRecordInput(1, jan, 30.0, 390.0, 50_000.0, true),
            RefuelRecordInput(2, feb, 36.0, 468.0, 50_600.0, true),
        )
        val stats = VehicleCalculations.computeRefuelStats(refuels).associateBy { it.id }
        val summaries = VehicleCalculations.computeMonthlySummaries(trips, refuels, stats)

        assertEquals(2, summaries.size)
        assertEquals("2026-01", summaries[0].monthKey)
        assertEquals(200.0, summaries[0].totalDistanceKm!!, 0.001)
        assertEquals(390.0, summaries[0].totalSpentMad, 0.001)
        assertEquals("2026-02", summaries[1].monthKey)
        assertNull(summaries[1].totalDistanceKm)
        assertEquals(6.0, summaries[1].averageConsumptionLPer100Km!!, 0.001)
    }

    @Test
    fun formatters_returnNonDisponibleWhenUnavailable() {
        val missingSpeed = TelemetryValue.unavailable<Double>(DataAvailabilityStatus.UNIMPLEMENTED)
        assertEquals("Non disponible", VehicleCalculations.formatSpeed(missingSpeed))
        assertEquals("Non disponible", VehicleCalculations.formatFuelPercent(missingSpeed))
        assertEquals("Non disponible", VehicleCalculations.formatRangeKm(missingSpeed))
        assertEquals("Non disponible", VehicleCalculations.formatOdometerKm(missingSpeed))
        assertEquals("Non disponible", VehicleCalculations.formatConsumption(null))
        assertEquals("Non disponible", VehicleCalculations.formatCostPerKmMad(null))
    }

    @Test
    fun formatDuration_formatsSecondsMinutesHours() {
        assertEquals("45s", VehicleCalculations.formatDuration(45_000L))
        assertEquals("12m 05s", VehicleCalculations.formatDuration((12 * 60 + 5) * 1000L))
        assertEquals("1h 04m", VehicleCalculations.formatDuration((64 * 60 + 10) * 1000L))
    }
}
