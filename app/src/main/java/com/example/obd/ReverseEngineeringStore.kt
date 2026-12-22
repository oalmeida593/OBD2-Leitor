package com.example.obd

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Repositório local persistente para análise e engenharia reversa:
 * - sessions.jsonl: metadados de cada conexão Bluetooth SPP / ELM327
 * - comm_frames.jsonl: CADA quadro TX, RX e evento com bytes em HEX, latência (ms) e DTCs
 * - saved_dtcs.json: CADA código DTC já observado (não é apagado pelo Modo 04), com palavra HEX e notas
 */
class ReverseEngineeringStore(private val context: Context) {

    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS", Locale.US)
    private val shortTimeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val fileStampFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

    private val lock = Any()
    private val nextSeq = AtomicLong(1L)

    private val storeDir: File by lazy {
        File(context.filesDir, "re_store").apply { mkdirs() }
    }

    val sessionsFile: File by lazy { File(storeDir, "sessions.jsonl") }
    val framesFile: File by lazy { File(storeDir, "comm_frames.jsonl") }
    val savedDtcsFile: File by lazy { File(storeDir, "saved_dtcs.json") }

    private val _frames = MutableStateFlow<List<CommFrame>>(emptyList())
    val frames: StateFlow<List<CommFrame>> = _frames.asStateFlow()

    private val _savedDtcs = MutableStateFlow<List<SavedDtcRecord>>(emptyList())
    val savedDtcs: StateFlow<List<SavedDtcRecord>> = _savedDtcs.asStateFlow()

    private val _sessions = MutableStateFlow<List<CaptureSession>>(emptyList())
    val sessions: StateFlow<List<CaptureSession>> = _sessions.asStateFlow()

    private val _totalBytes = MutableStateFlow(0L)
    val totalBytes: StateFlow<Long> = _totalBytes.asStateFlow()

    @Volatile
    var currentSessionId: String = "boot"
        private set

    init {
        loadFromDisk()
    }

    private fun loadFromDisk() {
        synchronized(lock) {
            val loadedSessions = mutableListOf<CaptureSession>()
            if (sessionsFile.exists()) {
                sessionsFile.forEachLine(Charsets.UTF_8) { line ->
                    if (line.isBlank()) return@forEachLine
                    runCatching { parseSession(JSONObject(line)) }.onSuccess { loadedSessions.add(it) }
                }
            }
            _sessions.value = loadedSessions

            val loadedFrames = mutableListOf<CommFrame>()
            var maxSeq = 0L
            if (framesFile.exists()) {
                framesFile.forEachLine(Charsets.UTF_8) { line ->
                    if (line.isBlank()) return@forEachLine
                    runCatching { parseFrame(JSONObject(line)) }.onSuccess { frame ->
                        loadedFrames.add(frame)
                        if (frame.seq > maxSeq) maxSeq = frame.seq
                    }
                }
            }
            nextSeq.set(maxSeq + 1L)
            _frames.value = if (loadedFrames.size > MAX_IN_MEMORY_FRAMES) {
                loadedFrames.takeLast(MAX_IN_MEMORY_FRAMES)
            } else {
                loadedFrames
            }

            val loadedDtcs = mutableListOf<SavedDtcRecord>()
            if (savedDtcsFile.exists()) {
                runCatching {
                    val arr = JSONArray(savedDtcsFile.readText(Charsets.UTF_8))
                    for (i in 0 until arr.length()) {
                        loadedDtcs.add(parseDtcRecord(arr.getJSONObject(i)))
                    }
                }
            }
            _savedDtcs.value = loadedDtcs.sortedByDescending { it.lastSeenIso }
            updateTotalBytesLocked()
        }
    }

    fun startSession(adapter: PairedAdapter): CaptureSession {
        val now = Date()
        val sessionId = "sess_${synchronized(fileStampFormat) { fileStampFormat.format(now) }}"
        val session = CaptureSession(
            sessionId = sessionId,
            startedAtIso = synchronized(isoFormat) { isoFormat.format(now) },
            adapterName = adapter.name,
            adapterAddress = adapter.address,
        )
        currentSessionId = sessionId
        synchronized(lock) {
            runCatching {
                sessionsFile.appendText(session.toJson().toString() + "\n", Charsets.UTF_8)
            }
            _sessions.value = _sessions.value + session
            updateTotalBytesLocked()
        }
        return session
    }

