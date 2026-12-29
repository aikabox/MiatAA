package com.example.ble

import android.content.Context
import android.content.Intent
import com.example.data.BleDeviceInfo
import com.example.data.CarDisplayInfo
import com.example.data.ConnectionState
import com.example.data.DashboardConfig
import com.example.data.GattDebugInfo
import com.example.data.ObdPid
import com.example.data.PidStatus
import com.example.data.SessionLogSummary
import com.example.data.SettingsRepository
import com.example.data.TelemetrySnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sin

/**
 * Single source of truth for live MX-5 ND telemetry, BLE connection state, visibility state,
 * session debug logs, and dashboard config. Shared by the Phone Companion UI and Android Auto.
 */
class TelemetryRepository(
    private val context: Context,
    val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val sessionLogger: SessionLogger = SessionLogger(context.applicationContext)
    val sessionLogs: StateFlow<List<SessionLogSummary>> = sessionLogger.savedLogs

    private val _config = MutableStateFlow(DashboardConfig())
    val config: StateFlow<DashboardConfig> = _config.asStateFlow()

    private val _telemetry = MutableStateFlow(TelemetrySnapshot())
    val telemetry: StateFlow<TelemetrySnapshot> = _telemetry.asStateFlow()

    private val _carDisplayInfo = MutableStateFlow(CarDisplayInfo())
    val carDisplayInfo: StateFlow<CarDisplayInfo> = _carDisplayInfo.asStateFlow()

    @Volatile
    private var isPhoneForeground: Boolean = false
    @Volatile
    private var isCarSurfaceVisible: Boolean = false

    private var simJob: Job? = null
    private val historyLimit = 90
    private var samplesInWindow = 0
    private var windowStartMs = System.currentTimeMillis()

    val bleManager: BleObdManager = BleObdManager(
        context = context.applicationContext,
        sessionLogger = sessionLogger,
        onPidValue = { pid, value, timestampMs ->
            if (!_telemetry.value.isSimulationMode) {
                recordSample(pid, value, isSimulation = false, sampleTimeMs = timestampMs)
            }
        },
        onPidStatus = { pid, status, pausedUntilMs ->
            _telemetry.update { current ->
                val newStatuses = if (current.pidStatuses[pid] == status) current.pidStatuses
                else current.pidStatuses + (pid to status)
                val newPaused = if (pausedUntilMs != null) {
                    current.pausedUntilMs + (pid to pausedUntilMs)
                } else {
                    current.pausedUntilMs - pid
                }
                if (newStatuses === current.pidStatuses && newPaused == current.pausedUntilMs) current
                else current.copy(pidStatuses = newStatuses, pausedUntilMs = newPaused)
            }
        },
        getActiveDisplayedPids = { _config.value.activeDisplayedPids() },
        isPollingAllowed = { isPhoneForeground || isCarSurfaceVisible },
        getPollingIntervalMs = { pid -> _config.value.pollingIntervalFor(pid) },
        getMinCommandGapMs = { _config.value.pollingIntervals.minCommandGapMs },
        getUseGenericOilPid = { _config.value.oilTempUseGenericPid },
        getFastPollingEnabled = { _config.value.fastPollingOptimization },
        getSessionSummaryHeader = {
            val cfg = _config.value
            val p = cfg.pollingIntervals
            "Layout: ${cfg.activePage.name} | Polling: R=${p.fastMs}ms M=${p.mediumMs}ms L=${p.slowMs}ms gap=${p.minCommandGapMs}ms | Opt=${cfg.fastPollingOptimization} | Olio015C=${cfg.oilTempUseGenericPid}\n${_carDisplayInfo.value.toLogSummary()}"
        },
        onSessionDisconnect = { deviceName, _ ->
            if (_config.value.disconnectReminderEnabled && !_telemetry.value.isSimulationMode) {
                DisconnectReminderNotifier.showDisconnectReminder(context, deviceName)
            }
        }
    )

    val connectionState: StateFlow<ConnectionState> = bleManager.connectionState
    val discoveredDevices: StateFlow<List<BleDeviceInfo>> = bleManager.discoveredDevices
    val gattDebug: StateFlow<GattDebugInfo> = bleManager.gattDebug

    init {
        scope.launch {
            var lastPage = _config.value.activePage
            var lastPids = _config.value.activeDisplayedPids()
            settingsRepository.configFlow.collect { newConfig ->
                _config.value = newConfig
                val newPids = newConfig.activeDisplayedPids()
                if (newConfig.activePage != lastPage || newPids != lastPids) {
                    lastPage = newConfig.activePage
                    lastPids = newPids
                    bleManager.logLayoutChange(newConfig.activePage.name, newPids)
                }
            }
        }
        scope.launch {
            settingsRepository.lastCarDisplayFlow.collect { saved ->
                if (saved != null && !_carDisplayInfo.value.hasSurface) {
                    _carDisplayInfo.value = saved
                }
            }
        }
    }

    fun setPhoneForeground(foreground: Boolean) {
        isPhoneForeground = foreground
    }

    fun setCarSurfaceVisible(visible: Boolean) {
        isCarSurfaceVisible = visible
    }

    fun onCarSurfaceAvailable(width: Int, height: Int, dpi: Int) {
        val updated = CarDisplayInfo(
            surfaceWidth = width,
            surfaceHeight = height,
            dpi = dpi,
            isSurfaceActive = true
        )
        _carDisplayInfo.value = updated
        scope.launch { settingsRepository.saveLastCarDisplay(updated) }
        sessionLogger.logEvent("AA_DISP", "surface=${width}x${height} @${dpi}dpi (reset visible/stable)")
    }

    fun onCarVisibleAreaChanged(left: Int, top: Int, right: Int, bottom: Int) {
        var latest: CarDisplayInfo? = null
        _carDisplayInfo.update { current ->
            current.copy(
                visibleLeft = left,
                visibleTop = top,
                visibleRight = right,
                visibleBottom = bottom,
                hasVisibleArea = true
            ).also { latest = it }
        }
        latest?.let { info -> scope.launch { settingsRepository.saveLastCarDisplay(info) } }
        val w = (right - left).coerceAtLeast(0)
        val h = (bottom - top).coerceAtLeast(0)
        sessionLogger.logEvent("AA_DISP", "visible=${w}x${h} [$left,$top-$right,$bottom]")
    }

    fun onCarStableAreaChanged(left: Int, top: Int, right: Int, bottom: Int) {
        var latest: CarDisplayInfo? = null
        _carDisplayInfo.update { current ->
            current.copy(
                stableLeft = left,
                stableTop = top,
                stableRight = right,
                stableBottom = bottom,
                hasStableArea = true
            ).also { latest = it }
        }
        latest?.let { info -> scope.launch { settingsRepository.saveLastCarDisplay(info) } }
        val w = (right - left).coerceAtLeast(0)
        val h = (bottom - top).coerceAtLeast(0)
        sessionLogger.logEvent("AA_DISP", "stable=${w}x${h} [$left,$top-$right,$bottom]")
    }

    fun onCarSurfaceDestroyed() {
        _carDisplayInfo.update { it.copy(isSurfaceActive = false) }
        sessionLogger.logEvent("AA_DISP", "surface destroyed")
    }

    /**
     * Called when the user selects MiatAA on the Mazda MX-5 Android Auto screen (USB).
     * Automatically reconnects to the saved OBD2 BLE adapter without forcing a background FGS.
     */
    fun onCarSessionStarted() {
        isCarSurfaceVisible = true
        val cfg = _config.value
        val addr = cfg.savedDeviceAddress
        val state = connectionState.value
        if (cfg.autoReconnect &&
            !addr.isNullOrBlank() &&
            !_telemetry.value.isSimulationMode &&
            state is ConnectionState.Disconnected &&
            TelemetryForegroundService.hasConnectedDevicePermission(context)
        ) {
            bleManager.connect(addr, cfg.savedDeviceName ?: "Adattatore BLE")
        }
    }

    /**
     * Called when the USB Android Auto session ends or MiatAA is closed on the car screen.
     * Cleanly shuts down BLE polling if the phone app is not currently open in foreground
     * and fires the disconnect reminder if a real session was active.
     */
    fun onCarSessionStopped() {
        isCarSurfaceVisible = false
        if (!isPhoneForeground && !_telemetry.value.isSimulationMode) {
            bleManager.disconnect(notifyUser = true, reason = "car_session_end")
            TelemetryForegroundService.stop(context)
        }
    }

    fun startScan() {
        stopSimulation()
        bleManager.startScan()
    }

    fun stopScan() {
        bleManager.stopScan()
    }

    fun connect(address: String, name: String) {
        stopSimulation()
        bleManager.connect(address, name)
        scope.launch {
            settingsRepository.setSavedDevice(address, name)
        }
    }

    fun disconnect() {
        bleManager.disconnect(notifyUser = true, reason = "manual")
        if (!_telemetry.value.isSimulationMode) {
            _telemetry.update { it.copy(hz = 0f, pausedUntilMs = emptyMap()) }
        }
    }

    fun startPidVerification() {
        stopSimulation()
        bleManager.requestPidVerification()
    }

    fun clearPidBackoff() {
        bleManager.clearBackoff()
        _telemetry.update { current ->
            val cleanedStatuses = current.pidStatuses.filterValues {
                it != PidStatus.PAUSED && it != PidStatus.UNSUPPORTED
            }
            current.copy(pidStatuses = cleanedStatuses, pausedUntilMs = emptyMap())
        }
    }

    fun resetPeaks() {
        _telemetry.update { it.copy(peaks = emptyMap()) }
    }

    fun refreshSessionLogs() {
        sessionLogger.refreshList()
    }

    fun getSessionLogText(fileName: String): String =
        sessionLogger.readLogText(fileName)

    fun createShareLogIntent(fileName: String): Intent? =
        sessionLogger.createShareIntent(fileName)

    fun clearSessionLogs() {
        sessionLogger.clearAll()
    }

    fun sendTestDisconnectNotification(): Boolean =
        DisconnectReminderNotifier.showTestNotification(context)

    /**
     * Bench-preview telemetry generator modeled on MX-5 ND Skyactiv-G values.
     * Respects visibility & adaptive refresh cadence so even demo mode keeps the phone cool.
     */
    fun startSimulation() {
        bleManager.disconnect(notifyUser = false, reason = "simulation_start")
        stopSimulation()
        _telemetry.value = TelemetrySnapshot(isSimulationMode = true)
        windowStartMs = System.currentTimeMillis()
        samplesInWindow = 0

        simJob = scope.launch {
            var t = 0.0
            while (isActive) {
                if (!isPhoneForeground && !isCarSurfaceVisible) {
                    delay(400L)
                    continue
                }
                t += 0.08
                val warmWave = sin(t * 0.25).toFloat()
                val briskWave = sin(t * 0.55).toFloat()

                val oilTemp = (94f + warmWave * 33f).coerceIn(58f, 128f)
                val coolant = (89f + warmWave * 6f).coerceIn(76f, 102f)
                val intakeTemp = (31f + briskWave * 12f).coerceIn(18f, 52f)
                val voltage = (13.9f + sin(t * 0.4).toFloat() * 0.35f).coerceIn(12.6f, 14.5f)

                val flP = (2.06f + sin(t * 0.32).toFloat() * 0.16f).coerceIn(1.86f, 2.26f)
                val frP = (2.05f + sin(t * 0.28 + 1.2).toFloat() * 0.15f).coerceIn(1.86f, 2.25f)
                val rlP = (2.04f + sin(t * 0.25 + 2.4).toFloat() * 0.14f).coerceIn(1.88f, 2.24f)
                val rrP = (2.07f + sin(t * 0.22 + 3.6).toFloat() * 0.14f).coerceIn(1.89f, 2.24f)

                val flT = (39f + warmWave * 12f).coerceIn(22f, 70f)
                val frT = (37f + warmWave * 11f).coerceIn(22f, 68f)
                val rlT = (43f + warmWave * 14f).coerceIn(24f, 74f)
                val rrT = (41f + warmWave * 13f).coerceIn(24f, 72f)

                val baseSpeed = (86f + briskWave * 28f).coerceIn(24f, 138f)
                val turnDelta = sin(t * 0.45).toFloat() * 3.5f
                val flSpd = (baseSpeed - turnDelta).coerceIn(0f, 200f)
                val frSpd = (baseSpeed + turnDelta).coerceIn(0f, 200f)
                val rlSpd = (baseSpeed - turnDelta * 0.85f).coerceIn(0f, 200f)
                val rrSpd = (baseSpeed + turnDelta * 0.85f).coerceIn(0f, 200f)

                val load = (38f + briskWave * 34f).coerceIn(12f, 95f)
                val throttle = (26f + briskWave * 42f).coerceIn(2f, 99f)
                val pedal = (24f + briskWave * 44f).coerceIn(0f, 100f)
                val timing = (18f + sin(t * 0.6).toFloat() * 11f).coerceIn(2f, 36f)
                val maf = (24f + briskWave * 48f).coerceIn(4f, 130f)
                val mapKpa = (46f + briskWave * 46f).coerceIn(24f, 101f)
                val rpm = (3200f + briskWave * 2800f).coerceIn(850f, 7450f)
                val stft = (sin(t * 0.9).toFloat() * 6.5f).coerceIn(-12f, 12f)
                val ltft = (1.8f + sin(t * 0.09).toFloat() * 2.2f).coerceIn(-8f, 8f)
                val afrCmd = (0.98f - briskWave * 0.14f).coerceIn(0.80f, 1.05f)
                val fuelRail = (78f + briskWave * 88f).coerceIn(32f, 198f)
                val catTemp = (620f + warmWave * 195f).coerceIn(340f, 895f)
                val fuel = (64f - ((t * 0.015) % 8.0).toFloat()).coerceIn(15f, 100f)

                val updates = mapOf(
                    ObdPid.OIL_TEMP to oilTemp,
                    ObdPid.COOLANT to coolant,
                    ObdPid.INTAKE_TEMP to intakeTemp,
                    ObdPid.VOLTAGE to voltage,
                    ObdPid.TPMS_FL_P to flP,
                    ObdPid.TPMS_FR_P to frP,
                    ObdPid.TPMS_RL_P to rlP,
                    ObdPid.TPMS_RR_P to rrP,
                    ObdPid.TPMS_FL_T to flT,
                    ObdPid.TPMS_FR_T to frT,
                    ObdPid.TPMS_RL_T to rlT,
                    ObdPid.TPMS_RR_T to rrT,
                    ObdPid.WHEEL_SPD_FL to flSpd,
                    ObdPid.WHEEL_SPD_FR to frSpd,
                    ObdPid.WHEEL_SPD_RL to rlSpd,
                    ObdPid.WHEEL_SPD_RR to rrSpd,
                    ObdPid.ENGINE_LOAD to load,
                    ObdPid.THROTTLE to throttle,
                    ObdPid.PEDAL_POS to pedal,
                    ObdPid.TIMING to timing,
                    ObdPid.MAF to maf,
                    ObdPid.MAP to mapKpa,
                    ObdPid.RPM_OBD to rpm,
                    ObdPid.VEHICLE_SPEED to baseSpeed,
                    ObdPid.STFT to stft,
                    ObdPid.LTFT to ltft,
                    ObdPid.AFR_CMD to afrCmd,
                    ObdPid.FUEL_RAIL_P to fuelRail,
                    ObdPid.CAT_TEMP to catTemp,
                    ObdPid.FUEL_LEVEL to fuel
                )
                recordBatch(updates, isSimulation = true)
                // Gentle 120ms cadence in demo (~8 fps max) to avoid warming the device
                delay(120L)
            }
        }
    }

    fun stopSimulation() {
        simJob?.cancel()
        simJob = null
        if (_telemetry.value.isSimulationMode) {
            _telemetry.value = TelemetrySnapshot(isSimulationMode = false)
        }
    }

    private fun recordSample(
        pid: ObdPid,
        value: Float,
        isSimulation: Boolean,
        sampleTimeMs: Long = System.currentTimeMillis()
    ) {
        samplesInWindow++
        val elapsed = (sampleTimeMs - windowStartMs).coerceAtLeast(1L)
        val hz = if (elapsed >= 1000L) {
            val rate = samplesInWindow * 1000f / elapsed
            samplesInWindow = 0
            windowStartMs = sampleTimeMs
            rate
        } else {
            _telemetry.value.hz
        }

        _telemetry.update { current ->
            val newValues = current.values.toMutableMap().apply { put(pid, value) }
            val newUpdated = current.lastUpdatedMs.toMutableMap().apply { put(pid, sampleTimeMs) }
            val newPeaks = current.peaks.toMutableMap().apply {
                val prev = this[pid]
                if (prev == null || value > prev) put(pid, value)
            }
            val newHistory = current.history.toMutableMap().apply {
                val list = (this[pid] ?: emptyList()).toMutableList()
                list.add(value)
                if (list.size > historyLimit) list.removeAt(0)
                put(pid, list)
            }
            current.copy(
                values = newValues,
                peaks = newPeaks,
                history = newHistory,
                lastUpdatedMs = newUpdated,
                isSimulationMode = isSimulation,
                hz = hz,
                timestampMs = sampleTimeMs
            )
        }
    }

    private fun recordBatch(batch: Map<ObdPid, Float>, isSimulation: Boolean) {
        val now = System.currentTimeMillis()
        samplesInWindow++
        val elapsed = (now - windowStartMs).coerceAtLeast(1L)
        val hz = if (elapsed >= 1000L) {
            val rate = samplesInWindow * 1000f / elapsed
            samplesInWindow = 0
            windowStartMs = now
            rate
        } else {
            _telemetry.value.hz
        }

        _telemetry.update { current ->
            val newValues = current.values.toMutableMap()
            val newUpdated = current.lastUpdatedMs.toMutableMap()
            val newPeaks = current.peaks.toMutableMap()
            val newHistory = current.history.toMutableMap()

            batch.forEach { (pid, value) ->
                newValues[pid] = value
                newUpdated[pid] = now
                val prevPeak = newPeaks[pid]
                if (prevPeak == null || value > prevPeak) newPeaks[pid] = value
                val list = (newHistory[pid] ?: emptyList()).toMutableList()
                list.add(value)
                if (list.size > historyLimit) list.removeAt(0)
                newHistory[pid] = list
            }
            current.copy(
                values = newValues,
                peaks = newPeaks,
                history = newHistory,
                lastUpdatedMs = newUpdated,
                isSimulationMode = isSimulation,
                hz = hz,
                timestampMs = now
            )
        }
    }
}
