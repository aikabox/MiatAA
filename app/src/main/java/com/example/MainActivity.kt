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
import com.example.ui.theme.AppIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MainViewModel
import com.example.ui.screens.AdapterScreen
import com.example.ui.screens.CockpitScreen
import com.example.ui.screens.ConfigScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.theme.MiatAATheme

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    COCKPIT("Cockpit", AppIcons.Speed, AppIcons.Speed),
    ADAPTER("BLE", AppIcons.Bluetooth, AppIcons.Bluetooth),
    CONFIG("Cruscotto", AppIcons.Tune, AppIcons.Tune),
    GUIDE("Guida AA", AppIcons.DirectionsCar, AppIcons.DirectionsCarOutlined)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MiatAATheme {
                MiatAARoot()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as? MiatAAApp)?.telemetryRepository?.setPhoneForeground(true)
    }

    override fun onStop() {
        (application as? MiatAAApp)?.telemetryRepository?.setPhoneForeground(false)
        super.onStop()
    }
}

@Composable
private fun MiatAARoot(
    viewModel: MainViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(AppTab.COCKPIT) }

    if (activeTab != AppTab.COCKPIT) {
        BackHandler { activeTab = AppTab.COCKPIT }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        AppTab.COCKPIT -> CockpitScreen(
                            state = state,
                            onSelectPage = viewModel::setActivePage,
                            onToggleSimulation = viewModel::toggleSimulation,
                            onResetPeaks = viewModel::resetPeaks,
                            onOpenAdapterTab = { activeTab = AppTab.ADAPTER }
                        )

                        AppTab.ADAPTER -> AdapterScreen(
                            state = state,
                            onStartScan = viewModel::startScan,
                            onStopScan = viewModel::stopScan,
                            onConnect = viewModel::connect,
                            onDisconnect = viewModel::disconnect,
                            onStartPidVerification = viewModel::startPidVerification,
                            onClearPidBackoff = viewModel::clearPidBackoff,
                            onSetAutoReconnect = viewModel::setAutoReconnect,
                            onSetPollingIntervals = viewModel::setPollingIntervals,
                            onSetPidPollingClass = viewModel::setPidPollingClass,
                            onResetPidPollingOverrides = viewModel::resetPidPollingOverrides,
                            onClearSavedDevice = viewModel::clearSavedDevice
                        )

                        AppTab.CONFIG -> ConfigScreen(
                            state = state,
                            onSelectUnits = viewModel::setUnitSystem,
                            onSelectHoodSensor = viewModel::setHoodSensor,
                            onToggleWheelMetric = viewModel::toggleWheelMetric,
                            onSelectValuesGridLayout = viewModel::setValuesGridLayout,
                            onUpdateSlot = viewModel::updateSlot,
                            onSetGraphCount = viewModel::setGraphCount,
                            onSetGraphPid = viewModel::setGraphPid,
                            onSetGraphColor = viewModel::setGraphColor,
                            onSetTpmsThresholds = viewModel::setTpmsThresholds,
                            onSetOilThresholds = viewModel::setOilThresholds,
                            onSetOilTempUseGenericPid = viewModel::setOilTempUseGenericPid
                        )

                        AppTab.GUIDE -> GuideScreen()
                    }
                }
            }
        }
    }
}
