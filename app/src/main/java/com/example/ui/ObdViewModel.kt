package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.obd.BluetoothStatus
import com.example.obd.CaptureSession
import com.example.obd.CommFrame
import com.example.obd.ConnectionState
import com.example.obd.DtcCatalog
import com.example.obd.DtcCategory
import com.example.obd.DtcClearResult
import com.example.obd.DtcItem
import com.example.obd.DtcReadResult
import com.example.obd.Elm327Client
import com.example.obd.ExportFormat
import com.example.obd.ExtraPidsState
import com.example.obd.LivePidParser
import com.example.obd.LiveTelemetryState
import com.example.obd.LogLevel
import com.example.obd.PairedAdapter
import com.example.obd.ReverseEngineeringStore
import com.example.obd.SavedDtcRecord
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class CodesViewMode(val label: String) {
    CURRENT("Leitura atual"),
    SAVED("Arquivo salvo"),
}

enum class CodesFilter(val label: String) {
    ALL("Todos"),
    P("P"),
    C("C"),
    B("B"),
    U("U"),
    UNKNOWN("Sem catálogo"),
}

enum class LogFilter(val label: String) {
    ALL("Todos"),
    TX("TX"),
    RX("RX"),
    INFO("INFO"),
    ERR("ERR/WARN"),
}

data class ObdUiState(
    val bluetoothStatus: BluetoothStatus = BluetoothStatus.AVAILABLE,
    val pairedAdapters: List<PairedAdapter> = emptyList(),
    val selectedAdapter: PairedAdapter? = null,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val isBusyDtc: Boolean = false,
    val isBusyManualCmd: Boolean = false,
    val activeDtcAction: String? = null,
    val codesViewMode: CodesViewMode = CodesViewMode.CURRENT,
    val dtcItems: List<DtcItem> = emptyList(),
    val hasPerformedRead: Boolean = false,
    val lastReadTimestamp: String? = null,
    val lastRawMode03: String? = null,
    val lastDtcError: String? = null,
    val codesFilter: CodesFilter = CodesFilter.ALL,
    val expandedCodes: Set<String> = emptySet(),
    val expandedSavedCodes: Set<String> = emptySet(),
    val showClearCodesDialog: Boolean = false,
    val showClearSavedArchiveDialog: Boolean = false,
    val logFilter: LogFilter = LogFilter.ALL,
    val showHexInLog: Boolean = true,
    val manualCommand: String = "",
    val showClearLogDialog: Boolean = false,
    val pendingExportFormat: ExportFormat = ExportFormat.JSONL,
    val catalogSize: Int = DtcCatalog.count,
) {
    val isConnected: Boolean get() = connectionState is ConnectionState.Connected

    val filteredDtcs: List<DtcItem>
        get() = when (codesFilter) {
            CodesFilter.ALL -> dtcItems
            CodesFilter.P -> dtcItems.filter { it.category == DtcCategory.POWERTRAIN }
            CodesFilter.C -> dtcItems.filter { it.category == DtcCategory.CHASSIS }
            CodesFilter.B -> dtcItems.filter { it.category == DtcCategory.BODY }
            CodesFilter.U -> dtcItems.filter { it.category == DtcCategory.NETWORK }
            CodesFilter.UNKNOWN -> dtcItems.filter { !it.isInCatalog }
        }
}

class ObdViewModel(application: Application) : AndroidViewModel(application) {

    val store = ReverseEngineeringStore(application.applicationContext)
    private val elmClient = Elm327Client(application.applicationContext, store)

    private val _uiState = MutableStateFlow(ObdUiState())
    val uiState: StateFlow<ObdUiState> = _uiState.asStateFlow()

    val frames: StateFlow<List<CommFrame>> = store.frames
    val savedDtcs: StateFlow<List<SavedDtcRecord>> = store.savedDtcs
    val sessions: StateFlow<List<CaptureSession>> = store.sessions
    val totalStoreBytes: StateFlow<Long> = store.totalBytes

