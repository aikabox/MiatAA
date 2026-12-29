package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MiatAAApp
import com.example.ble.TelemetryForegroundService
import com.example.data.BleDeviceInfo
import com.example.data.CarDisplayInfo
import com.example.data.ConnectionState
import com.example.data.DashboardConfig
import com.example.data.DashboardPage
import com.example.data.GattDebugInfo
import com.example.data.GraphLineStyle
import com.example.data.HoodSensor
import com.example.data.ObdPid
import com.example.data.PollingClass
import com.example.data.PollingIntervals
import com.example.data.SensorTheme
import com.example.data.TelemetrySnapshot
import android.content.Intent
import com.example.data.SessionLogSummary
import com.example.data.UnitSystem
import com.example.data.ValuesGridLayout
import com.example.data.WheelMetric
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val config: DashboardConfig = DashboardConfig(),
    val telemetry: TelemetrySnapshot = TelemetrySnapshot(),
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val discoveredDevices: List<BleDeviceInfo> = emptyList(),
    val gattDebug: GattDebugInfo = GattDebugInfo(),
    val sessionLogs: List<SessionLogSummary> = emptyList(),
    val carDisplayInfo: CarDisplayInfo = CarDisplayInfo()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MiatAAApp
    private val telemetryRepo = app.telemetryRepository
    private val settingsRepo = app.settingsRepository

    val uiState: StateFlow<MainUiState> = combine(
        telemetryRepo.config,
        telemetryRepo.telemetry,
        telemetryRepo.connectionState,
        telemetryRepo.discoveredDevices,
        telemetryRepo.gattDebug
    ) { config, telemetry, connection, devices, gatt ->
        MainUiState(
            config = config,
            telemetry = telemetry,
            connectionState = connection,
            discoveredDevices = devices,
            gattDebug = gatt
        )
    }.combine(telemetryRepo.sessionLogs) { base, logs ->
        base.copy(sessionLogs = logs)
    }.combine(telemetryRepo.carDisplayInfo) { base, disp ->
        base.copy(carDisplayInfo = disp)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    fun startScan() {
        telemetryRepo.startScan()
    }

    fun stopScan() {
        telemetryRepo.stopScan()
    }

    fun connect(address: String, name: String) {
        if (TelemetryForegroundService.hasConnectedDevicePermission(app)) {
            TelemetryForegroundService.start(app)
        }
        telemetryRepo.connect(address, name)
    }

    fun connectSaved() {
        val cfg = uiState.value.config
        val addr = cfg.savedDeviceAddress ?: return
        connect(addr, cfg.savedDeviceName ?: "Adattatore BLE")
    }

    fun disconnect() {
        telemetryRepo.disconnect()
        TelemetryForegroundService.stop(app)
    }

    fun startPidVerification() {
        telemetryRepo.startPidVerification()
    }

    fun clearPidBackoff() {
        telemetryRepo.clearPidBackoff()
    }

    fun getSessionLogText(fileName: String): String =
        telemetryRepo.getSessionLogText(fileName)

    fun createShareLogIntent(fileName: String): Intent? =
        telemetryRepo.createShareLogIntent(fileName)

    fun clearSessionLogs() {
        telemetryRepo.clearSessionLogs()
    }

    fun toggleSimulation() {
        val turningOn = !uiState.value.telemetry.isSimulationMode
        if (turningOn) {
            TelemetryForegroundService.stop(app)
            telemetryRepo.startSimulation()
        } else {
            telemetryRepo.stopSimulation()
        }
    }

    fun resetPeaks() {
        telemetryRepo.resetPeaks()
    }

    fun sendTestDisconnectNotification(): Boolean =
        telemetryRepo.sendTestDisconnectNotification()

    fun setActivePage(page: DashboardPage) {
        viewModelScope.launch { settingsRepo.setActivePage(page) }
    }

    fun setUnitSystem(unitSystem: UnitSystem) {
        viewModelScope.launch { settingsRepo.setUnitSystem(unitSystem) }
    }

    fun setShowHoodSensor(show: Boolean) {
        viewModelScope.launch { settingsRepo.setShowHoodSensor(show) }
    }

    fun setHoodSensor(sensor: HoodSensor) {
        viewModelScope.launch { settingsRepo.setHoodSensor(sensor) }
    }

    fun setTopViewHoodPid(pid: ObdPid) {
        viewModelScope.launch { settingsRepo.setTopViewHoodPid(pid) }
    }

    fun setShowIntakeTemp(show: Boolean) {
        viewModelScope.launch { settingsRepo.setShowIntakeTemp(show) }
    }

    fun setTopViewLeftMidPid(pid: ObdPid) {
        viewModelScope.launch { settingsRepo.setTopViewLeftMidPid(pid) }
    }

    fun setShowBatteryVoltage(show: Boolean) {
        viewModelScope.launch { settingsRepo.setShowBatteryVoltage(show) }
    }

    fun setTopViewLeftBottomPid(pid: ObdPid) {
        viewModelScope.launch { settingsRepo.setTopViewLeftBottomPid(pid) }
    }

    fun toggleWheelMetric(metric: WheelMetric) {
        val current = uiState.value.config.wheelMetrics
        val updated = if (metric in current) {
            if (current.size > 1) current - metric else current
        } else {
            current + metric
        }
        viewModelScope.launch { settingsRepo.setWheelMetrics(updated) }
    }

    fun setValuesGridLayout(layout: ValuesGridLayout) {
        viewModelScope.launch { settingsRepo.setValuesGridLayout(layout) }
    }

    fun setSlotPid(slotIndex: Int, pid: ObdPid) {
        viewModelScope.launch { settingsRepo.setSlotPid(slotIndex, pid) }
    }

    fun setGraphCount(count: Int) {
        viewModelScope.launch { settingsRepo.setGraphCount(count) }
    }

    fun setGraphPid(index: Int, pid: ObdPid) {
        viewModelScope.launch {
            settingsRepo.setGraphPid(index, pid, uiState.value.config.graphPids)
        }
    }

    fun setGraphDynamicScale(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setGraphDynamicScale(enabled) }
    }

    fun setExpandIntoTopArea(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setExpandIntoTopArea(enabled) }
    }

    fun setFastPollingOptimization(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setFastPollingOptimization(enabled) }
    }

    fun saveSensorTheme(theme: SensorTheme, applyToAllWheels: Boolean) {
        val targets = if (applyToAllWheels) theme.pid.wheelPeers() else listOf(theme.pid)
        val themes = targets.map { peer -> theme.copy(pid = peer) }
        val categoryKey = theme.pid.wheelCategoryKey()
        val currentMap = uiState.value.config.wheelApplyAllByCategory
        viewModelScope.launch {
            if (categoryKey != null) {
                settingsRepo.setWheelApplyAll(categoryKey, applyToAllWheels, currentMap)
            }
            settingsRepo.saveSensorThemes(themes)
        }
    }

    fun resetSensorTheme(pid: ObdPid, applyToAllWheels: Boolean) {
        val targets = if (applyToAllWheels) pid.wheelPeers() else listOf(pid)
        val categoryKey = pid.wheelCategoryKey()
        val currentMap = uiState.value.config.wheelApplyAllByCategory
        viewModelScope.launch {
            if (categoryKey != null) {
                settingsRepo.setWheelApplyAll(categoryKey, applyToAllWheels, currentMap)
            }
            settingsRepo.resetSensorThemes(targets)
        }
    }

    fun saveSensorScale(
        pid: ObdPid,
        minMetric: Float,
        maxMetric: Float,
        lineStyle: GraphLineStyle? = null,
        applyToAllWheels: Boolean = false
    ) {
        val safeMax = maxMetric.coerceAtLeast(minMetric + 0.1f)
        val targets = if (applyToAllWheels) pid.wheelPeers() else listOf(pid)
        val cfg = uiState.value.config
        val themes = targets.map { peer ->
            val current = cfg.themeFor(peer)
            val newLow = current.thresholdLowMetric.coerceIn(minMetric, safeMax)
            val newHigh = current.thresholdHighMetric.coerceIn(newLow, safeMax)
            current.copy(
                pid = peer,
                minMetric = minMetric,
                maxMetric = safeMax,
                thresholdLowMetric = newLow,
                thresholdHighMetric = newHigh,
                lineStyle = lineStyle ?: current.lineStyle
            )
        }
        viewModelScope.launch { settingsRepo.saveSensorThemes(themes) }
    }

    fun setAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoReconnect(enabled) }
    }

    fun setDisconnectReminderEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setDisconnectReminderEnabled(enabled) }
    }

    fun setOppoInstallerMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setOppoInstallerMode(enabled) }
    }

    fun setPollingIntervals(intervals: PollingIntervals) {
        viewModelScope.launch { settingsRepo.setPollingIntervals(intervals) }
    }

    fun setPidPollingClass(pid: ObdPid, pollingClass: PollingClass) {
        viewModelScope.launch {
            settingsRepo.setPidPollingClass(pid, pollingClass, uiState.value.config.pidPollingOverrides)
        }
    }

    fun resetPidPollingOverrides() {
        viewModelScope.launch { settingsRepo.resetPidPollingOverrides() }
    }

    fun setOilTempUseGenericPid(useGeneric: Boolean) {
        viewModelScope.launch { settingsRepo.setOilTempUseGenericPid(useGeneric) }
    }

    fun clearSavedDevice() {
        viewModelScope.launch { settingsRepo.setSavedDevice(null, null) }
    }
}
