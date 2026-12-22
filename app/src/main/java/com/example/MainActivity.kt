package com.example

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.ObdViewModel
import com.example.ui.components.CommandsSheet
import com.example.ui.screens.CodesScreen
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LogScreen
import com.example.ui.theme.Obd2LeitorTheme
import com.example.ui.theme.Obd2Theme

enum class AppDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    CONNECT(
        labelRes = R.string.nav_connect,
        selectedIcon = Icons.Filled.Bluetooth,
        unselectedIcon = Icons.Outlined.Bluetooth,
        testTag = "nav_connect",
    ),
    DASHBOARD(
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Filled.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        testTag = "nav_dashboard",
    ),
    CODES(
        labelRes = R.string.nav_codes,
        selectedIcon = Icons.Filled.Warning,
        unselectedIcon = Icons.Outlined.WarningAmber,
        testTag = "nav_codes",
    ),
    LOG(
        labelRes = R.string.nav_log,
        selectedIcon = Icons.Filled.Terminal,
        unselectedIcon = Icons.Outlined.Terminal,
        testTag = "nav_log",
    ),
}

class MainActivity : ComponentActivity() {

    private val viewModel: ObdViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Obd2LeitorTheme(darkTheme = true) {
                Obd2LeitorApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshBluetoothAndAdapters(logRefresh = false)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Obd2LeitorApp(viewModel: ObdViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val frames by viewModel.frames.collectAsStateWithLifecycle()
    val savedDtcs by viewModel.savedDtcs.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val totalStoreBytes by viewModel.totalStoreBytes.collectAsStateWithLifecycle()
    val liveData by viewModel.liveData.collectAsStateWithLifecycle()
    val extraPids by viewModel.extraPids.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppDestination.CONNECT) }
    var showCommandsSheet by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshBluetoothAndAdapters()
    }

    val exportCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportCaptureTo(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Voltar das abas secundárias retorna para Conexão
    BackHandler(enabled = currentTab != AppDestination.CONNECT) {
        currentTab = AppDestination.CONNECT
    }

    val filteredFrames = remember(frames, uiState.logFilter) {
        viewModel.filterFrames(frames, uiState.logFilter)
    }

    val requestPermissionAction: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            viewModel.refreshBluetoothAndAdapters()
        }
    }

    val enableBluetoothAction: () -> Unit = {
        runCatching {
            enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            }
        }
    }

    val openBluetoothSettingsAction: () -> Unit = {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        if (uiState.isConnected) Obd2Theme.diagnostic.success
                                        else MaterialTheme.colorScheme.primary,
                                    ),
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    DestinationIcon(
                                        dest = dest,
                                        selected = selected,
                                        dtcCount = uiState.dtcItems.size,
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    DestinationIcon(
                                        dest = dest,
                                        selected = selected,
                                        dtcCount = uiState.dtcItems.size,
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize(),
                    ) {
                        when (currentTab) {
                            AppDestination.CONNECT -> ConnectScreen(
                                uiState = uiState,
                                onRefresh = { viewModel.refreshBluetoothAndAdapters() },
                                onRequestPermission = requestPermissionAction,
                                onEnableBluetooth = enableBluetoothAction,
                                onOpenBluetoothSettings = openBluetoothSettingsAction,
                                onSelectAdapter = { viewModel.selectAdapter(it) },
                                onConnect = { viewModel.connectSelected() },
                                onDisconnect = { viewModel.disconnect() },
                                onGoToCodes = { currentTab = AppDestination.CODES },
                                onOpenCommands = { currentTab = AppDestination.DASHBOARD },
                            )

                            AppDestination.DASHBOARD -> DashboardScreen(
                                isConnected = uiState.isConnected,
                                liveState = liveData,
                                extraPidsState = extraPids,
                                onTogglePolling = { viewModel.toggleLivePolling() },
                                onReadExtraPid = { cmd -> viewModel.readExtraPid(cmd) },
                                onReadAllExtraPids = { cmds -> viewModel.readAllExtraPids(cmds) },
                                onGoToConnect = { currentTab = AppDestination.CONNECT },
                                onOpenPids = { showCommandsSheet = true },
                            )

                            AppDestination.CODES -> CodesScreen(
                                uiState = uiState,
                                savedDtcs = savedDtcs,
                                onSelectViewMode = { viewModel.setCodesViewMode(it) },
                                onReadCodes = { viewModel.readConfirmedCodes() },
                                onRequestClearCodes = { viewModel.requestClearCodesDialog() },
                                onConfirmClearCodes = { viewModel.confirmClearCodes() },
                                onDismissClearCodes = { viewModel.dismissClearCodesDialog() },
                                onToggleExpand = { viewModel.toggleDtcExpanded(it) },
                                onToggleSavedExpand = { viewModel.toggleSavedDtcExpanded(it) },
                                onSaveDtcNote = { code, note -> viewModel.updateSavedDtcNote(code, note) },
                                onRequestClearArchive = { viewModel.requestClearSavedArchiveDialog() },
                                onConfirmClearArchive = { viewModel.confirmClearSavedArchive() },
                                onDismissClearArchive = { viewModel.dismissClearSavedArchiveDialog() },
                                onSelectFilter = { viewModel.setCodesFilter(it) },
                                onGoToConnect = { currentTab = AppDestination.CONNECT },
                            )

                            AppDestination.LOG -> LogScreen(
                                uiState = uiState,
                                filteredFrames = filteredFrames,
                                totalFrameCount = frames.size,
                                sessionCount = sessions.size,
                                savedDtcCount = savedDtcs.size,
                                totalBytes = totalStoreBytes,
                                onSelectFilter = { viewModel.setLogFilter(it) },
                                onToggleHex = { viewModel.toggleShowHexInLog() },
                                onManualCommandChange = { viewModel.updateManualCommand(it) },
                                onSendManualCommand = { viewModel.sendManualCommand(it) },
                                onExportFormat = { format ->
                                    val fileName = viewModel.prepareExport(format)
                                    exportCaptureLauncher.launch(fileName)
                                },
                                onRequestClearLog = { viewModel.requestClearLogDialog() },
                                onConfirmClearLog = { viewModel.confirmClearLog() },
                                onDismissClearLog = { viewModel.dismissClearLogDialog() },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCommandsSheet) {
        CommandsSheet(
            isConnected = uiState.isConnected,
            isBusy = uiState.isBusyManualCmd,
            recentFrames = frames,
            onSendCommand = { cmd -> viewModel.sendManualCommand(cmd) },
            onOpenLog = { currentTab = AppDestination.LOG },
            onDismiss = { showCommandsSheet = false },
        )
    }
}

@Composable
private fun DestinationIcon(
    dest: AppDestination,
    selected: Boolean,
    dtcCount: Int,
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest == AppDestination.CODES && dtcCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = Obd2Theme.diagnostic.warning,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ) {
                    Text(if (dtcCount > 99) "99+" else "$dtcCount")
                }
            },
        ) {
            Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
    }
}
