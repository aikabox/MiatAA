package com.example.data

import kotlin.math.roundToInt

/**
 * Configurable polling frequency class for each OBD2 sensor.
 * Every PID has a sensible default class, and the user can reassign any PID in the BLE tab.
 */
enum class PollingClass(val id: String, val label: String, val shortLabel: String) {
    FAST("fast", "Rapido", "R"),
    MEDIUM("medium", "Medio", "M"),
    SLOW("slow", "Lento", "L");

    fun next(): PollingClass = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromId(id: String?): PollingClass? = entries.firstOrNull { it.id == id }
    }
}

enum class PidStatus {
    UNKNOWN,
    SUPPORTED,
    UNSUPPORTED
}

enum class ObdPid(
    val id: String,
    val header: String?,
    val command: String,
    val responsePrefix: String,
    val label: String,
    val shortLabel: String,
    val metricUnit: String,
    val imperialUnit: String,
    val defaultMin: Float,
    val defaultMax: Float,
    val defaultWarning: Float,
    val defaultDanger: Float,
    val decimals: Int = 0,
    val defaultPollingClass: PollingClass = PollingClass.MEDIUM
) {
    // Primary MX-5 ND hidden telemetry sensors (Mode 22 & Mode 01)
    OIL_TEMP(
        id = "oil_temp",
        header = "7E0",
        command = "221310",
        responsePrefix = "621310",
        label = "Temperatura Olio Motore",
        shortLabel = "OLIO",
        metricUnit = "°C",
        imperialUnit = "°F",
        defaultMin = 40f,
        defaultMax = 140f,
        defaultWarning = 115f,
        defaultDanger = 125f,
        decimals = 0,
        defaultPollingClass = PollingClass.MEDIUM
    ),
    INTAKE_TEMP(
        id = "intake_temp",
        header = "7E0",
        command = "010F",
        responsePrefix = "410F",
        label = "Aria Aspirata (IAT)",
        shortLabel = "IAT",
        metricUnit = "°C",
        imperialUnit = "°F",
        defaultMin = 0f,
        defaultMax = 75f,
        defaultWarning = 45f,
        defaultDanger = 58f,
        decimals = 0,
        defaultPollingClass = PollingClass.MEDIUM
    ),
    COOLANT(
        id = "coolant",
        header = "7E0",
        command = "0105",
        responsePrefix = "4105",
        label = "Liquido Refrigerante",
        shortLabel = "ACQUA",
        metricUnit = "°C",
        imperialUnit = "°F",
        defaultMin = 40f,
        defaultMax = 120f,
        defaultWarning = 100f,
        defaultDanger = 108f,
        decimals = 0,
        defaultPollingClass = PollingClass.MEDIUM
    ),
    VOLTAGE(
        id = "voltage",
        header = null,
        command = "ATRV",
        responsePrefix = "",
        label = "Tensione Batteria",
        shortLabel = "VOLT",
        metricUnit = "V",
        imperialUnit = "V",
        defaultMin = 10.5f,
        defaultMax = 15.5f,
        defaultWarning = 14.9f,
        defaultDanger = 15.2f,
        decimals = 1,
        defaultPollingClass = PollingClass.MEDIUM
    ),
    AMBIENT_TEMP(
        id = "ambient_temp",
        header = "7E0",
        command = "0146",
        responsePrefix = "4146",
        label = "Temperatura Esterna",
        shortLabel = "EST",
        metricUnit = "°C",
        imperialUnit = "°F",
        defaultMin = -10f,
        defaultMax = 50f,
        defaultWarning = 38f,
        defaultDanger = 45f,
        decimals = 0,
        defaultPollingClass = PollingClass.SLOW
    ),

    // Direct TPMS sensors on Mazda MX-5 ND (Instrument Cluster header 720, Mode 22)
    TPMS_FL_P(
        id = "tpms_fl_p",
        header = "720",
        command = "222A05",
        responsePrefix = "622A05",
        label = "Pressione Gomma ANT SX",
        shortLabel = "P. ANT SX",
        metricUnit = "bar",
        imperialUnit = "psi",
        defaultMin = 1.4f,
        defaultMax = 2.8f,
        defaultWarning = 2.10f,
        defaultDanger = 2.55f,
        decimals = 2,
        defaultPollingClass = PollingClass.SLOW
    ),
    TPMS_RL_P(
        id = "tpms_rl_p",
        header = "720",
        command = "222A06",
        responsePrefix = "622A06",
        label = "Pressione Gomma POST SX",
        shortLabel = "P. POST SX",
        metricUnit = "bar",
        imperialUnit = "psi",
        defaultMin = 1.4f,
        defaultMax = 2.8f,
        defaultWarning = 2.10f,
        defaultDanger = 2.55f,
        decimals = 2,
        defaultPollingClass = PollingClass.SLOW
    ),
    TPMS_FR_P(
        id = "tpms_fr_p",
        header = "720",
        command = "222A07",
        responsePrefix = "622A07",
        label = "Pressione Gomma ANT DX",
        shortLabel = "P. ANT DX",
        metricUnit = "bar",
        imperialUnit = "psi",
        defaultMin = 1.4f,
        defaultMax = 2.8f,
        defaultWarning = 2.10f,
        defaultDanger = 2.55f,
        decimals = 2,
        defaultPollingClass = PollingClass.SLOW
    ),
    TPMS_RR_P(
        id = "tpms_rr_p",
        header = "720",
        command = "222A08",
        responsePrefix = "622A08",
        label = "Pressione Gomma POST DX",
        shortLabel = "P. POST DX",
        metricUnit = "bar",
        imperialUnit = "psi",
        defaultMin = 1.4f,
        defaultMax = 2.8f,
        defaultWarning = 2.10f,
        defaultDanger = 2.55f,
        decimals = 2,
        defaultPollingClass = PollingClass.SLOW
    ),
    TPMS_FL_T(
        id = "tpms_fl_t",
        header = "720",
        command = "222A0A",
        responsePrefix = "622A0A",
        label = "Temp. Gomma ANT SX",
        shortLabel = "T. ANT SX",
        metricUnit = "°C",
        imperialUnit = "°F",
        defaultMin = 0f,
        defaultMax = 95f,
        defaultWarning = 65f,
        defaultDanger = 80f,
        decimals = 0,
        defaultPollingClass = PollingClass.SLOW
    ),
    TPMS_RL_T(
        id = "tpms_rl_t",
        header = "720",
        command = "222A0B",
        responsePrefix = "622A0B",
        label = "Temp. Gomma POST SX",
        shortLabel = "T. POST SX",
        metricUnit = "°C",
        imperialUnit = "°F",
        defaultMin = 0f,
        defaultMax = 95f,
        defaultWarning = 65f,
        defaultDanger = 80f,
        decimals = 0,
        defaultPollingClass = PollingClass.SLOW
    ),
    TPMS_FR_T(
        id = "tpms_fr_t",
        header = "720",
        command = "222A0C",
        responsePrefix = "622A0C",
        label = "Temp. Gomma ANT DX",
        shortLabel = "T. ANT DX",
        metricUnit = "°C",
        imperialUnit = "°F",
        defaultMin = 0f,
        defaultMax = 95f,
        defaultWarning = 65f,
        defaultDanger = 80f,
        decimals = 0,
        defaultPollingClass = PollingClass.SLOW
    ),
    TPMS_RR_T(
        id = "tpms_rr_t",
        header = "720",
        command = "222A0D",
        responsePrefix = "622A0D",
        label = "Temp. Gomma POST DX",
        shortLabel = "T. POST DX",
        metricUnit = "°C",
        imperialUnit = "°F",
        defaultMin = 0f,
        defaultMax = 95f,
        defaultWarning = 65f,
        defaultDanger = 80f,
        decimals = 0,
        defaultPollingClass = PollingClass.SLOW
    ),

    // Individual ABS/DSC wheel speed sensors (header 760, Mode 22)
    WHEEL_SPD_FL(
        id = "wheel_spd_fl",
        header = "760",
        command = "222B06",
        responsePrefix = "622B06",
        label = "Velocità Ruota ANT SX",
        shortLabel = "V. ANT SX",
        metricUnit = "km/h",
        imperialUnit = "mph",
        defaultMin = 0f,
        defaultMax = 200f,
        defaultWarning = 140f,
        defaultDanger = 180f,
        decimals = 0,
        defaultPollingClass = PollingClass.SLOW
    ),
    WHEEL_SPD_FR(
        id = "wheel_spd_fr",
        header = "760",
        command = "222B07",
        responsePrefix = "622B07",
        label = "Velocità Ruota ANT DX",
        shortLabel = "V. ANT DX",
        metricUnit = "km/h",
        imperialUnit = "mph",
        defaultMin = 0f,
        defaultMax = 200f,
        defaultWarning = 140f,
        defaultDanger = 180f,
        decimals = 0,
        defaultPollingClass = PollingClass.SLOW
    ),
    WHEEL_SPD_RL(
        id = "wheel_spd_rl",
        header = "760",
        command = "222B08",
        responsePrefix = "622B08",
        label = "Velocità Ruota POST SX",
        shortLabel = "V. POST SX",
        metricUnit = "km/h",
        imperialUnit = "mph",
        defaultMin = 0f,
        defaultMax = 200f,
        defaultWarning = 140f,
        defaultDanger = 180f,
        decimals = 0,
        defaultPollingClass = PollingClass.SLOW
    ),
    WHEEL_SPD_RR(
        id = "wheel_spd_rr",
        header = "760",
        command = "222B09",
        responsePrefix = "622B09",
        label = "Velocità Ruota POST DX",
        shortLabel = "V. POST DX",
        metricUnit = "km/h",
        imperialUnit = "mph",
        defaultMin = 0f,
        defaultMax = 200f,
        defaultWarning = 140f,
        defaultDanger = 180f,
        decimals = 0,
        defaultPollingClass = PollingClass.SLOW
    ),

    // Standard OBD2 engine / tuning / diagnostics sensors (Mode 01 on PCM 7E0)
    TIMING(
        id = "timing",
        header = "7E0",
        command = "010E",
        responsePrefix = "410E",
        label = "Anticipo Accensione",
        shortLabel = "ADV",
        metricUnit = "°",
        imperialUnit = "°",
        defaultMin = -15f,
        defaultMax = 45f,
        defaultWarning = 34f,
        defaultDanger = 40f,
        decimals = 1,
        defaultPollingClass = PollingClass.FAST
    ),
    ENGINE_LOAD(
        id = "load",
        header = "7E0",
        command = "0104",
        responsePrefix = "4104",
        label = "Carico Motore",
        shortLabel = "LOAD",
        metricUnit = "%",
        imperialUnit = "%",
        defaultMin = 0f,
        defaultMax = 100f,
        defaultWarning = 85f,
        defaultDanger = 96f,
        decimals = 0,
        defaultPollingClass = PollingClass.FAST
    ),
    THROTTLE(
        id = "throttle",
        header = "7E0",
        command = "0111",
        responsePrefix = "4111",
        label = "Posizione Farfalla",
        shortLabel = "GAS",
        metricUnit = "%",
        imperialUnit = "%",
        defaultMin = 0f,
        defaultMax = 100f,
        defaultWarning = 88f,
        defaultDanger = 96f,
        decimals = 0,
        defaultPollingClass = PollingClass.FAST
    ),
    PEDAL_POS(
        id = "pedal_pos",
        header = "7E0",
        command = "0149",
        responsePrefix = "4149",
        label = "Pedale Acceleratore",
        shortLabel = "PEDALE",
        metricUnit = "%",
        imperialUnit = "%",
        defaultMin = 0f,
        defaultMax = 100f,
        defaultWarning = 90f,
        defaultDanger = 98f,
        decimals = 0,
        defaultPollingClass = PollingClass.FAST
    ),
    MAP(
        id = "map",
        header = "7E0",
        command = "010B",
        responsePrefix = "410B",
        label = "Pressione Collettore (MAP)",
        shortLabel = "MAP",
        metricUnit = "kPa",
        imperialUnit = "psi",
        defaultMin = 15f,
        defaultMax = 105f,
        defaultWarning = 98f,
        defaultDanger = 103f,
        decimals = 0,
        defaultPollingClass = PollingClass.FAST
    ),
    MAF(
        id = "maf",
        header = "7E0",
        command = "0110",
        responsePrefix = "4110",
        label = "Flusso Aria (MAF)",
        shortLabel = "MAF",
        metricUnit = "g/s",
        imperialUnit = "g/s",
        defaultMin = 0f,
        defaultMax = 180f,
        defaultWarning = 140f,
        defaultDanger = 165f,
        decimals = 1,
        defaultPollingClass = PollingClass.FAST
    ),
    RPM_OBD(
        id = "rpm",
        header = "7E0",
        command = "010C",
        responsePrefix = "410C",
        label = "Giri Motore (RPM)",
        shortLabel = "RPM",
        metricUnit = "rpm",
        imperialUnit = "rpm",
        defaultMin = 0f,
        defaultMax = 7800f,
        defaultWarning = 6800f,
        defaultDanger = 7350f,
        decimals = 0,
        defaultPollingClass = PollingClass.FAST
    ),
    VEHICLE_SPEED(
        id = "vehicle_speed",
        header = "7E0",
        command = "010D",
        responsePrefix = "410D",
        label = "Velocità Veicolo OBD",
        shortLabel = "KM/H",
        metricUnit = "km/h",
        imperialUnit = "mph",
        defaultMin = 0f,
        defaultMax = 230f,
        defaultWarning = 135f,
        defaultDanger = 180f,
        decimals = 0,
        defaultPollingClass = PollingClass.FAST
    ),
    STFT(
        id = "stft",
        header = "7E0",
        command = "0106",
        responsePrefix = "4106",
        label = "Correttore Carbur. Breve (STFT)",
        shortLabel = "STFT",
        metricUnit = "%",
        imperialUnit = "%",
        defaultMin = -25f,
        defaultMax = 25f,
        defaultWarning = 12f,
        defaultDanger = 18f,
        decimals = 1,
        defaultPollingClass = PollingClass.FAST
    ),
    LTFT(
        id = "ltft",
        header = "7E0",
        command = "0107",
        responsePrefix = "4107",
        label = "Correttore Carbur. Lungo (LTFT)",
        shortLabel = "LTFT",
        metricUnit = "%",
        imperialUnit = "%",
        defaultMin = -25f,
        defaultMax = 25f,
        defaultWarning = 10f,
        defaultDanger = 15f,
        decimals = 1,
        defaultPollingClass = PollingClass.MEDIUM
    ),
    AFR_CMD(
        id = "afr_cmd",
        header = "7E0",
        command = "0144",
        responsePrefix = "4144",
        label = "AFR / Lambda Comandato",
        shortLabel = "AFR CMD",
        metricUnit = "λ",
        imperialUnit = "AFR",
        defaultMin = 0.70f,
        defaultMax = 1.30f,
        defaultWarning = 1.08f,
        defaultDanger = 1.18f,
        decimals = 2,
        defaultPollingClass = PollingClass.FAST
    ),
    O2_LAMBDA(
        id = "o2_lambda",
        header = "7E0",
        command = "0124",
        responsePrefix = "4124",
        label = "Sonda O2 Wideband (B1S1)",
        shortLabel = "O2 λ",
        metricUnit = "λ",
        imperialUnit = "AFR",
        defaultMin = 0.70f,
        defaultMax = 1.30f,
        defaultWarning = 1.08f,
        defaultDanger = 1.18f,
        decimals = 2,
        defaultPollingClass = PollingClass.FAST
    ),
    FUEL_RAIL_P(
        id = "fuel_rail_p",
        header = "7E0",
        command = "0123",
        responsePrefix = "4123",
        label = "Pressione Rail Benzina (GDI)",
        shortLabel = "RAIL",
        metricUnit = "bar",
        imperialUnit = "psi",
        defaultMin = 20f,
        defaultMax = 220f,
        defaultWarning = 195f,
        defaultDanger = 210f,
        decimals = 0,
        defaultPollingClass = PollingClass.MEDIUM
    ),
    CAT_TEMP(
        id = "cat_temp",
        header = "7E0",
        command = "013C",
        responsePrefix = "413C",
        label = "Temperatura Catalizzatore",
        shortLabel = "CAT",
        metricUnit = "°C",
        imperialUnit = "°F",
        defaultMin = 200f,
        defaultMax = 980f,
        defaultWarning = 860f,
        defaultDanger = 930f,
        decimals = 0,
        defaultPollingClass = PollingClass.MEDIUM
    ),
    FUEL_LEVEL(
        id = "fuel",
        header = "7E0",
        command = "012F",
        responsePrefix = "412F",
        label = "Livello Carburante",
        shortLabel = "FUEL",
        metricUnit = "%",
        imperialUnit = "%",
        defaultMin = 0f,
        defaultMax = 100f,
        defaultWarning = 95f,
        defaultDanger = 99f,
        decimals = 0,
        defaultPollingClass = PollingClass.SLOW
    );

    fun unitFor(units: UnitSystem): String = when (units) {
        UnitSystem.METRIC -> metricUnit
        UnitSystem.IMPERIAL -> imperialUnit
    }

    fun convertFromMetric(value: Float, units: UnitSystem): Float = when (units) {
        UnitSystem.METRIC -> value
        UnitSystem.IMPERIAL -> when (this) {
            COOLANT, OIL_TEMP, INTAKE_TEMP, AMBIENT_TEMP, CAT_TEMP,
            TPMS_FL_T, TPMS_FR_T, TPMS_RL_T, TPMS_RR_T -> value * 9f / 5f + 32f
            TPMS_FL_P, TPMS_FR_P, TPMS_RL_P, TPMS_RR_P, FUEL_RAIL_P -> value * 14.5038f
            MAP -> value * 0.145038f
            WHEEL_SPD_FL, WHEEL_SPD_FR, WHEEL_SPD_RL, WHEEL_SPD_RR, VEHICLE_SPEED -> value * 0.621371f
            AFR_CMD, O2_LAMBDA -> value * 14.7f
            else -> value
        }
    }

    fun formatValue(value: Float?, units: UnitSystem): String {
        if (value == null) return "--"
        val converted = convertFromMetric(value, units)
        val effDecimals = when {
            units == UnitSystem.IMPERIAL && this in TPMS_PRESSURE_PIDS -> 1
            units == UnitSystem.IMPERIAL && (this == AFR_CMD || this == O2_LAMBDA) -> 1
            else -> decimals
        }
        return when (effDecimals) {
            0 -> converted.roundToInt().toString()
            1 -> String.format(java.util.Locale.US, "%.1f", converted)
            else -> String.format(java.util.Locale.US, "%.2f", converted)
        }
    }

    companion object {
        val TPMS_PRESSURE_PIDS = listOf(TPMS_FL_P, TPMS_RL_P, TPMS_FR_P, TPMS_RR_P)
        val TPMS_TEMP_PIDS = listOf(TPMS_FL_T, TPMS_RL_T, TPMS_FR_T, TPMS_RR_T)
        val WHEEL_SPEED_PIDS = listOf(WHEEL_SPD_FL, WHEEL_SPD_FR, WHEEL_SPD_RL, WHEEL_SPD_RR)
        val ALL_TPMS_PIDS = TPMS_PRESSURE_PIDS + TPMS_TEMP_PIDS

        val MX5_PRIMARY_PIDS = listOf(
            OIL_TEMP, INTAKE_TEMP, COOLANT, VOLTAGE, AMBIENT_TEMP
        ) + ALL_TPMS_PIDS + WHEEL_SPEED_PIDS

        fun fromId(id: String?): ObdPid? = entries.firstOrNull { it.id == id }
    }
}