    private val _liveData = MutableStateFlow(LiveTelemetryState())
    val liveData: StateFlow<LiveTelemetryState> = _liveData.asStateFlow()

    private val _extraPids = MutableStateFlow(ExtraPidsState())
    val extraPids: StateFlow<ExtraPidsState> = _extraPids.asStateFlow()

    private var pollingJob: Job? = null

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        if (store.frames.value.isEmpty()) {
            store.recordFrame(
                direction = LogLevel.INFO,
                command = null,
                rawText = "OBD2 Leitor iniciado. Captura persistente ativa (HEX + DTCs). Catálogo local: ${DtcCatalog.count} códigos.",
            )
        }
        refreshBluetoothAndAdapters(logRefresh = false)
    }

    fun refreshBluetoothAndAdapters(logRefresh: Boolean = true) {
        val status = elmClient.checkBluetoothStatus()
        if (status != BluetoothStatus.AVAILABLE) {
            _uiState.update {
                it.copy(
                    bluetoothStatus = status,
                    pairedAdapters = emptyList(),
                )
            }
            if (logRefresh) {
                store.recordFrame(LogLevel.INFO, null, "Lista de pareados não carregada. Status Bluetooth: $status")
            }
            return
        }

        val result = elmClient.listPairedAdapters()
        result.onSuccess { adapters ->
            _uiState.update { current ->
                val keptSelection = current.selectedAdapter?.let { prev ->
                    adapters.firstOrNull { it.address == prev.address }
                }
                val newSelection = keptSelection ?: adapters.firstOrNull { it.isLikelyObd } ?: adapters.firstOrNull()
                current.copy(
                    bluetoothStatus = BluetoothStatus.AVAILABLE,
                    pairedAdapters = adapters,
                    selectedAdapter = newSelection,
                )
            }
        }.onFailure { err ->
            store.recordFrame(LogLevel.ERR, null, "Erro ao listar adaptadores pareados: ${err.message}")
            _events.tryEmit("Erro ao consultar dispositivos pareados.")
        }
    }

    fun selectAdapter(adapter: PairedAdapter) {
        _uiState.update { it.copy(selectedAdapter = adapter) }
    }

    fun connectSelected() {
        val target = _uiState.value.selectedAdapter ?: run {
            _events.tryEmit("Selecione um adaptador pareado antes de conectar.")
            return
        }

        if (_uiState.value.connectionState is ConnectionState.Connecting ||
            _uiState.value.connectionState is ConnectionState.Initializing
        ) {
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    connectionState = ConnectionState.Connecting(target),
                    lastDtcError = null,
                )
            }

            val result = elmClient.connectAndInitialize(
                adapterInfo = target,
                onStep = { step ->
                    _uiState.update { current ->
                        current.copy(connectionState = ConnectionState.Initializing(target, step))
                    }
                },
            )

            result.onSuccess { connected ->
                val initialV = connected.voltage?.let { LivePidParser.parseVoltage(it) }
                _uiState.update { it.copy(connectionState = connected) }
                _liveData.update { it.copy(voltageV = initialV ?: it.voltageV) }
                _events.tryEmit("Conectado a ${connected.adapter.name}.")
            }.onFailure { err ->
                val message = err.message ?: "Falha desconhecida ao conectar via SPP."
                _uiState.update {
                    it.copy(connectionState = ConnectionState.Error(target, message))
                }
                _events.tryEmit(message)
            }
        }
    }

    fun toggleLivePolling() {
        if (_liveData.value.isPolling) {
            stopLivePolling()
        } else {
            startLivePolling()
        }
    }

    fun startLivePolling() {
        if (!_uiState.value.isConnected) {
            _events.tryEmit("Conecte ao ELM327 para iniciar a leitura ao vivo.")
            return
        }
        if (pollingJob?.isActive == true) return
        _liveData.update { it.copy(isPolling = true, statusMessage = null) }
        pollingJob = viewModelScope.launch {
            while (isActive && _uiState.value.isConnected) {
                val res = elmClient.pollLiveTelemetrySnapshot(_liveData.value)
                res.onSuccess { snapshot ->
                    _liveData.value = snapshot
                }.onFailure { err ->
                    _liveData.update {
                        it.copy(isPolling = false, statusMessage = err.message)
                    }
                    _events.tryEmit("Leitura ao vivo interrompida: ${err.message ?: "erro"}")
                    return@launch
                }
                delay(250L)
            }
            _liveData.update { it.copy(isPolling = false) }
        }
    }

    fun stopLivePolling() {
        pollingJob?.cancel()
        pollingJob = null
        _liveData.update { it.copy(isPolling = false) }
    }

    fun readExtraPid(command: String) {
        if (!_uiState.value.isConnected) {
            _events.tryEmit("Conecte ao ELM327 para ler $command.")
            return
        }
        if (_extraPids.value.busyCommand != null || _extraPids.value.isReadingAll) return

        viewModelScope.launch {
            _extraPids.update { it.copy(busyCommand = command) }
            elmClient.readExtraPid(command)
                .onSuccess { reading ->
                    _extraPids.update { current ->
                        current.copy(
                            readings = current.readings + (command to reading),
                            busyCommand = null,
                        )
                    }
                }
                .onFailure { err ->
                    _extraPids.update { it.copy(busyCommand = null) }
                    _events.tryEmit(err.message ?: "Falha ao consultar $command.")
                }
        }
    }

    fun readAllExtraPids(commands: List<String>) {
        if (!_uiState.value.isConnected) {
            _events.tryEmit("Conecte ao ELM327 para ler os PIDs adicionais.")
            return
        }
        if (_extraPids.value.busyCommand != null || _extraPids.value.isReadingAll) return

        viewModelScope.launch {
            _extraPids.update { it.copy(isReadingAll = true) }
            for (cmd in commands) {
                if (!_uiState.value.isConnected) break
                _extraPids.update { it.copy(busyCommand = cmd) }
                elmClient.readExtraPid(cmd)
                    .onSuccess { reading ->
                        _extraPids.update { current ->
                            current.copy(readings = current.readings + (cmd to reading))
                        }
                    }
                    .onFailure { err ->
                        _events.tryEmit("Erro em $cmd: ${err.message ?: "falha"}")
                    }
            }
            _extraPids.update { it.copy(busyCommand = null, isReadingAll = false) }
            _events.tryEmit("Consulta dos PIDs adicionais concluída.")
        }
    }

    fun disconnect() {
        stopLivePolling()
        viewModelScope.launch {
            elmClient.disconnect()
            _uiState.update {
                it.copy(
                    connectionState = ConnectionState.Disconnected,
                    isBusyDtc = false,
                    isBusyManualCmd = false,
                    activeDtcAction = null,
                )
            }
            _liveData.value = LiveTelemetryState()
            _extraPids.value = ExtraPidsState()
            _events.tryEmit("Adaptador desconectado.")
        }
    }

    fun setCodesViewMode(mode: CodesViewMode) {
        _uiState.update { it.copy(codesViewMode = mode) }
    }

    fun readConfirmedCodes() {
        if (!_uiState.value.isConnected || _uiState.value.isBusyDtc) {
            if (!_uiState.value.isConnected) {
                _events.tryEmit("Conecte ao adaptador ELM327 antes de ler os códigos.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusyDtc = true,
                    activeDtcAction = "Consultando modo 03…",
                    lastDtcError = null,
                    codesViewMode = CodesViewMode.CURRENT,
                )
            }

            when (val result = elmClient.readConfirmedDtcs()) {
                is DtcReadResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isBusyDtc = false,
                            activeDtcAction = null,
                            dtcItems = result.codes,
                            hasPerformedRead = true,
                            lastReadTimestamp = result.timestampLabel,
                            lastRawMode03 = result.rawResponse,
                            lastDtcError = null,
                            codesFilter = CodesFilter.ALL,
                            expandedCodes = result.codes.firstOrNull()?.let { first -> setOf(first.code) } ?: emptySet(),
                        )
                    }
                    val count = result.codes.size
                    val feedback = if (count == 0) {
                        "Nenhum código de falha confirmado encontrado."
                    } else {
                        "$count código(s) salvo(s) no arquivo de análise."
                    }
                    _events.tryEmit(feedback)
                }

                is DtcReadResult.NoData -> {
                    _uiState.update {
                        it.copy(
                            isBusyDtc = false,
                            activeDtcAction = null,
                            dtcItems = emptyList(),
                            hasPerformedRead = true,
                            lastReadTimestamp = result.timestampLabel,
                            lastRawMode03 = result.rawResponse,
                            lastDtcError = null,
                        )
                    }
                    _events.tryEmit("Nenhum código confirmado (NO DATA).")
                }

                is DtcReadResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isBusyDtc = false,
                            activeDtcAction = null,
                            lastRawMode03 = result.rawResponse,
                            lastDtcError = result.message,
                        )
                    }
                    _events.tryEmit(result.message)
                }
            }
        }
    }

    fun requestClearCodesDialog() {
        if (!_uiState.value.isConnected) {
            _events.tryEmit("Conecte ao adaptador ELM327 antes de apagar códigos.")
            return
        }
        _uiState.update { it.copy(showClearCodesDialog = true) }
    }

    fun dismissClearCodesDialog() {
        _uiState.update { it.copy(showClearCodesDialog = false) }
    }

    fun confirmClearCodes() {
        _uiState.update { it.copy(showClearCodesDialog = false) }
        if (!_uiState.value.isConnected || _uiState.value.isBusyDtc) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusyDtc = true,
                    activeDtcAction = "Apagando códigos (modo 04)…",
                    lastDtcError = null,
                )
            }

            when (val result = elmClient.clearDtcs()) {
                is DtcClearResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isBusyDtc = false,
                            activeDtcAction = null,
                            dtcItems = emptyList(),
                            hasPerformedRead = false,
                            lastRawMode03 = null,
                            expandedCodes = emptySet(),
                        )
                    }
                    _events.tryEmit("Códigos apagados (44). Cópias anteriores mantidas no Arquivo salvo.")
                }

                is DtcClearResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isBusyDtc = false,
                            activeDtcAction = null,
                            lastDtcError = result.message,
                        )
                    }
                    _events.tryEmit(result.message)
                }
            }
        }
    }

    fun toggleDtcExpanded(code: String) {
        _uiState.update { current ->
            val updated = if (code in current.expandedCodes) {
                current.expandedCodes - code
            } else {
                current.expandedCodes + code
            }
            current.copy(expandedCodes = updated)
        }
    }

    fun toggleSavedDtcExpanded(code: String) {
        _uiState.update { current ->
            val updated = if (code in current.expandedSavedCodes) {
                current.expandedSavedCodes - code
            } else {
                current.expandedSavedCodes + code
            }
            current.copy(expandedSavedCodes = updated)
        }
    }

    fun updateSavedDtcNote(code: String, note: String) {
        store.updateDtcNote(code, note)
        _events.tryEmit("Nota técnica salva para $code.")
    }

    fun requestClearSavedArchiveDialog() {
        _uiState.update { it.copy(showClearSavedArchiveDialog = true) }
    }

    fun dismissClearSavedArchiveDialog() {
        _uiState.update { it.copy(showClearSavedArchiveDialog = false) }
    }

    fun confirmClearSavedArchive() {
        _uiState.update { it.copy(showClearSavedArchiveDialog = false) }
        viewModelScope.launch {
            store.clearSavedDtcs()
                .onSuccess {
                    store.recordFrame(LogLevel.INFO, null, "Arquivo local de DTCs salvos foi limpo pelo usuário.")
                    _events.tryEmit("Arquivo de códigos salvos limpo.")
                }
                .onFailure {
                    _events.tryEmit("Falha ao limpar arquivo de códigos salvos.")
                }
        }
    }

    fun setCodesFilter(filter: CodesFilter) {
        _uiState.update { it.copy(codesFilter = filter) }
    }

    fun setLogFilter(filter: LogFilter) {
        _uiState.update { it.copy(logFilter = filter) }
    }

    fun toggleShowHexInLog() {
        _uiState.update { it.copy(showHexInLog = !it.showHexInLog) }
    }

    fun updateManualCommand(value: String) {
        _uiState.update { it.copy(manualCommand = value.uppercase()) }
    }

    fun sendManualCommand(overrideCommand: String? = null) {
        val cmd = (overrideCommand ?: _uiState.value.manualCommand).trim().uppercase()
        if (cmd.isEmpty()) return
        if (!_uiState.value.isConnected || _uiState.value.isBusyManualCmd) {
            if (!_uiState.value.isConnected) {
                _events.tryEmit("Conecte ao ELM327 para enviar comandos manuais.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusyManualCmd = true) }
            elmClient.sendRawCommand(cmd)
                .onSuccess {
                    if (overrideCommand == null) {
                        _uiState.update { it.copy(manualCommand = "") }
                    }
                    _events.tryEmit("TX '$cmd' capturado com HEX no log.")
                }
                .onFailure { err ->
                    _events.tryEmit(err.message ?: "Erro ao enviar comando manual.")
                }
            _uiState.update { it.copy(isBusyManualCmd = false) }
        }
    }

    fun requestClearLogDialog() {
        _uiState.update { it.copy(showClearLogDialog = true) }
    }

    fun dismissClearLogDialog() {
        _uiState.update { it.copy(showClearLogDialog = false) }
    }

    fun confirmClearLog() {
        _uiState.update { it.copy(showClearLogDialog = false) }
        viewModelScope.launch {
            store.clearAllFrames()
                .onSuccess {
                    store.recordFrame(LogLevel.INFO, null, "Log de comunicações TX/RX reiniciado pelo usuário.")
                    _events.tryEmit("Log de comunicações limpo (arquivo de DTCs mantido).")
                }
                .onFailure {
                    _events.tryEmit("Não foi possível limpar o log de comunicações.")
                }
        }
    }

    fun prepareExport(format: ExportFormat): String {
        _uiState.update { it.copy(pendingExportFormat = format) }
        return store.suggestedExportName(format)
    }

    fun exportCaptureTo(uri: Uri) {
        val format = _uiState.value.pendingExportFormat
        viewModelScope.launch {
            store.exportToUri(uri, format)
                .onSuccess {
                    store.recordFrame(
                        LogLevel.INFO,
                        null,
                        "Captura completa exportada em formato .${format.extension}.",
                    )
                    _events.tryEmit("Captura .${format.extension} exportada com sucesso.")
                }
                .onFailure { err ->
                    store.recordFrame(LogLevel.ERR, null, "Falha ao exportar .${format.extension}: ${err.message}")
                    _events.tryEmit("Não foi possível exportar a captura.")
                }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        if (granted) {
            store.recordFrame(LogLevel.INFO, null, "Permissão BLUETOOTH_CONNECT concedida.")
            refreshBluetoothAndAdapters()
        } else {
            store.recordFrame(LogLevel.WARN, null, "Permissão BLUETOOTH_CONNECT negada pelo usuário.")
            refreshBluetoothAndAdapters()
            _events.tryEmit("Permissão Bluetooth necessária para listar adaptadores pareados.")
        }
    }

    fun filterFrames(list: List<CommFrame>, filter: LogFilter): List<CommFrame> {
        return when (filter) {
            LogFilter.ALL -> list
            LogFilter.TX -> list.filter { it.direction == LogLevel.TX }
            LogFilter.RX -> list.filter { it.direction == LogLevel.RX }
            LogFilter.INFO -> list.filter { it.direction == LogLevel.INFO }
            LogFilter.ERR -> list.filter { it.direction == LogLevel.ERR || it.direction == LogLevel.WARN }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopLivePolling()
        kotlinx.coroutines.runBlocking {
            runCatching { elmClient.disconnect() }
        }
    }
}
