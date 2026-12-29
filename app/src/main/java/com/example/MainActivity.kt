package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.OctaviaViewModel
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.RefuelsScreen
import com.example.ui.screens.TripsScreen
import com.example.ui.theme.OctaviaDataTheme

private enum class OctaviaDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    DASHBOARD("Direct", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    TRIPS("Trajets", Icons.Filled.Route, Icons.Outlined.Route, "nav_trips"),
    REFUELS("Pleins", Icons.Filled.LocalGasStation, Icons.Outlined.LocalGasStation, "nav_refuels"),
    DIAGNOSTICS("Diag.", Icons.Filled.Build, Icons.Outlined.Build, "nav_diagnostics"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as OctaviaDataApp).container.repository
        setContent {
            val viewModel: OctaviaViewModel = viewModel(
                factory = OctaviaViewModel.Factory(repository),
            )
            OctaviaDataRoot(viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OctaviaDataRoot(viewModel: OctaviaViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var currentDestination by rememberSaveable { mutableStateOf(OctaviaDestination.DASHBOARD) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Bouton retour sur les onglets secondaires -> retour au tableau de bord
    BackHandler(enabled = currentDestination != OctaviaDestination.DASHBOARD) {
        currentDestination = OctaviaDestination.DASHBOARD
    }

    OctaviaDataTheme(darkTheme = uiState.darkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = "OctaviaData",
                                style = MaterialTheme.typography.headlineMedium,
                            )
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                        ),
                    )
                },
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            OctaviaDestination.entries.forEach { dest ->
                                val selected = currentDestination == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentDestination = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            OctaviaDestination.entries.forEach { dest ->
                                val selected = currentDestination == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentDestination = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        when (currentDestination) {
                            OctaviaDestination.DASHBOARD -> DashboardScreen(
                                uiState = uiState,
                                onSelectSource = viewModel::switchSource,
                                onSelectScenario = viewModel::selectScenario,
                                onToggleTrip = viewModel::toggleTripRecording,
                                onCancelTrip = viewModel::cancelTripRecording,
                            )

                            OctaviaDestination.TRIPS -> TripsScreen(
                                uiState = uiState,
                                onExportCsv = { viewModel.exportTripsCsv(context) },
                                onDeleteTrip = viewModel::deleteTrip,
                            )

                            OctaviaDestination.REFUELS -> RefuelsScreen(
                                uiState = uiState,
                                onAddRefuel = { liters, price, odo, full, station, notes ->
                                    viewModel.addRefuel(liters, price, odo, full, station, notes)
                                },
                                onDeleteRefuel = viewModel::deleteRefuel,
                                onExportCsv = { viewModel.exportRefuelsCsv(context) },
                            )

                            OctaviaDestination.DIAGNOSTICS -> DiagnosticsScreen(
                                uiState = uiState,
                                onRefreshPermissions = viewModel::refreshPermissions,
                                onToggleTheme = viewModel::toggleTheme,
                                onClearLogs = viewModel::clearDiagnostics,
                                onExportCsv = { viewModel.exportDiagnosticsCsv(context) },
                            )
                        }
                    }
                }
            }
        }
    }
}