enum class UnitSystem(val id: String, val label: String) {
    METRIC("metric", "Metrico (bar, °C, km/h)"),
    IMPERIAL("imperial", "Imperiale (psi, °F, mph)");

    companion object {
        fun fromId(id: String?): UnitSystem =
            entries.firstOrNull { it.id == id } ?: METRIC
    }
}

enum class GaugeStyle(val id: String, val label: String) {
    NEEDLE("needle", "Ago"),
    ARC("arc", "Arco"),
    MINIMAL("minimal", "Minimal");

    companion object {
        fun fromId(id: String?): GaugeStyle =
            entries.firstOrNull { it.id == id } ?: ARC
    }
}

enum class DashboardPage(val id: String, val label: String) {
    TOP_VIEW("top_view", "Vista dall'alto"),
    VALUES("values", "Valori"),
    GRAPH("graph", "Grafico");

    fun next(): DashboardPage = entries[(ordinal + 1) % entries.size]
    fun prev(): DashboardPage = entries[(ordinal - 1 + entries.size) % entries.size]

    companion object {
        fun fromId(id: String?): DashboardPage = when (id) {
            "top_view", "mx5_car" -> TOP_VIEW
            "values", "grid4", "wide2" -> VALUES
            "graph" -> GRAPH
            else -> TOP_VIEW
        }
    }
}

