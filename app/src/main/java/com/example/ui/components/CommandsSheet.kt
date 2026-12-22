package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.obd.CommFrame
import com.example.obd.LogLevel
import com.example.obd.ObdCommandCatalog
import com.example.obd.ObdCommandSpec
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.Obd2Theme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandsSheet(
    isConnected: Boolean,
    isBusy: Boolean,
    recentFrames: List<CommFrame>,
    onSendCommand: (String) -> Unit,
    onOpenLog: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val diag = Obd2Theme.diagnostic

    val lastRxOrErr = remember(recentFrames) {
        recentFrames.lastOrNull { it.direction == LogLevel.RX || it.direction == LogLevel.ERR }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Column {
                        Text(
                            text = "Modos e PIDs OBD-II",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (isConnected) {
                                "Somente leitura. Toque em Enviar para consultar e salvar no Log."
                            } else {
                                "Somente leitura. Conecte o adaptador para enviar."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenLog()
                    },
                    modifier = Modifier.testTag("sheet_open_log_button"),
                ) {
                    Text("Ver Log")
                }
            }

            if (isConnected && lastRxOrErr != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = diag.terminalBg,
                    border = BorderStroke(1.dp, diag.terminalBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Última resposta (${lastRxOrErr.command ?: "—"})",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = diag.logInfo,
                            )
                            if (lastRxOrErr.latencyMs != null) {
                                Text(
                                    text = "${lastRxOrErr.latencyMs}ms • ${lastRxOrErr.byteCount}B",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = diag.logWarn,
                                )
                            }
                        }
                        Text(
                            text = lastRxOrErr.rawText,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (lastRxOrErr.direction == LogLevel.ERR) diag.logError else diag.rx,
                            maxLines = 2,
                        )
                        if (lastRxOrErr.rawHex.isNotEmpty()) {
                            Text(
                                text = "HEX: ${lastRxOrErr.rawHex}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = diag.logInfo.copy(alpha = 0.85f),
                                maxLines = 2,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = diag.divider)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = ObdCommandCatalog.all,
                    key = { it.command },
                ) { spec ->
                    CommandSpecRow(
                        spec = spec,
                        isConnected = isConnected,
                        isBusy = isBusy,
                        onSend = { onSendCommand(spec.command) },
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    NoticeBanner(
                        body = "Somente modos e PIDs OBD-II de leitura. Todas as respostas ficam salvas com HEX no Log.",
                        isWarning = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun CommandSpecRow(
    spec: ObdCommandSpec,
    isConnected: Boolean,
    isBusy: Boolean,
    onSend: () -> Unit,
) {
    val diag = Obd2Theme.diagnostic

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, diag.border),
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
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = spec.command,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                    color = diag.tx,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = spec.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            FilledTonalButton(
                onClick = onSend,
                enabled = isConnected && !isBusy,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.testTag("sheet_send_${spec.command}"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "Enviar ${spec.command}",
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Enviar", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
