package com.example.domain.model

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Constantes et calculs métier purs (testés unitairement sans Android).
 */
object VehicleCalculations {
    const val NOT_AVAILABLE = "Non disponible"
    private const val MPS_TO_KMH = 3.6
    private const val METERS_TO_KM = 1000.0

    private val frenchSymbols = DecimalFormatSymbols(Locale.FRANCE).apply {
        decimalSeparator = ','
        groupingSeparator = ' '
    }

    fun metersPerSecondToKmh(mps: Double?): Double? {
        if (mps == null || !mps.isFinite() || mps < 0.0) return null
        return mps * MPS_TO_KMH
    }

    fun metersToKm(meters: Double?): Double? {
        if (meters == null || !meters.isFinite() || meters < 0.0) return null
        return meters / METERS_TO_KM
    }

    fun isValidPercent(value: Double?): Boolean {
        return value != null && value.isFinite() && value in 0.0..100.0
    }

    /**
     * Calcule la distance parcourue (km) à partir de deux relevés odomètre.
     * Retourne null si l'un des relevés manque ou si la différence est négative.
     */
    fun computeTripDistanceKm(startOdometerKm: Double?, endOdometerKm: Double?): Double? {
        if (startOdometerKm == null || endOdometerKm == null) return null
        if (!startOdometerKm.isFinite() || !endOdometerKm.isFinite()) return null
        val delta = endOdometerKm - startOdometerKm
        return if (delta >= 0.0) delta else null
    }

    /**
     * Calcule la vitesse moyenne (km/h) à partir de la distance (km) et de la durée (ms).
     */
    fun computeAverageSpeedKmh(distanceKm: Double?, durationMillis: Long): Double? {
        if (distanceKm == null || !distanceKm.isFinite() || distanceKm < 0.0) return null
        if (durationMillis <= 0L) return null
        val hours = durationMillis / 3_600_000.0
        if (hours <= 0.0) return null
        return distanceKm / hours
    }

    /**
     * Calcule la variation de carburant en points de pourcentage (fin - début).
     * Une valeur négative signifie une consommation (ex : -4,2 %).
     */
    fun computeFuelDeltaPercent(startFuelPercent: Double?, endFuelPercent: Double?): Double? {
        if (!isValidPercent(startFuelPercent) || !isValidPercent(endFuelPercent)) return null
        return endFuelPercent!! - startFuelPercent!!
    }

    /**
     * Calcule la consommation en L/100 km entre deux pleins.
     */
    fun computeConsumptionLPer100Km(liters: Double, distanceKm: Double?): Double? {
        if (!liters.isFinite() || liters <= 0.0) return null
        if (distanceKm == null || !distanceKm.isFinite() || distanceKm <= 0.0) return null
        return (liters / distanceKm) * 100.0
    }

    /**
     * Calcule le coût au kilomètre (MAD/km).
     */
    fun computeCostPerKmMad(totalPriceMad: Double, distanceKm: Double?): Double? {
        if (!totalPriceMad.isFinite() || totalPriceMad < 0.0) return null
        if (distanceKm == null || !distanceKm.isFinite() || distanceKm <= 0.0) return null
        return totalPriceMad / distanceKm
    }

    /**
     * Calcule le prix unitaire au litre (MAD/L).
     */
    fun computePricePerLiterMad(totalPriceMad: Double, liters: Double): Double? {
        if (!totalPriceMad.isFinite() || totalPriceMad < 0.0) return null
        if (!liters.isFinite() || liters <= 0.0) return null
        return totalPriceMad / liters
    }

