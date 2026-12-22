package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.obd.ExtraPidReading
import com.example.obd.ExtraPidsState
import com.example.obd.LiveTelemetryState
import com.example.ui.theme.DiagnosticCyan
import com.example.ui.theme.FaultCrimson
import com.example.ui.theme.IgnitionAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.Obd2Theme
import com.example.ui.theme.ReadyEmerald
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private data class GaugeConfig(
    val id: String,
    val title: String,
    val pidTag: String,
    val unit: String,
    val value: Float?,
    val min: Float,
    val max: Float,
    val majorSteps: Int,
    val scaleDivisor: Float = 1f,
    val decimals: Int = 0,
    val dangerHighStart: Float? = null,
    val dangerLowEnd: Float? = null,
    val accent: Color = DiagnosticCyan,
) {
    fun formatValue(): String {
        val v = value ?: return "—"
        return if (decimals == 0) {
            String.format(Locale.US, "%.0f", v)
        } else {
            String.format(Locale.US, "%.${decimals}f", v)
        }
    }

    fun isInDanger(): Boolean {
        val v = value ?: return false
        if (dangerHighStart != null && v >= dangerHighStart) return true
        if (dangerLowEnd != null && v <= dangerLowEnd) return true
        return false
    }
}

private data class ExtraPidSpec(
    val command: String,
    val title: String,
    val hint: String,
)

private val MISSING_OBD_PIDS = listOf(
    ExtraPidSpec(
        command = "0101",
        title = "Status da luz MIL e monitores",
        hint = "Luz de injeção acesa/apagada e qtd. de DTCs",
    ),
    ExtraPidSpec(
        command = "07",
        title = "Códigos de falha pendentes",
        hint = "Ainda não confirmados para acender a luz",
    ),
    ExtraPidSpec(
        command = "0A",
        title = "Códigos permanentes",
        hint = "Em carros 2009 costuma responder NO DATA",
    ),
    ExtraPidSpec(
        command = "020200",
        title = "Freeze frame",
        hint = "DTC que disparou a foto dos sensores na falha",
    ),
    ExtraPidSpec(
        command = "0902",
        title = "Número do chassi (VIN)",
        hint = "Se a central suportar leitura via OBD-II",
    ),
    ExtraPidSpec(
        command = "0100",
        title = "PIDs suportados (01–20)",
        hint = "Bitmask inicial para engenharia reversa",
    ),
    ExtraPidSpec(
        command = "0120",
        title = "PIDs suportados (21–40)",
        hint = "Continuação se o bit final de 0100 permitir",
    ),
    ExtraPidSpec(
        command = "0140",
        title = "PIDs suportados (41–60)",
        hint = "Continuação se o bit final de 0120 permitir",
    ),
)

