package com.example.data.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.RefuelEntity
import com.example.data.local.TripEntity
import com.example.domain.model.ComputedRefuelStats
import com.example.domain.model.VehicleCalculations
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Export CSV RFC 4180 (séparateur ';', UTF-8 avec BOM pour Excel FR).
 * Utilise FileProvider (aucune permission de stockage large requise).
 */
object CsvExporter {
    private const val UTF8_BOM = "\uFEFF"
    private const val SEP = ";"

    private fun dateFormat() = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.FRANCE)

    fun escape(value: String): String {
        val needsQuotes = value.contains(SEP) || value.contains('"') || value.contains('\n') || value.contains('\r')
        if (!needsQuotes) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }

    private fun numOrNa(value: Double?, decimals: Int = 2): String {
        return if (value != null && value.isFinite()) {
            String.format(Locale.FRANCE, "%.${decimals}f", value)
        } else {
            VehicleCalculations.NOT_AVAILABLE
        }
    }

    fun buildTripsCsv(trips: List<TripEntity>): String {
        val df = dateFormat()
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine(
            listOf(
                "ID", "Debut", "Fin", "Duree_s", "Odo_Debut_km", "Odo_Fin_km",
                "Distance_km", "Vitesse_Moy_kmh", "Carburant_Debut_pct", "Carburant_Fin_pct",
                "Variation_Carburant_pct", "Source", "Notes",
            ).joinToString(SEP),
        )
        for (trip in trips) {
            sb.appendLine(
                listOf(
                    trip.id.toString(),
                    df.format(Date(trip.startTimeMillis)),
                    df.format(Date(trip.endTimeMillis)),
                    (trip.durationMillis / 1000L).toString(),
                    numOrNa(trip.startOdometerKm, 1),
                    numOrNa(trip.endOdometerKm, 1),
                    numOrNa(trip.distanceKm, 2),
                    numOrNa(trip.averageSpeedKmh, 1),
                    numOrNa(trip.startFuelPercent, 1),
                    numOrNa(trip.endFuelPercent, 1),
                    numOrNa(trip.fuelDeltaPercent, 1),
                    trip.source,
                    trip.notes,
                ).joinToString(SEP) { escape(it) },
            )
        }
        return sb.toString()
    }

    fun buildRefuelsCsv(
        refuels: List<RefuelEntity>,
        statsById: Map<Long, ComputedRefuelStats>,
    ): String {
        val df = dateFormat()
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine(
            listOf(
                "ID", "Date", "Litres", "Prix_Total_MAD", "Kilometrage_km",
                "Plein_Complet", "Prix_Litre_MAD", "Distance_Depuis_Precedent_km",
                "Conso_L_100km", "Cout_MAD_km", "Station", "Notes",
            ).joinToString(SEP),
        )
        for (refuel in refuels) {
            val stat = statsById[refuel.id]
            sb.appendLine(
                listOf(
                    refuel.id.toString(),
                    df.format(Date(refuel.timestampMillis)),
                    numOrNa(refuel.liters, 2),
                    numOrNa(refuel.totalPriceMad, 2),
                    numOrNa(refuel.odometerKm, 0),
                    if (refuel.isFullTank) "Oui" else "Partiel",
                    numOrNa(stat?.pricePerLiterMad, 2),
                    numOrNa(stat?.distanceSincePreviousKm, 1),
                    numOrNa(stat?.consumptionLPer100Km, 2),
                    numOrNa(stat?.costPerKmMad, 2),
                    refuel.station,
                    refuel.notes,
                ).joinToString(SEP) { escape(it) },
            )
        }
        return sb.toString()
    }

    fun buildDiagnosticsCsv(logs: List<DiagnosticLogEntity>): String {
        val df = dateFormat()
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine(
            listOf("ID", "Horodatage", "Source", "Donnee", "Statut", "Code_CarValue", "Message")
                .joinToString(SEP),
        )
        for (entry in logs) {
            sb.appendLine(
                listOf(
                    entry.id.toString(),
                    df.format(Date(entry.timestampMillis)),
                    entry.source,
                    entry.metricKey,
                    entry.status,
                    entry.rawStatusCode?.toString() ?: VehicleCalculations.NOT_AVAILABLE,
                    entry.message,
                ).joinToString(SEP) { escape(it) },
            )
        }
        return sb.toString()
    }

    /**
     * Écrit le fichier dans le cache interne et lance la feuille de partage Android via FileProvider.
     */
    fun shareCsv(context: Context, fileName: String, content: String, chooserTitle: String): Result<Unit> {
        return runCatching {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportsDir, fileName)
            file.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
