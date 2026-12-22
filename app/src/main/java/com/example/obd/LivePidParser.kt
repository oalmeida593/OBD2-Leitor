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

data class ExtraPidReading(
    val command: String,
    val displayValue: String,
    val rawResponse: String,
    val isNoData: Boolean = false,
    val isError: Boolean = false,
)

data class ExtraPidsState(
    val readings: Map<String, ExtraPidReading> = emptyMap(),
    val busyCommand: String? = null,
    val isReadingAll: Boolean = false,
)

/**
 * Decodificador puro para respostas OBD-II Modo 01 (dados ao vivo + bitmasks),
 * Modo 02 (freeze frame), Modo 07/0A (pendentes/permanentes), Modo 09 (VIN) e ATRV (tensão).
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

    /**
     * Decodifica 0101 (41 01 A B C D): bit 7 de A = MIL acesa/apagada, bits 0..6 de A = qtd. DTCs.
     */
    fun parseMilStatus(rawResponse: String): String? {
        val bytes = extractMode01Bytes(rawResponse, expectedPid = "01", needed = 4) ?: return null
        val milOn = (bytes[0] and 0x80) != 0
        val dtcCount = bytes[0] and 0x7F
        val milLabel = if (milOn) "MIL acesa" else "MIL apagada"
        return "$milLabel • $dtcCount DTC(s)"
    }

    /**
     * Decodifica bitmask 0100 / 0120 / 0140 (4 bytes = 32 PIDs).
     */
    fun parseSupportedPidsMask(rawResponse: String, pidHex: String): String? {
        val bytes = extractMode01Bytes(rawResponse, expectedPid = pidHex, needed = 4) ?: return null
        val count = bytes.sumOf { Integer.bitCount(it) }
        val hexStr = bytes.joinToString("") { b -> b.toString(16).uppercase().padStart(2, '0') }
        val hasNext = (bytes[3] and 0x01) != 0
        val nextHint = if (hasNext) " • próx. OK" else ""
        return "0x$hexStr ($count PIDs$nextHint)"
    }

    /**
     * Decodifica 020200 (Freeze Frame DTC — resposta 42 02 00 XX YY).
     */
    fun parseFreezeFrameDtc(rawResponse: String): String? {
        val lines = normalizeHexLines(rawResponse)
        for (line in lines) {
            val idx = line.indexOf("420200")
            if (idx >= 0 && line.length >= idx + 10) {
                val word = line.substring(idx + 6, idx + 10)
                return if (word == "0000") {
                    "Nenhum DTC congelado"
                } else {
                    val dtc = DtcParser.decodeTwoBytesToDtc(word) ?: return null
                    "$dtc (HEX $word)"
                }
            }
            val idxShort = line.indexOf("4202")
            if (idxShort >= 0 && line.length >= idxShort + 8) {
                val word = line.substring(idxShort + 4, idxShort + 8)
                if (word == "0000") return "Nenhum DTC congelado"
                val dtc = DtcParser.decodeTwoBytesToDtc(word)
                if (dtc != null) return "$dtc (HEX $word)"
            }
        }
        return null
    }

    /**
     * Decodifica Modo 07 (resposta 47) ou Modo 0A (resposta 4A) reaproveitando DtcParser.
     */
    fun parsePendingOrPermanentDtcs(rawResponse: String, expectedServiceByte: String): List<String>? {
        val upper = rawResponse.uppercase()
        if (upper.contains("NO DATA")) return emptyList()
        if (upper.contains("UNABLE") || upper.contains("ERROR") || upper.trim() == "?") return null

        val replaced = rawResponse.replace(
            Regex("\\b$expectedServiceByte", RegexOption.IGNORE_CASE),
            "43",
        ).let { s ->
            val compact = s.replace(">", "").replace(" ", "").trim().uppercase()
            if (compact.startsWith(expectedServiceByte.uppercase())) {
                "43" + compact.substring(expectedServiceByte.length)
            } else {
                s
            }
        }

        return when (val out = DtcParser.parseMode03WithHex(replaced)) {
            is DtcParser.DetailedParseOutcome.Codes -> out.pairs.map { it.code }
            DtcParser.DetailedParseOutcome.NoData -> emptyList()
            is DtcParser.DetailedParseOutcome.Error -> null
        }
    }

    /**
     * Decodifica 0902 (VIN em ASCII a partir da resposta 49 02 01 ...).
     */
    fun parseVin(rawResponse: String): String? {
        val upper = rawResponse.uppercase()
        if (upper.contains("NO DATA") || upper.contains("UNABLE") || upper.contains("ERROR")) {
            return null
        }

        val cleanedLines = upper
            .replace("\r", "\n")
            .lines()
            .map { it.replace(">", "").trim() }
            .filter { it.isNotEmpty() && !it.equals("SEARCHING...", ignoreCase = true) }

        val hexPayload = buildString {
            for (line in cleanedLines) {
                val content = if (line.contains(':')) {
                    line.substringAfter(':').replace(" ", "")
                } else {
                    line.replace(" ", "")
                }
                if (HEX_REGEX.matches(content)) {
                    append(content)
                }
            }
        }

        val idx = hexPayload.indexOf("4902")
        if (idx < 0) return null
        // Pula "4902" + byte de contagem/índice "01" (se presente)
        var start = idx + 4
        if (hexPayload.length >= start + 2) {
            val nextByte = hexPayload.substring(start, start + 2)
            if (nextByte == "01" || nextByte == "00") start += 2
        }

        val chars = StringBuilder()
        var i = start
        while (i + 2 <= hexPayload.length) {
            val b = hexPayload.substring(i, i + 2).toIntOrNull(16) ?: break
            i += 2
            if (b in 32..126) {
                chars.append(b.toChar())
            }
        }
        return chars.toString().trim().takeIf { it.length >= 6 }
    }

    fun formatExtraReading(command: String, rawResponse: String): ExtraPidReading {
        val upper = rawResponse.uppercase()
        val cleanRaw = rawResponse.replace("\r", " ").replace("\n", " ").replace(">", "").trim()
        if (upper.contains("NO DATA") || cleanRaw.isEmpty()) {
            return ExtraPidReading(
                command = command,
                displayValue = "NO DATA (não suportado)",
                rawResponse = cleanRaw.ifEmpty { "NO DATA" },
                isNoData = true,
            )
        }
        if (upper.contains("UNABLE") || upper.contains("ERROR") || cleanRaw == "?") {
            return ExtraPidReading(
                command = command,
                displayValue = "Erro / não reconhecido",
                rawResponse = cleanRaw,
                isError = true,
            )
        }

        val decoded = when (command.uppercase()) {
            "0101" -> parseMilStatus(rawResponse)
            "0100" -> parseSupportedPidsMask(rawResponse, "00")
            "0120" -> parseSupportedPidsMask(rawResponse, "20")
            "0140" -> parseSupportedPidsMask(rawResponse, "40")
            "020200" -> parseFreezeFrameDtc(rawResponse)
            "07" -> parsePendingOrPermanentDtcs(rawResponse, "47")?.let { list ->
                if (list.isEmpty()) "Nenhum pendente" else list.joinToString(", ")
            }
            "0A" -> parsePendingOrPermanentDtcs(rawResponse, "4A")?.let { list ->
                if (list.isEmpty()) "Nenhum permanente" else list.joinToString(", ")
            }
            "0902" -> parseVin(rawResponse)
            else -> null
        }

        return ExtraPidReading(
            command = command,
            displayValue = decoded ?: cleanRaw,
            rawResponse = cleanRaw,
        )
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
        val lines = normalizeHexLines(rawResponse)

        for (line in lines) {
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

    private fun normalizeHexLines(rawResponse: String): List<String> {
        return rawResponse
            .uppercase()
            .replace("\r", "\n")
            .lines()
            .map { it.replace(">", "").replace(" ", "").trim() }
            .filter { it.isNotEmpty() && HEX_REGEX.matches(it) }
    }

    private val HEX_REGEX = Regex("^[0-9A-F]+$")
    private val VOLTAGE_REGEX = Regex("(\\d{1,2}(?:\\.\\d{1,2})?)\\s*V?")
}
