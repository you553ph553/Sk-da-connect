package com.example.data.source

import android.content.Context
import android.content.pm.PackageManager
import androidx.car.app.CarContext
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.EnergyLevel
import androidx.car.app.hardware.info.Mileage
import androidx.car.app.hardware.info.Speed
import androidx.core.content.ContextCompat
import com.example.domain.model.DataAvailabilityStatus
import com.example.domain.model.DataSourceType
import com.example.domain.model.DiagnosticEvent
import com.example.domain.model.SourceConnectionState
import com.example.domain.model.TelemetryValue
import com.example.domain.model.VehicleCalculations
import com.example.domain.model.VehicleTelemetrySnapshot
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Implémentation Android Auto via Car App Library (Car App API 3+).
 * Écoute en lecture seule : carburant/autonomie, vitesse et kilométrage.
 * Vérifie strictement CarValue.status et les permissions com.google.android.gms.permission.CAR_*.
 * Ne simule ni n'invente jamais une valeur manquante.
 */
class AndroidAutoVehicleDataSource(
    private val appContext: Context,
) : VehicleDataSource {

    companion object {
        const val PERMISSION_CAR_FUEL = "com.google.android.gms.permission.CAR_FUEL"
        const val PERMISSION_CAR_SPEED = "com.google.android.gms.permission.CAR_SPEED"
        const val PERMISSION_CAR_MILEAGE = "com.google.android.gms.permission.CAR_MILEAGE"

        val REQUIRED_PERMISSIONS = listOf(
            PERMISSION_CAR_FUEL,
            PERMISSION_CAR_SPEED,
            PERMISSION_CAR_MILEAGE,
        )

        fun mapCarValueStatus(status: Int): DataAvailabilityStatus = when (status) {
            CarValue.STATUS_SUCCESS -> DataAvailabilityStatus.SUCCESS
            CarValue.STATUS_UNIMPLEMENTED -> DataAvailabilityStatus.UNIMPLEMENTED
            CarValue.STATUS_UNAVAILABLE -> DataAvailabilityStatus.UNAVAILABLE
            CarValue.STATUS_UNKNOWN -> DataAvailabilityStatus.UNKNOWN
            else -> DataAvailabilityStatus.ERROR
        }
    }

    override val sourceType: DataSourceType = DataSourceType.ANDROID_AUTO

    private val _telemetry = MutableStateFlow(initialDisconnectedSnapshot())
    override val telemetry: StateFlow<VehicleTelemetrySnapshot> = _telemetry.asStateFlow()

    private val _diagnosticEvents = MutableSharedFlow<DiagnosticEvent>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val diagnosticEvents: Flow<DiagnosticEvent> = _diagnosticEvents.asSharedFlow()

    private var attachedCarContext: CarContext? = null
    private var energyListener: OnCarDataAvailableListener<EnergyLevel>? = null
    private var speedListener: OnCarDataAvailableListener<Speed>? = null
    private var mileageListener: OnCarDataAvailableListener<Mileage>? = null
    private var lastStatuses = mutableMapOf<String, DataAvailabilityStatus>()
    private var isStarted = false

    fun getPermissionStatusMap(context: Context = appContext): Map<String, Boolean> {
        return REQUIRED_PERMISSIONS.associateWith { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Appelé depuis [com.example.car.OctaviaCarSession] lorsque l'hôte Android Auto se connecte.
     */
    fun attachCarContext(carContext: CarContext) {
        detachCarContext()
        attachedCarContext = carContext
        emitDiagnostic("connexion", DataAvailabilityStatus.SUCCESS, null, "Session Android Auto attachée")
        registerListenersIfReady()
    }

    /**
     * Appelé lorsque les permissions Android Auto viennent d'être accordées ou modifiées.
     */
    fun onPermissionsChanged() {
        registerListenersIfReady()
    }

    /**
     * Appelé depuis [com.example.car.OctaviaCarSession] à la destruction de la session.
     */
    fun detachCarContext() {
        val ctx = attachedCarContext
        if (ctx != null) {
            try {
                val carInfo = ctx.getCarService(CarHardwareManager::class.java).carInfo
                energyListener?.let { carInfo.removeEnergyLevelListener(it) }
                speedListener?.let { carInfo.removeSpeedListener(it) }
                mileageListener?.let { carInfo.removeMileageListener(it) }
            } catch (e: Exception) {
                emitDiagnostic(
                    "connexion",
                    DataAvailabilityStatus.ERROR,
                    null,
                    "Erreur retrait listeners : ${e.message ?: "inconnue"}",
                )
            }
        }
        energyListener = null
        speedListener = null
        mileageListener = null
        attachedCarContext = null
        _telemetry.value = initialDisconnectedSnapshot()
        emitDiagnostic(
            "connexion",
            DataAvailabilityStatus.DISCONNECTED,
            null,
            "Session Android Auto déconnectée",
        )
    }

    override fun start() {
        isStarted = true
        val permissions = getPermissionStatusMap(attachedCarContext ?: appContext)
        _telemetry.update { it.copy(permissionsGranted = permissions) }
        if (attachedCarContext != null) {
            registerListenersIfReady()
        } else {
            _telemetry.update {
                it.copy(
                    source = DataSourceType.ANDROID_AUTO,
                    connectionState = SourceConnectionState.WAITING_HOST,
                    permissionsGranted = permissions,
                )
            }
            emitDiagnostic(
                "connexion",
                DataAvailabilityStatus.DISCONNECTED,
                null,
                "En attente de connexion Android Auto (câble ou sans fil)",
            )
        }
    }

    override fun stop() {
        isStarted = false
        // On ne détache pas le CarContext ici pour laisser l'écran voiture actif si nécessaire.
    }

    private fun registerListenersIfReady() {
        val carContext = attachedCarContext ?: return
        val permissions = getPermissionStatusMap(carContext)
        _telemetry.update {
            it.copy(
                source = DataSourceType.ANDROID_AUTO,
                connectionState = SourceConnectionState.CONNECTED,
                permissionsGranted = permissions,
            )
        }

        val carInfo = try {
            carContext.getCarService(CarHardwareManager::class.java).carInfo
        } catch (e: Exception) {
            _telemetry.update { it.copy(connectionState = SourceConnectionState.ERROR) }
            emitDiagnostic(
                "car_hardware",
                DataAvailabilityStatus.ERROR,
                null,
                "CarHardwareManager indisponible : ${e.message ?: "inconnue"}",
            )
            return
        }

        val executor = carContext.mainExecutor

        // 1. Carburant & autonomie (CAR_FUEL)
        if (permissions[PERMISSION_CAR_FUEL] == true) {
            if (energyListener == null) {
                val listener = OnCarDataAvailableListener<EnergyLevel> { data ->
                    handleEnergyLevel(data)
                }
                try {
                    carInfo.addEnergyLevelListener(executor, listener)
                    energyListener = listener
                    emitDiagnostic("fuel", DataAvailabilityStatus.UNKNOWN, null, "Listener carburant/autonomie actif")
                } catch (e: SecurityException) {
                    markFuelPermissionDenied("SecurityException : CAR_FUEL refusée")
                } catch (e: Exception) {
                    emitDiagnostic("fuel", DataAvailabilityStatus.ERROR, null, "Erreur addEnergyLevelListener : ${e.message}")
                }
            }
        } else {
            markFuelPermissionDenied("Permission com.google.android.gms.permission.CAR_FUEL manquante")
        }

        // 2. Vitesse (CAR_SPEED)
        if (permissions[PERMISSION_CAR_SPEED] == true) {
            if (speedListener == null) {
                val listener = OnCarDataAvailableListener<Speed> { data ->
                    handleSpeed(data)
                }
                try {
                    carInfo.addSpeedListener(executor, listener)
                    speedListener = listener
                    emitDiagnostic("speed", DataAvailabilityStatus.UNKNOWN, null, "Listener vitesse actif")
                } catch (e: SecurityException) {
                    markSpeedPermissionDenied("SecurityException : CAR_SPEED refusée")
                } catch (e: Exception) {
                    emitDiagnostic("speed", DataAvailabilityStatus.ERROR, null, "Erreur addSpeedListener : ${e.message}")
                }
            }
        } else {
            markSpeedPermissionDenied("Permission com.google.android.gms.permission.CAR_SPEED manquante")
        }

        // 3. Kilométrage / Odomètre (CAR_MILEAGE)
        if (permissions[PERMISSION_CAR_MILEAGE] == true) {
            if (mileageListener == null) {
                val listener = OnCarDataAvailableListener<Mileage> { data ->
                    handleMileage(data)
                }
                try {
                    carInfo.addMileageListener(executor, listener)
                    mileageListener = listener
                    emitDiagnostic("mileage", DataAvailabilityStatus.UNKNOWN, null, "Listener kilométrage actif")
                } catch (e: SecurityException) {
                    markMileagePermissionDenied("SecurityException : CAR_MILEAGE refusée")
                } catch (e: Exception) {
                    emitDiagnostic("mileage", DataAvailabilityStatus.ERROR, null, "Erreur addMileageListener : ${e.message}")
                }
            }
        } else {
            markMileagePermissionDenied("Permission com.google.android.gms.permission.CAR_MILEAGE manquante")
        }
    }

    private fun handleEnergyLevel(data: EnergyLevel) {
        val now = System.currentTimeMillis()
        val fuelReading = extractTelemetryValue(
            metricKey = "fuel_percent",
            carValue = data.fuelPercent,
            timestampMillis = now,
            transform = { raw -> raw.toDouble().takeIf { VehicleCalculations.isValidPercent(it) } },
        )
        val rangeReading = extractTelemetryValue(
            metricKey = "range_km",
            carValue = data.rangeRemainingMeters,
            timestampMillis = now,
            transform = { raw -> VehicleCalculations.metersToKm(raw.toDouble()) },
        )
        val fuelLowReading = extractTelemetryValue(
            metricKey = "fuel_low",
            carValue = data.energyIsLow,
            timestampMillis = now,
            transform = { it },
        )

        _telemetry.update {
            it.copy(
                connectionState = SourceConnectionState.CONNECTED,
                fuelPercent = fuelReading,
                rangeKm = rangeReading,
                fuelLow = fuelLowReading,
                lastUpdatedMillis = now,
            )
        }
    }

    private fun handleSpeed(data: Speed) {
        val now = System.currentTimeMillis()
        val displaySpeed = extractTelemetryValue(
            metricKey = "speed_display",
            carValue = data.displaySpeedMetersPerSecond,
            timestampMillis = now,
            transform = { raw -> VehicleCalculations.metersPerSecondToKmh(raw.toDouble()) },
        )
        val rawSpeed = extractTelemetryValue(
            metricKey = "speed_raw",
            carValue = data.rawSpeedMetersPerSecond,
            timestampMillis = now,
            transform = { raw -> VehicleCalculations.metersPerSecondToKmh(raw.toDouble()) },
        )
        // Si la vitesse affichée est absente mais la vitesse brute est disponible, on la conserve séparément
        val effectiveSpeed = if (displaySpeed.isAvailable) {
            displaySpeed
        } else if (rawSpeed.isAvailable) {
            rawSpeed.copy(detail = "Fallback vitesse brute")
        } else {
            displaySpeed
        }

        _telemetry.update {
            it.copy(
                connectionState = SourceConnectionState.CONNECTED,
                speedKmh = effectiveSpeed,
                rawSpeedKmh = rawSpeed,
                lastUpdatedMillis = now,
            )
        }
    }

    private fun handleMileage(data: Mileage) {
        val now = System.currentTimeMillis()
        val odometer = extractTelemetryValue(
            metricKey = "odometer_km",
            carValue = data.odometerMeters,
            timestampMillis = now,
            transform = { raw -> VehicleCalculations.metersToKm(raw.toDouble()) },
        )
        _telemetry.update {
            it.copy(
                connectionState = SourceConnectionState.CONNECTED,
                odometerKm = odometer,
                lastUpdatedMillis = now,
            )
        }
    }

    private fun <I, O> extractTelemetryValue(
        metricKey: String,
        carValue: CarValue<I>,
        timestampMillis: Long,
        transform: (I) -> O?,
    ): TelemetryValue<O> {
        val mappedStatus = mapCarValueStatus(carValue.status)
        if (mappedStatus != DataAvailabilityStatus.SUCCESS) {
            recordStatusChange(metricKey, mappedStatus, carValue.status, "CarValue.status = ${carValue.status} (${mappedStatus.labelFr})")
            return TelemetryValue.unavailable(
                status = mappedStatus,
                rawCarValueStatus = carValue.status,
                timestampMillis = timestampMillis,
            )
        }
        val raw = carValue.value
        val converted = if (raw != null) transform(raw) else null
        if (converted == null) {
            recordStatusChange(metricKey, DataAvailabilityStatus.UNAVAILABLE, carValue.status, "Valeur nulle ou invalide malgré STATUS_SUCCESS")
            return TelemetryValue.unavailable(
                status = DataAvailabilityStatus.UNAVAILABLE,
                rawCarValueStatus = carValue.status,
                detail = "Valeur nulle",
                timestampMillis = timestampMillis,
            )
        }
        recordStatusChange(metricKey, DataAvailabilityStatus.SUCCESS, carValue.status, "Donnée reçue (${mappedStatus.labelFr})")
        return TelemetryValue.available(
            value = converted,
            timestampMillis = timestampMillis,
            rawCarValueStatus = carValue.status,
        )
    }

    private fun markFuelPermissionDenied(detail: String) {
        _telemetry.update {
            it.copy(
                fuelPercent = TelemetryValue.unavailable(DataAvailabilityStatus.PERMISSION_DENIED, detail = detail),
                fuelLow = TelemetryValue.unavailable(DataAvailabilityStatus.PERMISSION_DENIED, detail = detail),
                rangeKm = TelemetryValue.unavailable(DataAvailabilityStatus.PERMISSION_DENIED, detail = detail),
            )
        }
        recordStatusChange("fuel_permission", DataAvailabilityStatus.PERMISSION_DENIED, null, detail)
    }

    private fun markSpeedPermissionDenied(detail: String) {
        _telemetry.update {
            it.copy(
                speedKmh = TelemetryValue.unavailable(DataAvailabilityStatus.PERMISSION_DENIED, detail = detail),
                rawSpeedKmh = TelemetryValue.unavailable(DataAvailabilityStatus.PERMISSION_DENIED, detail = detail),
            )
        }
        recordStatusChange("speed_permission", DataAvailabilityStatus.PERMISSION_DENIED, null, detail)
    }

    private fun markMileagePermissionDenied(detail: String) {
        _telemetry.update {
            it.copy(
                odometerKm = TelemetryValue.unavailable(DataAvailabilityStatus.PERMISSION_DENIED, detail = detail),
            )
        }
        recordStatusChange("mileage_permission", DataAvailabilityStatus.PERMISSION_DENIED, null, detail)
    }

    private fun recordStatusChange(
        metricKey: String,
        status: DataAvailabilityStatus,
        rawCode: Int?,
        message: String,
    ) {
        if (lastStatuses[metricKey] != status) {
            lastStatuses[metricKey] = status
            emitDiagnostic(metricKey, status, rawCode, message)
        }
    }

    private fun emitDiagnostic(
        metricKey: String,
        status: DataAvailabilityStatus,
        rawCode: Int?,
        message: String,
    ) {
        _diagnosticEvents.tryEmit(
            DiagnosticEvent(
                source = sourceType,
                metricKey = metricKey,
                status = status,
                rawStatusCode = rawCode,
                message = message,
            ),
        )
    }

    private fun initialDisconnectedSnapshot(): VehicleTelemetrySnapshot {
        val permissions = getPermissionStatusMap(appContext)
        return VehicleTelemetrySnapshot(
            source = DataSourceType.ANDROID_AUTO,
            connectionState = SourceConnectionState.WAITING_HOST,
            speedKmh = TelemetryValue.unavailable(DataAvailabilityStatus.DISCONNECTED),
            rawSpeedKmh = TelemetryValue.unavailable(DataAvailabilityStatus.DISCONNECTED),
            fuelPercent = TelemetryValue.unavailable(DataAvailabilityStatus.DISCONNECTED),
            fuelLow = TelemetryValue.unavailable(DataAvailabilityStatus.DISCONNECTED),
            rangeKm = TelemetryValue.unavailable(DataAvailabilityStatus.DISCONNECTED),
            odometerKm = TelemetryValue.unavailable(DataAvailabilityStatus.DISCONNECTED),
            engineRpm = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2),
            coolantTempC = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2),
            permissionsGranted = permissions,
        )
    }
}