enum class WheelMetric(val id: String, val label: String, val shortLabel: String) {
    PRESSURE("pressure", "Pressione", "bar"),
    TEMPERATURE("temperature", "Temperatura", "°"),
    SPEED("speed", "Velocità", "km/h");

    companion object {
        val DEFAULT_SET = setOf(PRESSURE, TEMPERATURE)
        fun fromId(id: String?): WheelMetric? = entries.firstOrNull { it.id == id }
    }
}

enum class HoodSensor(val id: String, val label: String, val shortLabel: String, val pid: ObdPid) {
    OIL("oil", "Olio motore", "OLIO", ObdPid.OIL_TEMP),
    COOLANT("coolant", "Acqua motore", "ACQUA", ObdPid.COOLANT);

    companion object {
        fun fromId(id: String?): HoodSensor =
            entries.firstOrNull { it.id == id } ?: OIL
    }
}

enum class ValuesGridLayout(val id: String, val label: String, val count: Int) {
    SINGLE("single", "1 centrale", 1),
    ROW_1X2("row_1x2", "1 × 2", 2),
    TWO_PLUS_ONE("two_plus_one", "1×2 + 1", 3),
    GRID_2X2("grid_2x2", "2 × 2", 4),
    GRID_2X3("grid_2x3", "2 × 3", 6);

