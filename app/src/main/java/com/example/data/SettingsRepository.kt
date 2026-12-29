package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.miatAADataStore: DataStore<Preferences> by preferencesDataStore(name = "miataa_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_PAGE = stringPreferencesKey("active_page")
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")

        // Top-down view customization
        val SHOW_HOOD_SENSOR = booleanPreferencesKey("show_hood_sensor")
        val HOOD_SENSOR = stringPreferencesKey("hood_sensor")
        val TOP_VIEW_HOOD_PID = stringPreferencesKey("top_view_hood_pid")
        val SHOW_INTAKE_TEMP = booleanPreferencesKey("show_intake_temp")
        val TOP_VIEW_LEFT_MID_PID = stringPreferencesKey("top_view_left_mid_pid")
        val SHOW_BATTERY_VOLTAGE = booleanPreferencesKey("show_battery_voltage")
        val TOP_VIEW_LEFT_BOTTOM_PID = stringPreferencesKey("top_view_left_bottom_pid")
        val WHEEL_METRICS = stringPreferencesKey("wheel_metrics")

        // Values grid layout customization
        val VALUES_GRID_LAYOUT = stringPreferencesKey("values_grid_layout")

        // Graph customization (up to 4 traces)
        val GRAPH_COUNT = intPreferencesKey("graph_count")
        val GRAPH_PIDS = stringPreferencesKey("graph_pids")
        val GRAPH_DYNAMIC_SCALE = booleanPreferencesKey("graph_dynamic_scale")
        val EXPAND_TOP_AREA = booleanPreferencesKey("expand_top_area")
        val FAST_POLLING_OPTIMIZATION = booleanPreferencesKey("fast_polling_optimization")

        // Oil temp generic PID option
        val OIL_GENERIC_PID = booleanPreferencesKey("oil_generic_pid")

        // BLE, reminder & 3-tier configurable polling
        val SAVED_DEVICE_ADDRESS = stringPreferencesKey("saved_device_address")
        val SAVED_DEVICE_NAME = stringPreferencesKey("saved_device_name")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val DISCONNECT_REMINDER = booleanPreferencesKey("disconnect_reminder")
        val OPPO_INSTALLER_MODE = booleanPreferencesKey("oppo_installer_mode")
        val POLL_FAST_MS = longPreferencesKey("poll_fast_ms")
        val POLL_MEDIUM_MS = longPreferencesKey("poll_medium_ms")
        val POLL_SLOW_MS = longPreferencesKey("poll_slow_ms")
        val POLL_MIN_GAP_MS = longPreferencesKey("poll_min_gap_ms")
        val PID_CLASS_OVERRIDES = stringPreferencesKey("pid_class_overrides")
        val WHEEL_APPLY_ALL_BY_CATEGORY = stringPreferencesKey("wheel_apply_all_by_category")
        val LAST_CAR_DISPLAY = stringPreferencesKey("last_car_display")

        fun slotPid(index: Int) = stringPreferencesKey("slot_${index}_pid")
        fun sensorTheme(pidId: String) = stringPreferencesKey("sensor_theme_$pidId")
    }

    val configFlow: Flow<DashboardConfig> = context.miatAADataStore.data.map { prefs ->
        val defaultSlots = DashboardConfig.defaultSlots()
        val slots = defaultSlots.mapIndexed { index, defaultSlot ->
            // Safe fallback if a legacy slot pointed to the removed AMBIENT_TEMP PID
            val pid = ObdPid.fromId(prefs[Keys.slotPid(index)]) ?: defaultSlot.pid
            GaugeSlotConfig(slotIndex = index, pid = pid)
        }

        val defaultGraphPids = DashboardConfig.defaultGraphPids()
        val storedGraphPids = prefs[Keys.GRAPH_PIDS]
            ?.split(",")
            ?.mapNotNull { ObdPid.fromId(it.trim()) }
            .orEmpty()
        val graphPids = (0..3).map { i ->
            storedGraphPids.getOrElse(i) { defaultGraphPids[i] }
        }

        val wheelMetrics = prefs[Keys.WHEEL_METRICS]
            ?.split(",")
            ?.mapNotNull { WheelMetric.fromId(it.trim()) }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: WheelMetric.DEFAULT_SET

        val overrides = prefs[Keys.PID_CLASS_OVERRIDES]
            ?.split(",")
            ?.mapNotNull { entry ->
                val parts = entry.split("=")
                if (parts.size != 2) return@mapNotNull null
                val pid = ObdPid.fromId(parts[0].trim()) ?: return@mapNotNull null
                val cls = PollingClass.fromId(parts[1].trim()) ?: return@mapNotNull null
                pid to cls
            }
            ?.toMap()
            .orEmpty()

        val wheelApplyAll = prefs[Keys.WHEEL_APPLY_ALL_BY_CATEGORY]
            ?.split(",")
            ?.mapNotNull { entry ->
                val parts = entry.split("=")
                if (parts.size != 2) return@mapNotNull null
                val key = parts[0].trim()
                val enabled = parts[1].trim().toBooleanStrictOrNull() ?: return@mapNotNull null
                key to enabled
            }
            ?.toMap()
            .orEmpty()

        val sensorThemes = buildMap {
            ObdPid.entries.forEach { pid ->
                val raw = prefs[Keys.sensorTheme(pid.id)] ?: return@forEach
                decodeSensorTheme(pid, raw)?.let { put(pid, it) }
            }
        }

        val pollingIntervals = PollingIntervals(
            fastMs = (prefs[Keys.POLL_FAST_MS] ?: 250L).coerceIn(100L, 2000L),
            mediumMs = (prefs[Keys.POLL_MEDIUM_MS] ?: 1500L).coerceIn(400L, 10_000L),
            slowMs = (prefs[Keys.POLL_SLOW_MS] ?: 5000L).coerceIn(1500L, 30_000L),
            minCommandGapMs = (prefs[Keys.POLL_MIN_GAP_MS] ?: 45L).coerceIn(25L, 250L)
        )

        DashboardConfig(
            activePage = DashboardPage.fromId(prefs[Keys.ACTIVE_PAGE]),
            unitSystem = UnitSystem.fromId(prefs[Keys.UNIT_SYSTEM]),
            showHoodSensor = prefs[Keys.SHOW_HOOD_SENSOR] ?: true,
            hoodSensor = HoodSensor.fromId(prefs[Keys.HOOD_SENSOR]),
            topViewHoodPid = ObdPid.fromId(prefs[Keys.TOP_VIEW_HOOD_PID])
                ?: HoodSensor.fromId(prefs[Keys.HOOD_SENSOR]).pid,
            showIntakeTemp = prefs[Keys.SHOW_INTAKE_TEMP] ?: true,
            topViewLeftMidPid = ObdPid.fromId(prefs[Keys.TOP_VIEW_LEFT_MID_PID]) ?: ObdPid.INTAKE_TEMP,
            showBatteryVoltage = prefs[Keys.SHOW_BATTERY_VOLTAGE] ?: true,
            topViewLeftBottomPid = ObdPid.fromId(prefs[Keys.TOP_VIEW_LEFT_BOTTOM_PID]) ?: ObdPid.VOLTAGE,
            wheelMetrics = wheelMetrics,
            valuesGridLayout = ValuesGridLayout.fromId(prefs[Keys.VALUES_GRID_LAYOUT]),
            slots = slots,
            graphCount = (prefs[Keys.GRAPH_COUNT] ?: 3).coerceIn(1, 4),
            graphPids = graphPids,
            graphDynamicScale = prefs[Keys.GRAPH_DYNAMIC_SCALE] ?: true,
            expandIntoTopArea = prefs[Keys.EXPAND_TOP_AREA] ?: false,
            fastPollingOptimization = prefs[Keys.FAST_POLLING_OPTIMIZATION] ?: false,
            sensorThemes = sensorThemes,
            savedDeviceAddress = prefs[Keys.SAVED_DEVICE_ADDRESS],
            savedDeviceName = prefs[Keys.SAVED_DEVICE_NAME],
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            disconnectReminderEnabled = prefs[Keys.DISCONNECT_REMINDER] ?: true,
            oppoInstallerMode = prefs[Keys.OPPO_INSTALLER_MODE] ?: true,
            pollingIntervals = pollingIntervals,
            pidPollingOverrides = overrides,
            oilTempUseGenericPid = prefs[Keys.OIL_GENERIC_PID] ?: false,
            wheelApplyAllByCategory = wheelApplyAll
        )
    }

    val lastCarDisplayFlow: Flow<CarDisplayInfo?> = context.miatAADataStore.data.map { prefs ->
        decodeCarDisplayInfo(prefs[Keys.LAST_CAR_DISPLAY])
    }

    suspend fun setActivePage(page: DashboardPage) {
        context.miatAADataStore.edit { it[Keys.ACTIVE_PAGE] = page.id }
    }

    suspend fun setUnitSystem(units: UnitSystem) {
        context.miatAADataStore.edit { it[Keys.UNIT_SYSTEM] = units.id }
    }

    suspend fun setShowHoodSensor(show: Boolean) {
        context.miatAADataStore.edit { it[Keys.SHOW_HOOD_SENSOR] = show }
    }

    suspend fun setHoodSensor(sensor: HoodSensor) {
        context.miatAADataStore.edit {
            it[Keys.HOOD_SENSOR] = sensor.id
            it[Keys.TOP_VIEW_HOOD_PID] = sensor.pid.id
        }
    }

    suspend fun setTopViewHoodPid(pid: ObdPid) {
        context.miatAADataStore.edit { prefs ->
            prefs[Keys.TOP_VIEW_HOOD_PID] = pid.id
            HoodSensor.entries.firstOrNull { it.pid == pid }?.let { prefs[Keys.HOOD_SENSOR] = it.id }
        }
    }

    suspend fun setShowIntakeTemp(show: Boolean) {
        context.miatAADataStore.edit { it[Keys.SHOW_INTAKE_TEMP] = show }
    }

    suspend fun setTopViewLeftMidPid(pid: ObdPid) {
        context.miatAADataStore.edit { it[Keys.TOP_VIEW_LEFT_MID_PID] = pid.id }
    }

    suspend fun setShowBatteryVoltage(show: Boolean) {
        context.miatAADataStore.edit { it[Keys.SHOW_BATTERY_VOLTAGE] = show }
    }

    suspend fun setTopViewLeftBottomPid(pid: ObdPid) {
        context.miatAADataStore.edit { it[Keys.TOP_VIEW_LEFT_BOTTOM_PID] = pid.id }
    }

    suspend fun setWheelMetrics(metrics: Set<WheelMetric>) {
        if (metrics.isEmpty()) return
        context.miatAADataStore.edit {
            it[Keys.WHEEL_METRICS] = metrics.joinToString(",") { m -> m.id }
        }
    }

    suspend fun setValuesGridLayout(layout: ValuesGridLayout) {
        context.miatAADataStore.edit { it[Keys.VALUES_GRID_LAYOUT] = layout.id }
    }

    suspend fun setSlotPid(slotIndex: Int, pid: ObdPid) {
        context.miatAADataStore.edit { it[Keys.slotPid(slotIndex)] = pid.id }
    }

    suspend fun setGraphCount(count: Int) {
        context.miatAADataStore.edit { it[Keys.GRAPH_COUNT] = count.coerceIn(1, 4) }
    }

    suspend fun setGraphPid(index: Int, pid: ObdPid, current: List<ObdPid>) {
        val defaults = DashboardConfig.defaultGraphPids()
        val mutable = (0..3).map { current.getOrElse(it) { defaults[it] } }.toMutableList()
        if (index in 0..3) mutable[index] = pid
        context.miatAADataStore.edit { it[Keys.GRAPH_PIDS] = mutable.joinToString(",") { p -> p.id } }
    }

    suspend fun setGraphDynamicScale(enabled: Boolean) {
        context.miatAADataStore.edit { it[Keys.GRAPH_DYNAMIC_SCALE] = enabled }
    }

    suspend fun setExpandIntoTopArea(enabled: Boolean) {
        context.miatAADataStore.edit { it[Keys.EXPAND_TOP_AREA] = enabled }
    }

    suspend fun setFastPollingOptimization(enabled: Boolean) {
        context.miatAADataStore.edit { it[Keys.FAST_POLLING_OPTIMIZATION] = enabled }
    }

    suspend fun saveSensorThemes(themes: List<SensorTheme>) {
        context.miatAADataStore.edit { prefs ->
            themes.forEach { theme ->
                prefs[Keys.sensorTheme(theme.pid.id)] = encodeSensorTheme(theme)
            }
        }
    }

    suspend fun resetSensorThemes(pids: List<ObdPid>) {
        context.miatAADataStore.edit { prefs ->
            pids.forEach { prefs.remove(Keys.sensorTheme(it.id)) }
        }
    }

    suspend fun setOilTempUseGenericPid(useGeneric: Boolean) {
        context.miatAADataStore.edit { it[Keys.OIL_GENERIC_PID] = useGeneric }
    }

    suspend fun setSavedDevice(address: String?, name: String?) {
        context.miatAADataStore.edit { prefs ->
            if (address == null) {
                prefs.remove(Keys.SAVED_DEVICE_ADDRESS)
                prefs.remove(Keys.SAVED_DEVICE_NAME)
            } else {
                prefs[Keys.SAVED_DEVICE_ADDRESS] = address
                prefs[Keys.SAVED_DEVICE_NAME] = name ?: "Adattatore BLE"
            }
        }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.miatAADataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setDisconnectReminderEnabled(enabled: Boolean) {
        context.miatAADataStore.edit { it[Keys.DISCONNECT_REMINDER] = enabled }
    }

    suspend fun setOppoInstallerMode(enabled: Boolean) {
        context.miatAADataStore.edit { it[Keys.OPPO_INSTALLER_MODE] = enabled }
    }

    suspend fun setPollingIntervals(intervals: PollingIntervals) {
        context.miatAADataStore.edit { prefs ->
            prefs[Keys.POLL_FAST_MS] = intervals.fastMs.coerceIn(100L, 2000L)
            prefs[Keys.POLL_MEDIUM_MS] = intervals.mediumMs.coerceIn(400L, 10_000L)
            prefs[Keys.POLL_SLOW_MS] = intervals.slowMs.coerceIn(1500L, 30_000L)
            prefs[Keys.POLL_MIN_GAP_MS] = intervals.minCommandGapMs.coerceIn(25L, 250L)
        }
    }

    suspend fun setPidPollingClass(pid: ObdPid, pollingClass: PollingClass, current: Map<ObdPid, PollingClass>) {
        val mutable = current.toMutableMap()
        if (pollingClass == pid.defaultPollingClass) {
            mutable.remove(pid)
        } else {
            mutable[pid] = pollingClass
        }
        context.miatAADataStore.edit { prefs ->
            prefs[Keys.PID_CLASS_OVERRIDES] = mutable.entries.joinToString(",") { "${it.key.id}=${it.value.id}" }
        }
    }

    suspend fun resetPidPollingOverrides() {
        context.miatAADataStore.edit { it.remove(Keys.PID_CLASS_OVERRIDES) }
    }

    suspend fun setWheelApplyAll(categoryKey: String, applyAll: Boolean, current: Map<String, Boolean>) {
        val updated = current.toMutableMap().apply { put(categoryKey, applyAll) }
        context.miatAADataStore.edit { prefs ->
            prefs[Keys.WHEEL_APPLY_ALL_BY_CATEGORY] = updated.entries.joinToString(",") { "${it.key}=${it.value}" }
        }
    }

    suspend fun saveLastCarDisplay(info: CarDisplayInfo) {
        if (!info.hasSurface) return
        context.miatAADataStore.edit { prefs ->
            prefs[Keys.LAST_CAR_DISPLAY] = encodeCarDisplayInfo(info)
        }
    }

    private fun encodeCarDisplayInfo(info: CarDisplayInfo): String = listOf(
        info.surfaceWidth,
        info.surfaceHeight,
        info.dpi,
        info.visibleLeft,
        info.visibleTop,
        info.visibleRight,
        info.visibleBottom,
        if (info.hasVisibleArea) 1 else 0,
        info.stableLeft,
        info.stableTop,
        info.stableRight,
        info.stableBottom,
        if (info.hasStableArea) 1 else 0
    ).joinToString("|")

    private fun decodeCarDisplayInfo(raw: String?): CarDisplayInfo? {
        if (raw.isNullOrBlank()) return null
        val p = raw.split("|").map { it.toIntOrNull() }
        if (p.size < 13 || p.any { it == null }) return null
        val sw = p[0]!!
        val sh = p[1]!!
        if (sw <= 0 || sh <= 0) return null
        return CarDisplayInfo(
            surfaceWidth = sw,
            surfaceHeight = sh,
            dpi = p[2]!!,
            visibleLeft = p[3]!!,
            visibleTop = p[4]!!,
            visibleRight = p[5]!!,
            visibleBottom = p[6]!!,
            hasVisibleArea = p[7] == 1,
            stableLeft = p[8]!!,
            stableTop = p[9]!!,
            stableRight = p[10]!!,
            stableBottom = p[11]!!,
            hasStableArea = p[12] == 1,
            isSurfaceActive = false
        )
    }

    private fun encodeSensorTheme(theme: SensorTheme): String = listOf(
        theme.bandMode.id,
        theme.minMetric,
        theme.maxMetric,
        theme.thresholdLowMetric,
        theme.thresholdHighMetric,
        theme.lowColorArgb,
        theme.normalColorArgb,
        theme.highColorArgb,
        theme.graphColorArgb,
        theme.dynamicColor,
        theme.lineStyle.id
    ).joinToString("|")

    private fun decodeSensorTheme(pid: ObdPid, raw: String): SensorTheme? {
        val parts = raw.split("|")
        if (parts.size < 9) return null
        val fallback = SensorTheme.defaultFor(pid)
        val min = parts[1].toFloatOrNull() ?: fallback.minMetric
        val max = (parts[2].toFloatOrNull() ?: fallback.maxMetric).coerceAtLeast(min + 0.1f)
        val low = (parts[3].toFloatOrNull() ?: fallback.thresholdLowMetric).coerceIn(min, max)
        val high = (parts[4].toFloatOrNull() ?: fallback.thresholdHighMetric).coerceIn(low, max)
        val dynamic = if (parts.size >= 10) parts[9].toBooleanStrictOrNull() ?: true else true
        val lineStyle = if (parts.size >= 11) GraphLineStyle.fromId(parts[10]) else GraphLineStyle.SOLID
        return SensorTheme(
            pid = pid,
            bandMode = BandMode.fromId(parts[0]),
            minMetric = min,
            maxMetric = max,
            thresholdLowMetric = low,
            thresholdHighMetric = high,
            lowColorArgb = parts[5].toIntOrNull() ?: fallback.lowColorArgb,
            normalColorArgb = parts[6].toIntOrNull() ?: fallback.normalColorArgb,
            highColorArgb = parts[7].toIntOrNull() ?: fallback.highColorArgb,
            graphColorArgb = parts[8].toIntOrNull() ?: fallback.graphColorArgb,
            dynamicColor = dynamic,
            lineStyle = lineStyle
        )
    }
}
