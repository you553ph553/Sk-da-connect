package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.export.CsvExporter
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.RefuelEntity
import com.example.data.local.TripEntity
import com.example.data.repository.ActiveTripRecording
import com.example.data.repository.OctaviaRepository
import com.example.domain.model.ComputedRefuelStats
import com.example.domain.model.DataSourceType
import com.example.domain.model.MonthlySummary
import com.example.domain.model.RefuelRecordInput
import com.example.domain.model.SimulationScenario
import com.example.domain.model.TripSummaryInput
import com.example.domain.model.VehicleCalculations
import com.example.domain.model.VehicleTelemetrySnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class OctaviaUiState(
    val telemetry: VehicleTelemetrySnapshot = VehicleTelemetrySnapshot(),
    val activeSource: DataSourceType = DataSourceType.SIMULATION,
    val simulationScenario: SimulationScenario = SimulationScenario.ROUTE_NATIONALE,
    val darkTheme: Boolean = true,
    val activeTrip: ActiveTripRecording? = null,
    val activeTripElapsedMillis: Long = 0L,
    val trips: List<TripEntity> = emptyList(),
    val refuels: List<RefuelEntity> = emptyList(),
    val refuelStatsById: Map<Long, ComputedRefuelStats> = emptyMap(),
    val monthlySummaries: List<MonthlySummary> = emptyList(),
    val diagnostics: List<DiagnosticLogEntity> = emptyList(),
    val totalSpentMad: Double = 0.0,
    val totalLiters: Double = 0.0,
    val averageConsumptionLPer100Km: Double? = null,
    val averageCostPerKmMad: Double? = null,
)

