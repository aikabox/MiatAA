package com.example.data

import kotlin.math.roundToInt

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
    PAUSED,
    UNSUPPORTED
}

enum class PidGroup(val id: String, val label: String) {
    ENGINE("engine", "Motore"),
    TPMS("tpms", "Gomme / TPMS"),
    WHEEL_ABS("wheel_abs", "Ruote ABS"),
    TUNING("tuning", "Tuning / Carburante")
}

enum class BandMode(val id: String, val label: String) {
    TWO_BAND("two", "2 fasce"),
    THREE_BAND("three", "3 fasce");

    companion object {
        fun fromId(id: String?): BandMode = entries.firstOrNull { it.id == id } ?: TWO_BAND
    }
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
    val defaultPollingClass: PollingClass = PollingClass.MEDIUM,
    val group: PidGroup = PidGroup.ENGINE
) {
    // Primary MX-5 ND telemetry sensors (Mode 22 & Mode 01)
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
        defaultWarning = 75f,
        defaultDanger = 115f,
        decimals = 0,
        defaultPollingClass = PollingClass.MEDIUM,
        group = PidGroup.ENGINE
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
        defaultWarning = 18f,
        defaultDanger = 38f,
        decimals = 0,
        defaultPollingClass = PollingClass.MEDIUM,
        group = PidGroup.ENGINE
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
        defaultWarning = 70f,
        defaultDanger = 102f,
        decimals = 0,
        defaultPollingClass = PollingClass.MEDIUM,
        group = PidGroup.ENGINE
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
        defaultWarning = 12.3f,
        defaultDanger = 14.8f,
        decimals = 1,
        defaultPollingClass = PollingClass.MEDIUM,
        group = PidGroup.ENGINE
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
        defaultWarning = 2.00f,
        defaultDanger = 2.10f,
        decimals = 2,
        defaultPollingClass = PollingClass.SLOW,
        group = PidGroup.TPMS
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
        defaultWarning = 2.00f,
        defaultDanger = 2.10f,
        decimals = 2,
        defaultPollingClass = PollingClass.SLOW,
        group = PidGroup.TPMS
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
        defaultWarning = 2.00f,
        defaultDanger = 2.10f,
        decimals = 2,
        defaultPollingClass = PollingClass.SLOW,
        group = PidGroup.TPMS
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
        defaultWarning = 2.00f,
        defaultDanger = 2.10f,
        decimals = 2,
        defaultPollingClass = PollingClass.SLOW,
        group = PidGroup.TPMS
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
        defaultPollingClass = PollingClass.SLOW,
        group = PidGroup.TPMS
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
        defaultPollingClass = PollingClass.SLOW,
        group = PidGroup.TPMS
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
        defaultPollingClass = PollingClass.SLOW,
        group = PidGroup.TPMS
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
        defaultPollingClass = PollingClass.SLOW,
        group = PidGroup.TPMS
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
        defaultPollingClass = PollingClass.SLOW,
        group = PidGroup.WHEEL_ABS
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
        defaultPollingClass = PollingClass.SLOW,
        group = PidGroup.WHEEL_ABS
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
        defaultPollingClass = PollingClass.SLOW,
        group = PidGroup.WHEEL_ABS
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
        defaultPollingClass = PollingClass.SLOW,
        group = PidGroup.WHEEL_ABS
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
        defaultPollingClass = PollingClass.FAST,
        group = PidGroup.TUNING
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
        defaultPollingClass = PollingClass.FAST,
        group = PidGroup.ENGINE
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
        defaultPollingClass = PollingClass.FAST,
        group = PidGroup.ENGINE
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
        defaultPollingClass = PollingClass.FAST,
        group = PidGroup.ENGINE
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
        defaultPollingClass = PollingClass.FAST,
        group = PidGroup.TUNING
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
        defaultPollingClass = PollingClass.FAST,
        group = PidGroup.TUNING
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
        defaultPollingClass = PollingClass.FAST,
        group = PidGroup.ENGINE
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
        defaultPollingClass = PollingClass.FAST,
        group = PidGroup.ENGINE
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
        defaultWarning = -12f,
        defaultDanger = 12f,
        decimals = 1,
        defaultPollingClass = PollingClass.FAST,
        group = PidGroup.TUNING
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
        defaultWarning = -10f,
        defaultDanger = 10f,
        decimals = 1,
        defaultPollingClass = PollingClass.MEDIUM,
        group = PidGroup.TUNING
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
        defaultWarning = 0.78f,
        defaultDanger = 1.08f,
        decimals = 2,
        defaultPollingClass = PollingClass.FAST,
        group = PidGroup.TUNING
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
        defaultPollingClass = PollingClass.MEDIUM,
        group = PidGroup.TUNING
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
        defaultPollingClass = PollingClass.MEDIUM,
        group = PidGroup.TUNING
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
        defaultWarning = 15f,
        defaultDanger = 95f,
        decimals = 0,
        defaultPollingClass = PollingClass.SLOW,
        group = PidGroup.ENGINE
    );

    fun unitFor(units: UnitSystem): String = when (units) {
        UnitSystem.METRIC -> metricUnit
        UnitSystem.IMPERIAL -> imperialUnit
    }

    fun convertFromMetric(value: Float, units: UnitSystem): Float = when (units) {
        UnitSystem.METRIC -> value
        UnitSystem.IMPERIAL -> when (this) {
            COOLANT, OIL_TEMP, INTAKE_TEMP, CAT_TEMP,
            TPMS_FL_T, TPMS_FR_T, TPMS_RL_T, TPMS_RR_T -> value * 9f / 5f + 32f
            TPMS_FL_P, TPMS_FR_P, TPMS_RL_P, TPMS_RR_P, FUEL_RAIL_P -> value * 14.5038f
            MAP -> value * 0.145038f
            WHEEL_SPD_FL, WHEEL_SPD_FR, WHEEL_SPD_RL, WHEEL_SPD_RR, VEHICLE_SPEED -> value * 0.621371f
            AFR_CMD -> value * 14.7f
            else -> value
        }
    }

    fun convertToMetric(value: Float, units: UnitSystem): Float = when (units) {
        UnitSystem.METRIC -> value
        UnitSystem.IMPERIAL -> when (this) {
            COOLANT, OIL_TEMP, INTAKE_TEMP, CAT_TEMP,
            TPMS_FL_T, TPMS_FR_T, TPMS_RL_T, TPMS_RR_T -> (value - 32f) * 5f / 9f
            TPMS_FL_P, TPMS_FR_P, TPMS_RL_P, TPMS_RR_P, FUEL_RAIL_P -> value / 14.5038f
            MAP -> value / 0.145038f
            WHEEL_SPD_FL, WHEEL_SPD_FR, WHEEL_SPD_RL, WHEEL_SPD_RR, VEHICLE_SPEED -> value / 0.621371f
            AFR_CMD -> value / 14.7f
            else -> value
        }
    }

    fun formatValue(value: Float?, units: UnitSystem): String {
        if (value == null) return "--"
        val converted = convertFromMetric(value, units)
        val effDecimals = when {
            units == UnitSystem.IMPERIAL && this in TPMS_PRESSURE_PIDS -> 1
            units == UnitSystem.IMPERIAL && this == AFR_CMD -> 1
            else -> decimals
        }
        return when (effDecimals) {
            0 -> converted.roundToInt().toString()
            1 -> String.format(java.util.Locale.US, "%.1f", converted)
            else -> String.format(java.util.Locale.US, "%.2f", converted)
        }
    }

    fun wheelPeers(): List<ObdPid> = when (this) {
        in TPMS_PRESSURE_PIDS -> TPMS_PRESSURE_PIDS
        in TPMS_TEMP_PIDS -> TPMS_TEMP_PIDS
        in WHEEL_SPEED_PIDS -> WHEEL_SPEED_PIDS
        else -> listOf(this)
    }

    fun wheelCategoryKey(): String? = when (this) {
        in TPMS_PRESSURE_PIDS -> "tpms_p"
        in TPMS_TEMP_PIDS -> "tpms_t"
        in WHEEL_SPEED_PIDS -> "wheel_spd"
        else -> null
    }

    companion object {
        val TPMS_PRESSURE_PIDS = listOf(TPMS_FL_P, TPMS_RL_P, TPMS_FR_P, TPMS_RR_P)
        val TPMS_TEMP_PIDS = listOf(TPMS_FL_T, TPMS_RL_T, TPMS_FR_T, TPMS_RR_T)
        val WHEEL_SPEED_PIDS = listOf(WHEEL_SPD_FL, WHEEL_SPD_FR, WHEEL_SPD_RL, WHEEL_SPD_RR)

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

object TelemetryPalette {
    val swatches: List<Pair<String, Int>> = listOf(
        "Ciano" to 0xFF00E5FF.toInt(),
        "Azzurro" to 0xFF4FC3F7.toInt(),
        "Verde" to 0xFF00E676.toInt(),
        "Giallo" to 0xFFFFB300.toInt(),
        "Arancione" to 0xFFFF7043.toInt(),
        "Rosso" to 0xFFFF3D57.toInt(),
        "Blu" to 0xFF448AFF.toInt(),
        "Viola" to 0xFFC084FC.toInt(),
        "Bianco" to 0xFFE6EDF5.toInt()
    )
}

enum class GraphLineStyle(
    val id: String,
    val label: String,
    val strokeWidth: Float,
    val dashIntervals: FloatArray?
) {
    SOLID("solid", "Continua", 3.8f, null),
    THICK("thick", "Spessa", 6.8f, null),
    DASHED("dashed", "Trattegg.", 3.8f, floatArrayOf(16f, 10f)),
    DOTTED("dotted", "Puntini", 4.6f, floatArrayOf(2f, 10f)),
    DASH_DOT("dash_dot", "Tratto-pto", 3.8f, floatArrayOf(18f, 8f, 3f, 8f));

    companion object {
        fun fromId(id: String?): GraphLineStyle =
            entries.firstOrNull { it.id == id } ?: SOLID
    }
}

/**
 * Global per-sensor visual theme (2 or 3 bands, thresholds, scale, colors, graph line style).
 * Shared identically across TOP_VIEW, VALUES, GRAPH, and the phone preview.
 */
data class SensorTheme(
    val pid: ObdPid,
    val bandMode: BandMode,
    val minMetric: Float,
    val maxMetric: Float,
    val thresholdLowMetric: Float,
    val thresholdHighMetric: Float,
    val lowColorArgb: Int,
    val normalColorArgb: Int,
    val highColorArgb: Int,
    val graphColorArgb: Int,
    val dynamicColor: Boolean = true,
    val lineStyle: GraphLineStyle = GraphLineStyle.SOLID
) {
    fun resolveColor(value: Float?, mutedColor: Int): Int {
        if (value == null) return mutedColor
        if (!dynamicColor) return normalColorArgb
        return when (bandMode) {
            BandMode.TWO_BAND -> if (value >= thresholdHighMetric) highColorArgb else normalColorArgb
            BandMode.THREE_BAND -> when {
                value < thresholdLowMetric -> lowColorArgb
                value <= thresholdHighMetric -> normalColorArgb
                else -> highColorArgb
            }
        }
    }

    fun isDanger(value: Float?): Boolean {
        if (value == null || !dynamicColor) return false
        return when (bandMode) {
            BandMode.TWO_BAND -> value >= thresholdHighMetric
            BandMode.THREE_BAND -> when {
                pid in ObdPid.TPMS_PRESSURE_PIDS -> value < thresholdLowMetric
                else -> value > thresholdHighMetric || (pid == ObdPid.VOLTAGE && value < thresholdLowMetric)
            }
        }
    }

    fun progressFraction(value: Float?): Float {
        if (value == null) return 0f
        val span = (maxMetric - minMetric).coerceAtLeast(0.01f)
        return ((value - minMetric) / span).coerceIn(0f, 1f)
    }

    companion object {
        private const val CYAN = 0xFF00E5FF.toInt()
        private const val LIGHT_BLUE = 0xFF4FC3F7.toInt()
        private const val ICE_WHITE = 0xFFD6E2EE.toInt()
        private const val GREEN = 0xFF00E676.toInt()
        private const val AMBER = 0xFFFFB300.toInt()
        private const val ORANGE = 0xFFFF7043.toInt()
        private const val RED = 0xFFFF3D57.toInt()
        private const val BLUE = 0xFF448AFF.toInt()
        private const val SPEED_CYAN = 0xFF8BE9FD.toInt()
        private const val PURPLE = 0xFFC084FC.toInt()

        fun defaultFor(pid: ObdPid): SensorTheme = when (pid) {
            ObdPid.OIL_TEMP -> SensorTheme(
                pid = pid,
                bandMode = BandMode.THREE_BAND,
                minMetric = 40f,
                maxMetric = 140f,
                thresholdLowMetric = 75f,
                thresholdHighMetric = 115f,
                lowColorArgb = AMBER,
                normalColorArgb = GREEN,
                highColorArgb = RED,
                graphColorArgb = AMBER
            )
            ObdPid.COOLANT -> SensorTheme(
                pid = pid,
                bandMode = BandMode.THREE_BAND,
                minMetric = 40f,
                maxMetric = 120f,
                thresholdLowMetric = 70f,
                thresholdHighMetric = 102f,
                lowColorArgb = AMBER,
                normalColorArgb = GREEN,
                highColorArgb = RED,
                graphColorArgb = CYAN
            )
            ObdPid.INTAKE_TEMP -> SensorTheme(
                pid = pid,
                bandMode = BandMode.THREE_BAND,
                minMetric = 0f,
                maxMetric = 75f,
                thresholdLowMetric = 18f,
                thresholdHighMetric = 38f,
                lowColorArgb = LIGHT_BLUE,
                normalColorArgb = GREEN,
                highColorArgb = AMBER,
                graphColorArgb = GREEN
            )
            ObdPid.VOLTAGE -> SensorTheme(
                pid = pid,
                bandMode = BandMode.THREE_BAND,
                minMetric = 10.5f,
                maxMetric = 15.5f,
                thresholdLowMetric = 12.3f,
                thresholdHighMetric = 14.8f,
                lowColorArgb = AMBER,
                normalColorArgb = CYAN,
                highColorArgb = RED,
                graphColorArgb = BLUE
            )
            ObdPid.TPMS_FL_P, ObdPid.TPMS_FR_P, ObdPid.TPMS_RL_P, ObdPid.TPMS_RR_P -> SensorTheme(
                pid = pid,
                bandMode = BandMode.THREE_BAND,
                minMetric = 1.4f,
                maxMetric = 2.8f,
                thresholdLowMetric = 2.00f,
                thresholdHighMetric = 2.10f,
                lowColorArgb = RED,
                normalColorArgb = GREEN,
                highColorArgb = AMBER,
                graphColorArgb = GREEN
            )
            ObdPid.TPMS_FL_T, ObdPid.TPMS_FR_T, ObdPid.TPMS_RL_T, ObdPid.TPMS_RR_T -> SensorTheme(
                pid = pid,
                bandMode = BandMode.TWO_BAND,
                minMetric = 0f,
                maxMetric = 95f,
                thresholdLowMetric = 40f,
                thresholdHighMetric = 65f,
                lowColorArgb = LIGHT_BLUE,
                normalColorArgb = ICE_WHITE,
                highColorArgb = AMBER,
                graphColorArgb = ORANGE
            )
            ObdPid.WHEEL_SPD_FL, ObdPid.WHEEL_SPD_FR, ObdPid.WHEEL_SPD_RL, ObdPid.WHEEL_SPD_RR -> SensorTheme(
                pid = pid,
                bandMode = BandMode.TWO_BAND,
                minMetric = 0f,
                maxMetric = 200f,
                thresholdLowMetric = 50f,
                thresholdHighMetric = 140f,
                lowColorArgb = LIGHT_BLUE,
                normalColorArgb = SPEED_CYAN,
                highColorArgb = AMBER,
                graphColorArgb = SPEED_CYAN
            )
            ObdPid.STFT, ObdPid.LTFT -> SensorTheme(
                pid = pid,
                bandMode = BandMode.THREE_BAND,
                minMetric = -25f,
                maxMetric = 25f,
                thresholdLowMetric = -10f,
                thresholdHighMetric = 10f,
                lowColorArgb = AMBER,
                normalColorArgb = GREEN,
                highColorArgb = RED,
                graphColorArgb = PURPLE
            )
            ObdPid.AFR_CMD -> SensorTheme(
                pid = pid,
                bandMode = BandMode.THREE_BAND,
                minMetric = 0.70f,
                maxMetric = 1.30f,
                thresholdLowMetric = 0.78f,
                thresholdHighMetric = 1.08f,
                lowColorArgb = LIGHT_BLUE,
                normalColorArgb = GREEN,
                highColorArgb = RED,
                graphColorArgb = CYAN
            )
            ObdPid.TIMING -> SensorTheme(
                pid = pid,
                bandMode = BandMode.TWO_BAND,
                minMetric = pid.defaultMin,
                maxMetric = pid.defaultMax,
                thresholdLowMetric = 5f,
                thresholdHighMetric = pid.defaultWarning,
                lowColorArgb = LIGHT_BLUE,
                normalColorArgb = CYAN,
                highColorArgb = AMBER,
                graphColorArgb = PURPLE
            )
            else -> SensorTheme(
                pid = pid,
                bandMode = BandMode.TWO_BAND,
                minMetric = pid.defaultMin,
                maxMetric = pid.defaultMax,
                thresholdLowMetric = pid.defaultMin,
                thresholdHighMetric = pid.defaultWarning,
                lowColorArgb = AMBER,
                normalColorArgb = CYAN,
                highColorArgb = RED,
                graphColorArgb = CYAN
            )
        }
    }
}

data class GaugeSlotConfig(
    val slotIndex: Int,
    val pid: ObdPid
)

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
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    // Top-down view options (4 wheels always visible; hood, IAT, voltage toggleable)
    val showHoodSensor: Boolean = true,
    val hoodSensor: HoodSensor = HoodSensor.OIL,
    val topViewHoodPid: ObdPid = ObdPid.OIL_TEMP,
    val showIntakeTemp: Boolean = true,
    val topViewLeftMidPid: ObdPid = ObdPid.INTAKE_TEMP,
    val showBatteryVoltage: Boolean = true,
    val topViewLeftBottomPid: ObdPid = ObdPid.VOLTAGE,
    val wheelMetrics: Set<WheelMetric> = WheelMetric.DEFAULT_SET,
    // Values layout options (1..6 sensors)
    val valuesGridLayout: ValuesGridLayout = ValuesGridLayout.GRID_2X2,
    val slots: List<GaugeSlotConfig> = defaultSlots(),
    // Graph layout options (1..4 traces)
    val graphCount: Int = 3,
    val graphPids: List<ObdPid> = defaultGraphPids(),
    val graphDynamicScale: Boolean = true,
    // Allow drawing into the reserved Android Auto top overlay strip (frecce / banner)
    val expandIntoTopArea: Boolean = false,
    // Experimental ELM327 fast polling (multi-PID Mode 01, expected response count, ATAT2/ATST19, 20ms gap)
    val fastPollingOptimization: Boolean = false,
    // Global per-sensor themes (colors & 2/3-band thresholds across all layouts)
    val sensorThemes: Map<ObdPid, SensorTheme> = emptyMap(),
    // BLE, reminder & 3-tier configurable polling
    val savedDeviceAddress: String? = null,
    val savedDeviceName: String? = null,
    val autoReconnect: Boolean = true,
    val disconnectReminderEnabled: Boolean = true,
    val oppoInstallerMode: Boolean = true,
    val pollingIntervals: PollingIntervals = PollingIntervals(),
    val pidPollingOverrides: Map<ObdPid, PollingClass> = emptyMap(),
    val oilTempUseGenericPid: Boolean = false,
    val wheelApplyAllByCategory: Map<String, Boolean> = emptyMap()
) {
    fun themeFor(pid: ObdPid): SensorTheme = sensorThemes[pid] ?: SensorTheme.defaultFor(pid)

    fun shouldApplyThemeToAllWheels(pid: ObdPid): Boolean =
        pid.wheelCategoryKey()?.let { wheelApplyAllByCategory[it] ?: true } ?: false

    fun slotFor(index: Int): GaugeSlotConfig =
        slots.getOrNull(index) ?: defaultSlots().getOrElse(index) { GaugeSlotConfig(index, ObdPid.OIL_TEMP) }

    fun activeSlots(): List<GaugeSlotConfig> =
        (0 until valuesGridLayout.count).map { slotFor(it) }

    fun activeGraphPids(): List<ObdPid> =
        (0 until graphCount.coerceIn(1, 4)).map {
            graphPids.getOrElse(it) { defaultGraphPids().getOrElse(it) { ObdPid.OIL_TEMP } }
        }

    fun pollingClassFor(pid: ObdPid): PollingClass =
        pidPollingOverrides[pid] ?: pid.defaultPollingClass

    fun pollingIntervalFor(pid: ObdPid): Long =
        pollingIntervals.intervalFor(pollingClassFor(pid))

    /**
     * Computes ONLY the PIDs visibly displayed on the active layout (skipping hidden top-view fields).
     */
    fun activeDisplayedPids(): List<ObdPid> = when (activePage) {
        DashboardPage.TOP_VIEW -> buildList {
            if (showHoodSensor) add(topViewHoodPid)
            if (showIntakeTemp) add(topViewLeftMidPid)
            if (showBatteryVoltage) add(topViewLeftBottomPid)
            if (WheelMetric.PRESSURE in wheelMetrics) addAll(ObdPid.TPMS_PRESSURE_PIDS)
            if (WheelMetric.TEMPERATURE in wheelMetrics) addAll(ObdPid.TPMS_TEMP_PIDS)
            if (WheelMetric.SPEED in wheelMetrics) addAll(ObdPid.WHEEL_SPEED_PIDS)
        }
        DashboardPage.VALUES -> activeSlots().map { it.pid }
        DashboardPage.GRAPH -> activeGraphPids()
    }.distinct()

    fun graphRenderMinIntervalMs(): Long {
        val fastestMs = activeGraphPids().minOfOrNull { pollingIntervalFor(it) } ?: pollingIntervals.slowMs
        return fastestMs.coerceIn(100L, 10_000L)
    }

    /**
     * Estimated maximum refresh rate (FPS) for the currently visible layout,
     * based on the shortest polling interval among its active displayed PIDs.
     */
    fun estimatedMaxFps(): Float {
        val minIntervalMs = if (activePage == DashboardPage.GRAPH) {
            graphRenderMinIntervalMs()
        } else {
            val visible = activeDisplayedPids()
            (visible.minOfOrNull { pollingIntervalFor(it) } ?: pollingIntervals.slowMs)
                .coerceAtLeast(100L)
        }
        return 1000f / minIntervalMs.toFloat()
    }

    companion object {
        fun defaultSlots(): List<GaugeSlotConfig> = listOf(
            GaugeSlotConfig(0, ObdPid.OIL_TEMP),
            GaugeSlotConfig(1, ObdPid.INTAKE_TEMP),
            GaugeSlotConfig(2, ObdPid.COOLANT),
            GaugeSlotConfig(3, ObdPid.VOLTAGE),
            GaugeSlotConfig(4, ObdPid.TIMING),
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

data class CarDisplayInfo(
    val surfaceWidth: Int = 0,
    val surfaceHeight: Int = 0,
    val dpi: Int = 0,
    val visibleLeft: Int = 0,
    val visibleTop: Int = 0,
    val visibleRight: Int = 0,
    val visibleBottom: Int = 0,
    val hasVisibleArea: Boolean = false,
    val stableLeft: Int = 0,
    val stableTop: Int = 0,
    val stableRight: Int = 0,
    val stableBottom: Int = 0,
    val hasStableArea: Boolean = false,
    val isSurfaceActive: Boolean = false
) {
    val hasSurface: Boolean get() = surfaceWidth > 0 && surfaceHeight > 0
    val visibleWidth: Int get() = (visibleRight - visibleLeft).coerceAtLeast(0)
    val visibleHeight: Int get() = (visibleBottom - visibleTop).coerceAtLeast(0)
    val stableWidth: Int get() = (stableRight - stableLeft).coerceAtLeast(0)
    val stableHeight: Int get() = (stableBottom - stableTop).coerceAtLeast(0)

    val effectiveSurfaceWidth: Int get() = if (hasSurface) surfaceWidth else DEFAULT_SURFACE_WIDTH
    val effectiveSurfaceHeight: Int get() = if (hasSurface) surfaceHeight else DEFAULT_SURFACE_HEIGHT
    val effectiveVisibleLeft: Int
        get() = if (hasSurface && hasVisibleArea) visibleLeft.coerceIn(0, effectiveSurfaceWidth)
        else if (hasSurface) 0 else DEFAULT_VISIBLE_LEFT
    val effectiveVisibleTop: Int
        get() = if (hasSurface && hasVisibleArea) visibleTop.coerceIn(0, effectiveSurfaceHeight)
        else if (hasSurface) 0 else DEFAULT_VISIBLE_TOP
    val effectiveVisibleRight: Int
        get() = if (hasSurface && hasVisibleArea) visibleRight.coerceIn(effectiveVisibleLeft + 1, effectiveSurfaceWidth)
        else if (hasSurface) effectiveSurfaceWidth else DEFAULT_VISIBLE_RIGHT
    val effectiveVisibleBottom: Int
        get() = if (hasSurface && hasVisibleArea) visibleBottom.coerceIn(effectiveVisibleTop + 1, effectiveSurfaceHeight)
        else if (hasSurface) effectiveSurfaceHeight else DEFAULT_VISIBLE_BOTTOM
    val effectiveVisibleWidth: Int get() = (effectiveVisibleRight - effectiveVisibleLeft).coerceAtLeast(1)
    val effectiveVisibleHeight: Int get() = (effectiveVisibleBottom - effectiveVisibleTop).coerceAtLeast(1)

    fun toLogSummary(): String {
        if (!hasSurface) return "Display AA: non ancora rilevato"
        val vis = if (hasVisibleArea) "${visibleWidth}x${visibleHeight} [$visibleLeft,$visibleTop-$visibleRight,$visibleBottom]" else "—"
        val stb = if (hasStableArea) "${stableWidth}x${stableHeight} [$stableLeft,$stableTop-$stableRight,$stableBottom]" else "—"
        return "Display AA: ${surfaceWidth}x${surfaceHeight} @${dpi}dpi | vis=$vis | stb=$stb | attivo=$isSurfaceActive"
    }

    companion object {
        // Real geometry measured on Mazda MX-5 ND MZD Connect (800x480 screen, 80px AA dock, 88px top nav strip)
        const val DEFAULT_SURFACE_WIDTH = 800
        const val DEFAULT_SURFACE_HEIGHT = 400
        const val DEFAULT_VISIBLE_LEFT = 12
        const val DEFAULT_VISIBLE_TOP = 88
        const val DEFAULT_VISIBLE_RIGHT = 788
        const val DEFAULT_VISIBLE_BOTTOM = 388
    }
}

data class SessionLogSummary(
    val fileName: String,
    val timestampLabel: String,
    val sizeBytes: Long
)

data class GattDebugInfo(
    val serviceUuid: String = "—",
    val writeUuid: String = "—",
    val notifyUuid: String = "—",
    val activeHeader: String = "7E0",
    val mtu: Int = 23,
    val avgLatencyMs: Long = 0L,
    val pausedCount: Int = 0,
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
    val lastUpdatedMs: Map<ObdPid, Long> = emptyMap(),
    val pausedUntilMs: Map<ObdPid, Long> = emptyMap(),
    val isSimulationMode: Boolean = false,
    val hz: Float = 0f,
    val timestampMs: Long = System.currentTimeMillis()
) {
    fun isPidPaused(pid: ObdPid, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (isSimulationMode) return false
        val status = pidStatuses[pid]
        if (status == PidStatus.UNSUPPORTED) return true
        val until = pausedUntilMs[pid] ?: 0L
        return status == PidStatus.PAUSED && until > nowMs
    }

    fun isPidStale(pid: ObdPid, config: DashboardConfig, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (isSimulationMode) return false
        if (isPidPaused(pid, nowMs)) return true
        val last = lastUpdatedMs[pid] ?: return false
        val staleThreshold = maxOf(config.pollingIntervalFor(pid) * 4L, 6500L)
        return (nowMs - last) > staleThreshold
    }
}