    fun updateCurrentSessionMetadata(
        firmware: String?,
        protocol: String?,
        protocolNumber: String?,
        voltage: String?,
    ) {
        val sid = currentSessionId
        synchronized(lock) {
            val updated = _sessions.value.map { s ->
                if (s.sessionId == sid) {
                    s.copy(
                        firmware = firmware ?: s.firmware,
                        protocol = protocol ?: s.protocol,
                        protocolNumber = protocolNumber ?: s.protocolNumber,
                        voltage = voltage ?: s.voltage,
                    )
                } else {
                    s
                }
            }
            _sessions.value = updated
            rewriteSessionsLocked(updated)
        }
    }

    fun endCurrentSession() {
        val sid = currentSessionId
        if (sid == "boot") return
        val endedAt = synchronized(isoFormat) { isoFormat.format(Date()) }
        synchronized(lock) {
            val updated = _sessions.value.map { s ->
                if (s.sessionId == sid && s.endedAtIso == null) s.copy(endedAtIso = endedAt) else s
            }
            _sessions.value = updated
            rewriteSessionsLocked(updated)
        }
    }

    fun recordFrame(
        direction: LogLevel,
        command: String?,
        rawText: String,
        rawBytes: ByteArray = ByteArray(0),
        latencyMs: Long? = null,
        parsedDtcs: List<String> = emptyList(),
    ): CommFrame {
        val now = Date()
        val frame = CommFrame(
            seq = nextSeq.getAndIncrement(),
            sessionId = currentSessionId,
            timestampIso = synchronized(isoFormat) { isoFormat.format(now) },
            shortTime = synchronized(shortTimeFormat) { shortTimeFormat.format(now) },
            direction = direction,
            command = command,
            rawText = rawText.replace("\r", "\\r").replace("\n", "\\n").trim(),
            rawHex = rawBytes.toSpacedHex(),
            byteCount = rawBytes.size,
            latencyMs = latencyMs,
            parsedDtcs = parsedDtcs,
        )

        synchronized(lock) {
            runCatching {
                framesFile.appendText(frame.toJson().toString() + "\n", Charsets.UTF_8)
            }
            val current = _frames.value
            _frames.value = if (current.size >= MAX_IN_MEMORY_FRAMES) {
                current.drop(current.size - MAX_IN_MEMORY_FRAMES + 1) + frame
            } else {
                current + frame
            }
            updateTotalBytesLocked()
        }
        return frame
    }

    fun recordDtcs(
        pairs: List<DecodedDtcPair>,
        rawFrame: String,
        adapter: PairedAdapter,
        protocol: String?,
    ) {
        if (pairs.isEmpty()) return
        val nowIso = synchronized(isoFormat) { isoFormat.format(Date()) }
        val normalizedRaw = rawFrame.replace("\r", "\\r").replace("\n", "\\n").trim()

        synchronized(lock) {
            val byCode = _savedDtcs.value.associateBy { it.code }.toMutableMap()
            for (pair in pairs) {
                val desc = DtcCatalog.lookup(pair.code)
                val existing = byCode[pair.code]
                if (existing != null) {
                    byCode[pair.code] = existing.copy(
                        rawHexWord = pair.rawHexWord.ifBlank { existing.rawHexWord },
                        lastSeenIso = nowIso,
                        seenCount = existing.seenCount + 1,
                        rawFrame = normalizedRaw,
                        sessionId = currentSessionId,
                        adapterName = adapter.name,
                        adapterAddress = adapter.address,
                        protocol = protocol ?: existing.protocol,
                        inCatalog = desc != null,
                        catalogTitle = desc?.title,
                    )
                } else {
                    byCode[pair.code] = SavedDtcRecord(
                        code = pair.code,
                        rawHexWord = pair.rawHexWord,
                        category = DtcCategory.fromCode(pair.code),
                        firstSeenIso = nowIso,
                        lastSeenIso = nowIso,
                        seenCount = 1,
                        rawFrame = normalizedRaw,
                        sessionId = currentSessionId,
                        adapterName = adapter.name,
                        adapterAddress = adapter.address,
                        protocol = protocol,
                        inCatalog = desc != null,
                        catalogTitle = desc?.title,
                        userNote = "",
                    )
                }
            }
            val list = byCode.values.sortedByDescending { it.lastSeenIso }
            _savedDtcs.value = list
            writeDtcsLocked(list)
        }
    }