    /**
     * Enrichit une liste de pleins triée par kilométrage croissant (ou chronologique).
     * Calcule distance depuis le plein précédent, L/100 km et MAD/km uniquement si le plein
     * précédent existe et que les deux sont valides.
     */
    fun computeRefuelStats(records: List<RefuelRecordInput>): List<ComputedRefuelStats> {
        if (records.isEmpty()) return emptyList()
        val sorted = records.sortedWith(compareBy<RefuelRecordInput> { it.odometerKm }.thenBy { it.timestampMillis })
        val statsById = mutableMapOf<Long, ComputedRefuelStats>()
        var previousFull: RefuelRecordInput? = null
        var accumulatedLiters = 0.0
        var accumulatedPriceMad = 0.0

        for (entry in sorted) {
            val pricePerLiter = computePricePerLiterMad(entry.totalPriceMad, entry.liters)
            if (entry.isFullTank) {
                val baseOdo = previousFull?.odometerKm
                val distance = computeTripDistanceKm(baseOdo, entry.odometerKm)?.takeIf { it > 0.0 }
                val totalLiters = entry.liters + accumulatedLiters
                val totalCost = entry.totalPriceMad + accumulatedPriceMad
                val consumption = computeConsumptionLPer100Km(totalLiters, distance)
                val costPerKm = computeCostPerKmMad(totalCost, distance)
                statsById[entry.id] = ComputedRefuelStats(
                    id = entry.id,
                    distanceSincePreviousKm = distance,
                    consumptionLPer100Km = consumption,
                    costPerKmMad = costPerKm,
                    pricePerLiterMad = pricePerLiter,
                )
                previousFull = entry
                accumulatedLiters = 0.0
                accumulatedPriceMad = 0.0
            } else {
                // Plein partiel : on cumule pour le prochain plein complet afin de ne pas fausser le L/100 km.
                accumulatedLiters += entry.liters
                accumulatedPriceMad += entry.totalPriceMad
                statsById[entry.id] = ComputedRefuelStats(
                    id = entry.id,
                    distanceSincePreviousKm = null,
                    consumptionLPer100Km = null,
                    costPerKmMad = null,
                    pricePerLiterMad = pricePerLiter,
                )
            }
        }

        // Restitue du plus récent au plus ancien pour l'affichage UI.
        return records
            .sortedByDescending { it.timestampMillis }
            .mapNotNull { statsById[it.id] }
    }

    /**
     * Agrège les données par mois (clé YYYY-MM) pour les graphiques mensuels.
     */
    fun computeMonthlySummaries(
        trips: List<TripSummaryInput>,
        refuels: List<RefuelRecordInput>,
        computedStats: Map<Long, ComputedRefuelStats>,
    ): List<MonthlySummary> {
        val monthBuckets = linkedMapOf<String, MutableMonthlyBucket>()

        fun bucketFor(timestampMillis: Long): MutableMonthlyBucket {
            val key = monthKey(timestampMillis)
            return monthBuckets.getOrPut(key) { MutableMonthlyBucket(key, monthLabelFr(timestampMillis)) }
        }

        for (trip in trips) {
            val bucket = bucketFor(trip.startTimeMillis)
            bucket.tripCount += 1
            if (trip.distanceKm != null && trip.distanceKm >= 0.0) {
                bucket.totalDistanceKm += trip.distanceKm
                bucket.hasDistance = true
            }
        }

        for (refuel in refuels) {
            val bucket = bucketFor(refuel.timestampMillis)
            bucket.refuelCount += 1
            bucket.totalLiters += refuel.liters
            bucket.totalSpentMad += refuel.totalPriceMad
            val stat = computedStats[refuel.id]
            val consumption = stat?.consumptionLPer100Km
            if (consumption != null && stat.distanceSincePreviousKm != null && stat.distanceSincePreviousKm > 0.0) {
                bucket.weightedConsumptionNumerator += consumption * stat.distanceSincePreviousKm
                bucket.weightedConsumptionDenominator += stat.distanceSincePreviousKm
            }
        }

        return monthBuckets.values
            .sortedBy { it.monthKey }
            .map { bucket ->
                val avgConsumption = if (bucket.weightedConsumptionDenominator > 0.0) {
                    bucket.weightedConsumptionNumerator / bucket.weightedConsumptionDenominator
                } else {
                    null
                }
                MonthlySummary(
                    monthKey = bucket.monthKey,
                    labelFr = bucket.labelFr,
                    totalDistanceKm = if (bucket.hasDistance) bucket.totalDistanceKm else null,
                    totalLiters = bucket.totalLiters,
                    totalSpentMad = bucket.totalSpentMad,
                    averageConsumptionLPer100Km = avgConsumption,
                    tripCount = bucket.tripCount,
                    refuelCount = bucket.refuelCount,
                )
            }
    }

