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
import com.example.ui.screens.AaScreen
import com.example.ui.screens.BleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThemesScreen
import com.example.ui.theme.AppIcons
import com.example.ui.theme.MiatAATheme

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    AA("AA", AppIcons.DirectionsCar, AppIcons.DirectionsCarOutlined),
    THEMES("Temi", AppIcons.Palette, AppIcons.PaletteOutlined),
    BLE("BLE", AppIcons.Bluetooth, AppIcons.Bluetooth),
    SETTINGS("Impostazioni", AppIcons.Settings, AppIcons.Settings)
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
    var activeTab by rememberSaveable { mutableStateOf(AppTab.AA) }

    if (activeTab != AppTab.AA) {
        BackHandler { activeTab = AppTab.AA }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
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
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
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
                                modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        AppTab.AA -> AaScreen(
                            state = state,
                            onSelectPage = viewModel::setActivePage,
                            onSetShowHoodSensor = viewModel::setShowHoodSensor,
                            onSetTopViewHoodPid = viewModel::setTopViewHoodPid,
                            onSetShowIntakeTemp = viewModel::setShowIntakeTemp,
                            onSetTopViewLeftMidPid = viewModel::setTopViewLeftMidPid,
                            onSetShowBatteryVoltage = viewModel::setShowBatteryVoltage,
                            onSetTopViewLeftBottomPid = viewModel::setTopViewLeftBottomPid,
                            onToggleWheelMetric = viewModel::toggleWheelMetric,
                            onSelectValuesGridLayout = viewModel::setValuesGridLayout,
                            onSetSlotPid = viewModel::setSlotPid,
                            onSetGraphCount = viewModel::setGraphCount,
                            onSetGraphPid = viewModel::setGraphPid,
                            onSetGraphDynamicScale = viewModel::setGraphDynamicScale,
                            onSetExpandIntoTopArea = viewModel::setExpandIntoTopArea,
                            onSetFastPollingOptimization = viewModel::setFastPollingOptimization,
                            onSaveSensorScale = viewModel::saveSensorScale,
                            onToggleSimulation = viewModel::toggleSimulation,
                            onResetPeaks = viewModel::resetPeaks,
                            onConnectSaved = viewModel::connectSaved,
                            onDisconnect = viewModel::disconnect,
                            onOpenBleTab = { activeTab = AppTab.BLE },
                            onOpenSettingsTab = { activeTab = AppTab.SETTINGS }
                        )

                        AppTab.THEMES -> ThemesScreen(
                            state = state,
                            onSaveSensorTheme = viewModel::saveSensorTheme,
                            onResetSensorTheme = viewModel::resetSensorTheme
                        )

                        AppTab.BLE -> BleScreen(
                            state = state,
                            onConnectSaved = viewModel::connectSaved,
                            onDisconnect = viewModel::disconnect,
                            onOpenSettingsTab = { activeTab = AppTab.SETTINGS },
                            onStartPidVerification = viewModel::startPidVerification,
                            onClearPidBackoff = viewModel::clearPidBackoff,
                            onSetPollingIntervals = viewModel::setPollingIntervals,
                            onSetPidPollingClass = viewModel::setPidPollingClass,
                            onResetPidPollingOverrides = viewModel::resetPidPollingOverrides,
                            onReadSessionLog = viewModel::getSessionLogText,
                            onCreateShareLogIntent = viewModel::createShareLogIntent,
                            onClearSessionLogs = viewModel::clearSessionLogs
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onStartScan = viewModel::startScan,
                            onStopScan = viewModel::stopScan,
                            onConnect = viewModel::connect,
                            onClearSavedDevice = viewModel::clearSavedDevice,
                            onSetAutoReconnect = viewModel::setAutoReconnect,
                            onSetDisconnectReminderEnabled = viewModel::setDisconnectReminderEnabled,
                            onSendTestNotification = viewModel::sendTestDisconnectNotification,
                            onSelectUnits = viewModel::setUnitSystem,
                            onSetOppoInstallerMode = viewModel::setOppoInstallerMode
                        )
                    }
                }
            }
        }
    }
}
