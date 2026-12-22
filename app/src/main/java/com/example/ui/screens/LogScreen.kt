package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.obd.CommFrame
import com.example.obd.ExportFormat
import com.example.obd.LogLevel
import com.example.ui.LogFilter
import com.example.ui.ObdUiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NoticeBanner
import com.example.ui.components.formatBytes
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.Obd2Theme

private val QUICK_PROBE_COMMANDS = listOf("0100", "0101", "0105", "010C", "07", "0A")

@Composable
fun LogScreen(
    uiState: ObdUiState,
    filteredFrames: List<CommFrame>,
    totalFrameCount: Int,
    sessionCount: Int,
    savedDtcCount: Int,
    totalBytes: Long,
    onSelectFilter: (LogFilter) -> Unit,
    onToggleHex: () -> Unit,
    onManualCommandChange: (String) -> Unit,
    onSendManualCommand: (String?) -> Unit,
    onExportFormat: (ExportFormat) -> Unit,
    onRequestClearLog: () -> Unit,
    onConfirmClearLog: () -> Unit,
    onDismissClearLog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val diag = Obd2Theme.diagnostic
    val listState = rememberLazyListState()

    LaunchedEffect(filteredFrames.size) {
        if (filteredFrames.isNotEmpty()) {
            listState.animateScrollToItem(filteredFrames.lastIndex)
        }
    }

    if (uiState.showClearLogDialog) {
        AlertDialog(
            onDismissRequest = onDismissClearLog,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.log_clear_dialog_title)) },
            text = {
                Text(
                    text = "Todos os quadros TX/RX e sessões salvos serão apagados. Os códigos salvos no Arquivo salvo permanecem intactos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmClearLog,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_clear_log_button"),
                ) {
                    Text("Limpar")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissClearLog) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, diag.border),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Captura TX / RX + HEX",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "$sessionCount sessão(ões) • $totalFrameCount quadros • $savedDtcCount DTCs • ${formatBytes(totalBytes)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onRequestClearLog,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("clear_log_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Limpar log", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Limpar", style = MaterialTheme.typography.labelMedium)
                    }
                }

                // Exportações estruturadas para engenharia reversa (.jsonl, .csv, .log)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExportFormat.entries.forEach { format ->
                        if (format == ExportFormat.JSONL) {
                            Button(
                                onClick = { onExportFormat(format) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("export_jsonl_button"),
                            ) {
                                Icon(Icons.Outlined.DataObject, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Exportar .JSONL", maxLines = 1)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onExportFormat(format) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("export_${format.extension}_button"),
                            ) {
                                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(".${format.extension.uppercase()}", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Filtros + Toggle HEX
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = uiState.showHexInLog,
                onClick = onToggleHex,
                label = {
                    Text(
                        text = "HEX",
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = diag.successContainer,
                    selectedLabelColor = diag.onSuccessContainer,
                ),
                modifier = Modifier.testTag("log_toggle_hex"),
            )
            LogFilter.entries.forEach { filter ->
                FilterChip(
                    selected = uiState.logFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.testTag("log_filter_${filter.name.lowercase()}"),
                )
            }
        }

        // Terminal persistente com seq, latência, bytes e HEX dump
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = MaterialTheme.shapes.large,
            color = diag.terminalBg,
            border = BorderStroke(1.dp, diag.terminalBorder),
        ) {
            if (filteredFrames.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStatePanel(
                        icon = Icons.Outlined.Terminal,
                        title = stringResource(R.string.log_empty_title),
                        body = stringResource(R.string.log_empty_body),
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LegendDot("TX", diag.tx)
                            LegendDot("RX", diag.rx)
                            LegendDot("WARN", diag.logWarn)
                            LegendDot("ERR", diag.logError)
                        }
                        Text(
                            text = "${filteredFrames.size} quadro(s)",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = diag.logInfo,
                        )
                    }
                    HorizontalDivider(color = diag.terminalBorder)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = filteredFrames,
                            key = { it.seq },
                        ) { frame ->
                            FrameEntryRow(
                                frame = frame,
                                showHex = uiState.showHexInLog,
                            )
                        }
                    }
                }
            }
        }

        // Envio manual de comandos AT / OBD-II para sondagem e engenharia reversa
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, diag.border),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (uiState.isConnected) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        QUICK_PROBE_COMMANDS.forEach { cmd ->
                            FilterChip(
                                selected = false,
                                onClick = { onSendManualCommand(cmd) },
                                enabled = !uiState.isBusyManualCmd,
                                label = {
                                    Text(
                                        text = cmd,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                modifier = Modifier.testTag("quick_cmd_$cmd"),
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = uiState.manualCommand,
                        onValueChange = onManualCommandChange,
                        enabled = uiState.isConnected && !uiState.isBusyManualCmd,
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = if (uiState.isConnected) "Comando AT / OBD (ex.: 0100, AT@1)" else "Conecte para enviar comandos manuais",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Send,
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = { onSendManualCommand(null) },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_command_input"),
                    )
                    IconButton(
                        onClick = { onSendManualCommand(null) },
                        enabled = uiState.isConnected && uiState.manualCommand.isNotBlank() && !uiState.isBusyManualCmd,
                        modifier = Modifier.testTag("send_manual_command_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "Enviar comando",
                            tint = if (uiState.isConnected && uiState.manualCommand.isNotBlank()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }

        NoticeBanner(
            body = "Persistência local ativa (JSONL + HEX). " + stringResource(R.string.log_privacy_note),
            isWarning = false,
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(RoundedCornerShape(50))
                .background(color),
        )
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}

@Composable
private fun FrameEntryRow(
    frame: CommFrame,
    showHex: Boolean,
) {
    val diag = Obd2Theme.diagnostic
    val tagColor = when (frame.direction) {
        LogLevel.TX -> diag.tx
        LogLevel.RX -> diag.rx
        LogLevel.INFO -> diag.logInfo
        LogLevel.WARN -> diag.logWarn
        LogLevel.ERR -> diag.logError
    }

    val headerText = buildAnnotatedString {
        withStyle(SpanStyle(color = diag.logInfo.copy(alpha = 0.55f))) {
            append("#${frame.seq.toString().padStart(4, '0')} ")
        }
        withStyle(SpanStyle(color = diag.logInfo.copy(alpha = 0.72f))) {
            append("${frame.shortTime} ")
        }
        withStyle(SpanStyle(color = tagColor, fontWeight = FontWeight.Bold)) {
            append("[${frame.direction.tag}] ")
        }
        if (frame.latencyMs != null) {
            withStyle(SpanStyle(color = diag.logWarn.copy(alpha = 0.85f))) {
                append("${frame.latencyMs}ms ")
            }
        }
        if (frame.byteCount > 0) {
            withStyle(SpanStyle(color = diag.logInfo.copy(alpha = 0.65f))) {
                append("${frame.byteCount}B ")
            }
        }
        withStyle(
            SpanStyle(
                color = if (frame.direction == LogLevel.TX || frame.direction == LogLevel.RX) {
                    tagColor.copy(alpha = 0.96f)
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                },
            ),
        ) {
            append(frame.rawText)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(
                when (frame.direction) {
                    LogLevel.TX -> diag.tx.copy(alpha = 0.05f)
                    LogLevel.RX -> diag.rx.copy(alpha = 0.05f)
                    LogLevel.ERR -> diag.logError.copy(alpha = 0.08f)
                    else -> Color.Transparent
                },
            )
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = headerText,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth(),
        )
        if (showHex && frame.rawHex.isNotEmpty()) {
            Text(
                text = "HEX: ${frame.rawHex}",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = diag.logInfo.copy(alpha = 0.82f),
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        if (frame.parsedDtcs.isNotEmpty()) {
            Text(
                text = "DTC: ${frame.parsedDtcs.joinToString(", ")}",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = diag.warning,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
    }
}
