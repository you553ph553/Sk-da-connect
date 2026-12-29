package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.DataSourceType
import com.example.domain.model.SimulationScenario
import com.example.domain.model.VehicleCalculations
import com.example.ui.OctaviaUiState
import com.example.ui.components.FuelGaugeCard
import com.example.ui.components.OctaviaHeroBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SpeedometerGaugeCard
import com.example.ui.components.TelemetryKpiCard
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo

@Composable
fun DashboardScreen(
    uiState: OctaviaUiState,
    onSelectSource: (DataSourceType) -> Unit,
    onSelectScenario: (SimulationScenario) -> Unit,
    onToggleTrip: () -> Unit,
    onCancelTrip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val telemetry = uiState.telemetry
    val isSimulation = uiState.activeSource == DataSourceType.SIMULATION
    val isObd2 = uiState.activeSource == DataSourceType.OBD_II
    val isTripActive = uiState.activeTrip != null

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            OctaviaHeroBanner(
                sourceBadge = when (uiState.activeSource) {
                    DataSourceType.ANDROID_AUTO -> "ANDROID AUTO"
                    DataSourceType.SIMULATION -> "SIMULATION"
                    DataSourceType.OBD_II -> "OBD-II PHASE 2"
                },
                connectionLabel = telemetry.connectionState.labelFr,
                isLive = telemetry.speedKmh.isAvailable || telemetry.fuelPercent.isAvailable || telemetry.odometerKm.isAvailable,
                isSimulation = isSimulation,
            )
        }

        // Sélecteur de source VehicleDataSource (Android Auto / Simulation / OBD-II)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SOURCE DE DONNÉES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    DataSourceType.entries.forEachIndexed { index, source ->
                        val selected = uiState.activeSource == source
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = DataSourceType.entries.size,
                            ),
                            onClick = { onSelectSource(source) },
                            selected = selected,
                            icon = {
                                SegmentedButtonDefaults.Icon(active = selected) {
                                    val icon = when (source) {
                                        DataSourceType.ANDROID_AUTO -> Icons.Filled.DirectionsCar
                                        DataSourceType.SIMULATION -> Icons.Outlined.Science
                                        DataSourceType.OBD_II -> Icons.Filled.Bluetooth
                                    }
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            },
                            modifier = Modifier.testTag("source_btn_${source.name.lowercase()}"),
                        ) {
                            Text(
                                text = when (source) {
                                    DataSourceType.ANDROID_AUTO -> "Auto"
                                    DataSourceType.SIMULATION -> "Simul."
                                    DataSourceType.OBD_II -> "OBD-II"
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Bannière informative selon la source active
        item {
            AnimatedVisibility(visible = isSimulation) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = StatusAmber.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Science,
                                contentDescription = null,
                                tint = StatusAmber,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Mode Simulation actif : valeurs fictives pour tester sans voiture.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SimulationScenario.entries.forEach { scenario ->
                            FilterChip(
                                selected = uiState.simulationScenario == scenario,
                                onClick = { onSelectScenario(scenario) },
                                label = { Text(scenario.labelFr) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.testTag("scenario_${scenario.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isObd2) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = StatusInfo.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, StatusInfo.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = StatusInfo,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "ELM327 Bluetooth prévu en Phase 2 : toutes les données affichent « Non disponible ».",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Bouton d'enregistrement de trajet
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = if (isTripActive) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = BorderStroke(
                    1.dp,
                    if (isTripActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isTripActive) "Trajet en cours" else "Enregistrer un trajet",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isTripActive) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Text(
                            text = if (isTripActive) {
                                val dist = VehicleCalculations.computeTripDistanceKm(
                                    uiState.activeTrip?.startOdometerKm,
                                    telemetry.odometerKm.takeIf { it.isAvailable }?.value,
                                )
                                "${VehicleCalculations.formatDuration(uiState.activeTripElapsedMillis)} • ${
                                    if (dist != null) "${VehicleCalculations.formatDecimal(dist, 2)} km" else VehicleCalculations.NOT_AVAILABLE
                                }"
                            } else {
                                "Durée, distance, vitesse moy. et variation carburant"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isTripActive) {
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isTripActive) {
                            IconButton(
                                onClick = onCancelTrip,
                                modifier = Modifier.testTag("cancel_trip_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Annuler le trajet",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Button(
                            onClick = onToggleTrip,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isTripActive) StatusError else MaterialTheme.colorScheme.primary,
                                contentColor = if (isTripActive) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.testTag("toggle_trip_button"),
                        ) {
                            Icon(
                                imageVector = if (isTripActive) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isTripActive) "Arrêter" else "Démarrer")
                        }
                    }
                }
            }
        }

        // Tableau de bord en direct
        item {
            SectionHeader(
                title = "Télémétrie en direct",
                subtitle = "Valeurs vérifiées • « Non disponible » si le capteur ne répond pas",
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SpeedometerGaugeCard(
                    speedKmh = telemetry.speedKmh.value,
                    status = telemetry.speedKmh.status,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            FuelGaugeCard(
                fuelPercent = telemetry.fuelPercent.value,
                rangeKm = telemetry.rangeKm.value,
                isLow = telemetry.fuelLow.takeIf { it.isAvailable }?.value,
                status = telemetry.fuelPercent.status,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TelemetryKpiCard(
                    label = "KILOMÉTRAGE",
                    value = VehicleCalculations.formatOdometerKm(telemetry.odometerKm),
                    subtitle = telemetry.odometerKm.status.labelFr,
                    icon = Icons.Filled.Route,
                    status = telemetry.odometerKm.status,
                    modifier = Modifier.weight(1f),
                )
                TelemetryKpiCard(
                    label = "VITESSE BRUTE",
                    value = VehicleCalculations.formatSpeed(telemetry.rawSpeedKmh),
                    subtitle = telemetry.rawSpeedKmh.status.labelFr,
                    icon = Icons.Filled.Speed,
                    status = telemetry.rawSpeedKmh.status,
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
                    label = "RÉGIME MOTEUR",
                    value = if (telemetry.engineRpm.isAvailable) "${telemetry.engineRpm.value} tr/min" else VehicleCalculations.NOT_AVAILABLE,
                    subtitle = "ELM327 (Phase 2)",
                    icon = Icons.Filled.DirectionsCar,
                    status = telemetry.engineRpm.status,
                    accent = StatusInfo,
                    modifier = Modifier.weight(1f),
                )
                TelemetryKpiCard(
                    label = "TEMP. LIQUIDE",
                    value = if (telemetry.coolantTempC.isAvailable) "${VehicleCalculations.formatDecimal(telemetry.coolantTempC.value, 0)} °C" else VehicleCalculations.NOT_AVAILABLE,
                    subtitle = "ELM327 (Phase 2)",
                    icon = Icons.Filled.Thermostat,
                    status = telemetry.coolantTempC.status,
                    accent = StatusInfo,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Synthèse rapide pleins MAD
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TelemetryKpiCard(
                    label = "CONSO. MOY.",
                    value = VehicleCalculations.formatConsumption(uiState.averageConsumptionLPer100Km),
                    subtitle = "Basée sur les pleins",
                    icon = Icons.Filled.LocalGasStation,
                    modifier = Modifier.weight(1f),
                )
                TelemetryKpiCard(
                    label = "COÛT AU KM",
                    value = VehicleCalculations.formatCostPerKmMad(uiState.averageCostPerKmMad),
                    subtitle = "En dirhams (MAD)",
                    icon = Icons.Filled.LocalGasStation,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}
