package com.example.data.source

import com.example.domain.model.DataSourceType
import com.example.domain.model.DiagnosticEvent
import com.example.domain.model.SimulationScenario
import com.example.domain.model.VehicleTelemetrySnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Interface commune des 3 sources de données véhicule :
 * 1) Android Auto (Car App Library / CarHardwareManager)
 * 2) Simulation (test sans voiture)
 * 3) OBD-II (ELM327 Bluetooth — Phase 2)
 */
interface VehicleDataSource {
    val sourceType: DataSourceType
    val telemetry: StateFlow<VehicleTelemetrySnapshot>
    val diagnosticEvents: Flow<DiagnosticEvent>

    fun start()
    fun stop()

    fun setSimulationScenario(scenario: SimulationScenario) {}
}
