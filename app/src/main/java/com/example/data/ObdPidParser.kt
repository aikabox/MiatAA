package com.example.data

object ObdPidParser {

    /**
     * Parses raw ASCII hex responses from an ELM327 / Nexas Nexlink BLE adapter
     * for both standard SAE Mode 01 (41xx) and Mazda Skyactiv-G Mode 22 (62xxxx) PIDs.
     */
    fun parseResponse(pid: ObdPid, rawResponse: String, oilUseGenericMode01: Boolean = false): Float? {
        if (pid == ObdPid.VOLTAGE) {
            return parseVoltage(rawResponse)
        }
        val cleaned = rawResponse
            .uppercase()
            .replace("\r", "")
            .replace("\n", "")
            .replace(">", "")
            .replace(" ", "")
            .trim()

        if (cleaned.isEmpty() ||
            cleaned.contains("NODATA") ||
            cleaned.contains("UNABLETOCONNECT") ||
            cleaned.contains("ERROR") ||
            cleaned.contains("STOPPED") ||
            cleaned.contains("7F22") || // Negative Response Code for Mode 22
            cleaned.contains("7F01") || // Negative Response Code for Mode 01
            cleaned.contains("?")
        ) {
            return null
        }

        // Handle optional generic 015C fallback for oil temp if user enabled it
        if (pid == ObdPid.OIL_TEMP && oilUseGenericMode01) {
            val idx = cleaned.indexOf("415C")
            if (idx < 0) return null
            val a = readOneByte(cleaned.substring(idx + 4)) ?: return null
            return (a - 40).toFloat()
        }

        val prefix = pid.responsePrefix
        val idx = cleaned.indexOf(prefix)
        if (idx < 0) return null

        val dataHex = cleaned.substring(idx + prefix.length)
        return when (pid) {
            // Mazda Skyactiv-G Mode 22 Engine Oil Temperature (PCM 7E0 -> 221310)
            ObdPid.OIL_TEMP -> {
                val (a, b) = readTwoBytes(dataHex) ?: return null
                (((a * 256) + b) / 100f) - 40f
            }
            // Standard Mode 01 temperatures: A - 40 [°C]
            ObdPid.COOLANT, ObdPid.INTAKE_TEMP -> {
                val a = readOneByte(dataHex) ?: return null
                (a - 40).toFloat()
            }
            // Mazda MX-5 ND TPMS Tire Pressure (IC 720 -> 222A05..222A08) [bar]
            ObdPid.TPMS_FL_P, ObdPid.TPMS_RL_P, ObdPid.TPMS_FR_P, ObdPid.TPMS_RR_P -> {
                val a = readOneByte(dataHex) ?: return null
                if (a == 0xFF) return null
                (a * 1.373f) / 100f
            }
            // Mazda MX-5 ND TPMS Tire Temperature (IC 720 -> 222A0A..222A0D) [°C]
            ObdPid.TPMS_FL_T, ObdPid.TPMS_RL_T, ObdPid.TPMS_FR_T, ObdPid.TPMS_RR_T -> {
                val a = readOneByte(dataHex) ?: return null
                if (a == 0xFF) return null
                (a - 50).toFloat()
            }
            // Individual ABS/DSC wheel speed sensors (header 760 -> 222B06..222B09) [km/h]
            ObdPid.WHEEL_SPD_FL, ObdPid.WHEEL_SPD_FR, ObdPid.WHEEL_SPD_RL, ObdPid.WHEEL_SPD_RR -> {
                val pair = readTwoBytes(dataHex)
                if (pair != null) {
                    val raw = (pair.first * 256) + pair.second
                    if (raw == 0xFFFF) null else (raw / 100f).coerceIn(0f, 300f)
                } else {
                    val a = readOneByte(dataHex) ?: return null
                    if (a == 0xFF) null else a.toFloat()
                }
            }
            // Percent sensors: (A * 100) / 255 [%]
            ObdPid.ENGINE_LOAD, ObdPid.THROTTLE, ObdPid.PEDAL_POS, ObdPid.FUEL_LEVEL -> {
                val a = readOneByte(dataHex) ?: return null
                (a * 100f) / 255f
            }
            // Fuel trims: (A / 1.28) - 100 [%]
            ObdPid.STFT, ObdPid.LTFT -> {
                val a = readOneByte(dataHex) ?: return null
                (a / 1.28f) - 100f
            }
            // Intake manifold absolute pressure [kPa] & Vehicle Speed [km/h]
            ObdPid.MAP, ObdPid.VEHICLE_SPEED -> {
                val a = readOneByte(dataHex) ?: return null
                a.toFloat()
            }
            // Engine RPM: ((A * 256) + B) / 4
            ObdPid.RPM_OBD -> {
                val (a, b) = readTwoBytes(dataHex) ?: return null
                ((a * 256) + b) / 4f
            }
            // Fuel Rail Pressure (GDI): ((A * 256) + B) * 10 kPa -> / 100 = bar
            ObdPid.FUEL_RAIL_P -> {
                val (a, b) = readTwoBytes(dataHex) ?: return null
                ((a * 256) + b) / 10f
            }
            // Catalyst Temperature B1S1: (((A * 256) + B) / 10) - 40 [°C]
            ObdPid.CAT_TEMP -> {
                val (a, b) = readTwoBytes(dataHex) ?: return null
                (((a * 256) + b) / 10f) - 40f
            }
            // Lambda / Equivalence ratio: ((A * 256) + B) * (2 / 65536) [λ]
            ObdPid.AFR_CMD -> {
                val (a, b) = readTwoBytes(dataHex) ?: return null
                ((a * 256) + b) * (2f / 65536f)
            }
            // MAF: ((A * 256) + B) / 100 [g/s]
            ObdPid.MAF -> {
                val (a, b) = readTwoBytes(dataHex) ?: return null
                ((a * 256) + b) / 100f
            }
            // Ignition timing advance: (A / 2) - 64 [°]
            ObdPid.TIMING -> {
                val a = readOneByte(dataHex) ?: return null
                (a / 2f) - 64f
            }
            ObdPid.VOLTAGE -> null
        }
    }