    companion object {
        fun fromId(id: String?): ValuesGridLayout =
            entries.firstOrNull { it.id == id } ?: GRID_2X2
    }
}

enum class GaugeTheme(
    val id: String,
    val label: String,
    val primaryArgb: Int,
    val secondaryArgb: Int,
    val accentArgb: Int,
    val warningArgb: Int,
    val dangerArgb: Int
) {
    CYAN_SPORT(
        id = "cyan",
        label = "Cyan Sport",
        primaryArgb = 0xFF00E5FF.toInt(),
        secondaryArgb = 0xFF3D7BFF.toInt(),
        accentArgb = 0xFF00E676.toInt(),
        warningArgb = 0xFFFFB300.toInt(),
        dangerArgb = 0xFFFF3D57.toInt()
    );

    companion object {
        fun fromId(id: String?): GaugeTheme = CYAN_SPORT
    }
}

object TelemetryPalette {
    val swatches: List<Pair<String, Int>> = listOf(
        "Ciano" to 0xFF00E5FF.toInt(),
        "Verde" to 0xFF00E676.toInt(),
        "Giallo" to 0xFFFFB300.toInt(),
        "Rosso" to 0xFFFF3D57.toInt(),
        "Blu" to 0xFF448AFF.toInt(),
        "Arancione" to 0xFFFF7043.toInt(),
        "Viola" to 0xFFC084FC.toInt(),
        "Bianco" to 0xFFE6EDF5.toInt()
    )

