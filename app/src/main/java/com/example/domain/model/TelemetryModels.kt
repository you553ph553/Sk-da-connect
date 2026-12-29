package com.example.domain.model

/**
 * Source de données véhicule supportée par OctaviaData.
 */
enum class DataSourceType(val labelFr: String, val shortLabel: String) {
    ANDROID_AUTO("Android Auto", "AA"),
    SIMULATION("Simulation", "SIM"),
    OBD_II("OBD-II (Phase 2)", "OBD"),
}

/**
 * Scénarios de simulation pour tester l'application sans voiture.
 */
enum class SimulationScenario(val labelFr: String, val descriptionFr: String) {
    VILLE("Ville", "Trafic urbain modéré (0–55 km/h)"),
    ROUTE_NATIONALE("Route nationale", "Conduite fluide (65–95 km/h)"),
    AUTOROUTE("Autoroute", "Croisière rapide (110–125 km/h)"),
    PARTIEL("Capteurs partiels", "Simule des données non disponibles"),
}

/**
 * Statut explicite de chaque donnée véhicule (mappé depuis CarValue.status).
 */
enum class DataAvailabilityStatus(val labelFr: String, val isOk: Boolean) {
    SUCCESS("Disponible", true),
    UNIMPLEMENTED("Non implémenté", false),
    UNAVAILABLE("Non disponible", false),
    UNKNOWN("Inconnu", false),
    PERMISSION_DENIED("Permission refusée", false),
    DISCONNECTED("Déconnecté", false),
    PHASE_2("Phase 2 (ELM327)", false),
    ERROR("Erreur lecture", false),
}

/**
 * État global de connexion de la source active.
 */
enum class SourceConnectionState(val labelFr: String) {
    IDLE("En veille"),
    WAITING_HOST("En attente d'Android Auto"),
    CONNECTED("Connecté"),
    SIMULATING("Simulation active"),
    PHASE_2_STUB("Phase 2 non activée"),
    ERROR("Erreur de connexion"),
}

/**
 * Valeur de télémétrie en lecture seule.
 * Règle d'or : si [status] != SUCCESS ou [value] == null, on affiche toujours "Non disponible".
 */
data class TelemetryValue<T>(
    val value: T? = null,
    val status: DataAvailabilityStatus = DataAvailabilityStatus.UNKNOWN,
    val timestampMillis: Long = 0L,
    val rawCarValueStatus: Int? = null,
    val detail: String? = null,
) {
    val isAvailable: Boolean
        get() = status == DataAvailabilityStatus.SUCCESS && value != null

    companion object {
        fun <T> unavailable(
            status: DataAvailabilityStatus = DataAvailabilityStatus.UNAVAILABLE,
            rawCarValueStatus: Int? = null,
            detail: String? = null,
            timestampMillis: Long = System.currentTimeMillis(),
        ): TelemetryValue<T> = TelemetryValue(
            value = null,
            status = status,
            timestampMillis = timestampMillis,
            rawCarValueStatus = rawCarValueStatus,
            detail = detail,
        )

        fun <T> available(
            value: T,
            timestampMillis: Long = System.currentTimeMillis(),
            rawCarValueStatus: Int? = null,
            detail: String? = null,
        ): TelemetryValue<T> = TelemetryValue(
            value = value,
            status = DataAvailabilityStatus.SUCCESS,
            timestampMillis = timestampMillis,
            rawCarValueStatus = rawCarValueStatus,
            detail = detail,
        )
    }
}

/**
 * Instantané complet de télémétrie véhicule (lecture seule).
 */
data class VehicleTelemetrySnapshot(
    val source: DataSourceType = DataSourceType.SIMULATION,
    val connectionState: SourceConnectionState = SourceConnectionState.IDLE,
    val speedKmh: TelemetryValue<Double> = TelemetryValue.unavailable(DataAvailabilityStatus.UNKNOWN),
    val rawSpeedKmh: TelemetryValue<Double> = TelemetryValue.unavailable(DataAvailabilityStatus.UNKNOWN),
    val fuelPercent: TelemetryValue<Double> = TelemetryValue.unavailable(DataAvailabilityStatus.UNKNOWN),
    val fuelLow: TelemetryValue<Boolean> = TelemetryValue.unavailable(DataAvailabilityStatus.UNKNOWN),
    val rangeKm: TelemetryValue<Double> = TelemetryValue.unavailable(DataAvailabilityStatus.UNKNOWN),
    val odometerKm: TelemetryValue<Double> = TelemetryValue.unavailable(DataAvailabilityStatus.UNKNOWN),
    // Phase 2 (ELM327) : affichés comme "Non disponible" en Phase 1
    val engineRpm: TelemetryValue<Int> = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2),
    val coolantTempC: TelemetryValue<Double> = TelemetryValue.unavailable(DataAvailabilityStatus.PHASE_2),
    val lastUpdatedMillis: Long = 0L,
    val permissionsGranted: Map<String, Boolean> = emptyMap(),
)

/**
 * Événement du journal de diagnostic.
 */
data class DiagnosticEvent(
    val timestampMillis: Long = System.currentTimeMillis(),
    val source: DataSourceType,
    val metricKey: String,
    val status: DataAvailabilityStatus,
    val rawStatusCode: Int? = null,
    val message: String,
)
