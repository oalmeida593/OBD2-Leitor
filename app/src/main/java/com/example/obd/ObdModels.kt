package com.example.obd

enum class BluetoothStatus {
    AVAILABLE,
    PERMISSION_REQUIRED,
    DISABLED,
    UNAVAILABLE,
}

data class PairedAdapter(
    val name: String,
    val address: String,
    val isLikelyObd: Boolean,
)

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class Connecting(val adapter: PairedAdapter) : ConnectionState
    data class Initializing(val adapter: PairedAdapter, val step: String) : ConnectionState
    data class Connected(
        val adapter: PairedAdapter,
        val firmware: String? = null,
        val protocol: String? = null,
        val voltage: String? = null,
    ) : ConnectionState

    data class Error(
        val adapter: PairedAdapter?,
        val message: String,
    ) : ConnectionState
}

enum class DtcCategory(
    val prefix: Char,
    val labelPt: String,
    val shortPt: String,
) {
    POWERTRAIN('P', "Trem de força (Motor/Câmbio)", "Powertrain"),
    CHASSIS('C', "Chassi (Freios/Direção/Suspensão)", "Chassi"),
    BODY('B', "Carroceria (Conforto/Cabine)", "Carroceria"),
    NETWORK('U', "Rede de comunicação (CAN/Barramento)", "Rede");

    companion object {
        fun fromCode(code: String): DtcCategory {
            return when (code.firstOrNull()?.uppercaseChar()) {
                'P' -> POWERTRAIN
                'C' -> CHASSIS
                'B' -> BODY
                'U' -> NETWORK
                else -> POWERTRAIN
            }
        }
    }
}

data class DtcDescription(
    val code: String,
    val title: String,
    val subsystem: String,
    val explanation: String,
    val commonChecks: List<String>,
)

data class DtcItem(
    val code: String,
    val category: DtcCategory,
    val description: DtcDescription?,
    val rawHexWord: String = "",
) {
    val isInCatalog: Boolean get() = description != null
}

sealed interface DtcReadResult {
    data class Success(
        val codes: List<DtcItem>,
        val rawResponse: String,
        val timestampLabel: String,
    ) : DtcReadResult

    data class NoData(
        val rawResponse: String,
        val timestampLabel: String,
    ) : DtcReadResult

    data class Failure(
        val message: String,
        val rawResponse: String?,
    ) : DtcReadResult
}

sealed interface DtcClearResult {
    data class Success(val rawResponse: String) : DtcClearResult
    data class Failure(val message: String, val rawResponse: String?) : DtcClearResult
}

enum class LogLevel(val tag: String) {
    TX("TX"),
    RX("RX"),
    INFO("INFO"),
    WARN("WARN"),
    ERR("ERR"),
}

data class TechLogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String,
) {
    fun formatLine(): String = "[$timestamp] [${level.tag}] $message"
}
