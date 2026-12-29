package com.example.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.data.source.AndroidAutoVehicleDataSource
import com.example.domain.model.VehicleCalculations
import com.example.domain.model.VehicleTelemetrySnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Écran principal Android Auto (Car App API 3 compatible).
 * Affiche en lecture seule les données Octavia 2020 et demande les permissions CAR_* manquantes.
 * Ne jamais inventer une valeur : affiche "Non disponible" si CarValue.status != STATUS_SUCCESS.
 */
class OctaviaCarScreen(
    carContext: CarContext,
    private val dataSource: AndroidAutoVehicleDataSource,
) : Screen(carContext), DefaultLifecycleObserver {

    private val screenScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectorJob: Job? = null
    private var latestSnapshot: VehicleTelemetrySnapshot = dataSource.telemetry.value

    init {
        lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        collectorJob = screenScope.launch {
            dataSource.telemetry.collect { snapshot ->
                latestSnapshot = snapshot
                invalidate()
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        collectorJob?.cancel()
        collectorJob = null
    }

    override fun onDestroy(owner: LifecycleOwner) {
        screenScope.cancel()
    }

    override fun onGetTemplate(): Template {
        val missingPermissions = AndroidAutoVehicleDataSource.REQUIRED_PERMISSIONS.filter { perm ->
            latestSnapshot.permissionsGranted[perm] != true
        }

        val paneBuilder = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle("Vitesse : ${VehicleCalculations.formatSpeed(latestSnapshot.speedKmh)}")
                    .addText("Statut : ${latestSnapshot.speedKmh.status.labelFr}")
                    .build(),
            )
            .addRow(
                Row.Builder()
                    .setTitle("Carburant : ${VehicleCalculations.formatFuelPercent(latestSnapshot.fuelPercent)}")
                    .addText(
                        "Autonomie : ${VehicleCalculations.formatRangeKm(latestSnapshot.rangeKm)} • ${latestSnapshot.fuelPercent.status.labelFr}",
                    )
                    .build(),
            )
            .addRow(
                Row.Builder()
                    .setTitle("Kilométrage : ${VehicleCalculations.formatOdometerKm(latestSnapshot.odometerKm)}")
                    .addText("Statut : ${latestSnapshot.odometerKm.status.labelFr}")
                    .build(),
            )

        if (missingPermissions.isNotEmpty()) {
            paneBuilder.addAction(
                Action.Builder()
                    .setTitle("Autoriser (${missingPermissions.size})")
                    .setBackgroundColor(CarColor.GREEN)
                    .setOnClickListener {
                        carContext.requestPermissions(missingPermissions) { _, _ ->
                            dataSource.onPermissionsChanged()
                            invalidate()
                        }
                    }
                    .build(),
            )
        }

        paneBuilder.addAction(
            Action.Builder()
                .setTitle("Diagnostic")
                .setOnClickListener {
                    screenManager.push(OctaviaCarDiagnosticsScreen(carContext, dataSource))
                }
                .build(),
        )

        return PaneTemplate.Builder(paneBuilder.build())
            .setTitle("OctaviaData")
            .setHeaderAction(Action.APP_ICON)
            .build()
    }
}

/**
 * Écran secondaire Android Auto détaillant le statut de chaque permission et donnée CarValue.
 */
class OctaviaCarDiagnosticsScreen(
    carContext: CarContext,
    private val dataSource: AndroidAutoVehicleDataSource,
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val snap = dataSource.telemetry.value
        val listBuilder = ItemList.Builder()

        listBuilder.addItem(
            Row.Builder()
                .setTitle("Connexion : ${snap.connectionState.labelFr}")
                .addText("Car App API hôte : ${carContext.carAppApiLevel}")
                .build(),
        )

        AndroidAutoVehicleDataSource.REQUIRED_PERMISSIONS.forEach { perm ->
            val shortName = perm.substringAfterLast('.')
            val granted = snap.permissionsGranted[perm] == true
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Permission $shortName")
                    .addText(if (granted) "Accordée" else "Non accordée")
                    .build(),
            )
        }

        listBuilder.addItem(
            Row.Builder()
                .setTitle("Vitesse affichée")
                .addText("${VehicleCalculations.formatSpeed(snap.speedKmh)} (${snap.speedKmh.status.labelFr})")
                .build(),
        )
        listBuilder.addItem(
            Row.Builder()
                .setTitle("Carburant & autonomie")
                .addText("${VehicleCalculations.formatFuelPercent(snap.fuelPercent)} • ${VehicleCalculations.formatRangeKm(snap.rangeKm)}")
                .build(),
        )
        listBuilder.addItem(
            Row.Builder()
                .setTitle("Odomètre")
                .addText("${VehicleCalculations.formatOdometerKm(snap.odometerKm)} (${snap.odometerKm.status.labelFr})")
                .build(),
        )

        return ListTemplate.Builder()
            .setTitle("Diagnostic Octavia")
            .setHeaderAction(Action.BACK)
            .setSingleList(listBuilder.build())
            .build()
    }
}
