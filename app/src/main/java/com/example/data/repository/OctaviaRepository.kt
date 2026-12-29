package com.example.data.repository

import com.example.data.local.DiagnosticDao
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.RefuelDao
import com.example.data.local.RefuelEntity
import com.example.data.local.TripDao
import com.example.data.local.TripEntity
import com.example.data.local.UserPreferences
import com.example.data.local.VehiclePreferencesRepository
import com.example.data.source.AndroidAutoVehicleDataSource
import com.example.data.source.Obd2VehicleDataSource
import com.example.data.source.SimulationVehicleDataSource
import com.example.data.source.VehicleDataSource
import com.example.domain.model.DataSourceType
import com.example.domain.model.DiagnosticEvent
import com.example.domain.model.SimulationScenario
import com.example.domain.model.VehicleCalculations
import com.example.domain.model.VehicleTelemetrySnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Trajet actuellement en cours d'enregistrement.
 */
data class ActiveTripRecording(
    val startTimeMillis: Long,
    val startOdometerKm: Double?,
    val startFuelPercent: Double?,
    val source: DataSourceType,
)

/**
 * Dépôt central coordonnant :
 * - Les 3 implémentations VehicleDataSource (Android Auto, Simulation, OBD-II)
 * - La persistance Room (trajets, pleins en MAD, diagnostics)
 * - L'enregistrement des trajets sans jamais inventer une donnée manquante
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OctaviaRepository(
    private val tripDao: TripDao,
    private val refuelDao: RefuelDao,
    private val diagnosticDao: DiagnosticDao,
    private val preferencesRepository: VehiclePreferencesRepository,
    val androidAutoDataSource: AndroidAutoVehicleDataSource,
    private val simulationDataSource: SimulationVehicleDataSource,
    private val obd2DataSource: Obd2VehicleDataSource,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val sources: Map<DataSourceType, VehicleDataSource> = mapOf(
        DataSourceType.ANDROID_AUTO to androidAutoDataSource,
        DataSourceType.SIMULATION to simulationDataSource,
        DataSourceType.OBD_II to obd2DataSource,
    )

    private val _activeSourceType = MutableStateFlow(DataSourceType.SIMULATION)
    val activeSourceType: StateFlow<DataSourceType> = _activeSourceType.asStateFlow()

    val activeTelemetry: Flow<VehicleTelemetrySnapshot> = _activeSourceType.flatMapLatest { type ->
        sources.getValue(type).telemetry
    }

    val trips: Flow<List<TripEntity>> = tripDao.observeAll()
    val refuels: Flow<List<RefuelEntity>> = refuelDao.observeAll()
    val diagnostics: Flow<List<DiagnosticLogEntity>> = diagnosticDao.observeRecent()
    val preferences: Flow<UserPreferences> = preferencesRepository.preferences

    private val _activeTrip = MutableStateFlow<ActiveTripRecording?>(null)
    val activeTrip: StateFlow<ActiveTripRecording?> = _activeTrip.asStateFlow()

    init {
        // Journalisation automatique des événements de diagnostic provenant des 3 sources
        scope.launch {
            merge(
                androidAutoDataSource.diagnosticEvents,
                simulationDataSource.diagnosticEvents,
                obd2DataSource.diagnosticEvents,
            ).collect { event ->
                persistDiagnostic(event)
            }
        }
    }

    fun initializeWithPreferences(prefs: UserPreferences) {
        simulationDataSource.setSimulationScenario(prefs.simulationScenario)
        switchSource(prefs.selectedSource, persist = false)
    }

    fun switchSource(type: DataSourceType, persist: Boolean = true) {
        val current = _activeSourceType.value
        if (current != type) {
            sources.getValue(current).stop()
        }
        _activeSourceType.value = type
        sources.getValue(type).start()
        if (persist) {
            scope.launch { preferencesRepository.setSelectedSource(type) }
        }
    }

    fun setSimulationScenario(scenario: SimulationScenario) {
        simulationDataSource.setSimulationScenario(scenario)
        scope.launch { preferencesRepository.setSimulationScenario(scenario) }
    }

    fun setDarkTheme(enabled: Boolean) {
        scope.launch { preferencesRepository.setDarkTheme(enabled) }
    }

    fun startTripRecording(currentSnapshot: VehicleTelemetrySnapshot) {
        if (_activeTrip.value != null) return
        _activeTrip.value = ActiveTripRecording(
            startTimeMillis = System.currentTimeMillis(),
            startOdometerKm = currentSnapshot.odometerKm.takeIf { it.isAvailable }?.value,
            startFuelPercent = currentSnapshot.fuelPercent.takeIf { it.isAvailable }?.value,
            source = currentSnapshot.source,
        )
    }

    suspend fun stopAndSaveTrip(currentSnapshot: VehicleTelemetrySnapshot): TripEntity? {
        val recording = _activeTrip.value ?: return null
        _activeTrip.value = null

        val endTime = System.currentTimeMillis()
        val duration = (endTime - recording.startTimeMillis).coerceAtLeast(1_000L)
        val endOdo = currentSnapshot.odometerKm.takeIf { it.isAvailable }?.value
        val endFuel = currentSnapshot.fuelPercent.takeIf { it.isAvailable }?.value

        // Calculs stricts : null si une donnée source est absente (jamais inventée)
        val distanceKm = VehicleCalculations.computeTripDistanceKm(recording.startOdometerKm, endOdo)
        val avgSpeedKmh = VehicleCalculations.computeAverageSpeedKmh(distanceKm, duration)
        val fuelDelta = VehicleCalculations.computeFuelDeltaPercent(recording.startFuelPercent, endFuel)

        val entity = TripEntity(
            startTimeMillis = recording.startTimeMillis,
            endTimeMillis = endTime,
            durationMillis = duration,
            startOdometerKm = recording.startOdometerKm,
            endOdometerKm = endOdo,
            distanceKm = distanceKm,
            averageSpeedKmh = avgSpeedKmh,
            startFuelPercent = recording.startFuelPercent,
            endFuelPercent = endFuel,
            fuelDeltaPercent = fuelDelta,
            source = recording.source.labelFr,
        )
        val id = tripDao.insert(entity)
        return entity.copy(id = id)
    }

    fun cancelTripRecording() {
        _activeTrip.update { null }
    }

    suspend fun deleteTrip(id: Long) {
        tripDao.deleteById(id)
    }

    suspend fun addRefuel(
        timestampMillis: Long,
        liters: Double,
        totalPriceMad: Double,
        odometerKm: Double,
        isFullTank: Boolean,
        station: String,
        notes: String,
    ) {
        refuelDao.insert(
            RefuelEntity(
                timestampMillis = timestampMillis,
                liters = liters,
                totalPriceMad = totalPriceMad,
                odometerKm = odometerKm,
                isFullTank = isFullTank,
                station = station.trim(),
                notes = notes.trim(),
            ),
        )
    }

    suspend fun deleteRefuel(id: Long) {
        refuelDao.deleteById(id)
    }

    suspend fun clearDiagnostics() {
        diagnosticDao.deleteAll()
    }

    fun refreshAndroidAutoPermissions() {
        androidAutoDataSource.onPermissionsChanged()
    }

    private suspend fun persistDiagnostic(event: DiagnosticEvent) {
        diagnosticDao.insert(
            DiagnosticLogEntity(
                timestampMillis = event.timestampMillis,
                source = event.source.labelFr,
                metricKey = event.metricKey,
                status = event.status.labelFr,
                rawStatusCode = event.rawStatusCode,
                message = event.message,
            ),
        )
    }
}