class OctaviaViewModel(
    private val repository: OctaviaRepository,
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _activeTripElapsedMillis = MutableStateFlow(0L)

    init {
        viewModelScope.launch {
            val prefs = repository.preferences.first()
            repository.initializeWithPreferences(prefs)
        }
        viewModelScope.launch {
            while (isActive) {
                val trip = repository.activeTrip.value
                _activeTripElapsedMillis.value = if (trip != null) {
                    (System.currentTimeMillis() - trip.startTimeMillis).coerceAtLeast(0L)
                } else {
                    0L
                }
                delay(1_000L)
            }
        }
    }

    private data class CoreRecords(
        val trips: List<TripEntity>,
        val refuels: List<RefuelEntity>,
        val diagnostics: List<DiagnosticLogEntity>,
        val activeTrip: ActiveTripRecording?,
        val elapsedMillis: Long,
    )

    private val coreRecordsFlow = combine(
        repository.trips,
        repository.refuels,
        repository.diagnostics,
        repository.activeTrip,
        _activeTripElapsedMillis,
    ) { trips, refuels, diagnostics, activeTrip, elapsed ->
        CoreRecords(trips, refuels, diagnostics, activeTrip, elapsed)
    }

    val uiState: StateFlow<OctaviaUiState> = combine(
        repository.activeTelemetry,
        repository.activeSourceType,
        repository.preferences,
        coreRecordsFlow,
    ) { telemetry, activeSource, prefs, records ->
        val refuelInputs = records.refuels.map {
            RefuelRecordInput(
                id = it.id,
                timestampMillis = it.timestampMillis,
                liters = it.liters,
                totalPriceMad = it.totalPriceMad,
                odometerKm = it.odometerKm,
                isFullTank = it.isFullTank,
            )
        }
        val computedStatsList = VehicleCalculations.computeRefuelStats(refuelInputs)
        val statsMap = computedStatsList.associateBy { it.id }

        val tripInputs = records.trips.map {
            TripSummaryInput(startTimeMillis = it.startTimeMillis, distanceKm = it.distanceKm)
        }
        val monthlySummaries = VehicleCalculations.computeMonthlySummaries(
            trips = tripInputs,
            refuels = refuelInputs,
            computedStats = statsMap,
        )

        val totalSpentMad = records.refuels.sumOf { it.totalPriceMad }
        val totalLiters = records.refuels.sumOf { it.liters }

        val validStats = computedStatsList.filter {
            it.distanceSincePreviousKm != null && it.distanceSincePreviousKm > 0.0 && it.consumptionLPer100Km != null
        }
        val weightedDist = validStats.sumOf { it.distanceSincePreviousKm ?: 0.0 }
        val avgConsumption = if (weightedDist > 0.0) {
            validStats.sumOf { (it.consumptionLPer100Km ?: 0.0) * (it.distanceSincePreviousKm ?: 0.0) } / weightedDist
        } else {
            null
        }
        val avgCostPerKm = if (weightedDist > 0.0) {
            validStats.sumOf { (it.costPerKmMad ?: 0.0) * (it.distanceSincePreviousKm ?: 0.0) } / weightedDist
        } else {
            null
        }

        OctaviaUiState(
            telemetry = telemetry,
            activeSource = activeSource,
            simulationScenario = prefs.simulationScenario,
            darkTheme = prefs.darkTheme,
            activeTrip = records.activeTrip,
            activeTripElapsedMillis = records.elapsedMillis,
            trips = records.trips,
            refuels = records.refuels,
            refuelStatsById = statsMap,
            monthlySummaries = monthlySummaries,
            diagnostics = records.diagnostics,
            totalSpentMad = totalSpentMad,
            totalLiters = totalLiters,
            averageConsumptionLPer100Km = avgConsumption,
            averageCostPerKmMad = avgCostPerKm,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = OctaviaUiState(),
    )

    fun switchSource(type: DataSourceType) {
        repository.switchSource(type)
        _messages.tryEmit("Source active : ${type.labelFr}")
    }

    fun selectScenario(scenario: SimulationScenario) {
        repository.setSimulationScenario(scenario)
    }

    fun toggleTheme(dark: Boolean) {
        repository.setDarkTheme(dark)
    }

    fun toggleTripRecording() {
        val currentState = uiState.value
        if (currentState.activeTrip == null) {
            repository.startTripRecording(currentState.telemetry)
            _activeTripElapsedMillis.value = 0L
            _messages.tryEmit("Enregistrement du trajet démarré")
        } else {
            viewModelScope.launch {
                val saved = repository.stopAndSaveTrip(currentState.telemetry)
                _activeTripElapsedMillis.value = 0L
                if (saved != null) {
                    _messages.tryEmit("Trajet enregistré (${VehicleCalculations.formatDuration(saved.durationMillis)})")
                }
            }
        }
    }

    fun cancelTripRecording() {
        repository.cancelTripRecording()
        _activeTripElapsedMillis.value = 0L
        _messages.tryEmit("Enregistrement annulé")
    }

    fun deleteTrip(id: Long) {
        viewModelScope.launch {
            repository.deleteTrip(id)
            _messages.tryEmit("Trajet supprimé")
        }
    }

    fun addRefuel(
        liters: Double,
        totalPriceMad: Double,
        odometerKm: Double,
        isFullTank: Boolean,
        station: String,
        notes: String,
        timestampMillis: Long = System.currentTimeMillis(),
    ) {
        viewModelScope.launch {
            repository.addRefuel(
                timestampMillis = timestampMillis,
                liters = liters,
                totalPriceMad = totalPriceMad,
                odometerKm = odometerKm,
                isFullTank = isFullTank,
                station = station,
                notes = notes,
            )
            _messages.tryEmit("Plein enregistré (${VehicleCalculations.formatMad(totalPriceMad)})")
        }
    }

    fun deleteRefuel(id: Long) {
        viewModelScope.launch {
            repository.deleteRefuel(id)
            _messages.tryEmit("Plein supprimé")
        }
    }

    fun clearDiagnostics() {
        viewModelScope.launch {
            repository.clearDiagnostics()
            _messages.tryEmit("Journal de diagnostic effacé")
        }
    }

    fun refreshPermissions() {
        repository.refreshAndroidAutoPermissions()
    }

    fun exportTripsCsv(context: Context) {
        val state = uiState.value
        val content = CsvExporter.buildTripsCsv(state.trips)
        CsvExporter.shareCsv(context, "octaviadata_trajets.csv", content, "Exporter les trajets (CSV)")
            .onFailure { _messages.tryEmit("Échec de l'export CSV : ${it.message}") }
    }

    fun exportRefuelsCsv(context: Context) {
        val state = uiState.value
        val content = CsvExporter.buildRefuelsCsv(state.refuels, state.refuelStatsById)
        CsvExporter.shareCsv(context, "octaviadata_pleins.csv", content, "Exporter les pleins (CSV)")
            .onFailure { _messages.tryEmit("Échec de l'export CSV : ${it.message}") }
    }

    fun exportDiagnosticsCsv(context: Context) {
        val state = uiState.value
        val content = CsvExporter.buildDiagnosticsCsv(state.diagnostics)
        CsvExporter.shareCsv(context, "octaviadata_diagnostic.csv", content, "Exporter le diagnostic (CSV)")
            .onFailure { _messages.tryEmit("Échec de l'export CSV : ${it.message}") }
    }

    class Factory(private val repository: OctaviaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OctaviaViewModel(repository) as T
        }
    }
}