    /**
     * Detects explicit ISO 15765 negative responses indicating a PID/sub-function is
     * permanently unsupported by the queried ECU:
     * - NRC 11: serviceNotSupported
     * - NRC 12: subFunctionNotSupported (e.g. 7F0112 on MX-5 ND for 0124)
     * - NRC 31: requestOutOfRange (common UDS Mode 22 unsupported response)
     */
    fun isExplicitUnsupportedNegativeResponse(rawResponse: String): Boolean {
        val cleaned = rawResponse
            .uppercase()
            .replace("\r", "")
            .replace("\n", "")
            .replace(">", "")
            .replace(" ", "")
            .trim()
        return UNSUPPORTED_NRC_REGEX.containsMatchIn(cleaned)
    }

    private val UNSUPPORTED_NRC_REGEX = Regex("7F(?:01|22)(?:11|12|31)")

    fun parseVoltage(rawResponse: String): Float? {
        val regex = Regex("""(\d{1,2}(?:\.\d{1,2})?)\s*V?""", RegexOption.IGNORE_CASE)
        val cleaned = rawResponse.replace(">", " ").replace("ATRV", " ", ignoreCase = true)
        val match = regex.find(cleaned) ?: return null
        val value = match.groupValues[1].toFloatOrNull() ?: return null
        return if (value in 4f..30f) value else null
    }

