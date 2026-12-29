package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.DataSourceType
import com.example.domain.model.SimulationScenario
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.octaviaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "octavia_preferences",
)

data class UserPreferences(
    val selectedSource: DataSourceType = DataSourceType.SIMULATION,
    val simulationScenario: SimulationScenario = SimulationScenario.ROUTE_NATIONALE,
    val darkTheme: Boolean = true,
)

class VehiclePreferencesRepository(private val context: Context) {
    private object Keys {
        val SELECTED_SOURCE = stringPreferencesKey("selected_source")
        val SIMULATION_SCENARIO = stringPreferencesKey("simulation_scenario")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
    }

    val preferences: Flow<UserPreferences> = context.octaviaDataStore.data.map { prefs ->
        val source = prefs[Keys.SELECTED_SOURCE]
            ?.let { name -> DataSourceType.entries.firstOrNull { it.name == name } }
            ?: DataSourceType.SIMULATION
        val scenario = prefs[Keys.SIMULATION_SCENARIO]
            ?.let { name -> SimulationScenario.entries.firstOrNull { it.name == name } }
            ?: SimulationScenario.ROUTE_NATIONALE
        val darkTheme = prefs[Keys.DARK_THEME] ?: true
        UserPreferences(
            selectedSource = source,
            simulationScenario = scenario,
            darkTheme = darkTheme,
        )
    }

    suspend fun setSelectedSource(source: DataSourceType) {
        context.octaviaDataStore.edit { it[Keys.SELECTED_SOURCE] = source.name }
    }

    suspend fun setSimulationScenario(scenario: SimulationScenario) {
        context.octaviaDataStore.edit { it[Keys.SIMULATION_SCENARIO] = scenario.name }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.octaviaDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }
}