    fun monthKey(timestampMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.ROOT, "%04d-%02d", year, month)
    }

    private val shortMonthsFr = arrayOf(
        "Janv.", "Févr.", "Mars", "Avr.", "Mai", "Juin",
        "Juil.", "Août", "Sept.", "Oct.", "Nov.", "Déc.",
    )

    fun monthLabelFr(timestampMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val month = cal.get(Calendar.MONTH).coerceIn(0, 11)
        val yearShort = cal.get(Calendar.YEAR) % 100
        return "${shortMonthsFr[month]} $yearShort"
    }

    // --- Formatage français strict (toujours "Non disponible" si absent) ---

    fun formatDecimal(value: Double?, decimals: Int = 1): String {
        if (value == null || !value.isFinite()) return NOT_AVAILABLE
        val pattern = if (decimals <= 0) "#,##0" else "#,##0.${"0".repeat(decimals)}"
        return DecimalFormat(pattern, frenchSymbols).format(value)
    }

    fun formatSpeed(value: TelemetryValue<Double>): String {
        return if (value.isAvailable) "${formatDecimal(value.value, 0)} km/h" else NOT_AVAILABLE
    }

    fun formatFuelPercent(value: TelemetryValue<Double>): String {
        return if (value.isAvailable) "${formatDecimal(value.value, 1)} %" else NOT_AVAILABLE
    }

    fun formatRangeKm(value: TelemetryValue<Double>): String {
        return if (value.isAvailable) "${formatDecimal(value.value, 0)} km" else NOT_AVAILABLE
    }

    fun formatOdometerKm(value: TelemetryValue<Double>): String {
        return if (value.isAvailable) "${formatDecimal(value.value, 0)} km" else NOT_AVAILABLE
    }

    fun formatFuelDelta(deltaPercent: Double?): String {
        if (deltaPercent == null || !deltaPercent.isFinite()) return NOT_AVAILABLE
        val sign = when {
            deltaPercent > 0.01 -> "+"
            deltaPercent < -0.01 -> "−"
            else -> ""
        }
        return "$sign${formatDecimal(abs(deltaPercent), 1)} %"
    }

    fun formatDuration(durationMillis: Long): String {
        if (durationMillis < 0L) return NOT_AVAILABLE
        val totalSeconds = durationMillis / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L -> "${hours}h ${minutes.toString().padStart(2, '0')}m"
            minutes > 0L -> "${minutes}m ${seconds.toString().padStart(2, '0')}s"
            else -> "${seconds}s"
        }
    }

    fun formatConsumption(value: Double?): String {
        return if (value != null && value.isFinite()) "${formatDecimal(value, 2)} L/100" else NOT_AVAILABLE
    }

    fun formatCostPerKmMad(value: Double?): String {
        return if (value != null && value.isFinite()) "${formatDecimal(value, 2)} MAD/km" else NOT_AVAILABLE
    }

    fun formatMad(value: Double?): String {
        return if (value != null && value.isFinite()) "${formatDecimal(value, 2)} MAD" else NOT_AVAILABLE
    }

    fun formatLiters(value: Double?): String {
        return if (value != null && value.isFinite()) "${formatDecimal(value, 2)} L" else NOT_AVAILABLE
    }
}

data class RefuelRecordInput(
    val id: Long,
    val timestampMillis: Long,
    val liters: Double,
    val totalPriceMad: Double,
    val odometerKm: Double,
    val isFullTank: Boolean,
)

data class TripSummaryInput(
    val startTimeMillis: Long,
    val distanceKm: Double?,
)

data class ComputedRefuelStats(
    val id: Long,
    val distanceSincePreviousKm: Double?,
    val consumptionLPer100Km: Double?,
    val costPerKmMad: Double?,
    val pricePerLiterMad: Double?,
)

data class MonthlySummary(
    val monthKey: String,
    val labelFr: String,
    val totalDistanceKm: Double?,
    val totalLiters: Double,
    val totalSpentMad: Double,
    val averageConsumptionLPer100Km: Double?,
    val tripCount: Int,
    val refuelCount: Int,
)

private data class MutableMonthlyBucket(
    val monthKey: String,
    val labelFr: String,
    var totalDistanceKm: Double = 0.0,
    var hasDistance: Boolean = false,
    var totalLiters: Double = 0.0,
    var totalSpentMad: Double = 0.0,
    var weightedConsumptionNumerator: Double = 0.0,
    var weightedConsumptionDenominator: Double = 0.0,
    var tripCount: Int = 0,
    var refuelCount: Int = 0,
)
