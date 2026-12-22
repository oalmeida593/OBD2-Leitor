package com.example.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Cliente Bluetooth Clássico (perfil SPP) para adaptadores ELM327.
 * Registra CADA quadro TX/RX (texto + bytes exatos em HEX + latência ms) e CADA código DTC
 * observado no ReverseEngineeringStore para análise / engenharia reversa.
 */
class Elm327Client(
    private val context: Context,
    private val store: ReverseEngineeringStore,
) {
    private val ioMutex = Mutex()
    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null

    private var activeAdapter: PairedAdapter? = null
    private var activeProtocol: String? = null

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private fun bluetoothAdapter(): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.BLUETOOTH_CONNECT,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun checkBluetoothStatus(): BluetoothStatus {
        val adapter = bluetoothAdapter() ?: return BluetoothStatus.UNAVAILABLE
        if (!hasConnectPermission()) return BluetoothStatus.PERMISSION_REQUIRED
        return if (adapter.isEnabled) {
            BluetoothStatus.AVAILABLE
        } else {
            BluetoothStatus.DISABLED
        }
    }

    @SuppressLint("MissingPermission")
    fun listPairedAdapters(): Result<List<PairedAdapter>> {
        val status = checkBluetoothStatus()
        if (status != BluetoothStatus.AVAILABLE) {
            return Result.failure(IllegalStateException("Status Bluetooth inválido: $status"))
        }
        return runCatching {
            val adapter = bluetoothAdapter() ?: error("Adaptador Bluetooth indisponível.")
            val bonded = adapter.bondedDevices.orEmpty()
            store.recordFrame(
                direction = LogLevel.INFO,
                command = null,
                rawText = "Dispositivos pareados encontrados: ${bonded.size}",
            )
            bonded
                .map { device ->
                    val name = runCatching { device.name }.getOrNull().orEmpty().ifBlank { "Dispositivo sem nome" }
                    val address = device.address.orEmpty()
                    PairedAdapter(
                        name = name,
                        address = address,
                        isLikelyObd = isLikelyObdName(name),
                    )
                }
                .sortedWith(
                    compareByDescending<PairedAdapter> { it.isLikelyObd }
                        .thenBy { it.name.lowercase(Locale.getDefault()) }
                )
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun connectAndInitialize(
        adapterInfo: PairedAdapter,
        onStep: (String) -> Unit,
    ): Result<ConnectionState.Connected> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            disconnectInternal(logEvent = false)

            val status = checkBluetoothStatus()
            if (status != BluetoothStatus.AVAILABLE) {
                val msg = when (status) {
                    BluetoothStatus.PERMISSION_REQUIRED -> "Permissão Bluetooth não concedida."
                    BluetoothStatus.DISABLED -> "Bluetooth desligado."
                    BluetoothStatus.UNAVAILABLE -> "Hardware Bluetooth indisponível."
                    BluetoothStatus.AVAILABLE -> ""
                }
                store.recordFrame(LogLevel.ERR, null, "Falha antes de conectar: $msg")
                return@withLock Result.failure(IllegalStateException(msg))
            }

            val btAdapter = bluetoothAdapter()
                ?: return@withLock Result.failure(IllegalStateException("BluetoothAdapter nulo."))

            store.startSession(adapterInfo)
            activeAdapter = adapterInfo
            activeProtocol = null

            store.recordFrame(
                direction = LogLevel.INFO,
                command = null,
                rawText = "Iniciando sessão SPP com ${adapterInfo.name} (${adapterInfo.address})",
            )

            val device: BluetoothDevice = try {
                btAdapter.getRemoteDevice(adapterInfo.address)
            } catch (e: IllegalArgumentException) {
                val msg = "Endereço MAC inválido: ${adapterInfo.address}"
                store.recordFrame(LogLevel.ERR, null, msg)
                store.endCurrentSession()
                return@withLock Result.failure(e)
            }

            runCatching { btAdapter.cancelDiscovery() }

            val openedSocket = try {
                openRfcommSocket(device)
            } catch (e: Exception) {
                val msg = "Não foi possível abrir canal SPP: ${e.message ?: "erro desconhecido"}"
                store.recordFrame(LogLevel.ERR, null, msg)
                disconnectInternal(logEvent = false)
                store.endCurrentSession()
                return@withLock Result.failure(IOException(msg, e))
            }

            socket = openedSocket
            inputStream = openedSocket.inputStream
            outputStream = openedSocket.outputStream
            store.recordFrame(LogLevel.INFO, null, "Socket SPP conectado.")

            try {
                onStep("ATZ (reset)")
                val resetResp = sendCommandInternal("ATZ", timeoutMs = 4000L, postDelayMs = 400L)
                val firmwareFromReset = extractElmVersion(resetResp.text)

                onStep("ATE0 (desativar eco)")
                sendCommandInternal("ATE0", timeoutMs = 2000L)

                onStep("ATL0 (desativar quebras de linha)")
                sendCommandInternal("ATL0", timeoutMs = 2000L)

                onStep("ATS0 (compactar espaços)")
                sendCommandInternal("ATS0", timeoutMs = 2000L)

                onStep("ATH0 (desativar cabeçalhos)")
                sendCommandInternal("ATH0", timeoutMs = 2000L)

                onStep("ATSP0 (protocolo automático)")
                sendCommandInternal("ATSP0", timeoutMs = 2500L)

                onStep("ATI (identificação)")
                val idResp = runCatching { sendCommandInternal("ATI", timeoutMs = 2000L).text }.getOrNull()
                val firmware = extractElmVersion(idResp.orEmpty()) ?: firmwareFromReset ?: idResp?.cleanSingleLine()

                onStep("ATRV (tensão)")
                val voltageResp = runCatching { sendCommandInternal("ATRV", timeoutMs = 2000L).text }
                    .getOrNull()
                    ?.cleanSingleLine()
                    ?.takeIf { it.contains("V", ignoreCase = true) && !it.contains("?") }

                onStep("ATDP (protocolo)")
                val protocolResp = runCatching { sendCommandInternal("ATDP", timeoutMs = 2000L).text }
                    .getOrNull()
                    ?.cleanSingleLine()
                    ?.takeIf { it.isNotBlank() && !it.contains("?") }

                onStep("ATDPN (código do protocolo)")
                val protocolNumResp = runCatching { sendCommandInternal("ATDPN", timeoutMs = 2000L).text }
                    .getOrNull()
                    ?.cleanSingleLine()
                    ?.takeIf { it.isNotBlank() && !it.contains("?") }

                activeProtocol = protocolResp
                store.updateCurrentSessionMetadata(
                    firmware = firmware,
                    protocol = protocolResp,
                    protocolNumber = protocolNumResp,
                    voltage = voltageResp,
                )

                store.recordFrame(
                    direction = LogLevel.INFO,
                    command = null,
                    rawText = "ELM327 pronto | FW=${firmware ?: "n/d"} | Proto=${protocolResp ?: "auto"} (${protocolNumResp ?: "?"}) | V=${voltageResp ?: "n/d"}",
                )

                Result.success(
                    ConnectionState.Connected(
                        adapter = adapterInfo,
                        firmware = firmware,
                        protocol = protocolResp,
                        voltage = voltageResp,
                    )
                )
            } catch (e: Exception) {
                val msg = "Falha durante inicialização AT: ${e.message ?: "sem resposta"}"
                store.recordFrame(LogLevel.ERR, null, msg)
                disconnectInternal(logEvent = false)
                store.endCurrentSession()
                Result.failure(IOException(msg, e))
            }
        }
    }

    suspend fun readConfirmedDtcs(): DtcReadResult = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val timestamp = synchronized(timeFormat) { timeFormat.format(Date()) }
            if (socket?.isConnected != true) {
                store.recordFrame(LogLevel.WARN, null, "Tentativa de leitura modo 03 sem conexão ativa.")
                return@withLock DtcReadResult.Failure(
                    message = "Adaptador desconectado. Conecte antes de ler os códigos.",
                    rawResponse = null,
                )
            }

            try {
                store.recordFrame(LogLevel.INFO, "03", "Consultando códigos confirmados (Modo OBD-II 03)")
                val exchange = sendCommandInternal(
                    command = "03",
                    timeoutMs = 10_000L,
                    postProcessDtcs = { raw ->
                        when (val detailed = DtcParser.parseMode03WithHex(raw)) {
                            is DtcParser.DetailedParseOutcome.Codes -> detailed.pairs.map { it.code }
                            else -> emptyList()
                        }
                    },
                )

                when (val outcome = DtcParser.parseMode03WithHex(exchange.text)) {
                    is DtcParser.DetailedParseOutcome.Codes -> {
                        store.recordFrame(
                            direction = LogLevel.INFO,
                            command = "03",
                            rawText = "Códigos confirmados decodificados: ${outcome.pairs.size}",
                            parsedDtcs = outcome.pairs.map { it.code },
                        )

                        // Salva CADA código permanentemente no repositório de análise (com HEX original)
                        activeAdapter?.let { adapter ->
                            store.recordDtcs(
                                pairs = outcome.pairs,
                                rawFrame = exchange.text,
                                adapter = adapter,
                                protocol = activeProtocol,
                            )
                        }

                        val items = outcome.pairs.map { pair ->
                            DtcItem(
                                code = pair.code,
                                category = DtcCategory.fromCode(pair.code),
                                description = DtcCatalog.lookup(pair.code),
                                rawHexWord = pair.rawHexWord,
                            )
                        }
                        DtcReadResult.Success(
                            codes = items,
                            rawResponse = exchange.text.trim(),
                            timestampLabel = timestamp,
                        )
                    }

                    DtcParser.DetailedParseOutcome.NoData -> {
                        store.recordFrame(LogLevel.INFO, "03", "Modo 03 retornou sem códigos (NO DATA ou vazio).")
                        DtcReadResult.NoData(
                            rawResponse = exchange.text.trim().ifBlank { "NO DATA" },
                            timestampLabel = timestamp,
                        )
                    }

                    is DtcParser.DetailedParseOutcome.Error -> {
                        store.recordFrame(LogLevel.ERR, "03", "Erro ao interpretar modo 03: ${outcome.reason}")
                        DtcReadResult.Failure(
                            message = outcome.reason,
                            rawResponse = exchange.text.trim(),
                        )
                    }
                }
            } catch (e: Exception) {
                val msg = "Falha ao enviar modo 03: ${e.message ?: "erro de E/S"}"
                store.recordFrame(LogLevel.ERR, "03", msg)
                DtcReadResult.Failure(message = msg, rawResponse = null)
            }
        }
    }

    suspend fun clearDtcs(): DtcClearResult = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            if (socket?.isConnected != true) {
                store.recordFrame(LogLevel.WARN, null, "Tentativa de modo 04 sem conexão ativa.")
                return@withLock DtcClearResult.Failure(
                    message = "Adaptador desconectado. Conecte antes de apagar os códigos.",
                    rawResponse = null,
                )
            }

            try {
                store.recordFrame(
                    LogLevel.WARN,
                    "04",
                    "Enviando Modo OBD-II 04 (apagar códigos) após confirmação. Códigos anteriores permanecem no arquivo salvo.",
                )
                val exchange = sendCommandInternal("04", timeoutMs = 8_000L)
                if (DtcParser.isMode04Confirmed(exchange.text)) {
                    store.recordFrame(LogLevel.INFO, "04", "Central confirmou apagamento de códigos (modo 04 -> 44).")
                    DtcClearResult.Success(rawResponse = exchange.text.trim())
                } else {
                    val msg = "A central não confirmou o apagamento (esperado 44). Resposta: ${exchange.text.cleanSingleLine()}"
                    store.recordFrame(LogLevel.WARN, "04", msg)
                    DtcClearResult.Failure(message = msg, rawResponse = exchange.text.trim())
                }
            } catch (e: Exception) {
                val msg = "Falha ao enviar modo 04: ${e.message ?: "erro de E/S"}"
                store.recordFrame(LogLevel.ERR, "04", msg)
                DtcClearResult.Failure(message = msg, rawResponse = null)
            }
        }
    }

    /**
     * Envia um comando manual AT ou OBD-II diretamente para o ELM327,
     * registrando integralmente TX/RX em texto + HEX + latência para engenharia reversa.
     */
    suspend fun sendRawCommand(rawCommand: String): Result<String> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val cleaned = rawCommand.trim().uppercase(Locale.US)
            if (cleaned.isEmpty()) {
                return@withLock Result.failure(IllegalArgumentException("Comando vazio."))
            }
            if (socket?.isConnected != true) {
                store.recordFrame(LogLevel.WARN, cleaned, "Tentativa de comando manual sem conexão ativa.")
                return@withLock Result.failure(IllegalStateException("Adaptador desconectado."))
            }
            runCatching {
                val exchange = sendCommandInternal(
                    command = cleaned,
                    timeoutMs = 8_000L,
                    postProcessDtcs = { resp ->
                        if (cleaned == "03" || cleaned == "07" || cleaned == "0A") {
                            when (val d = DtcParser.parseMode03WithHex(resp)) {
                                is DtcParser.DetailedParseOutcome.Codes -> {
                                    activeAdapter?.let { adapter ->
                                        store.recordDtcs(d.pairs, resp, adapter, activeProtocol)
                                    }
                                    d.pairs.map { it.code }
                                }
                                else -> emptyList()
                            }
                        } else {
                            emptyList()
                        }
                    },
                )
                exchange.text.trim()
            }
        }
    }

    /**
     * Lê um ciclo completo dos 6 indicadores ao vivo (RPM, velocidade, borboleta,
     * arrefecimento, carga do motor e tensão) usando apenas comandos OBD-II de leitura + ATRV.
     */
    suspend fun pollLiveTelemetrySnapshot(
        previous: LiveTelemetryState,
    ): Result<LiveTelemetryState> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            if (socket?.isConnected != true) {
                return@withLock Result.failure(IllegalStateException("Adaptador desconectado."))
            }

            runCatching {
                val rpm = runCatching {
                    LivePidParser.parseRpm(sendCommandInternal("010C", timeoutMs = 1800L).text)
                }.getOrNull() ?: previous.rpm

                val speed = runCatching {
                    LivePidParser.parseSpeedKmh(sendCommandInternal("010D", timeoutMs = 1800L).text)
                }.getOrNull() ?: previous.speedKmh

                val throttle = runCatching {
                    LivePidParser.parseThrottlePct(sendCommandInternal("0111", timeoutMs = 1800L).text)
                }.getOrNull() ?: previous.throttlePct

                val coolant = runCatching {
                    LivePidParser.parseCoolantC(sendCommandInternal("0105", timeoutMs = 1800L).text)
                }.getOrNull() ?: previous.coolantC

                val load = runCatching {
                    LivePidParser.parseEngineLoadPct(sendCommandInternal("0104", timeoutMs = 1800L).text)
                }.getOrNull() ?: previous.engineLoadPct

                val voltage = runCatching {
                    LivePidParser.parseVoltage(sendCommandInternal("ATRV", timeoutMs = 1500L).text)
                }.getOrNull() ?: previous.voltageV

                val ts = synchronized(timeFormat) { timeFormat.format(Date()) }
                LiveTelemetryState(
                    rpm = rpm,
                    speedKmh = speed,
                    throttlePct = throttle,
                    coolantC = coolant,
                    engineLoadPct = load,
                    voltageV = voltage,
                    isPolling = true,
                    lastUpdatedLabel = ts,
                    statusMessage = null,
                )
            }
        }
    }

    /**
     * Consulta um PID/modo complementar (0101, 0100, 0120, 0140, 020200, 07, 0A, 0902)
     * e registra a resposta completa com HEX no repositório de análise.
     */
    suspend fun readExtraPid(command: String): Result<ExtraPidReading> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val cleaned = command.trim().uppercase(Locale.US)
            if (socket?.isConnected != true) {
                return@withLock Result.failure(IllegalStateException("Adaptador desconectado."))
            }
            runCatching {
                val exchange = sendCommandInternal(
                    command = cleaned,
                    timeoutMs = 5_000L,
                )
                val reading = LivePidParser.formatExtraReading(cleaned, exchange.text)
                // Se 07/0A trouxer DTCs válidos, arquiva automaticamente para análise
                if (cleaned == "07" || cleaned == "0A") {
                    val serviceByte = if (cleaned == "07") "47" else "4A"
                    val codes = LivePidParser.parsePendingOrPermanentDtcs(exchange.text, serviceByte).orEmpty()
                    if (codes.isNotEmpty()) {
                        activeAdapter?.let { adapter ->
                            val pairs = codes.map { code -> DecodedDtcPair(code = code, rawHexWord = "") }
                            store.recordDtcs(pairs, exchange.text, adapter, activeProtocol)
                        }
                    }
                }
                reading
            }
        }
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            disconnectInternal(logEvent = true)
            store.endCurrentSession()
            activeAdapter = null
            activeProtocol = null
        }
    }

    private fun disconnectInternal(logEvent: Boolean) {
        val hadConnection = socket != null
        runCatching { inputStream?.close() }
        runCatching { outputStream?.close() }
        runCatching { socket?.close() }
        inputStream = null
        outputStream = null
        socket = null
        if (logEvent && hadConnection) {
            store.recordFrame(LogLevel.INFO, null, "Conexão Bluetooth SPP encerrada.")
        }
    }

    @SuppressLint("MissingPermission")
    private fun openRfcommSocket(device: BluetoothDevice): BluetoothSocket {
        try {
            store.recordFrame(LogLevel.INFO, null, "Abrindo socket RFCOMM seguro via UUID SPP…")
            val primary = device.createRfcommSocketToServiceRecord(SPP_UUID)
            primary.connect()
            return primary
        } catch (primaryEx: IOException) {
            store.recordFrame(
                LogLevel.WARN,
                null,
                "Falha no UUID SPP padrão (${primaryEx.message}). Tentando fallback inseguro…",
            )
        }

        try {
            val insecure = device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
            insecure.connect()
            return insecure
        } catch (insecureEx: IOException) {
            store.recordFrame(
                LogLevel.WARN,
                null,
                "Falha no SPP inseguro (${insecureEx.message}). Tentando canal RFCOMM 1…",
            )
        }

        val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
        val fallback = method.invoke(device, 1) as BluetoothSocket
        fallback.connect()
        return fallback
    }

    private data class CommandExchange(
        val text: String,
        val rawBytes: ByteArray,
        val latencyMs: Long,
    )

    private suspend fun sendCommandInternal(
        command: String,
        timeoutMs: Long,
        postDelayMs: Long = 0L,
        postProcessDtcs: ((String) -> List<String>)? = null,
    ): CommandExchange {
        val out = outputStream ?: throw IOException("Stream de saída indisponível.")
        val inp = inputStream ?: throw IOException("Stream de entrada indisponível.")

        // Drena lixo residual e registra caso existam bytes inesperados no buffer!
        if (inp.available() > 0) {
            val stale = ByteArrayOutputStream()
            while (inp.available() > 0 && stale.size() < 512) {
                val b = inp.read()
                if (b < 0) break
                stale.write(b)
            }
            if (stale.size() > 0) {
                val staleBytes = stale.toByteArray()
                store.recordFrame(
                    direction = LogLevel.WARN,
                    command = command,
                    rawText = "Resíduo descartado antes do TX: ${String(staleBytes, Charsets.ISO_8859_1)}",
                    rawBytes = staleBytes,
                )
            }
        }

        val txBytes = (command + "\r").toByteArray(Charsets.US_ASCII)
        val startNanos = System.nanoTime()
        store.recordFrame(
            direction = LogLevel.TX,
            command = command,
            rawText = command,
            rawBytes = txBytes,
        )
        out.write(txBytes)
        out.flush()

        if (postDelayMs > 0) {
            delay(postDelayMs)
        }

        val rxBuffer = ByteArrayOutputStream()
        val deadline = System.currentTimeMillis() + timeoutMs

        while (System.currentTimeMillis() < deadline) {
            if (inp.available() > 0) {
                val b = inp.read()
                if (b < 0) {
                    throw IOException("Fim do stream Bluetooth (adaptador desconectado).")
                }
                rxBuffer.write(b)
                if (b.toChar() == '>') {
                    break
                }
                if (rxBuffer.size() > MAX_RESPONSE_CHARS) {
                    store.recordFrame(
                        direction = LogLevel.WARN,
                        command = command,
                        rawText = "Resposta truncada ao atingir limite ($MAX_RESPONSE_CHARS bytes).",
                    )
                    break
                }
            } else {
                delay(20L)
            }
        }

        val latencyMs = (System.nanoTime() - startNanos) / 1_000_000L
        val rxBytes = rxBuffer.toByteArray()
        if (rxBytes.isEmpty() && System.currentTimeMillis() >= deadline) {
            store.recordFrame(
                direction = LogLevel.ERR,
                command = command,
                rawText = "Timeout (${timeoutMs}ms) aguardando resposta para '$command'",
                latencyMs = latencyMs,
            )
            throw IOException("Tempo esgotado aguardando resposta de '$command'.")
        }

        // Remove apenas o prompt '>' ao interpretar texto; os bytes originais ficam intactos no rawHex!
        val rawWithPrompt = String(rxBytes, Charsets.ISO_8859_1)
        val textWithoutPrompt = rawWithPrompt.replace(">", "")
        val parsedDtcs = postProcessDtcs?.invoke(textWithoutPrompt).orEmpty()

        store.recordFrame(
            direction = LogLevel.RX,
            command = command,
            rawText = rawWithPrompt.ifBlank { "<vazio>" },
            rawBytes = rxBytes,
            latencyMs = latencyMs,
            parsedDtcs = parsedDtcs,
        )

        return CommandExchange(
            text = textWithoutPrompt,
            rawBytes = rxBytes,
            latencyMs = latencyMs,
        )
    }

    private fun extractElmVersion(response: String): String? {
        val regex = Regex("ELM\\s?327\\s*v?\\d+(?:\\.\\d+)*", RegexOption.IGNORE_CASE)
        return regex.find(response)?.value?.trim()
    }

    private fun String.cleanSingleLine(): String {
        return this
            .replace("\r", " ")
            .replace("\n", " ")
            .replace(">", "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun isLikelyObdName(name: String): Boolean {
        val upper = name.uppercase(Locale.US)
        return OBD_KEYWORDS.any { upper.contains(it) }
    }

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        private const val MAX_RESPONSE_CHARS = 8192
        private val OBD_KEYWORDS = listOf(
            "OBD", "ELM", "VLINK", "V-LINK", "VGATE", "CARISTA",
            "KONNWEI", "VEEPEAK", "SCAN", "AUTEL", "LAUNCH", "ICAR", "BDM", "HHOBD",
        )
    }
}
