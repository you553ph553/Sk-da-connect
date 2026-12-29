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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.data.local.TripEntity
import com.example.domain.model.VehicleCalculations
import com.example.ui.OctaviaUiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryKpiCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TripsScreen(
    uiState: OctaviaUiState,
    onExportCsv: () -> Unit,
    onDeleteTrip: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var tripToDelete by remember { mutableStateOf<TripEntity?>(null) }

    val trips = uiState.trips
    val totalDistance = trips.mapNotNull { it.distanceKm }.takeIf { it.isNotEmpty() }?.sum()
    val totalDurationMs = trips.sumOf { it.durationMillis }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Trajets",
                subtitle = "${trips.size} trajet(s) enregistré(s) localement",
                trailing = {
                    FilledTonalButton(
                        onClick = onExportCsv,
                        enabled = trips.isNotEmpty(),
                        modifier = Modifier.testTag("export_trips_csv_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CSV")
                    }
                },
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TelemetryKpiCard(
                    label = "DISTANCE TOTALE",
                    value = if (totalDistance != null) "${VehicleCalculations.formatDecimal(totalDistance, 1)} km" else VehicleCalculations.NOT_AVAILABLE,
                    icon = Icons.Filled.Route,
                    modifier = Modifier.weight(1f),
                )
                TelemetryKpiCard(
                    label = "DURÉE CUMULÉE",
                    value = if (trips.isNotEmpty()) VehicleCalculations.formatDuration(totalDurationMs) else VehicleCalculations.NOT_AVAILABLE,
                    icon = Icons.Filled.Schedule,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (trips.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Route,
                    title = "Aucun trajet enregistré",
                    description = "Appuyez sur « Démarrer » depuis le tableau de bord pour enregistrer un trajet (Android Auto ou mode Simulation).",
                )
            }
        } else {
            items(trips, key = { it.id }) { trip ->
                TripItemCard(
                    trip = trip,
                    onDeleteClick = { tripToDelete = trip },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }

    tripToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { tripToDelete = null },
            title = { Text("Supprimer ce trajet ?") },
            text = { Text("Cette action est définitive. Les données supprimées ne pourront pas être restaurées.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTrip(target.id)
                        tripToDelete = null
                    },
                ) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { tripToDelete = null }) {
                    Text("Annuler")
                }
            },
        )
    }
}

@Composable
private fun TripItemCard(
    trip: TripEntity,
    onDeleteClick: () -> Unit,
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.FRANCE) }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.FRANCE) }

    val dateLabel = dateFormat.format(Date(trip.startTimeMillis))
    val rangeTime = "${timeFormat.format(Date(trip.startTimeMillis))} → ${timeFormat.format(Date(trip.endTimeMillis))}"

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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "$rangeTime • ${trip.source}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Supprimer le trajet",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MiniMetric(
                    label = "Durée",
                    value = VehicleCalculations.formatDuration(trip.durationMillis),
                    icon = Icons.Filled.Schedule,
                    modifier = Modifier.weight(1f),
                )
                MiniMetric(
                    label = "Distance",
                    value = if (trip.distanceKm != null) {
                        "${VehicleCalculations.formatDecimal(trip.distanceKm, 2)} km"
                    } else {
                        VehicleCalculations.NOT_AVAILABLE
                    },
                    icon = Icons.Filled.Route,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MiniMetric(
                    label = "Vitesse moy.",
                    value = if (trip.averageSpeedKmh != null) {
                        "${VehicleCalculations.formatDecimal(trip.averageSpeedKmh, 1)} km/h"
                    } else {
                        VehicleCalculations.NOT_AVAILABLE
                    },
                    icon = Icons.Filled.Speed,
                    modifier = Modifier.weight(1f),
                )
                MiniMetric(
                    label = "Variation carb.",
                    value = VehicleCalculations.formatFuelDelta(trip.fuelDeltaPercent),
                    icon = Icons.Filled.LocalGasStation,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MiniMetric(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Column {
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
}
