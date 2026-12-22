package com.example.obd

/**
 * Converte respostas brutas do ELM327 (Modo 03 / Modo 04) em códigos DTC no formato P/C/B/U.
 * Suporta respostas espaçadas ou compactas, multi-frame CAN (ISO 15765-4) e linhas legadas
 * (ISO 9141-2 / KWP2000 / J1850), além de múltiplas ECUs.
 */
object DtcParser {

    sealed interface ParseOutcome {
        data class Codes(val codes: List<String>) : ParseOutcome
        data object NoData : ParseOutcome
        data class Error(val reason: String) : ParseOutcome
    }

    sealed interface DetailedParseOutcome {
        data class Codes(val pairs: List<DecodedDtcPair>) : DetailedParseOutcome
        data object NoData : DetailedParseOutcome
        data class Error(val reason: String) : DetailedParseOutcome
    }

    fun parseMode03(rawResponse: String): ParseOutcome {
        return when (val detailed = parseMode03WithHex(rawResponse)) {
            is DetailedParseOutcome.Codes -> ParseOutcome.Codes(detailed.pairs.map { it.code })
            DetailedParseOutcome.NoData -> ParseOutcome.NoData
            is DetailedParseOutcome.Error -> ParseOutcome.Error(detailed.reason)
        }
    }

    fun parseMode03WithHex(rawResponse: String): DetailedParseOutcome {
        val cleaned = rawResponse
            .replace("\r", "\n")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != ">" }
            .filterNot { it.equals("SEARCHING...", ignoreCase = true) }
            .filterNot { it.equals("03", ignoreCase = true) }

        if (cleaned.isEmpty()) {
            return DetailedParseOutcome.NoData
        }

        val joinedUpper = cleaned.joinToString(" ").uppercase()

        if (joinedUpper.contains("NO DATA")) {
            return DetailedParseOutcome.NoData
        }
        if (joinedUpper.contains("UNABLE TO CONNECT")) {
            return DetailedParseOutcome.Error("Adaptador não conseguiu conectar à central (UNABLE TO CONNECT).")
        }
        if (joinedUpper.contains("BUS INIT") && joinedUpper.contains("ERROR")) {
            return DetailedParseOutcome.Error("Falha na inicialização do barramento OBD-II (BUS INIT ERROR).")
        }
        if (joinedUpper.contains("CAN ERROR")) {
            return DetailedParseOutcome.Error("Erro de comunicação no barramento CAN (CAN ERROR).")
        }
        if (joinedUpper.contains("STOPPED")) {
            return DetailedParseOutcome.Error("Leitura interrompida pelo adaptador (STOPPED).")
        }
        if (cleaned.all { it == "?" }) {
            return DetailedParseOutcome.Error("Comando não reconhecido pelo adaptador (?).")
        }

        val resultPairs = linkedMapOf<String, DecodedDtcPair>()

        // Tenta primeiro detectar blocos multi-frame ISO-TP (ex: "00A\n0: 43 04 01 33...\n1: ...")
        val isoTpLines = cleaned.filter { line ->
            ISO_TP_LINE_REGEX.matches(line)
        }

        if (isoTpLines.isNotEmpty()) {
            val payloadHex = buildString {
                for (line in isoTpLines) {
                    val content = line.substringAfter(':').replace(" ", "").uppercase()
                    append(content)
                }
            }
            extractFromHexStream(payloadHex, forceCanCountByte = true, target = resultPairs)
            return DetailedParseOutcome.Codes(resultPairs.values.toList())
        }

        // Caso contrário, processa linha a linha (single-frame ou múltiplas ECUs)
        var found43 = false
        for (line in cleaned) {
            val compact = line.replace(" ", "").uppercase()
            if (!HEX_ONLY_REGEX.matches(compact)) continue

            val idx = if (compact.startsWith("43")) {
                0
            } else {
                val match = MODE_03_HEADER_REGEX.find(compact)
                match?.range?.first ?: -1
            }

            if (idx >= 0) {
                found43 = true
                val sub = compact.substring(idx)
                extractFromHexStream(sub, forceCanCountByte = false, target = resultPairs)
            }
        }

        return if (found43) {
            DetailedParseOutcome.Codes(resultPairs.values.toList())
        } else {
            DetailedParseOutcome.Error("Resposta inesperada ao comando 03: ${cleaned.joinToString(" | ")}")
        }
    }

    fun isMode04Confirmed(rawResponse: String): Boolean {
        val compact = rawResponse
            .replace("\r", "")
            .replace("\n", "")
            .replace(" ", "")
            .replace(">", "")
            .uppercase()
        if (compact.contains("44")) return true
        return compact == "OK"
    }

    private fun extractFromHexStream(
        stream: String,
        forceCanCountByte: Boolean,
        target: MutableMap<String, DecodedDtcPair>,
    ) {
        if (!stream.startsWith("43") || stream.length < 4) return

        var body = stream.substring(2)

        val byteCount = body.length / 2
        val hasCountByte = forceCanCountByte || (byteCount % 2 == 1)

        if (hasCountByte && body.length >= 2) {
            val expectedCount = body.substring(0, 2).toIntOrNull(16) ?: 0
            body = body.substring(2)
            if (expectedCount == 0) return

            val maxHexChars = expectedCount * 4
            if (body.length > maxHexChars) {
                body = body.substring(0, maxHexChars)
            }
        }

        var i = 0
        while (i + 4 <= body.length) {
            val pair = body.substring(i, i + 4)
            i += 4
            if (pair == "0000") continue
            val decoded = decodeTwoBytesToDtc(pair)
            if (decoded != null) {
                target.putIfAbsent(decoded, DecodedDtcPair(code = decoded, rawHexWord = pair))
            }
        }
    }

    /**
     * Converte 2 bytes em hexadecimal (4 caracteres) para o código SAE J2012 (ex: 0133 -> P0133).
     * Os 2 bits mais significativos definem o prefixo:
     * 00 -> P (Powertrain)
     * 01 -> C (Chassis)
     * 10 -> B (Body)
     * 11 -> U (Network)
     */
    fun decodeTwoBytesToDtc(fourHexChars: String): String? {
        val hex = fourHexChars.trim().uppercase()
        if (hex.length != 4 || hex == "0000" || !HEX_ONLY_REGEX.matches(hex)) return null

        val firstNibble = hex[0].digitToIntOrNull(16) ?: return null
        val prefix = when ((firstNibble shr 2) and 0x03) {
            0 -> 'P'
            1 -> 'C'
            2 -> 'B'
            else -> 'U'
        }
        val secondDigit = firstNibble and 0x03
        return "$prefix$secondDigit${hex.substring(1)}"
    }

    private val ISO_TP_LINE_REGEX = Regex("^[0-9A-Fa-f]:\\s*[0-9A-Fa-f\\s]+$")
    private val HEX_ONLY_REGEX = Regex("^[0-9A-F]+$")
    private val MODE_03_HEADER_REGEX = Regex("(?:^|[0-9A-F]{2})43(?:[0-9A-F]{2})+")
}
