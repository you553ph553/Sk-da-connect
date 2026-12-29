package com.example

import android.app.Application
import com.example.data.local.OctaviaDatabase
import com.example.data.local.VehiclePreferencesRepository
import com.example.data.repository.OctaviaRepository
import com.example.data.source.AndroidAutoVehicleDataSource
import com.example.data.source.Obd2VehicleDataSource
import com.example.data.source.SimulationVehicleDataSource

/**
 * Conteneur manuel d'injection de dépendances partagé entre MainActivity et OctaviaCarAppService.
 */
class AppContainer(application: Application) {
    val database: OctaviaDatabase = OctaviaDatabase.getInstance(application)
    val preferencesRepository: VehiclePreferencesRepository = VehiclePreferencesRepository(application)
    val androidAutoDataSource: AndroidAutoVehicleDataSource = AndroidAutoVehicleDataSource(application)
    val simulationDataSource: SimulationVehicleDataSource = SimulationVehicleDataSource()
    val obd2DataSource: Obd2VehicleDataSource = Obd2VehicleDataSource()

    val repository: OctaviaRepository = OctaviaRepository(
        tripDao = database.tripDao(),
        refuelDao = database.refuelDao(),
        diagnosticDao = database.diagnosticDao(),
        preferencesRepository = preferencesRepository,
        androidAutoDataSource = androidAutoDataSource,
        simulationDataSource = simulationDataSource,
        obd2DataSource = obd2DataSource,
    )
}

class OctaviaDataApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