    fun updateDtcNote(code: String, note: String) {
        synchronized(lock) {
            val updated = _savedDtcs.value.map { record ->
                if (record.code == code) record.copy(userNote = note.trim()) else record
            }
            _savedDtcs.value = updated
            writeDtcsLocked(updated)
        }
    }

    suspend fun clearAllFrames(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            synchronized(lock) {
                framesFile.writeText("", Charsets.UTF_8)
                sessionsFile.writeText("", Charsets.UTF_8)
                _frames.value = emptyList()
                _sessions.value = emptyList()
                nextSeq.set(1L)
                updateTotalBytesLocked()
            }
        }
    }

    suspend fun clearSavedDtcs(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            synchronized(lock) {
                savedDtcsFile.writeText("[]", Charsets.UTF_8)
                _savedDtcs.value = emptyList()
                updateTotalBytesLocked()
            }
        }
    }

    fun suggestedExportName(format: ExportFormat): String {
        val stamp = synchronized(fileStampFormat) { fileStampFormat.format(Date()) }
        return "obd2_captura_$stamp.${format.extension}"
    }

    suspend fun exportToUri(destinationUri: Uri, format: ExportFormat): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = synchronized(lock) {
                    when (format) {
                        ExportFormat.JSONL -> buildJsonlExportLocked()
                        ExportFormat.CSV -> buildCsvExportLocked()
                        ExportFormat.LOG -> buildTextLogExportLocked()
                    }
                }
                val stream = context.contentResolver.openOutputStream(destinationUri)
                    ?: error("Não foi possível abrir o destino selecionado.")
                stream.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                    out.flush()
                }
            }
        }

    private fun buildJsonlExportLocked(): String {
        val sb = StringBuilder()
        // Cabeçalho com resumo das sessões
        for (session in _sessions.value) {
            sb.appendLine(JSONObject().put("type", "session").put("data", session.toJson()).toString())
        }
        // Todos os códigos DTC salvos com nota, contagem e palavra HEX
        for (dtc in _savedDtcs.value) {
            sb.appendLine(JSONObject().put("type", "dtc").put("data", dtc.toJson()).toString())
        }
        // TODOS os quadros TX/RX/EVT do arquivo completo em disco (incluindo além do buffer em memória)
        if (framesFile.exists()) {
            framesFile.forEachLine(Charsets.UTF_8) { line ->
                if (line.isNotBlank()) {
                    sb.appendLine(JSONObject().put("type", "frame").put("data", JSONObject(line)).toString())
                }
            }
        }
        return sb.toString()
    }

    private fun buildCsvExportLocked(): String {
        val sb = StringBuilder()
        sb.appendLine("# CODIGOS DTC SALVOS")
        sb.appendLine("code,raw_hex_word,category,seen_count,first_seen,last_seen,adapter,protocol,in_catalog,catalog_title,raw_frame,user_note")
        for (d in _savedDtcs.value) {
            sb.appendLine(
                listOf(
                    d.code,
                    d.rawHexWord,
                    d.category.prefix.toString(),
                    d.seenCount.toString(),
                    d.firstSeenIso,
                    d.lastSeenIso,
                    d.adapterName,
                    d.protocol.orEmpty(),
                    d.inCatalog.toString(),
                    d.catalogTitle.orEmpty(),
                    d.rawFrame,
                    d.userNote,
                ).joinToString(",") { csvCell(it) }
            )
        }
        sb.appendLine()
        sb.appendLine("# COMUNICACAO TX/RX COMPLETA")
        sb.appendLine("seq,session_id,timestamp,direction,command,latency_ms,byte_count,raw_text,raw_hex,parsed_dtcs")
        if (framesFile.exists()) {
            framesFile.forEachLine(Charsets.UTF_8) { line ->
                if (line.isBlank()) return@forEachLine
                runCatching { parseFrame(JSONObject(line)) }.onSuccess { f ->
                    sb.appendLine(
                        listOf(
                            f.seq.toString(),
                            f.sessionId,
                            f.timestampIso,
                            f.direction.tag,
                            f.command.orEmpty(),
                            f.latencyMs?.toString().orEmpty(),
                            f.byteCount.toString(),
                            f.rawText,
                            f.rawHex,
                            f.parsedDtcs.joinToString(";"),
                        ).joinToString(",") { csvCell(it) }
                    )
                }
            }
        }
        return sb.toString()
    }

    private fun buildTextLogExportLocked(): String {
        val sb = StringBuilder()
        sb.appendLine("# OBD2 Leitor — Captura Completa para Análise / Engenharia Reversa")
        sb.appendLine("# Exportado em: ${synchronized(isoFormat) { isoFormat.format(Date()) }}")
        sb.appendLine("# Sessões: ${_sessions.value.size} | DTCs salvos: ${_savedDtcs.value.size}")
        sb.appendLine("# Atenção: contém respostas brutas e HEX do veículo. Revise antes de compartilhar.")
        sb.appendLine("# ===========================================================================")
        sb.appendLine()

        if (_savedDtcs.value.isNotEmpty()) {
            sb.appendLine("# --- CÓDIGOS DTC SALVOS ---")
            for (d in _savedDtcs.value) {
                val title = d.catalogTitle ?: "Sem descrição no catálogo local"
                sb.appendLine("${d.code} [HEX:${d.rawHexWord}] (${d.seenCount}x) | $title | Último: ${d.lastSeenIso}")
                sb.appendLine("    Frame: ${d.rawFrame}")
                if (d.userNote.isNotBlank()) {
                    sb.appendLine("    Nota: ${d.userNote}")
                }
            }
            sb.appendLine()
        }

        sb.appendLine("# --- COMUNICAÇÕES TX / RX ---")
        if (framesFile.exists()) {
            framesFile.forEachLine(Charsets.UTF_8) { line ->
                if (line.isBlank()) return@forEachLine
                runCatching { parseFrame(JSONObject(line)) }.onSuccess { f ->
                    val lat = if (f.latencyMs != null) " (${f.latencyMs}ms)" else ""
                    val bytes = if (f.byteCount > 0) " [${f.byteCount}B]" else ""
                    sb.appendLine("#${f.seq.toString().padStart(4, '0')} [${f.timestampIso}] [${f.direction.tag}]$lat$bytes ${f.rawText}")
                    if (f.rawHex.isNotEmpty()) {
                        sb.appendLine("      HEX: ${f.rawHex}")
                    }
                    if (f.parsedDtcs.isNotEmpty()) {
                        sb.appendLine("      DTC: ${f.parsedDtcs.joinToString(", ")}")
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun csvCell(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun rewriteSessionsLocked(list: List<CaptureSession>) {
        runCatching {
            val content = list.joinToString("\n") { it.toJson().toString() } + if (list.isNotEmpty()) "\n" else ""
            sessionsFile.writeText(content, Charsets.UTF_8)
            updateTotalBytesLocked()
        }
    }

    private fun writeDtcsLocked(list: List<SavedDtcRecord>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            savedDtcsFile.writeText(arr.toString(2), Charsets.UTF_8)
            updateTotalBytesLocked()
        }
    }

    private fun updateTotalBytesLocked() {
        val total = (if (sessionsFile.exists()) sessionsFile.length() else 0L) +
            (if (framesFile.exists()) framesFile.length() else 0L) +
            (if (savedDtcsFile.exists()) savedDtcsFile.length() else 0L)
        _totalBytes.value = total
    }

    private fun CaptureSession.toJson(): JSONObject = JSONObject()
        .put("sessionId", sessionId)
        .put("startedAtIso", startedAtIso)
        .put("adapterName", adapterName)
        .put("adapterAddress", adapterAddress)
        .put("firmware", firmware ?: JSONObject.NULL)
        .put("protocol", protocol ?: JSONObject.NULL)
        .put("protocolNumber", protocolNumber ?: JSONObject.NULL)
        .put("voltage", voltage ?: JSONObject.NULL)
        .put("endedAtIso", endedAtIso ?: JSONObject.NULL)

    private fun parseSession(obj: JSONObject): CaptureSession = CaptureSession(
        sessionId = obj.getString("sessionId"),
        startedAtIso = obj.getString("startedAtIso"),
        adapterName = obj.getString("adapterName"),
        adapterAddress = obj.getString("adapterAddress"),
        firmware = obj.optNullableString("firmware"),
        protocol = obj.optNullableString("protocol"),
        protocolNumber = obj.optNullableString("protocolNumber"),
        voltage = obj.optNullableString("voltage"),
        endedAtIso = obj.optNullableString("endedAtIso"),
    )

    private fun CommFrame.toJson(): JSONObject = JSONObject()
        .put("seq", seq)
        .put("sessionId", sessionId)
        .put("timestampIso", timestampIso)
        .put("shortTime", shortTime)
        .put("direction", direction.name)
        .put("command", command ?: JSONObject.NULL)
        .put("rawText", rawText)
        .put("rawHex", rawHex)
        .put("byteCount", byteCount)
        .put("latencyMs", latencyMs ?: JSONObject.NULL)
        .put("parsedDtcs", JSONArray(parsedDtcs))

    private fun parseFrame(obj: JSONObject): CommFrame {
        val dtcArr = obj.optJSONArray("parsedDtcs")
        val dtcs = buildList {
            if (dtcArr != null) {
                for (i in 0 until dtcArr.length()) {
                    add(dtcArr.getString(i))
                }
            }
        }
        return CommFrame(
            seq = obj.getLong("seq"),
            sessionId = obj.getString("sessionId"),
            timestampIso = obj.getString("timestampIso"),
            shortTime = obj.optString("shortTime", obj.getString("timestampIso").takeLast(12)),
            direction = runCatching { LogLevel.valueOf(obj.getString("direction")) }.getOrDefault(LogLevel.INFO),
            command = obj.optNullableString("command"),
            rawText = obj.optString("rawText", ""),
            rawHex = obj.optString("rawHex", ""),
            byteCount = obj.optInt("byteCount", 0),
            latencyMs = if (obj.isNull("latencyMs")) null else obj.optLong("latencyMs"),
            parsedDtcs = dtcs,
        )
    }

    private fun SavedDtcRecord.toJson(): JSONObject = JSONObject()
        .put("code", code)
        .put("rawHexWord", rawHexWord)
        .put("category", category.name)
        .put("firstSeenIso", firstSeenIso)
        .put("lastSeenIso", lastSeenIso)
        .put("seenCount", seenCount)
        .put("rawFrame", rawFrame)
        .put("sessionId", sessionId)
        .put("adapterName", adapterName)
        .put("adapterAddress", adapterAddress)
        .put("protocol", protocol ?: JSONObject.NULL)
        .put("inCatalog", inCatalog)
        .put("catalogTitle", catalogTitle ?: JSONObject.NULL)
        .put("userNote", userNote)

    private fun parseDtcRecord(obj: JSONObject): SavedDtcRecord = SavedDtcRecord(
        code = obj.getString("code"),
        rawHexWord = obj.optString("rawHexWord", ""),
        category = runCatching { DtcCategory.valueOf(obj.getString("category")) }.getOrDefault(DtcCategory.POWERTRAIN),
        firstSeenIso = obj.getString("firstSeenIso"),
        lastSeenIso = obj.getString("lastSeenIso"),
        seenCount = obj.optInt("seenCount", 1),
        rawFrame = obj.optString("rawFrame", ""),
        sessionId = obj.optString("sessionId", ""),
        adapterName = obj.optString("adapterName", ""),
        adapterAddress = obj.optString("adapterAddress", ""),
        protocol = obj.optNullableString("protocol"),
        inCatalog = obj.optBoolean("inCatalog", false),
        catalogTitle = obj.optNullableString("catalogTitle"),
        userNote = obj.optString("userNote", ""),
    )

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotEmpty() }
    }

    companion object {
        private const val MAX_IN_MEMORY_FRAMES = 800
    }
}
