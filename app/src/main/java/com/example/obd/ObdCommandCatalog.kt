package com.example.obd

data class ObdCommandSpec(
    val command: String,
    val title: String,
    val description: String,
)

/**
 * Lista enxuta de modos e PIDs OBD-II somente leitura para consulta e engenharia reversa.
 */
object ObdCommandCatalog {

    val all: List<ObdCommandSpec> = listOf(
        ObdCommandSpec(
            command = "0100",
            title = "PIDs suportados (01–20)",
            description = "Quais PIDs o carro suporta (bitmask; essencial para começar a engenharia reversa).",
        ),
        ObdCommandSpec(
            command = "0120",
            title = "PIDs suportados (21–40)",
            description = "Continuação do mapa de PIDs (se o bit final de 0100 permitir).",
        ),
        ObdCommandSpec(
            command = "0140",
            title = "PIDs suportados (41–60)",
            description = "Continuação do mapa de PIDs (se o bit final de 0120 permitir).",
        ),
        ObdCommandSpec(
            command = "0101",
            title = "Status da luz MIL e monitores",
            description = "Status da luz de injeção (MIL), quantidade de DTCs e monitores.",
        ),
        ObdCommandSpec(
            command = "0104",
            title = "Carga do motor",
            description = "Percentual de carga calculada do motor.",
        ),
        ObdCommandSpec(
            command = "0105",
            title = "Temperatura do arrefecimento (ECT)",
            description = "Temperatura do líquido de arrefecimento (valor decimal − 40 °C).",
        ),
        ObdCommandSpec(
            command = "010C",
            title = "Rotação (RPM)",
            description = "Rotação do motor: ((A × 256) + B) / 4.",
        ),
        ObdCommandSpec(
            command = "010D",
            title = "Velocidade do veículo",
            description = "Velocidade direta em km/h.",
        ),
        ObdCommandSpec(
            command = "0111",
            title = "Posição da borboleta (TPS)",
            description = "Percentual aproximado de abertura do acelerador.",
        ),
        ObdCommandSpec(
            command = "020200",
            title = "Freeze frame",
            description = "DTC que disparou a foto dos sensores na falha.",
        ),
        ObdCommandSpec(
            command = "07",
            title = "Códigos de falha pendentes",
            description = "Falhas detectadas que ainda não acenderam a luz.",
        ),
        ObdCommandSpec(
            command = "0A",
            title = "Códigos permanentes",
            description = "Em carros 2009 normalmente responde NO DATA.",
        ),
        ObdCommandSpec(
            command = "0902",
            title = "Número do chassi (VIN)",
            description = "Lê o VIN gravado na central, se a central suportar.",
        ),
    )
}