    /**
     * Parses a combined SAE J1979 Mode 01 multi-PID response (e.g. request `0104060E11` ->
     * response `41042106800E981132` or ISO-TP multi-frame `00A 0:41042106800E 1:981132000000`).
     * Walks bytes sequentially so trailing CAN padding cannot misalign decoded values.
     */
    fun parseMode01MultiResponse(rawResponse: String, requestedPids: List<ObdPid>): Map<ObdPid, Float> {
        val byPidHex = requestedPids
            .filter { it.command.startsWith("01") && it.command.length == 4 }
            .associateBy { it.command.substring(2, 4).uppercase() }
        if (byPidHex.isEmpty()) return emptyMap()

        val upperRaw = rawResponse.uppercase().replace(">", "\n")
        if (upperRaw.contains("NODATA") ||
            upperRaw.contains("NO DATA") ||
            upperRaw.contains("UNABLE") ||
            upperRaw.contains("ERROR") ||
            upperRaw.contains("STOPPED") ||
            upperRaw.contains("BUFFER") ||
            upperRaw.contains("7F01") ||
            upperRaw.contains("?")
        ) {
            return emptyMap()
        }

        // Reassemble ISO-TP multi-frame lines by dropping length headers (e.g. "00A") and "0:" prefixes
        val payloadBuilder = StringBuilder()
        upperRaw.split('\r', '\n').forEach { rawLine ->
            val compact = rawLine.replace(" ", "").trim()
            if (compact.isEmpty()) return@forEach
            val stripped = ISO_TP_FRAME_PREFIX.replace(compact, "")
            if (stripped.matches(ISO_TP_LENGTH_HEADER)) return@forEach
            payloadBuilder.append(stripped)
        }
        val cleaned = payloadBuilder.toString()
        if (cleaned.length < 6) return emptyMap()

        // Find start of "41" followed by one of the requested PID bytes
        var startIdx = -1
        var searchFrom = 0
        while (searchFrom + 4 <= cleaned.length) {
            val idx = cleaned.indexOf("41", searchFrom)
            if (idx < 0 || idx + 4 > cleaned.length) break
            val candidatePid = cleaned.substring(idx + 2, idx + 4)
            if (candidatePid in byPidHex) {
                startIdx = idx + 2
                break
            }
            searchFrom = idx + 2
        }
        if (startIdx < 0) return emptyMap()

        val remaining = byPidHex.toMutableMap()
        val result = LinkedHashMap<ObdPid, Float>()
        var cursor = startIdx
        while (cursor + 2 <= cleaned.length && remaining.isNotEmpty()) {
            val pidHex = cleaned.substring(cursor, cursor + 2)
            val pid = remaining.remove(pidHex) ?: break
            val dataBytes = mode01DataByteLength(pid) ?: break
            val dataChars = dataBytes * 2
            val dataStart = cursor + 2
            if (dataStart + dataChars > cleaned.length) break
            val dataHex = cleaned.substring(dataStart, dataStart + dataChars)
            val decoded = parseResponse(pid, "41$pidHex$dataHex")
            if (decoded != null) {
                result[pid] = decoded
            }
            cursor = dataStart + dataChars
        }
        return result
    }

    private fun mode01DataByteLength(pid: ObdPid): Int? = when (pid) {
        ObdPid.COOLANT,
        ObdPid.INTAKE_TEMP,
        ObdPid.ENGINE_LOAD,
        ObdPid.THROTTLE,
        ObdPid.PEDAL_POS,
        ObdPid.FUEL_LEVEL,
        ObdPid.STFT,
        ObdPid.LTFT,
        ObdPid.MAP,
        ObdPid.VEHICLE_SPEED,
        ObdPid.TIMING -> 1
        ObdPid.RPM_OBD,
        ObdPid.FUEL_RAIL_P,
        ObdPid.CAT_TEMP,
        ObdPid.AFR_CMD,
        ObdPid.MAF -> 2
        else -> null
    }

    private val ISO_TP_FRAME_PREFIX = Regex("^[0-9A-F]+:")
    private val ISO_TP_LENGTH_HEADER = Regex("^[0-9A-F]{3}$")

    private fun readOneByte(hex: String): Int? {
        if (hex.length < 2) return null
        return hex.substring(0, 2).toIntOrNull(16)
    }

    private fun readTwoBytes(hex: String): Pair<Int, Int>? {
        if (hex.length < 4) return null
        val a = hex.substring(0, 2).toIntOrNull(16) ?: return null
        val b = hex.substring(2, 4).toIntOrNull(16) ?: return null
        return a to b
    }
}