    val defaultGraphColors: List<Int> = listOf(
        0xFF00E5FF.toInt(),
        0xFF00E676.toInt(),
        0xFFFFB300.toInt(),
        0xFFC084FC.toInt()
    )
}

data class GaugeSlotConfig(
    val slotIndex: Int,
    val pid: ObdPid,
    val minMetric: Float = pid.defaultMin,
    val maxMetric: Float = pid.defaultMax,
    val warningMetric: Float = pid.defaultWarning,
    val dangerMetric: Float = pid.defaultDanger,
    val normalColorArgb: Int = defaultNormalColor(pid),
    val warningColorArgb: Int = 0xFFFFB300.toInt(),
    val dangerColorArgb: Int = 0xFFFF3D57.toInt()
) {
    companion object {
        fun defaultNormalColor(pid: ObdPid): Int = when {
            pid == ObdPid.OIL_TEMP || pid in ObdPid.TPMS_PRESSURE_PIDS -> 0xFF00E676.toInt()
            else -> 0xFF00E5FF.toInt()
        }
    }
}

data class PollingIntervals(
    val fastMs: Long = 250L,
    val mediumMs: Long = 1500L,
    val slowMs: Long = 5000L,
    val minCommandGapMs: Long = 45L
) {
    fun intervalFor(pollingClass: PollingClass): Long = when (pollingClass) {
        PollingClass.FAST -> fastMs
        PollingClass.MEDIUM -> mediumMs
        PollingClass.SLOW -> slowMs
    }
}

