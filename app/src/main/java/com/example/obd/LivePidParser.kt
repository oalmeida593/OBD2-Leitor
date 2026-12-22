package com.example.obd

data class LiveTelemetryState(
    val rpm: Float? = null,
    val speedKmh: Float? = null,
    val throttlePct: Float? = null,
    val coolantC: Float? = null,
    val engineLoadPct: Float? = null,
    val voltageV: Float? = null,
    val isPolling: Boolean = false,
    val lastUpdatedLabel: String? = null,
    val statusMessage: String? = null,
)

/**
 * Decodificador puro para respostas OBD-II Modo 01 (dados ao vivo) e ATRV (tensão).
 * Aceita frames com ou sem espaços, com eco ou múltiplas linhas.
 */
object LivePidParser {

    fun parseRpm(rawResponse: String): Float? {
        val bytes = extractMode01Bytes(rawResponse, expectedPid = "0C", needed = 2) ?: return null
        return ((bytes[0] * 256) + bytes[1]) / 4f
    }

    fun parseSpeedKmh(rawResponse: String): Float? {
        val bytes = extractMode01Bytes(rawResponse, expectedPid = "0D", needed = 1) ?: return null
        return bytes[0].toFloat()
    }

    fun parseThrottlePct(rawResponse: String): Float? {
        val bytes = extractMode01Bytes(rawResponse, expectedPid = "11", needed = 1) ?: return null
        return ((bytes[0] * 100f) / 255f).coerceIn(0f, 100f)
    }

    fun parseCoolantC(rawResponse: String): Float? {
        val bytes = extractMode01Bytes(rawResponse, expectedPid = "05", needed = 1) ?: return null
        return (bytes[0] - 40).toFloat()
    }

    fun parseEngineLoadPct(rawResponse: String): Float? {
        val bytes = extractMode01Bytes(rawResponse, expectedPid = "04", needed = 1) ?: return null
        return ((bytes[0] * 100f) / 255f).coerceIn(0f, 100f)
    }

    fun parseVoltage(rawResponse: String): Float? {
        val cleaned = rawResponse.uppercase()
        if (cleaned.contains("NO DATA") || cleaned.contains("?") || cleaned.contains("ERROR")) {
            return null
        }
        val match = VOLTAGE_REGEX.find(cleaned) ?: return null
        return match.groupValues[1].toFloatOrNull()?.takeIf { it in 0f..30f }
    }

    private fun extractMode01Bytes(
        rawResponse: String,
        expectedPid: String,
        needed: Int,
    ): List<Int>? {
        val upper = rawResponse.uppercase()
        if (upper.contains("NO DATA") || upper.contains("UNABLE") || upper.contains("ERROR")) {
            return null
        }

        val marker = "41${expectedPid.uppercase()}"
        val lines = upper
            .replace("\r", "\n")
            .lines()
            .map { it.replace(">", "").replace(" ", "").trim() }
            .filter { it.isNotEmpty() }

        for (line in lines) {
            if (!HEX_REGEX.matches(line)) continue
            val idx = line.indexOf(marker)
            if (idx < 0) continue
            val dataHex = line.substring(idx + marker.length)
            if (dataHex.length < needed * 2) continue
            val out = ArrayList<Int>(needed)
            for (i in 0 until needed) {
                val b = dataHex.substring(i * 2, i * 2 + 2).toIntOrNull(16) ?: return null
                out.add(b)
            }
            return out
        }
        return null
    }

    private val HEX_REGEX = Regex("^[0-9A-F]+$")
    private val VOLTAGE_REGEX = Regex("(\\d{1,2}(?:\\.\\d{1,2})?)\\s*V?")
}
