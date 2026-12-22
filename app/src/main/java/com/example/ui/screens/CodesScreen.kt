package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.obd.DtcItem
import com.example.obd.SavedDtcRecord
import com.example.ui.CodesFilter
import com.example.ui.CodesViewMode
import com.example.ui.ObdUiState
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.DtcCodeBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NoticeBanner
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.Obd2Theme

@Composable
fun CodesScreen(
    uiState: ObdUiState,
    savedDtcs: List<SavedDtcRecord>,
    onSelectViewMode: (CodesViewMode) -> Unit,
    onReadCodes: () -> Unit,
    onRequestClearCodes: () -> Unit,
    onConfirmClearCodes: () -> Unit,
    onDismissClearCodes: () -> Unit,
    onToggleExpand: (String) -> Unit,
    onToggleSavedExpand: (String) -> Unit,
    onSaveDtcNote: (String, String) -> Unit,
    onRequestClearArchive: () -> Unit,
    onConfirmClearArchive: () -> Unit,
    onDismissClearArchive: () -> Unit,
    onSelectFilter: (CodesFilter) -> Unit,
    onGoToConnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val diag = Obd2Theme.diagnostic

    if (uiState.showClearCodesDialog) {
        AlertDialog(
            onDismissRequest = onDismissClearCodes,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp),
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.clear_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.clear_dialog_body) +
                        "\n\n• As cópias já salvas no Arquivo salvo serão preservadas para análise.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmClearCodes,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_clear_codes_button"),
                ) {
                    Text(stringResource(R.string.clear_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissClearCodes,
                    modifier = Modifier.testTag("cancel_clear_codes_button"),
                ) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            },
        )
    }

    if (uiState.showClearSavedArchiveDialog) {
        AlertDialog(
            onDismissRequest = onDismissClearArchive,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Limpar arquivo de códigos salvos?") },
            text = {
                Text(
                    text = "Todos os códigos salvos permanentemente e suas notas técnicas serão apagados. Exporte em JSONL ou CSV antes se quiser manter backup.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmClearArchive,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_clear_archive_button"),
                ) {
                    Text("Limpar arquivo")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissClearArchive) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                CodesViewMode.entries.forEachIndexed { index, mode ->
                    val label = if (mode == CodesViewMode.SAVED) {
                        "${mode.label} (${savedDtcs.size})"
                    } else {
                        mode.label
                    }
                    SegmentedButton(
                        selected = uiState.codesViewMode == mode,
                        onClick = { onSelectViewMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = CodesViewMode.entries.size,
                        ),
                        modifier = Modifier.testTag("codes_mode_${mode.name.lowercase()}"),
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        if (uiState.codesViewMode == CodesViewMode.CURRENT) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, diag.border),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.codes_header_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Cada código lido é salvo automaticamente no Arquivo salvo com a palavra HEX original.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            ConnectionStatusPill(state = uiState.connectionState)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = onReadCodes,
                                enabled = uiState.isConnected && !uiState.isBusyDtc,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("read_codes_button"),
                            ) {
                                if (uiState.isBusyDtc) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(uiState.activeDtcAction ?: "Aguarde…", maxLines = 1)
                                } else {
                                    Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.action_read_codes))
                                }
                            }

                            OutlinedButton(
                                onClick = onRequestClearCodes,
                                enabled = uiState.isConnected && !uiState.isBusyDtc,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (uiState.isConnected && !uiState.isBusyDtc) {
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                                    } else {
                                        diag.border
                                    },
                                ),
                                modifier = Modifier.testTag("clear_codes_button"),
                            ) {
                                Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Apagar (04)")
                            }
                        }

                        if (uiState.lastReadTimestamp != null || uiState.dtcItems.isNotEmpty()) {
                            HorizontalDivider(color = diag.divider)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val unknownCount = uiState.dtcItems.count { !it.isInCatalog }
                                Text(
                                    text = "${uiState.dtcItems.size} código(s) • $unknownCount sem catálogo",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = if (uiState.dtcItems.isEmpty()) diag.success else diag.warning,
                                )
                                if (uiState.lastReadTimestamp != null) {
                                    Text(
                                        text = "${stringResource(R.string.label_last_read)}: ${uiState.lastReadTimestamp}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.lastDtcError != null) {
                item {
                    NoticeBanner(
                        title = "Falha na consulta ao veículo",
                        body = uiState.lastDtcError,
                        isWarning = true,
                        icon = Icons.Outlined.ErrorOutline,
                    )
                }
            }

            if (uiState.dtcItems.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CodesFilter.entries.forEach { filter ->
                            val count = when (filter) {
                                CodesFilter.ALL -> uiState.dtcItems.size
                                CodesFilter.P -> uiState.dtcItems.count { it.category.prefix == 'P' }
                                CodesFilter.C -> uiState.dtcItems.count { it.category.prefix == 'C' }
                                CodesFilter.B -> uiState.dtcItems.count { it.category.prefix == 'B' }
                                CodesFilter.U -> uiState.dtcItems.count { it.category.prefix == 'U' }
                                CodesFilter.UNKNOWN -> uiState.dtcItems.count { !it.isInCatalog }
                            }
                            if (filter == CodesFilter.ALL || count > 0) {
                                FilterChip(
                                    selected = uiState.codesFilter == filter,
                                    onClick = { onSelectFilter(filter) },
                                    label = {
                                        Text(
                                            text = "${filter.label} ($count)",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    modifier = Modifier.testTag("codes_filter_${filter.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                items(
                    items = uiState.filteredDtcs,
                    key = { it.code },
                ) { item ->
                    DtcFaultCard(
                        item = item,
                        expanded = item.code in uiState.expandedCodes,
                        onToggle = { onToggleExpand(item.code) },
                    )
                }
            } else if (!uiState.isConnected) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.LinkOff,
                        title = stringResource(R.string.codes_not_connected_title),
                        body = stringResource(R.string.codes_not_connected_body),
                        action = {
                            Button(
                                onClick = onGoToConnect,
                                modifier = Modifier.testTag("go_to_connect_button"),
                            ) {
                                Text("Ir para Conexão")
                            }
                        },
                    )
                }
            } else if (!uiState.hasPerformedRead) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.Search,
                        title = stringResource(R.string.codes_ready_title),
                        body = stringResource(R.string.codes_ready_body),
                        action = {
                            Button(
                                onClick = onReadCodes,
                                enabled = !uiState.isBusyDtc,
                            ) {
                                Text(stringResource(R.string.action_read_codes))
                            }
                        },
                    )
                }
            } else {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.CheckCircle,
                        title = stringResource(R.string.codes_empty_ok_title),
                        body = stringResource(R.string.codes_empty_ok_body),
                        accentColor = diag.success,
                    )
                }
            }

            if (!uiState.lastRawMode03.isNullOrBlank()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = diag.terminalBg,
                        border = BorderStroke(1.dp, diag.terminalBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "${stringResource(R.string.label_raw_frame)} (03)",
                                style = MaterialTheme.typography.labelSmall,
                                color = diag.logInfo,
                            )
                            Text(
                                text = uiState.lastRawMode03,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = diag.rx,
                            )
                        }
                    }
                }
            }
        } else {
            // Modo ARQUIVO SALVO (persistente entre sessões e após Modo 04)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, diag.border),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Arquivo de códigos para análise",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Mantém cada código já lido, palavra HEX, frame bruto, protocolo e suas notas técnicas — mesmo após Modo 04.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (savedDtcs.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onRequestClearArchive,
                                modifier = Modifier.testTag("clear_saved_archive_button"),
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Limpar")
                            }
                        }
                    }
                }
            }

            if (savedDtcs.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.Archive,
                        title = "Nenhum código arquivado ainda",
                        body = "Toda vez que um código DTC for lido (Modo 03, 07 ou 0A), ele será gravado aqui com os bytes HEX originais para engenharia reversa.",
                    )
                }
            } else {
                items(
                    items = savedDtcs,
                    key = { "saved_${it.code}" },
                ) { record ->
                    SavedDtcCard(
                        record = record,
                        expanded = record.code in uiState.expandedSavedCodes,
                        onToggle = { onToggleSavedExpand(record.code) },
                        onSaveNote = { note -> onSaveDtcNote(record.code, note) },
                    )
                }
            }
        }

        item {
            NoticeBanner(
                body = stringResource(R.string.codes_limitation_note),
                isWarning = false,
            )
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun DtcFaultCard(
    item: DtcItem,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val diag = Obd2Theme.diagnostic
    val desc = item.description

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onToggle)
            .testTag("dtc_card_${item.code}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isInCatalog) diag.border else diag.warning.copy(alpha = 0.45f),
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    DtcCodeBadge(code = item.code, category = item.category)
                    if (item.rawHexWord.isNotBlank()) {
                        Text(
                            text = "HEX ${item.rawHexWord}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = diag.tx,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = desc?.title ?: stringResource(R.string.unknown_code_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (desc != null) MaterialTheme.colorScheme.onSurface else diag.onWarningContainer,
                    )
                    Text(
                        text = desc?.subsystem ?: item.category.labelPt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Recolher detalhes" else "Expandir detalhes",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(color = diag.divider)

                    if (desc != null) {
                        Text(
                            text = desc.explanation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (desc.commonChecks.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.label_possible_checks),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                desc.commonChecks.forEach { check ->
                                    Text(
                                        text = "• $check",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(diag.warningContainer.copy(alpha = 0.55f))
                                .padding(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = diag.warning,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.unknown_code_warning),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = diag.onWarningContainer,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedDtcCard(
    record: SavedDtcRecord,
    expanded: Boolean,
    onToggle: () -> Unit,
    onSaveNote: (String) -> Unit,
) {
    val diag = Obd2Theme.diagnostic
    var noteDraft by remember(record.code, record.userNote) { mutableStateOf(record.userNote) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onToggle)
            .testTag("saved_dtc_card_${record.code}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (record.inCatalog) diag.border else diag.warning.copy(alpha = 0.45f),
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    DtcCodeBadge(code = record.code, category = record.category)
                    Text(
                        text = if (record.rawHexWord.isNotBlank()) "HEX ${record.rawHexWord}" else "${record.seenCount}×",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = diag.tx,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = record.catalogTitle ?: stringResource(R.string.unknown_code_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (record.inCatalog) MaterialTheme.colorScheme.onSurface else diag.onWarningContainer,
                    )
                    Text(
                        text = "Visto ${record.seenCount}× • ${record.lastSeenIso.replace('T', ' ').take(19)}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (record.userNote.isNotBlank() && !expanded) {
                        Text(
                            text = "Nota: ${record.userNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Recolher" else "Expandir",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(color = diag.divider)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(diag.terminalBg)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Sessão: ${record.sessionId} • ${record.adapterName}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = diag.logInfo,
                        )
                        Text(
                            text = "Protocolo: ${record.protocol ?: "Auto"} • 1º: ${record.firstSeenIso.replace('T', ' ').take(19)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = diag.logInfo,
                        )
                        Text(
                            text = "Frame bruto: ${record.rawFrame}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = diag.rx,
                        )
                    }

                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        label = { Text("Nota técnica / hipótese") },
                        placeholder = { Text("Ex.: ocorreu em marcha lenta, motor frio…") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_input_${record.code}"),
                        minLines = 2,
                        maxLines = 4,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Button(
                            onClick = { onSaveNote(noteDraft) },
                            enabled = noteDraft.trim() != record.userNote,
                            modifier = Modifier.testTag("save_note_button_${record.code}"),
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Salvar nota")
                        }
                    }
                }
            }
        }
    }
}
