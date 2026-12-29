package com.example.data.source

import com.example.domain.model.DataAvailabilityStatus
import com.example.domain.model.DataSourceType
import com.example.domain.model.DiagnosticEvent
import com.example.domain.model.SourceConnectionState
import com.example.domain.model.TelemetryValue
import com.example.domain.model.VehicleTelemetrySnapshot
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Implémentation OBD-II (ELM327 Bluetooth) — réservée à la Phase 2.
 * Aucune valeur inventée : tous les capteurs retournent explicitement DataAvailabilityStatus.PHASE_2.
 */
class Obd2VehicleDataSource : VehicleDataSource {

    override val sourceType: DataSourceType = DataSourceType.OBD_II

    private val _telemetry = MutableStateFlow(buildStubSnapshot())
    override val telemetry: StateFlow<VehicleTelemetrySnapshot> = _telemetry.asStateFlow()

    private val _diagnosticEvents = MutableSharedFlow<DiagnosticEvent>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val diagnosticEvents: Flow<DiagnosticEvent> = _diagnosticEvents.asSharedFlow()

    override fun start() {
        _telemetry.value = buildStubSnapshot()
        _diagnosticEvents.tryEmit(
            DiagnosticEvent(
                source = sourceType,
                metricKey = "obd2",
                status = DataAvailabilityStatus.PHASE_2,
                message = "Adaptateur ELM327 Bluetooth prévu en Phase 2 (non activé en Phase 1)",
            ),
        )
    }

    override fun stop() {
        // Aucun socket Bluetooth ouvert en Phase 1.
    }

    private fun buildStubSnapshot(): VehicleTelemetrySnapshot = VehicleTelemetrySnapshot(
        source = DataSourceType.OBD_II,
        connectionState = SourceConnectionState.PHASE_2_STUB,
        speedKmh = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2),
        rawSpeedKmh = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2),
        fuelPercent = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2),
        fuelLow = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2),
        rangeKm = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2),
        odometerKm = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2),
        engineRpm = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2),
        coolantTempC = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2),
        lastUpdatedMillis = System.currentTimeMillis(),
    )
}