data class DashboardConfig(
    val activePage: DashboardPage = DashboardPage.TOP_VIEW,
    val style: GaugeStyle = GaugeStyle.ARC,
    val theme: GaugeTheme = GaugeTheme.CYAN_SPORT,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    // Top-down view options
    val hoodSensor: HoodSensor = HoodSensor.OIL,
    val wheelMetrics: Set<WheelMetric> = WheelMetric.DEFAULT_SET,
    // Values layout options (1..6 sensors)
    val valuesGridLayout: ValuesGridLayout = ValuesGridLayout.GRID_2X2,
    val slots: List<GaugeSlotConfig> = defaultSlots(),
    // Graph layout options (1..4 traces)
    val graphCount: Int = 3,
    val graphPids: List<ObdPid> = defaultGraphPids(),
    val graphColors: List<Int> = TelemetryPalette.defaultGraphColors,
    // Thresholds
    val tpmsMinBar: Float = 2.00f,
    val tpmsMaxBar: Float = 2.10f,
    val oilColdMaxC: Float = 75f,
    val oilHotMinC: Float = 115f,
    // BLE & 3-tier configurable polling
    val savedDeviceAddress: String? = null,
    val savedDeviceName: String? = null,
    val autoReconnect: Boolean = true,
    val pollingIntervals: PollingIntervals = PollingIntervals(),
    val pidPollingOverrides: Map<ObdPid, PollingClass> = emptyMap(),
    val oilTempUseGenericPid: Boolean = false
) {
    fun slotFor(index: Int): GaugeSlotConfig =
        slots.getOrNull(index) ?: defaultSlots().getOrElse(index) { GaugeSlotConfig(index, ObdPid.OIL_TEMP) }

    fun activeSlots(): List<GaugeSlotConfig> =
        (0 until valuesGridLayout.count).map { slotFor(it) }

    fun activeGraphPids(): List<ObdPid> =
        (0 until graphCount.coerceIn(1, 4)).map {
            graphPids.getOrElse(it) { defaultGraphPids().getOrElse(it) { ObdPid.OIL_TEMP } }
        }

    fun graphColorFor(index: Int): Int =
        graphColors.getOrElse(index) { TelemetryPalette.defaultGraphColors.getOrElse(index) { 0xFF00E5FF.toInt() } }

    fun pollingClassFor(pid: ObdPid): PollingClass =
        pidPollingOverrides[pid] ?: pid.defaultPollingClass

    fun pollingIntervalFor(pid: ObdPid): Long =
        pollingIntervals.intervalFor(pollingClassFor(pid))

    /**
     * Computes ONLY the PIDs visibly displayed on the active layout.
     */
    fun activeDisplayedPids(): List<ObdPid> = when (activePage) {
        DashboardPage.TOP_VIEW -> buildList {
            add(hoodSensor.pid)
            add(ObdPid.INTAKE_TEMP)
            add(ObdPid.VOLTAGE)
            if (WheelMetric.PRESSURE in wheelMetrics) addAll(ObdPid.TPMS_PRESSURE_PIDS)
            if (WheelMetric.TEMPERATURE in wheelMetrics) addAll(ObdPid.TPMS_TEMP_PIDS)
            if (WheelMetric.SPEED in wheelMetrics) addAll(ObdPid.WHEEL_SPEED_PIDS)
        }
        DashboardPage.VALUES -> activeSlots().map { it.pid }
        DashboardPage.GRAPH -> activeGraphPids()
    }.distinct()

    /**
     * Adapts graph refresh cadence to the fastest sensor currently shown on the graph,
     * clamped to at least 100 ms (max 10 fps) to keep the phone cool.
     */
    fun graphRenderMinIntervalMs(): Long {
        val fastestMs = activeGraphPids().minOfOrNull { pollingIntervalFor(it) } ?: pollingIntervals.slowMs
        return fastestMs.coerceIn(100L, 10_000L)
    }

    companion object {
        fun defaultSlots(): List<GaugeSlotConfig> = listOf(
            GaugeSlotConfig(0, ObdPid.OIL_TEMP),
            GaugeSlotConfig(1, ObdPid.INTAKE_TEMP),
            GaugeSlotConfig(2, ObdPid.COOLANT),
            GaugeSlotConfig(3, ObdPid.VOLTAGE),
            GaugeSlotConfig(4, ObdPid.AMBIENT_TEMP),
            GaugeSlotConfig(5, ObdPid.ENGINE_LOAD)
        )

        fun defaultGraphPids(): List<ObdPid> = listOf(
            ObdPid.OIL_TEMP,
            ObdPid.COOLANT,
            ObdPid.INTAKE_TEMP,
            ObdPid.TIMING
        )
    }
}

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data object Scanning : ConnectionState
    data class Connecting(val deviceName: String) : ConnectionState
    data class Initializing(val deviceName: String) : ConnectionState
    data class Connected(val deviceName: String, val address: String) : ConnectionState
    data class Error(val message: String) : ConnectionState
}

data class BleDeviceInfo(
    val name: String,
    val address: String,
    val rssi: Int,
    val isLikelyObd: Boolean
)

data class GattDebugInfo(
    val serviceUuid: String = "—",
    val writeUuid: String = "—",
    val notifyUuid: String = "—",
    val activeHeader: String = "7E0",
    val mtu: Int = 23,
    val avgLatencyMs: Long = 0L,
    val isPollingIdle: Boolean = false,
    val isVerifyingPids: Boolean = false,
    val verifyProgress: Int = 0,
    val verifyTotal: Int = 0,
    val recentLogs: List<String> = emptyList()
)

data class TelemetrySnapshot(
    val values: Map<ObdPid, Float> = emptyMap(),
    val peaks: Map<ObdPid, Float> = emptyMap(),
    val history: Map<ObdPid, List<Float>> = emptyMap(),
    val pidStatuses: Map<ObdPid, PidStatus> = emptyMap(),
    val isSimulationMode: Boolean = false,
    val hz: Float = 0f,
    val timestampMs: Long = System.currentTimeMillis()
)