@Composable
fun DashboardScreen(
    isConnected: Boolean,
    liveState: LiveTelemetryState,
    extraPidsState: ExtraPidsState,
    onTogglePolling: () -> Unit,
    onReadExtraPid: (String) -> Unit,
    onReadAllExtraPids: (List<String>) -> Unit,
    onGoToConnect: () -> Unit,
    onOpenPids: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gauges = remember(liveState) {
        listOf(
            GaugeConfig(
                id = "rpm",
                title = "RPM",
                pidTag = "010C",
                unit = "rpm ×1000",
                value = liveState.rpm,
                min = 0f,
                max = 7000f,
                majorSteps = 7,
                scaleDivisor = 1000f,
                decimals = 0,
                dangerHighStart = 5500f,
                accent = DiagnosticCyan,
            ),
            GaugeConfig(
                id = "speed",
                title = "Velocidade",
                pidTag = "010D",
                unit = "km/h",
                value = liveState.speedKmh,
                min = 0f,
                max = 180f,
                majorSteps = 6,
                decimals = 0,
                dangerHighStart = 140f,
                accent = DiagnosticCyan,
            ),
            GaugeConfig(
                id = "throttle",
                title = "Borboleta",
                pidTag = "0111",
                unit = "%",
                value = liveState.throttlePct,
                min = 0f,
                max = 100f,
                majorSteps = 5,
                decimals = 0,
                accent = IgnitionAmber,
            ),
            GaugeConfig(
                id = "coolant",
                title = "Arrefecim.",
                pidTag = "0105",
                unit = "°C",
                value = liveState.coolantC,
                min = 0f,
                max = 130f,
                majorSteps = 6,
                decimals = 0,
                dangerHighStart = 102f,
                accent = IgnitionAmber,
            ),
            GaugeConfig(
                id = "load",
                title = "Carga",
                pidTag = "0104",
                unit = "%",
                value = liveState.engineLoadPct,
                min = 0f,
                max = 100f,
                majorSteps = 5,
                decimals = 0,
                dangerHighStart = 90f,
                accent = DiagnosticCyan,
            ),
            GaugeConfig(
                id = "voltage",
                title = "Tensão",
                pidTag = "ATRV",
                unit = "V",
                value = liveState.voltageV,
                min = 8f,
                max = 16f,
                majorSteps = 4,
                decimals = 1,
                dangerLowEnd = 11.8f,
                dangerHighStart = 14.9f,
                accent = ReadyEmerald,
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                // Textura sutil de fibra de carbono automotiva (nítida em qualquer densidade)
                drawRect(color = Color(0xFF0E1216))
                val tile = 14.dp.toPx()
                val cols = (size.width / tile).toInt() + 2
                val rows = (size.height / tile).toInt() + 2
                val cellA = Color(0xFF151B22)
                val cellB = Color(0xFF1C232C)
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        val isEven = (r + c) % 2 == 0
                        val x = c * tile
                        val y = r * tile
                        drawRect(
                            color = if (isEven) cellA else cellB,
                            topLeft = Offset(x, y),
                            size = Size(tile * 0.9f, tile * 0.48f),
                        )
                        drawRect(
                            color = if (isEven) cellB else cellA,
                            topLeft = Offset(x, y + tile * 0.5f),
                            size = Size(tile * 0.9f, tile * 0.48f),
                        )
                    }
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Barra de status e controle ao vivo (estilo painel automotivo)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = Color(0xE6141A21),
                border = BorderStroke(
                    1.dp,
                    when {
                        liveState.isPolling -> ReadyEmerald.copy(alpha = 0.45f)
                        isConnected -> DiagnosticCyan.copy(alpha = 0.4f)
                        else -> Obd2Theme.diagnostic.border
                    },
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    liveState.isPolling -> ReadyEmerald
                                    isConnected -> DiagnosticCyan
                                    else -> IgnitionAmber
                                },
                            ),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                liveState.isPolling -> "Leitura ao vivo ativa"
                                isConnected -> "Conectado • leitura pausada"
                                else -> "Aguardando adaptador ELM327"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                liveState.lastUpdatedLabel != null -> "Último ciclo: ${liveState.lastUpdatedLabel}"
                                isConnected -> "Toque em Iniciar para consultar os PIDs reais."
                                else -> "Mostradores exibem — até conectar ao carro."
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (isConnected) {
                        Button(
                            onClick = onTogglePolling,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (liveState.isPolling) FaultCrimson else ReadyEmerald,
                                contentColor = Color(0xFF0A0F12),
                            ),
                            modifier = Modifier.testTag("toggle_live_polling_button"),
                        ) {
                            Icon(
                                imageVector = if (liveState.isPolling) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (liveState.isPolling) "Pausar" else "Iniciar",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        }
                    } else {
                        Button(
                            onClick = onGoToConnect,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("dashboard_connect_button"),
                        ) {
                            Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Conectar", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
            }

            // Grade adaptativa de mostradores analógicos (2x3 em celular, 3x2 em telas largas)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 600.dp) 3 else 2
                val rows = gauges.chunked(columns)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowItems.forEach { config ->
                                AnalogDialGauge(
                                    config = config,
                                    isLive = liveState.isPolling && config.value != null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .testTag("gauge_${config.id}"),
                                )
                            }
                            if (rowItems.size < columns) {
                                repeat(columns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Seção com os 8 modos e PIDs OBD-II restantes (abaixo dos 6 mostradores)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Diagnóstico e PIDs adicionais",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFEAF1F8),
                    )
                    Text(
                        text = "Status, pendentes, freeze frame, VIN e bitmasks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { onReadAllExtraPids(MISSING_OBD_PIDS.map { it.command }) },
                    enabled = isConnected && !extraPidsState.isReadingAll && extraPidsState.busyCommand == null,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("read_all_extra_pids_button"),
                ) {
                    if (extraPidsState.isReadingAll) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (extraPidsState.isReadingAll) "Lendo…" else "Ler todos",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MISSING_OBD_PIDS.forEach { spec ->
                    ExtraPidCard(
                        spec = spec,
                        reading = extraPidsState.readings[spec.command],
                        isConnected = isConnected,
                        isBusyThis = extraPidsState.busyCommand == spec.command,
                        isAnyBusy = extraPidsState.busyCommand != null || extraPidsState.isReadingAll,
                        onRead = { onReadExtraPid(spec.command) },
                    )
                }
            }

            // Rodapé enxuto com atalho para a lista de PIDs somente leitura
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Somente leitura • Sem valores simulados",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onOpenPids,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("dashboard_open_pids_button"),
                ) {
                    Icon(Icons.Outlined.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PIDs", style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ExtraPidCard(
    spec: ExtraPidSpec,
    reading: ExtraPidReading?,
    isConnected: Boolean,
    isBusyThis: Boolean,
    isAnyBusy: Boolean,
    onRead: () -> Unit,
) {
    val diag = Obd2Theme.diagnostic
    val valueColor = when {
        reading == null -> Color(0xFF7B8C9E)
        reading.isError -> FaultCrimson
        reading.isNoData -> IgnitionAmber
        else -> ReadyEmerald
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("extra_pid_card_${spec.command}"),
        shape = MaterialTheme.shapes.medium,
        color = Color(0xE6141A21),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isBusyThis -> DiagnosticCyan.copy(alpha = 0.65f)
                reading != null && !reading.isNoData && !reading.isError -> ReadyEmerald.copy(alpha = 0.35f)
                else -> diag.border
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = spec.command,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                        color = DiagnosticCyan,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFFEAF1F8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = reading?.displayValue ?: "—",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodySmall,
                    color = valueColor,
                )

                Text(
                    text = if (reading != null) "RAW: ${reading.rawResponse}" else spec.hint,
                    fontFamily = if (reading != null) JetBrainsMonoFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            OutlinedButton(
                onClick = onRead,
                enabled = isConnected && !isAnyBusy,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("read_extra_pid_${spec.command}"),
            ) {
                if (isBusyThis) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = DiagnosticCyan,
                    )
                } else {
                    Text("Ler", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun AnalogDialGauge(
    config: GaugeConfig,
    isLive: Boolean,
    modifier: Modifier = Modifier,
) {
    val rawFraction = ((config.value ?: config.min) - config.min) / (config.max - config.min)
    val clampedFraction = rawFraction.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = clampedFraction,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessLow,
        ),
        label = "needle_${config.id}",
    )

    val inDanger = config.isInDanger()
    val hasValue = config.value != null
    val statusColor = when {
        inDanger -> FaultCrimson
        isLive -> ReadyEmerald
        hasValue -> config.accent
        else -> Color(0xFF536273)
    }

    val scalePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = Color(0xFFE5EEF7).toArgb()
        }
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val d = min(size.width, size.height)
            val radius = d / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            val startAngleDeg = 135f
            val sweepAngleDeg = 270f

            // Aro metálico externo escovado (estilo painel automotivo)
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFF4F5A66),
                        Color(0xFFC5CFD9),
                        Color(0xFF6B7785),
                        Color(0xFFE2E8F0),
                        Color(0xFF3E4854),
                        Color(0xFF8C97A4),
                        Color(0xFF4F5A66),
                    ),
                    center = center,
                ),
                radius = radius * 0.99f,
                center = center,
            )

            // Chanfro escuro interno do aro
            drawCircle(
                color = Color(0xFF1A212A),
                radius = radius * 0.91f,
                center = center,
            )

            // Mostrador escuro profundo (radial burgundy-obsidian inspirado em cockpit noturno)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1F1B20),
                        Color(0xFF12151B),
                        Color(0xFF0A0D11),
                    ),
                    center = Offset(center.x, center.y - radius * 0.12f),
                    radius = radius * 0.95f,
                ),
                radius = radius * 0.875f,
                center = center,
            )

            // Trilho de fundo e faixa de perigo / redline
            val arcRadius = radius * 0.81f
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)

            drawArc(
                color = Color(0xFF28323F),
                startAngle = startAngleDeg,
                sweepAngle = sweepAngleDeg,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = d * 0.024f, cap = StrokeCap.Round),
            )

            if (config.dangerHighStart != null) {
                val fracStart = ((config.dangerHighStart - config.min) / (config.max - config.min)).coerceIn(0f, 1f)
                drawArc(
                    color = FaultCrimson.copy(alpha = 0.85f),
                    startAngle = startAngleDeg + sweepAngleDeg * fracStart,
                    sweepAngle = sweepAngleDeg * (1f - fracStart),
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = d * 0.026f, cap = StrokeCap.Round),
                )
            }

            if (config.dangerLowEnd != null) {
                val fracEnd = ((config.dangerLowEnd - config.min) / (config.max - config.min)).coerceIn(0f, 1f)
                drawArc(
                    color = FaultCrimson.copy(alpha = 0.85f),
                    startAngle = startAngleDeg,
                    sweepAngle = sweepAngleDeg * fracEnd,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = d * 0.026f, cap = StrokeCap.Round),
                )
            }

            // Arco ativo suave acompanhando o ponteiro quando há leitura real
            if (hasValue && animatedFraction > 0.005f) {
                drawArc(
                    color = (if (inDanger) FaultCrimson else config.accent).copy(alpha = 0.72f),
                    startAngle = startAngleDeg,
                    sweepAngle = sweepAngleDeg * animatedFraction,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = d * 0.024f, cap = StrokeCap.Round),
                )
            }

            // Marcações (major e minor ticks) + rótulos numéricos da escala
            val totalMinorSteps = config.majorSteps * 2
            for (i in 0..totalMinorSteps) {
                val isMajor = i % 2 == 0
                val frac = i.toFloat() / totalMinorSteps.toFloat()
                val angleRad = ((startAngleDeg + sweepAngleDeg * frac) * PI / 180.0)
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()

                val tickOuter = radius * 0.78f
                val tickInner = if (isMajor) radius * 0.69f else radius * 0.735f
                drawLine(
                    color = if (isMajor) Color(0xFFEAF1F8) else Color(0xFF7B8C9E),
                    start = Offset(center.x + tickInner * cosA, center.y + tickInner * sinA),
                    end = Offset(center.x + tickOuter * cosA, center.y + tickOuter * sinA),
                    strokeWidth = if (isMajor) d * 0.014f else d * 0.008f,
                    cap = StrokeCap.Round,
                )

                if (isMajor) {
                    val labelVal = (config.min + (config.max - config.min) * frac) / config.scaleDivisor
                    val labelText = if (config.decimals > 0 && config.scaleDivisor == 1f && labelVal % 1f != 0f) {
                        String.format(Locale.US, "%.1f", labelVal)
                    } else {
                        String.format(Locale.US, "%.0f", labelVal)
                    }
                    val labelRadius = radius * 0.59f
                    scalePaint.textSize = d * 0.068f
                    drawContext.canvas.nativeCanvas.drawText(
                        labelText,
                        center.x + labelRadius * cosA,
                        center.y + labelRadius * sinA + scalePaint.textSize * 0.35f,
                        scalePaint,
                    )
                }
            }

            // Ponteiro analógico branco com brilho discreto
            val needleAngleRad = ((startAngleDeg + sweepAngleDeg * animatedFraction) * PI / 180.0)
            val nCos = cos(needleAngleRad).toFloat()
            val nSin = sin(needleAngleRad).toFloat()
            val tipLength = radius * 0.73f
            val tailLength = radius * 0.14f

            val tip = Offset(center.x + tipLength * nCos, center.y + tipLength * nSin)
            val tail = Offset(center.x - tailLength * nCos, center.y - tailLength * nSin)

            // Sombra/halo do ponteiro
            drawLine(
                color = (if (inDanger) FaultCrimson else Color.White).copy(alpha = 0.28f),
                start = tail,
                end = tip,
                strokeWidth = d * 0.044f,
                cap = StrokeCap.Round,
            )
            // Corpo do ponteiro
            drawLine(
                color = if (hasValue) Color(0xFFF8FAFC) else Color(0xFF94A3B8),
                start = tail,
                end = tip,
                strokeWidth = d * 0.022f,
                cap = StrokeCap.Round,
            )

            // Pino central metálico
            drawCircle(
                color = Color(0xFF0A0D12),
                radius = radius * 0.105f,
                center = center,
            )
            drawCircle(
                color = Color(0xFF2B3440),
                radius = radius * 0.072f,
                center = center,
            )
            drawCircle(
                color = if (inDanger) FaultCrimson else config.accent,
                radius = radius * 0.026f,
                center = center,
            )
        }

        // Textos centrais do mostrador (Título, leitura digital, unidade e LED de status)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 18.dp),
            ) {
                Text(
                    text = config.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFC9D6E3),
                    maxLines = 1,
                )
                Text(
                    text = config.formatValue(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = when {
                        inDanger -> FaultCrimson
                        hasValue -> Color(0xFFF8FAFC)
                        else -> Color(0xFF7B8C9E)
                    },
                    maxLines = 1,
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusColor),
                    )
                    Text(
                        text = config.unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9EB0C4),
                        maxLines = 1,
                    )
                }
                Text(
                    text = config.pidTag,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF536273),
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0x80090C10))
                        .padding(horizontal = 4.dp),
                )
            }
        }
    }
}
