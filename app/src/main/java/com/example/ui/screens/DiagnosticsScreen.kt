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
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.DiagnosticLogEntity
import com.example.data.source.AndroidAutoVehicleDataSource
import com.example.domain.model.DataAvailabilityStatus
import com.example.domain.model.VehicleCalculations
import com.example.ui.OctaviaUiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiagnosticsScreen(
    uiState: OctaviaUiState,
    onRefreshPermissions: () -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onClearLogs: () -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val telemetry = uiState.telemetry

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Diagnostic",
                subtitle = "Statut CarValue en direct et permissions Android Auto",
                trailing = {
                    IconButton(
                        onClick = onRefreshPermissions,
                        modifier = Modifier.testTag("refresh_permissions_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Actualiser les permissions",
                        )
                    }
                },
            )
        }

        // Préférence thème sombre / clair
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DarkMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "Thème Cockpit sombre",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Palette Škoda Émeraude & Vert Électrique",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = uiState.darkTheme,
                        onCheckedChange = onToggleTheme,
                        modifier = Modifier.testTag("theme_switch"),
                    )
                }
            }
        }

        // Statut des 3 permissions Android Auto
        item {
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
                    Text(
                        text = "Permissions Android Auto (Car App API 3+)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    AndroidAutoVehicleDataSource.REQUIRED_PERMISSIONS.forEach { permission ->
                        val granted = telemetry.permissionsGranted[permission] == true
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = permission.substringAfterLast('.'),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                Text(
                                    text = permission,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (granted) MaterialTheme.colorScheme.primary else StatusError,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (granted) "Accordée" else "À autoriser",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (granted) MaterialTheme.colorScheme.primary else StatusError,
                                )
                            }
                        }
                    }
                    Text(
                        text = "Astuce : les autorisations CAR_* sont demandées directement sur l'écran Android Auto au premier lancement.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Tableau en direct du statut CarValue de chaque donnée
        item {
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
                    Text(
                        text = "Statut de chaque donnée (CarValue.status)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    DiagnosticMetricRow(
                        label = "Carburant (%)",
                        value = VehicleCalculations.formatFuelPercent(telemetry.fuelPercent),
                        status = telemetry.fuelPercent.status,
                        rawCode = telemetry.fuelPercent.rawCarValueStatus,
                    )
                    DiagnosticMetricRow(
                        label = "Autonomie restante",
                        value = VehicleCalculations.formatRangeKm(telemetry.rangeKm),
                        status = telemetry.rangeKm.status,
                        rawCode = telemetry.rangeKm.rawCarValueStatus,
                    )
                    DiagnosticMetricRow(
                        label = "Réserve carburant basse",
                        value = when {
                            !telemetry.fuelLow.isAvailable -> VehicleCalculations.NOT_AVAILABLE
                            telemetry.fuelLow.value == true -> "Oui"
                            else -> "Non"
                        },
                        status = telemetry.fuelLow.status,
                        rawCode = telemetry.fuelLow.rawCarValueStatus,
                    )
                    DiagnosticMetricRow(
                        label = "Vitesse affichée",
                        value = VehicleCalculations.formatSpeed(telemetry.speedKmh),
                        status = telemetry.speedKmh.status,
                        rawCode = telemetry.speedKmh.rawCarValueStatus,
                    )
                    DiagnosticMetricRow(
                        label = "Vitesse brute",
                        value = VehicleCalculations.formatSpeed(telemetry.rawSpeedKmh),
                        status = telemetry.rawSpeedKmh.status,
                        rawCode = telemetry.rawSpeedKmh.rawCarValueStatus,
                    )
                    DiagnosticMetricRow(
                        label = "Kilométrage (Odomètre)",
                        value = VehicleCalculations.formatOdometerKm(telemetry.odometerKm),
                        status = telemetry.odometerKm.status,
                        rawCode = telemetry.odometerKm.rawCarValueStatus,
                    )
                    DiagnosticMetricRow(
                        label = "Régime moteur (OBD-II)",
                        value = VehicleCalculations.NOT_AVAILABLE,
                        status = telemetry.engineRpm.status,
                        rawCode = telemetry.engineRpm.rawCarValueStatus,
                    )
                    DiagnosticMetricRow(
                        label = "Température liquide (OBD-II)",
                        value = VehicleCalculations.NOT_AVAILABLE,
                        status = telemetry.coolantTempC.status,
                        rawCode = telemetry.coolantTempC.rawCarValueStatus,
                    )
                }
            }
        }

        // Carte Phase 2 ELM327 Bluetooth
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = StatusInfo.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, StatusInfo.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bluetooth,
                        contentDescription = null,
                        tint = StatusInfo,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Phase 2 — Adaptateur ELM327 Bluetooth",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "L'interface VehicleDataSource est prête (Obd2VehicleDataSource). La détection des PID (vitesse, régime moteur, température, carburant) sera ajoutée à votre demande.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Journal d'événements
        item {
            SectionHeader(
                title = "Journal d'événements",
                subtitle = "${uiState.diagnostics.size} entrée(s) récente(s)",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onClearLogs,
                            enabled = uiState.diagnostics.isNotEmpty(),
                            modifier = Modifier.testTag("clear_logs_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Effacer le journal",
                            )
                        }
                        FilledTonalButton(
                            onClick = onExportCsv,
                            enabled = uiState.diagnostics.isNotEmpty(),
                            modifier = Modifier.testTag("export_diagnostics_csv_button"),
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("CSV")
                        }
                    }
                },
            )
        }

        if (uiState.diagnostics.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.ErrorOutline,
                    title = "Journal vide",
                    description = "Les changements de source, statuts CarValue et erreurs de permission apparaîtront ici automatiquement.",
                )
            }
        } else {
            items(uiState.diagnostics, key = { it.id }) { entry ->
                DiagnosticLogRow(entry)
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun DiagnosticMetricRow(
    label: String,
    value: String,
    status: DataAvailabilityStatus,
    rawCode: Int?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (rawCode != null) "$value • code $rawCode" else value,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StatusPill(status = status)
    }
}

@Composable
private fun DiagnosticLogRow(entry: DiagnosticLogEntity) {
    val timeFormat = remember { SimpleDateFormat("dd/MM HH:mm:ss", Locale.FRANCE) }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${entry.metricKey} • ${entry.status}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = timeFormat.format(Date(entry.timestampMillis)),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (entry.rawStatusCode != null) {
                    "Source : ${entry.source} • CarValue.status=${entry.rawStatusCode}"
                } else {
                    "Source : ${entry.source}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
