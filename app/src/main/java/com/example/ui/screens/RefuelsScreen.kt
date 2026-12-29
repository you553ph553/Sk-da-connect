package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.RefuelEntity
import com.example.domain.model.ComputedRefuelStats
import com.example.domain.model.VehicleCalculations
import com.example.ui.OctaviaUiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MonthlyBarChartCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryKpiCard
import com.example.ui.theme.SkodaClassicGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RefuelsScreen(
    uiState: OctaviaUiState,
    onAddRefuel: (liters: Double, totalPriceMad: Double, odometerKm: Double, isFullTank: Boolean, station: String, notes: String) -> Unit,
    onDeleteRefuel: (Long) -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var refuelToDelete by remember { mutableStateOf<RefuelEntity?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Pleins & Conso.",
                subtitle = "Saisie manuelle en MAD • calcul L/100 km & coût/km",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(
                            onClick = onExportCsv,
                            enabled = uiState.refuels.isNotEmpty(),
                            modifier = Modifier.testTag("export_refuels_csv_button"),
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("CSV")
                        }
                        Button(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("add_refuel_button"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Plein")
                        }
                    }
                },
            )
        }

        // Synthèse globale
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TelemetryKpiCard(
                    label = "CONSO. MOYENNE",
                    value = VehicleCalculations.formatConsumption(uiState.averageConsumptionLPer100Km),
                    subtitle = "Pleins complets",
                    icon = Icons.Filled.LocalGasStation,
                    modifier = Modifier.weight(1f),
                )
                TelemetryKpiCard(
                    label = "COÛT MOYEN / KM",
                    value = VehicleCalculations.formatCostPerKmMad(uiState.averageCostPerKmMad),
                    subtitle = "Dirhams (MAD)",
                    icon = Icons.Filled.Payments,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TelemetryKpiCard(
                    label = "TOTAL DÉPENSÉ",
                    value = if (uiState.refuels.isNotEmpty()) VehicleCalculations.formatMad(uiState.totalSpentMad) else VehicleCalculations.NOT_AVAILABLE,
                    icon = Icons.Filled.Payments,
                    modifier = Modifier.weight(1f),
                )
                TelemetryKpiCard(
                    label = "VOLUME TOTAL",
                    value = if (uiState.refuels.isNotEmpty()) VehicleCalculations.formatLiters(uiState.totalLiters) else VehicleCalculations.NOT_AVAILABLE,
                    icon = Icons.Filled.LocalGasStation,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Graphiques mensuels
        item {
            MonthlyBarChartCard(
                title = "Dépenses mensuelles (MAD)",
                subtitle = "Somme des pleins saisis par mois",
                summaries = uiState.monthlySummaries,
                valueSelector = { it.totalSpentMad.takeIf { v -> v > 0.0 } },
                unitSuffix = " DH",
                barColor = MaterialTheme.colorScheme.primary,
                emptyMessage = "Ajoutez des pleins pour afficher les dépenses mensuelles.",
            )
        }

        item {
            MonthlyBarChartCard(
                title = "Consommation mensuelle (L/100 km)",
                subtitle = "Moyenne pondérée par la distance entre pleins complets",
                summaries = uiState.monthlySummaries,
                valueSelector = { it.averageConsumptionLPer100Km },
                unitSuffix = " L",
                barColor = SkodaClassicGreen,
                emptyMessage = "Au moins 2 pleins complets sont requis pour calculer L/100 km.",
            )
        }

        item {
            SectionHeader(
                title = "Historique des pleins",
                subtitle = "${uiState.refuels.size} plein(s) enregistré(s)",
            )
        }

        if (uiState.refuels.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.LocalGasStation,
                    title = "Aucun plein saisi",
                    description = "Enregistrez vos litres, le montant total en MAD et le kilométrage pour suivre automatiquement la consommation et le coût au km.",
                )
            }
        } else {
            items(uiState.refuels, key = { it.id }) { refuel ->
                RefuelItemCard(
                    refuel = refuel,
                    stats = uiState.refuelStatsById[refuel.id],
                    onDeleteClick = { refuelToDelete = refuel },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }

    if (showAddDialog) {
        val suggestedOdo = uiState.telemetry.odometerKm
            .takeIf { it.isAvailable }?.value
            ?.let { String.format(Locale.US, "%.0f", it) }
            .orEmpty()
        AddRefuelDialog(
            suggestedOdometer = suggestedOdo,
            onDismiss = { showAddDialog = false },
            onSave = { liters, price, odo, full, station, notes ->
                onAddRefuel(liters, price, odo, full, station, notes)
                showAddDialog = false
            },
        )
    }

    refuelToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { refuelToDelete = null },
            title = { Text("Supprimer ce plein ?") },
            text = { Text("Les statistiques mensuelles et L/100 km seront recalculées automatiquement.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRefuel(target.id)
                        refuelToDelete = null
                    },
                ) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { refuelToDelete = null }) {
                    Text("Annuler")
                }
            },
        )
    }
}

