package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.obd.BluetoothStatus
import com.example.obd.ConnectionState
import com.example.obd.PairedAdapter
import com.example.ui.ObdUiState
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NoticeBanner
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.Obd2Theme

@Composable
fun ConnectScreen(
    uiState: ObdUiState,
    onRefresh: () -> Unit,
    onRequestPermission: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onSelectAdapter: (PairedAdapter) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onGoToCodes: () -> Unit,
    onOpenCommands: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ConnectionHeroCard(
                uiState = uiState,
                onConnect = onConnect,
                onDisconnect = onDisconnect,
                onGoToCodes = onGoToCodes,
                onOpenCommands = onOpenCommands,
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.paired_devices_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.paired_devices_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onRefresh,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("refresh_adapters_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Atualizar",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        when (uiState.bluetoothStatus) {
            BluetoothStatus.PERMISSION_REQUIRED -> {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.Shield,
                        title = stringResource(R.string.bt_permission_title),
                        body = stringResource(R.string.bt_permission_body),
                        accentColor = Obd2Theme.diagnostic.warning,
                        action = {
                            Button(
                                onClick = onRequestPermission,
                                modifier = Modifier.testTag("request_bt_permission_button"),
                            ) {
                                Icon(Icons.Outlined.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.action_request_permission))
                            }
                        },
                    )
                }
            }

            BluetoothStatus.DISABLED -> {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.BluetoothDisabled,
                        title = stringResource(R.string.bt_disabled_title),
                        body = stringResource(R.string.bt_disabled_body),
                        accentColor = MaterialTheme.colorScheme.error,
                        action = {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onEnableBluetooth,
                                    modifier = Modifier.testTag("enable_bt_button"),
                                ) {
                                    Text(stringResource(R.string.action_enable_bt))
                                }
                                OutlinedButton(onClick = onOpenBluetoothSettings) {
                                    Text("Ajustes")
                                }
                            }
                        },
                    )
                }
            }

            BluetoothStatus.UNAVAILABLE -> {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.BluetoothDisabled,
                        title = stringResource(R.string.bt_unavailable_title),
                        body = stringResource(R.string.bt_unavailable_body),
                        accentColor = MaterialTheme.colorScheme.error,
                    )
                }
            }

            BluetoothStatus.AVAILABLE -> {
                if (uiState.pairedAdapters.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Bluetooth,
                            title = stringResource(R.string.bt_empty_title),
                            body = stringResource(R.string.bt_empty_body),
                            action = {
                                OutlinedButton(
                                    onClick = onOpenBluetoothSettings,
                                    modifier = Modifier.testTag("open_bt_settings_button"),
                                ) {
                                    Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.action_open_bt_settings))
                                }
                            },
                        )
                    }
                } else {
                    items(
                        items = uiState.pairedAdapters,
                        key = { it.address },
                    ) { adapter ->
                        val isSelected = uiState.selectedAdapter?.address == adapter.address
                        val isConnectedToThis = (uiState.connectionState as? ConnectionState.Connected)
                            ?.adapter?.address == adapter.address
                        PairedAdapterCard(
                            adapter = adapter,
                            isSelected = isSelected,
                            isConnected = isConnectedToThis,
                            onClick = { onSelectAdapter(adapter) },
                        )
                    }
                }
            }
        }

        item {
            NoticeBanner(
                title = stringResource(R.string.spp_limitation_title),
                body = stringResource(R.string.spp_limitation_body),
                isWarning = true,
            )
        }

        item {
            Text(
                text = stringResource(R.string.no_scan_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun ConnectionHeroCard(
    uiState: ObdUiState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onGoToCodes: () -> Unit,
    onOpenCommands: () -> Unit,
) {
    val state = uiState.connectionState
    val isConnectingOrInit = state is ConnectionState.Connecting || state is ConnectionState.Initializing
    val isConnected = state is ConnectionState.Connected
    val diag = Obd2Theme.diagnostic

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = when (state) {
                is ConnectionState.Connected -> diag.success.copy(alpha = 0.45f)
                is ConnectionState.Error -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                is ConnectionState.Connecting, is ConnectionState.Initializing -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                ConnectionState.Disconnected -> diag.border
            },
        ),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.obd2_hero_banner_1797881382653),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    alpha = 0.65f,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x800F1419),
                                    MaterialTheme.colorScheme.surfaceContainer,
                                ),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.app_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = uiState.selectedAdapter?.name ?: stringResource(R.string.label_no_adapter_selected),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    ConnectionStatusPill(state = state)
                }

                // Endereço MAC ou passo atual na base da imagem
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isConnectingOrInit) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    val subtitleLine = when (state) {
                        is ConnectionState.Connecting -> "Abrindo socket RFCOMM (SPP)…"
                        is ConnectionState.Initializing -> "Inicializando: ${state.step}"
                        is ConnectionState.Error -> state.message
                        is ConnectionState.Connected -> state.adapter.address
                        ConnectionState.Disconnected -> uiState.selectedAdapter?.address ?: "Selecione um adaptador pareado abaixo"
                    }
                    Text(
                        text = subtitleLine,
                        fontFamily = if (uiState.selectedAdapter != null && (state is ConnectionState.Disconnected || state is ConnectionState.Connected)) {
                            JetBrainsMonoFontFamily
                        } else {
                            MaterialTheme.typography.bodySmall.fontFamily
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state is ConnectionState.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            AnimatedVisibility(visible = isConnected) {
                val connected = state as? ConnectionState.Connected
                Column {
                    HorizontalDivider(color = diag.divider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TelemetryChip(
                            icon = Icons.Outlined.Memory,
                            label = stringResource(R.string.label_adapter_firmware),
                            value = connected?.firmware ?: "ELM327",
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryChip(
                            icon = Icons.Outlined.Tune,
                            label = stringResource(R.string.label_adapter_protocol),
                            value = connected?.protocol?.take(14) ?: "Auto",
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryChip(
                            icon = Icons.Outlined.Bolt,
                            label = stringResource(R.string.label_adapter_voltage),
                            value = connected?.voltage ?: "—",
                            modifier = Modifier.weight(0.75f),
                        )
                    }
                }
            }

            HorizontalDivider(color = diag.divider)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isConnected) {
                    Button(
                        onClick = onGoToCodes,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("go_to_codes_button"),
                    ) {
                        Text(stringResource(R.string.action_read_codes), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenCommands,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("open_dashboard_button"),
                    ) {
                        Icon(Icons.Outlined.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Painel", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onDisconnect,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("disconnect_button"),
                    ) {
                        Icon(Icons.Outlined.LinkOff, contentDescription = stringResource(R.string.action_disconnect), modifier = Modifier.size(18.dp))
                    }
                } else {
                    Button(
                        onClick = onConnect,
                        enabled = uiState.selectedAdapter != null &&
                            uiState.bluetoothStatus == BluetoothStatus.AVAILABLE &&
                            !isConnectingOrInit,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("connect_adapter_button"),
                    ) {
                        if (isConnectingOrInit) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Conectando…", maxLines = 1)
                        } else {
                            Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_connect), maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenCommands,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("open_dashboard_button"),
                    ) {
                        Icon(Icons.Outlined.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Painel", maxLines = 1)
                    }
                    if (isConnectingOrInit) {
                        TextButton(onClick = onDisconnect) {
                            Text("Cancelar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryChip(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PairedAdapterCard(
    adapter: PairedAdapter,
    isSelected: Boolean,
    isConnected: Boolean,
    onClick: () -> Unit,
) {
    val diag = Obd2Theme.diagnostic
    val borderColor = when {
        isConnected -> diag.success.copy(alpha = 0.6f)
        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        else -> diag.border
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("adapter_card_${adapter.address}"),
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isConnected -> diag.successContainer
                            adapter.isLikelyObd -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isConnected) Icons.Outlined.BluetoothConnected else Icons.Outlined.Bluetooth,
                    contentDescription = null,
                    tint = when {
                        isConnected -> diag.success
                        adapter.isLikelyObd -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(21.dp),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = adapter.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (adapter.isLikelyObd) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.badge_likely_obd),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                            )
                        }
                    }
                }
                Text(
                    text = adapter.address,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Icon(
                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (isSelected) "Selecionado" else "Não selecionado",
                tint = when {
                    isConnected -> diag.success
                    isSelected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
