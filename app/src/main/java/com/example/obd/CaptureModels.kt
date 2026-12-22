package com.example.obd

/**
 * Representa uma sessão de comunicação Bluetooth SPP com o adaptador ELM327.
 */
data class CaptureSession(
    val sessionId: String,
    val startedAtIso: String,
    val adapterName: String,
    val adapterAddress: String,
    val firmware: String? = null,
    val protocol: String? = null,
    val protocolNumber: String? = null,
    val voltage: String? = null,
    val endedAtIso: String? = null,
)

/**
 * Registro estruturado e persistente de cada quadro de comunicação (TX, RX ou evento).
 * Guarda os bytes exatos em hexadecimal e a latência para análise / engenharia reversa.
 */
data class CommFrame(
    val seq: Long,
    val sessionId: String,
    val timestampIso: String,
    val shortTime: String,
    val direction: LogLevel,
    val command: String?,
    val rawText: String,
    val rawHex: String,
    val byteCount: Int,
    val latencyMs: Long? = null,
    val parsedDtcs: List<String> = emptyList(),
)

/**
 * Código DTC salvo permanentemente no arquivo local de análise, preservando a palavra hex
 * original, o frame bruto, metadados da sessão e anotações do usuário mesmo após Modo 04.
 */
data class SavedDtcRecord(
    val code: String,
    val rawHexWord: String,
    val category: DtcCategory,
    val firstSeenIso: String,
    val lastSeenIso: String,
    val seenCount: Int,
    val rawFrame: String,
    val sessionId: String,
    val adapterName: String,
    val adapterAddress: String,
    val protocol: String?,
    val inCatalog: Boolean,
    val catalogTitle: String?,
    val userNote: String = "",
)

enum class ExportFormat(
    val extension: String,
    val mimeType: String,
    val label: String,
) {
    JSONL("jsonl", "application/octet-stream", "JSONL (HEX + DTCs)"),
    CSV("csv", "text/csv", "CSV (Planilha)"),
    LOG("log", "text/plain", "LOG (Texto)"),
}

/**
 * Par decodificado mantendo os 2 bytes hex originais (ex: "0133" -> "P0133").
 */
data class DecodedDtcPair(
    val code: String,
    val rawHexWord: String,
)

fun ByteArray.toSpacedHex(): String {
    if (isEmpty()) return ""
    val sb = StringBuilder(size * 3)
    for (i in indices) {
        val v = this[i].toInt() and 0xFF
        if (i > 0) sb.append(' ')
        val hex = v.toString(16).uppercase()
        if (hex.length == 1) sb.append('0')
        sb.append(hex)
    }
    return sb.toString()
}