@Composable
private fun RefuelItemCard(
    refuel: RefuelEntity,
    stats: ComputedRefuelStats?,
    onDeleteClick: () -> Unit,
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.FRANCE) }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${VehicleCalculations.formatMad(refuel.totalPriceMad)} • ${VehicleCalculations.formatLiters(refuel.liters)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val subtitle = buildString {
                        append(dateFormat.format(Date(refuel.timestampMillis)))
                        append(" • ${VehicleCalculations.formatDecimal(refuel.odometerKm, 0)} km")
                        if (!refuel.isFullTank) append(" • Partiel")
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Supprimer le plein",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatChip(
                    label = "Conso.",
                    value = VehicleCalculations.formatConsumption(stats?.consumptionLPer100Km),
                    modifier = Modifier.weight(1f),
                )
                StatChip(
                    label = "Coût/km",
                    value = VehicleCalculations.formatCostPerKmMad(stats?.costPerKmMad),
                    modifier = Modifier.weight(1f),
                )
                StatChip(
                    label = "MAD/L",
                    value = if (stats?.pricePerLiterMad != null) {
                        VehicleCalculations.formatDecimal(stats.pricePerLiterMad, 2)
                    } else {
                        VehicleCalculations.NOT_AVAILABLE
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            if (refuel.station.isNotBlank() || refuel.notes.isNotBlank()) {
                Text(
                    text = listOf(refuel.station, refuel.notes).filter { it.isNotBlank() }.joinToString(" — "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = if (value == VehicleCalculations.NOT_AVAILABLE) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AddRefuelDialog(
    suggestedOdometer: String,
    onDismiss: () -> Unit,
    onSave: (Double, Double, Double, Boolean, String, String) -> Unit,
) {
    var litersText by remember { mutableStateOf("") }
    var priceMadText by remember { mutableStateOf("") }
    var odometerText by remember { mutableStateOf(suggestedOdometer) }
    var station by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var isFullTank by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun parseNumber(raw: String): Double? = raw.trim().replace(',', '.').toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajouter un plein") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = litersText,
                    onValueChange = { litersText = it; errorMsg = null },
                    label = { Text("Litres (ex : 38,5)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("refuel_liters_input"),
                )
                OutlinedTextField(
                    value = priceMadText,
                    onValueChange = { priceMadText = it; errorMsg = null },
                    label = { Text("Prix total en MAD (ex : 485)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("refuel_price_input"),
                )
                OutlinedTextField(
                    value = odometerText,
                    onValueChange = { odometerText = it; errorMsg = null },
                    label = { Text("Kilométrage compteur (km)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("refuel_odometer_input"),
                )
                OutlinedTextField(
                    value = station,
                    onValueChange = { station = it },
                    label = { Text("Station (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(
                        checked = isFullTank,
                        onCheckedChange = { isFullTank = it },
                    )
                    Text(
                        text = "Plein complet (recommandé pour L/100 km)",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val liters = parseNumber(litersText)
                    val price = parseNumber(priceMadText)
                    val odo = parseNumber(odometerText)
                    when {
                        liters == null || liters <= 0.0 -> errorMsg = "Saisissez un nombre de litres valide (> 0)."
                        price == null || price < 0.0 -> errorMsg = "Saisissez un prix en MAD valide."
                        odo == null || odo <= 0.0 -> errorMsg = "Saisissez un kilométrage valide (> 0)."
                        else -> onSave(liters, price, odo, isFullTank, station, notes)
                    }
                },
                modifier = Modifier.testTag("refuel_save_button"),
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        },
    )
}
