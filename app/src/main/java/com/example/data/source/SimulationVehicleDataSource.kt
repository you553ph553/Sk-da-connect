package com.example.data.source

import com.example.domain.model.DataAvailabilityStatus
import com.example.domain.model.DataSourceType
import com.example.domain.model.DiagnosticEvent
import com.example.domain.model.SimulationScenario
import com.example.domain.model.SourceConnectionState
import com.example.domain.model.TelemetryValue
import com.example.domain.model.VehicleTelemetrySnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Mode Simulation pour tester OctaviaData sans voiture.
 * Permet également le scénario "Capteurs partiels" pour vérifier l'affichage "Non disponible".
 * Les valeurs sont explicitement étiquetées SIMULATION.
 */
class SimulationVehicleDataSource(
    initialScenario: SimulationScenario = SimulationScenario.ROUTE_NATIONALE,
) : VehicleDataSource {

    override val sourceType: DataSourceType = DataSourceType.SIMULATION

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var simJob: Job? = null

    private var currentScenario: SimulationScenario = initialScenario
    private var tickCount = 0L
    private var odometerKm = 84_215.4
    private var fuelPercent = 64.5
    private val fullTankRangeKm = 860.0

    private val _telemetry = MutableStateFlow(
        VehicleTelemetrySnapshot(
            source = DataSourceType.SIMULATION,
            connectionState = SourceConnectionState.IDLE,
        ),
    )
    override val telemetry: StateFlow<VehicleTelemetrySnapshot> = _telemetry.asStateFlow()

    private val _diagnosticEvents = MutableSharedFlow<DiagnosticEvent>(
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val diagnosticEvents: Flow<DiagnosticEvent> = _diagnosticEvents.asSharedFlow()

    override fun start() {
        if (simJob?.isActive == true) return
        emitEvent(
            metricKey = "simulation",
            status = DataAvailabilityStatus.SUCCESS,
            message = "Mode simulation démarré — scénario ${currentScenario.labelFr}",
        )
        emitTick()
        simJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                tickCount += 1L
                emitTick()
            }
        }
    }

    override fun stop() {
        simJob?.cancel()
        simJob = null
        _telemetry.value = _telemetry.value.copy(
            connectionState = SourceConnectionState.IDLE,
        )
        emitEvent(
            metricKey = "simulation",
            status = DataAvailabilityStatus.DISCONNECTED,
            message = "Mode simulation mis en pause",
        )
    }

    override fun setSimulationScenario(scenario: SimulationScenario) {
        if (currentScenario == scenario) return
        currentScenario = scenario
        emitEvent(
            metricKey = "scenario",
            status = if (scenario == SimulationScenario.PARTIEL) {
                DataAvailabilityStatus.UNIMPLEMENTED
            } else {
                DataAvailabilityStatus.SUCCESS
            },
            message = "Scénario simulé : ${scenario.labelFr} (${scenario.descriptionFr})",
        )
        emitTick()
    }

    private fun emitTick() {
        val now = System.currentTimeMillis()
        val wave = sin(tickCount / 5.0 * PI / 2.0)

        val targetSpeedKmh = when (currentScenario) {
            SimulationScenario.VILLE -> (28.0 + 22.0 * wave).coerceIn(0.0, 56.0)
            SimulationScenario.ROUTE_NATIONALE -> (82.0 + 12.0 * wave).coerceIn(60.0, 96.0)
            SimulationScenario.AUTOROUTE -> (118.0 + 6.0 * wave).coerceIn(108.0, 126.0)
            SimulationScenario.PARTIEL -> (74.0 + 10.0 * wave).coerceIn(50.0, 88.0)
        }

        // Progression physique réaliste (km/h -> km/s)
        val deltaDistanceKm = targetSpeedKmh / 3600.0
        odometerKm += deltaDistanceKm

        // Consommation réaliste ~5,4–6,8 L/100 km sur réservoir 45 L (Octavia 2020)
        val lPer100 = when (currentScenario) {
            SimulationScenario.VILLE -> 6.8
            SimulationScenario.ROUTE_NATIONALE -> 5.1
            SimulationScenario.AUTOROUTE -> 5.9
            SimulationScenario.PARTIEL -> 5.5
        }
        val litersBurned = (deltaDistanceKm * lPer100) / 100.0
        val percentDrop = (litersBurned / 45.0) * 100.0
        fuelPercent = (fuelPercent - percentDrop).let { if (it < 12.0) 82.0 else it }
        val rangeKm = (fuelPercent / 100.0) * fullTankRangeKm
        val isLow = fuelPercent <= 15.0

        val partial = currentScenario == SimulationScenario.PARTIEL

        val speedVal = TelemetryValue.available(
            value = targetSpeedKmh,
            timestampMillis = now,
            rawCarValueStatus = 1,
            detail = "Simulation (${currentScenario.labelFr})",
        )
        val rawSpeedVal = if (partial) {
            TelemetryValue.unavailable(
                status = DataAvailabilityStatus.UNIMPLEMENTED,
                rawCarValueStatus = 2,
                detail = "Simulé : vitesse brute non supportée",
                timestampMillis = now,
            )
        } else {
            TelemetryValue.available(
                value = targetSpeedKmh * 0.96,
                timestampMillis = now,
                rawCarValueStatus = 1,
            )
        }
        val fuelVal = if (partial) {
            TelemetryValue.unavailable(
                status = DataAvailabilityStatus.UNIMPLEMENTED,
                rawCarValueStatus = 2,
                detail = "Simulé : niveau carburant non fourni par le véhicule",
                timestampMillis = now,
            )
        } else {
            TelemetryValue.available(
                value = fuelPercent,
                timestampMillis = now,
                rawCarValueStatus = 1,
            )
        }
        val fuelLowVal = if (partial) {
            TelemetryValue.unavailable(
                status = DataAvailabilityStatus.UNAVAILABLE,
                rawCarValueStatus = 3,
                timestampMillis = now,
            )
        } else {
            TelemetryValue.available(
                value = isLow,
                timestampMillis = now,
                rawCarValueStatus = 1,
            )
        }
        val rangeVal = if (partial) {
            TelemetryValue.unavailable(
                status = DataAvailabilityStatus.UNAVAILABLE,
                rawCarValueStatus = 3,
                detail = "Simulé : autonomie indisponible",
                timestampMillis = now,
            )
        } else {
            TelemetryValue.available(
                value = rangeKm,
                timestampMillis = now,
                rawCarValueStatus = 1,
            )
        }
        val odoVal = TelemetryValue.available(
            value = odometerKm,
            timestampMillis = now,
            rawCarValueStatus = 1,
        )

        _telemetry.value = VehicleTelemetrySnapshot(
            source = DataSourceType.SIMULATION,
            connectionState = SourceConnectionState.SIMULATING,
            speedKmh = speedVal,
            rawSpeedKmh = rawSpeedVal,
            fuelPercent = fuelVal,
            fuelLow = fuelLowVal,
            rangeKm = rangeVal,
            odometerKm = odoVal,
            engineRpm = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2, timestampMillis = now),
            coolantTempC = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2, timestampMillis = now),
            lastUpdatedMillis = now,
            permissionsGranted = mapOf(
                AndroidAutoVehicleDataSource.PERMISSION_CAR_FUEL to true,
                AndroidAutoVehicleDataSource.PERMISSION_CAR_SPEED to true,
                AndroidAutoVehicleDataSource.PERMISSION_CAR_MILEAGE to true,
            ),
        )
    }

    private fun emitEvent(metricKey: String, status: DataAvailabilityStatus, message: String) {
        _diagnosticEvents.tryEmit(
            DiagnosticEvent(
                source = sourceType,
                metricKey = metricKey,
                status = status,
                message = message,
            ),
        )
    }
}
