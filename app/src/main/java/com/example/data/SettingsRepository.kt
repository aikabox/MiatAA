package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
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
        val GAUGE_STYLE = stringPreferencesKey("gauge_style")
        val GAUGE_THEME = stringPreferencesKey("gauge_theme")
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")

        // Top-down view customization
        val HOOD_SENSOR = stringPreferencesKey("hood_sensor")
        val WHEEL_METRICS = stringPreferencesKey("wheel_metrics")

        // Values grid layout customization
        val VALUES_GRID_LAYOUT = stringPreferencesKey("values_grid_layout")

        // Graph customization (up to 4 traces)
        val GRAPH_COUNT = intPreferencesKey("graph_count")
        val GRAPH_PIDS = stringPreferencesKey("graph_pids")
        val GRAPH_COLORS = stringPreferencesKey("graph_colors")

        // Thresholds
        val TPMS_MIN_BAR = floatPreferencesKey("tpms_min_bar")
        val TPMS_MAX_BAR = floatPreferencesKey("tpms_max_bar")
        val OIL_COLD_MAX_C = floatPreferencesKey("oil_cold_max_c")
        val OIL_HOT_MIN_C = floatPreferencesKey("oil_hot_min_c")
        val OIL_GENERIC_PID = booleanPreferencesKey("oil_generic_pid")

        // BLE & 3-tier configurable polling intervals + per-PID class overrides
        val SAVED_DEVICE_ADDRESS = stringPreferencesKey("saved_device_address")
        val SAVED_DEVICE_NAME = stringPreferencesKey("saved_device_name")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val POLL_FAST_MS = longPreferencesKey("poll_fast_ms")
        val POLL_MEDIUM_MS = longPreferencesKey("poll_medium_ms")
        val POLL_SLOW_MS = longPreferencesKey("poll_slow_ms")
        val POLL_MIN_GAP_MS = longPreferencesKey("poll_min_gap_ms")
        val PID_CLASS_OVERRIDES = stringPreferencesKey("pid_class_overrides")

        fun slotPid(index: Int) = stringPreferencesKey("slot_${index}_pid")
        fun slotMin(index: Int) = stringPreferencesKey("slot_${index}_min")
        fun slotMax(index: Int) = stringPreferencesKey("slot_${index}_max")
        fun slotWarn(index: Int) = stringPreferencesKey("slot_${index}_warn")
        fun slotDanger(index: Int) = stringPreferencesKey("slot_${index}_danger")
        fun slotNormalColor(index: Int) = intPreferencesKey("slot_${index}_normal_color")
        fun slotWarnColor(index: Int) = intPreferencesKey("slot_${index}_warn_color")
        fun slotDangerColor(index: Int) = intPreferencesKey("slot_${index}_danger_color")
    }

    val configFlow: Flow<DashboardConfig> = context.miatAADataStore.data.map { prefs ->
        val defaults = DashboardConfig.defaultSlots()
        val slots = defaults.mapIndexed { index, defaultSlot ->
            val pid = ObdPid.fromId(prefs[Keys.slotPid(index)]) ?: defaultSlot.pid
            val min = prefs[Keys.slotMin(index)]?.toFloatOrNull() ?: pid.defaultMin
            val max = (prefs[Keys.slotMax(index)]?.toFloatOrNull() ?: pid.defaultMax).coerceAtLeast(min + 0.1f)
            val warn = (prefs[Keys.slotWarn(index)]?.toFloatOrNull() ?: pid.defaultWarning).coerceIn(min, max)
            val danger = (prefs[Keys.slotDanger(index)]?.toFloatOrNull() ?: pid.defaultDanger).coerceIn(min, max)
            GaugeSlotConfig(
                slotIndex = index,
                pid = pid,
                minMetric = min,
                maxMetric = max,
                warningMetric = warn,
                dangerMetric = danger,
                normalColorArgb = prefs[Keys.slotNormalColor(index)] ?: GaugeSlotConfig.defaultNormalColor(pid),
                warningColorArgb = prefs[Keys.slotWarnColor(index)] ?: 0xFFFFB300.toInt(),
                dangerColorArgb = prefs[Keys.slotDangerColor(index)] ?: 0xFFFF3D57.toInt()
            )
        }

        val defaultGraphPids = DashboardConfig.defaultGraphPids()
        val storedGraphPids = prefs[Keys.GRAPH_PIDS]
            ?.split(",")
            ?.mapNotNull { ObdPid.fromId(it.trim()) }
            .orEmpty()
        val graphPids = (0..3).map { i ->
            storedGraphPids.getOrElse(i) { defaultGraphPids[i] }
        }

        val defaultGraphColors = TelemetryPalette.defaultGraphColors
        val storedGraphColors = prefs[Keys.GRAPH_COLORS]
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            .orEmpty()
        val graphColors = (0..3).map { i ->
            storedGraphColors.getOrElse(i) { defaultGraphColors[i] }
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

        val pollingIntervals = PollingIntervals(
            fastMs = (prefs[Keys.POLL_FAST_MS] ?: 250L).coerceIn(100L, 2000L),
            mediumMs = (prefs[Keys.POLL_MEDIUM_MS] ?: 1500L).coerceIn(400L, 10_000L),
            slowMs = (prefs[Keys.POLL_SLOW_MS] ?: 5000L).coerceIn(1500L, 30_000L),
            minCommandGapMs = (prefs[Keys.POLL_MIN_GAP_MS] ?: 45L).coerceIn(25L, 250L)
        )

        DashboardConfig(
            activePage = DashboardPage.fromId(prefs[Keys.ACTIVE_PAGE]),
            style = GaugeStyle.fromId(prefs[Keys.GAUGE_STYLE]),
            theme = GaugeTheme.fromId(prefs[Keys.GAUGE_THEME]),
            unitSystem = UnitSystem.fromId(prefs[Keys.UNIT_SYSTEM]),
            hoodSensor = HoodSensor.fromId(prefs[Keys.HOOD_SENSOR]),
            wheelMetrics = wheelMetrics,
            valuesGridLayout = ValuesGridLayout.fromId(prefs[Keys.VALUES_GRID_LAYOUT]),
            slots = slots,
            graphCount = (prefs[Keys.GRAPH_COUNT] ?: 3).coerceIn(1, 4),
            graphPids = graphPids,
            graphColors = graphColors,
            tpmsMinBar = prefs[Keys.TPMS_MIN_BAR] ?: 2.00f,
            tpmsMaxBar = prefs[Keys.TPMS_MAX_BAR] ?: 2.10f,
            oilColdMaxC = prefs[Keys.OIL_COLD_MAX_C] ?: 75f,
            oilHotMinC = prefs[Keys.OIL_HOT_MIN_C] ?: 115f,
            savedDeviceAddress = prefs[Keys.SAVED_DEVICE_ADDRESS],
            savedDeviceName = prefs[Keys.SAVED_DEVICE_NAME],
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            pollingIntervals = pollingIntervals,
            pidPollingOverrides = overrides,
            oilTempUseGenericPid = prefs[Keys.OIL_GENERIC_PID] ?: false
        )
    }

    suspend fun setActivePage(page: DashboardPage) {
        context.miatAADataStore.edit { it[Keys.ACTIVE_PAGE] = page.id }
    }

    suspend fun setStyle(style: GaugeStyle) {
        context.miatAADataStore.edit { it[Keys.GAUGE_STYLE] = style.id }
    }

    suspend fun setTheme(theme: GaugeTheme) {
        context.miatAADataStore.edit { it[Keys.GAUGE_THEME] = theme.id }
    }

    suspend fun setUnitSystem(units: UnitSystem) {
        context.miatAADataStore.edit { it[Keys.UNIT_SYSTEM] = units.id }
    }

    suspend fun setHoodSensor(sensor: HoodSensor) {
        context.miatAADataStore.edit { it[Keys.HOOD_SENSOR] = sensor.id }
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

    suspend fun updateSlot(slot: GaugeSlotConfig) {
        context.miatAADataStore.edit { prefs ->
            prefs[Keys.slotPid(slot.slotIndex)] = slot.pid.id
            prefs[Keys.slotMin(slot.slotIndex)] = slot.minMetric.toString()
            prefs[Keys.slotMax(slot.slotIndex)] = slot.maxMetric.toString()
            prefs[Keys.slotWarn(slot.slotIndex)] = slot.warningMetric.toString()
            prefs[Keys.slotDanger(slot.slotIndex)] = slot.dangerMetric.toString()
            prefs[Keys.slotNormalColor(slot.slotIndex)] = slot.normalColorArgb
            prefs[Keys.slotWarnColor(slot.slotIndex)] = slot.warningColorArgb
            prefs[Keys.slotDangerColor(slot.slotIndex)] = slot.dangerColorArgb
        }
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

    suspend fun setGraphColor(index: Int, colorArgb: Int, current: List<Int>) {
        val defaults = TelemetryPalette.defaultGraphColors
        val mutable = (0..3).map { current.getOrElse(it) { defaults[it] } }.toMutableList()
        if (index in 0..3) mutable[index] = colorArgb
        context.miatAADataStore.edit { it[Keys.GRAPH_COLORS] = mutable.joinToString(",") }
    }

    suspend fun setTpmsThresholds(minBar: Float, maxBar: Float) {
        val safeMin = minBar.coerceIn(1.4f, 2.6f)
        val safeMax = maxBar.coerceIn(safeMin, 3.0f)
        context.miatAADataStore.edit { prefs ->
            prefs[Keys.TPMS_MIN_BAR] = safeMin
            prefs[Keys.TPMS_MAX_BAR] = safeMax
        }
    }

    suspend fun setOilThresholds(coldMaxC: Float, hotMinC: Float) {
        val safeCold = coldMaxC.coerceIn(40f, 105f)
        val safeHot = hotMinC.coerceIn(safeCold + 5f, 140f)
        context.miatAADataStore.edit { prefs ->
            prefs[Keys.OIL_COLD_MAX_C] = safeCold
            prefs[Keys.OIL_HOT_MIN_C] = safeHot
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
                prefs[Keys.SAVED_DEVICE_NAME] = name ?: "Nexlink BLE"
            }
        }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.miatAADataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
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
}
