package com.sky22333.netboot

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri
import androidx.compose.ui.platform.LocalContext
import com.sky22333.netboot.runtime.hasLocalNetworkPermission
import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.ExitTransition
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.UsbOff
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.selection.SelectionContainer
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.sky22333.netboot.data.BootMode
import com.sky22333.netboot.data.DownloadState
import com.sky22333.netboot.data.IsoArchitecture
import com.sky22333.netboot.data.IsoLanguage
import com.sky22333.netboot.data.IsoState
import com.sky22333.netboot.data.RuntimeEventEntity
import com.sky22333.netboot.data.WindowsVersion
import com.sky22333.netboot.data.UsbPreparationStage
import com.sky22333.netboot.data.isBootFileUsable
import com.sky22333.netboot.runtime.RuntimeState
import com.sky22333.netboot.runtime.NetworkAdapter
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import java.util.Date
import java.text.DateFormat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { NetBootApp(viewModel) }
    }
}

/** Match system bars and icon contrast to the active Miuix theme. */
@Composable
private fun SetSystemBarsToMiuixTheme() {
    val background = MiuixTheme.colorScheme.background
    val view = LocalView.current
    if (view.isInEditMode) return
    val darkBackground = background.luminance() < 0.5f
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        window.setBackgroundDrawable(ColorDrawable(background.toArgb()))
        // Required on API 26–34; deprecated on API 35+.
        @Suppress("DEPRECATION")
        window.navigationBarColor = background.toArgb()
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightNavigationBars = !darkBackground
        controller.isAppearanceLightStatusBars = !darkBackground
    }
}

@Composable
private fun NetBootApp(viewModel: MainViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val mode = when (settings.themeMode) {
        1 -> ColorSchemeMode.Light
        2 -> ColorSchemeMode.Dark
        else -> ColorSchemeMode.System
    }
    MiuixTheme(
        controller = remember(mode) {
            ThemeController(
                colorSchemeMode = mode,
                lightColors = appColors(false),
                darkColors = appColors(true),
            )
        },
    ) {
        SetSystemBarsToMiuixTheme()
        MainShell(viewModel)
    }
}

@Composable
private fun MainShell(viewModel: MainViewModel) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var pxeForm by rememberSaveable(stateSaver = PxeFormState.Saver) { mutableStateOf(PxeFormState()) }
    val defaultScript by viewModel.defaultIpxeScript.collectAsStateWithLifecycle()
    LaunchedEffect(defaultScript) {
        if (pxeForm.script.isEmpty() && defaultScript.isNotEmpty()) pxeForm = pxeForm.copy(script = defaultScript)
    }
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val adapters by viewModel.networkAdapters.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.RESUMED)
    LaunchedEffect(profiles, adapters) { pxeForm = pxeForm.reconcile(profiles.firstOrNull(), adapters) }
    var editingScript by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val titles = listOf(R.string.home, R.string.images, R.string.pxe, R.string.settings)
    val icons = listOf(Icons.Outlined.Home, Icons.Outlined.Image, Icons.Outlined.Lan, Icons.Outlined.Settings)
    val resources = LocalResources.current
    val pager = rememberPagerState(initialPage = selected, pageCount = { titles.size })
    val focusManager = LocalFocusManager.current
    LaunchedEffect(selected) {
        focusManager.clearFocus()
        pager.animateScrollToPage(selected)
    }
    val wide = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() >= 600.dp }
    RequestNotificationPermissionOnce()
    LaunchedEffect(Unit) {
        viewModel.messages.collect { code -> snackbar.showSnackbar(resources.getString(messageResource(code))) }
    }
    if (editingScript) {
        ScriptEditorScreen(pxeForm.script, { pxeForm = pxeForm.copy(script = it) }, { editingScript = false })
        return
    }
    Scaffold(
        topBar = { SmallTopAppBar(stringResource(if (selected == 0) R.string.app_name else titles[selected])) },
        bottomBar = {
            if (!wide) NavigationBar {
                titles.forEachIndexed { index, title ->
                    NavigationBarItem(selected == index, { selected = index }, icons[index], stringResource(title))
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Row(Modifier.fillMaxSize()) {
            if (wide) NavigationRail(modifier = Modifier.padding(padding)) {
                titles.forEachIndexed { index, title ->
                    NavigationRailItem(selected == index, { selected = index }, icons[index], stringResource(title))
                }
            }
            Box(Modifier.weight(1f).clipToBounds(), contentAlignment = Alignment.TopCenter) {
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                    beyondViewportPageCount = 1,
                    userScrollEnabled = false,
                ) { page ->
                    when (page) {
                        0 -> HomeScreen(viewModel, padding, onNavigate = { selected = it })
                        1 -> ImagesScreen(viewModel, padding)
                        2 -> PxeScreen(viewModel, padding, pxeForm, adapters, { pxeForm = it }, { editingScript = true })
                        else -> SettingsScreen(viewModel, padding)
                    }
                }
            }
        }
    }
}

/** Request notification permission on API 33+ to show service notifications. */
@Composable
private fun RequestNotificationPermissionOnce() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    var requested by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(requested) {
        if (!requested) {
            requested = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun ScriptEditorScreen(value: String, onSave: (String) -> Unit, onClose: () -> Unit) {
    var draft by rememberSaveable { mutableStateOf(value) }
    var confirmDiscard by remember { mutableStateOf(false) }
    fun requestClose() { if (draft != value) confirmDiscard = true else onClose() }
    BackHandler(onBack = ::requestClose)
    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = stringResource(R.string.ipxe_script),
                navigationIcon = {
                    CompactIconButton(
                        icon = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cancel),
                        onClick = ::requestClose,
                    )
                },
                actions = {
                    CompactIconButton(
                        icon = Icons.Outlined.Check,
                        contentDescription = stringResource(R.string.save),
                        onClick = { onSave(draft); onClose() },
                    )
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.script_draft_hint), fontSize = 12.sp)
        TextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth().weight(1f),
            label = stringResource(R.string.ipxe_script),
            textStyle = MiuixTheme.textStyles.body2.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
        )
        }
    }
    OverlayDialog(show = confirmDiscard, title = stringResource(R.string.discard_changes), summary = stringResource(R.string.discard_changes_detail), onDismissRequest = { confirmDiscard = false }) {
        ActionRow {
            CompactButton({ confirmDiscard = false }, Modifier.weight(1f)) { Text(stringResource(R.string.cancel)) }
            CompactButton(onClose, Modifier.weight(1f), destructive = true) { Text(stringResource(R.string.confirm)) }
        }
    }
}

@Composable
private fun HomeScreen(viewModel: MainViewModel, padding: PaddingValues, onNavigate: (Int) -> Unit) {
    val state by viewModel.runtime.collectAsStateWithLifecycle()
    val assets by viewModel.assets.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val activeDownloads = downloads.count { it.state in listOf(DownloadState.Queued, DownloadState.Running, DownloadState.Verifying) }
    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                insideMargin = PaddingValues(20.dp),
            ) {
                Text(stringResource(R.string.dashboard_title), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(if (state.networkRunning || state.usbAttached) R.string.dashboard_active else R.string.dashboard_ready),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (state.usbPreparing || state.usbAttached || state.usbRecoveryRequired || state.networkRunning) {
                    RuntimeControls(viewModel, Modifier.padding(top = 12.dp))
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.root_status, when (state.rootAvailable) {
                        true -> stringResource(R.string.available)
                        false -> stringResource(R.string.unavailable)
                        null -> stringResource(R.string.not_checked)
                    }),
                    modifier = Modifier.weight(1f), fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                CompactIconButton(Icons.Outlined.Refresh, stringResource(R.string.refresh_capabilities), viewModel::refreshCapabilities, enabled = !state.busy && !state.usbPreparing)
            }
        }
        if (state.usbUnsupported) {
            item {
                HintCard(
                    stringResource(R.string.usb_unsupported_summary, usbCapabilityReason(state.usbCapability?.reason)),
                )
            }
        }
        item { SectionTitle(stringResource(R.string.quick_actions)) }
        item {
            ActionRow {
                DashboardAction(Icons.Outlined.Image, stringResource(R.string.images), stringResource(R.string.image_dashboard_summary, assets.count { it.state == IsoState.Ready }, activeDownloads), Modifier.weight(1f)) { onNavigate(1) }
                DashboardAction(Icons.Outlined.Lan, stringResource(R.string.pxe), stringResource(if (state.networkRunning) R.string.active else R.string.ready_to_configure), Modifier.weight(1f)) { onNavigate(2) }
            }
        }
        state.errorCode?.let { error -> item { HintCard(runtimeErrorText(error), error = true) } }
    }
}

@Composable
private fun RuntimeControls(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.runtime.collectAsStateWithLifecycle()
    val assets by viewModel.assets.collectAsStateWithLifecycle()
    val activeFileName = assets.firstOrNull { it.id == state.activeIsoId }?.fileName
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.usbPreparing) {
            BasicComponent(
                title = stringResource(R.string.usb_installer),
                summary = activeFileName,
                insideMargin = PaddingValues(0.dp),
                endActions = {
                    CompactIconButton(Icons.Outlined.Close, stringResource(R.string.cancel), viewModel::cancelUsbPreparation)
                },
                bottomAction = { PreparationProgress(state) },
            )
        }
        if (state.usbAttached || state.usbRecoveryRequired) {
            BasicComponent(
                title = stringResource(R.string.usb_installer),
                summary = if (state.usbRecoveryRequired) runtimeErrorText("usb_restore_failed") else listOfNotNull(activeFileName, usbHostConnectedText(state.usbHostConnected)).joinToString("\n"),
                insideMargin = PaddingValues(0.dp),
                enabled = !state.busy,
                endActions = {
                    CompactIconButton(
                        icon = if (state.usbRecoveryRequired) Icons.Outlined.Refresh else Icons.Outlined.UsbOff,
                        contentDescription = stringResource(if (state.usbRecoveryRequired) R.string.retry_restore else R.string.detach_usb),
                        onClick = viewModel::detachIso,
                        enabled = !state.busy,
                    )
                },
            )
        }
        if (state.networkRunning) {
            BasicComponent(
                title = stringResource(R.string.pxe_service),
                insideMargin = PaddingValues(0.dp),
                enabled = !state.busy,
                endActions = {
                    CompactIconButton(Icons.Outlined.StopCircle, stringResource(R.string.stop_pxe), viewModel::stopNetwork, enabled = !state.busy)
                },
            )
        }
    }
}

@Composable
private fun DashboardAction(icon: ImageVector, title: String, summary: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier,
        cornerRadius = 20.dp,
        insideMargin = PaddingValues(16.dp),
        onClick = onClick,
        showIndication = true,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(24.dp), tint = MiuixTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(summary, fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
        }
    }
}

@Composable
private fun ImagesScreen(viewModel: MainViewModel, padding: PaddingValues) {
    val assets by viewModel.assets.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val runtime by viewModel.runtime.collectAsStateWithLifecycle()
    val downloadCreationBusy by viewModel.downloadCreationBusy.collectAsStateWithLifecycle()
    val importProgress by viewModel.importProgress.collectAsStateWithLifecycle()
    val driverImport by viewModel.driverImport.collectAsStateWithLifecycle()
    var driverAssetId by rememberSaveable { mutableStateOf<String?>(null) }
    var driverPickerAssetId by rememberSaveable { mutableStateOf<String?>(null) }
    val driverFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = driverPickerAssetId
        if (uri != null && id != null) viewModel.changeDrivers(id, uri)
        driverPickerAssetId = null
    }
    val driverDirectoryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val id = driverPickerAssetId
        if (uri != null && id != null) viewModel.changeDrivers(id, uri)
        driverPickerAssetId = null
    }
    var version by rememberSaveable { mutableStateOf(WindowsVersion.Windows11) }
    var language by rememberSaveable { mutableStateOf(IsoLanguage.Chinese) }
    var architecture by rememberSaveable { mutableStateOf(IsoArchitecture.X64) }
    var pendingAttach by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    var pendingCancel by remember { mutableStateOf<String?>(null) }
    var detailAssetId by rememberSaveable { mutableStateOf<String?>(null) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::importIso) }
    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SectionTitle(stringResource(R.string.download_official)) }
        item {
            CompactCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                OverlayDropdownPreference(items = WindowsVersion.entries.map { it.product }, selectedIndex = version.ordinal, title = stringResource(R.string.windows_version), onSelectedIndexChange = {
                    version = WindowsVersion.entries[it]
                    if (version == WindowsVersion.Windows10) architecture = IsoArchitecture.X64
                })
                OverlayDropdownPreference(items = listOf(stringResource(R.string.iso_chinese), stringResource(R.string.iso_english)), selectedIndex = language.ordinal, title = stringResource(R.string.language), onSelectedIndexChange = { language = IsoLanguage.entries[it] })
                OverlayDropdownPreference(items = IsoArchitecture.entries.map { it.name }, selectedIndex = architecture.ordinal, title = stringResource(R.string.architecture), enabled = version == WindowsVersion.Windows11, onSelectedIndexChange = {
                    architecture = IsoArchitecture.entries[it]
                })
            }
        }
        item {
            ActionRow {
                CompactButton({ viewModel.download(version, language, architecture) }, Modifier.weight(1f), enabled = !downloadCreationBusy) { Text(stringResource(if (downloadCreationBusy) R.string.resolving_link else R.string.download_official)) }
                CompactButton({ importLauncher.launch(arrayOf("application/x-iso9660-image", "application/octet-stream")) }, Modifier.weight(1f)) { Text(stringResource(R.string.import_iso)) }
            }
        }
        if (downloads.isNotEmpty()) item { SectionTitle(stringResource(R.string.download_tasks)) }
        items(downloads, key = { "download:${it.id}" }) { task ->
            CompactCard(Modifier.fillMaxWidth().animateItem(placementSpec = spring(dampingRatio = 1f, stiffness = 600f))) {
                Text(assets.firstOrNull { it.id == task.isoAssetId }?.fileName.orEmpty(), fontWeight = FontWeight.Medium)
                Text(downloadStateText(task.state), fontSize = 13.sp)
                if (task.state == DownloadState.Verifying) {
                    LinearProgressIndicator()
                } else if (task.totalBytes > 0) {
                    LinearProgressIndicator(progress = (task.downloadedBytes.toFloat() / task.totalBytes).coerceIn(0f, 1f))
                    Text(stringResource(R.string.transfer_progress, formatBytes(task.downloadedBytes), formatBytes(task.totalBytes)), fontSize = 12.sp)
                }
                task.errorCode?.let { Text(runtimeErrorText(it), fontSize = 12.sp, color = MiuixTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (task.state == DownloadState.Running || task.state == DownloadState.Verifying) {
                        CompactIconButton(Icons.Outlined.Pause, stringResource(R.string.pause), { viewModel.pauseDownload(task.id) })
                    }
                    if (task.state in listOf(DownloadState.Paused, DownloadState.Failed, DownloadState.Queued)) {
                        if (task.errorCode != "remote_file_changed") CompactIconButton(Icons.Outlined.PlayArrow, stringResource(R.string.resume), { viewModel.resumeDownload(task.id) })
                    }
                    CompactIconButton(Icons.Outlined.Close, stringResource(R.string.cancel), { pendingCancel = task.id })
                }
            }
        }
        item { SectionTitle(stringResource(R.string.managed_images)) }
        runtime.errorCode?.let { error -> item { HintCard(runtimeErrorText(error), error = true) } }
        if (runtime.usbUnsupported) {
            item {
                HintCard(
                    stringResource(R.string.usb_unsupported_summary, usbCapabilityReason(runtime.usbCapability?.reason)),
                )
            }
        }
        if (runtime.usbRecoveryRequired) item { RuntimeControls(viewModel) }
        if (assets.isEmpty()) item { Text(stringResource(R.string.no_images)) }
        items(assets.filter { asset -> downloads.none { it.isoAssetId == asset.id } }, key = { "asset:${it.id}" }) { asset ->
            CompactCard(Modifier.fillMaxWidth().animateItem(placementSpec = spring(dampingRatio = 1f, stiffness = 600f))) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(asset.fileName, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                        Text(stringResource(R.string.image_summary, formatBytes(asset.fileSize), imageStateText(asset.state)), fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                    if (asset.sha256.isNotBlank()) CompactIconButton(Icons.Outlined.Info, stringResource(R.string.image_details), { detailAssetId = asset.id })
                }
                importProgress[asset.id]?.let { progress ->
                    Text(stringResource(if (progress.verifying) R.string.state_verifying else R.string.state_importing), fontSize = 13.sp)
                    if (progress.total > 0) {
                        LinearProgressIndicator(progress = (progress.bytes.toFloat() / progress.total).coerceIn(0f, 1f))
                        Text(stringResource(R.string.transfer_progress, formatBytes(progress.bytes), formatBytes(progress.total)), fontSize = 12.sp)
                    } else Text(formatBytes(progress.bytes), fontSize = 12.sp)
                    CompactIconButton(Icons.Outlined.Close, stringResource(R.string.cancel), { viewModel.cancelImport(asset.id) })
                }
                if (asset.source == "import" && asset.state == IsoState.Failed) {
                    Text(stringResource(R.string.import_retry_detail), fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    CompactIconButton(Icons.Outlined.FolderOpen, stringResource(R.string.import_again), { importLauncher.launch(arrayOf("application/x-iso9660-image", "application/octet-stream")) })
                }
                if (runtime.activeIsoId == asset.id && runtime.usbPreparing) {
                    PreparationProgress(runtime)
                    CompactIconButton(Icons.Outlined.Close, stringResource(R.string.cancel), viewModel::cancelUsbPreparation)
                }
                if (runtime.activeIsoId == asset.id && runtime.usbAttached) {
                    Text(usbHostConnectedText(runtime.usbHostConnected), fontSize = 13.sp, color = MiuixTheme.colorScheme.primary)
                    Text(stringResource(if (runtime.usbDiskMode) R.string.usb_disk_mode else R.string.usb_optical_mode), fontSize = 13.sp)
                }
                if (asset.driverName.isNotBlank()) Text(stringResource(R.string.usb_drivers_name, asset.driverName), fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                AnimatedVisibility(visible = driverImport?.assetId == asset.id, enter = fadeIn(tween(160)), exit = ExitTransition.None) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.usb_drivers_importing, formatBytes(driverImport?.bytes ?: 0)), Modifier.weight(1f), fontSize = 13.sp)
                        CompactIconButton(Icons.Outlined.Close, stringResource(R.string.cancel), viewModel::cancelDriverImport)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (asset.state == IsoState.Ready) CompactIconButton(Icons.Outlined.Extension, stringResource(R.string.usb_drivers), { driverAssetId = asset.id }, enabled = !runtime.busy && !runtime.usbPreparing && !runtime.usbAttached && !runtime.usbRecoveryRequired)
                    if (asset.state == IsoState.Ready && runtime.activeIsoId != asset.id) CompactIconButton(Icons.Outlined.Usb, stringResource(R.string.attach_usb), { pendingAttach = asset.id }, enabled = driverImport == null && !runtime.usbUnsupported && !runtime.busy && !runtime.usbPreparing && !runtime.usbAttached && !runtime.usbRecoveryRequired)
                    if (runtime.activeIsoId == asset.id && runtime.usbAttached) CompactIconButton(Icons.Outlined.UsbOff, stringResource(R.string.detach_usb), viewModel::detachIso, enabled = !runtime.busy)
                    if (runtime.activeIsoId != asset.id) CompactIconButton(Icons.Outlined.Delete, stringResource(R.string.delete), { pendingDelete = asset.id }, enabled = driverImport == null && !runtime.busy && !runtime.usbPreparing && !runtime.usbRecoveryRequired && asset.state !in listOf(IsoState.Downloading, IsoState.Verifying, IsoState.Importing))
                }
            }
        }
    }
    val driverAsset = assets.firstOrNull { it.id == driverAssetId }
    OverlayDialog(show = driverAsset != null, title = stringResource(R.string.usb_drivers), summary = stringResource(R.string.usb_drivers_detail), onDismissRequest = { driverAssetId = null }) {
        driverAsset?.let { asset ->
            Column(
                Modifier.heightIn(max = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() * 0.55f }).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(asset.driverName.ifEmpty { stringResource(R.string.usb_drivers_empty) })
                if (driverImport?.assetId == asset.id) {
                    Text(stringResource(R.string.usb_drivers_importing, formatBytes(driverImport?.bytes ?: 0)))
                    CompactIconButton(Icons.Outlined.Close, stringResource(R.string.cancel), viewModel::cancelDriverImport)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        CompactIconButton(Icons.Outlined.Add, stringResource(R.string.usb_drivers_zip), {
                            driverPickerAssetId = asset.id
                            driverFileLauncher.launch(arrayOf("*/*"))
                        }, enabled = driverImport == null && !runtime.busy && !runtime.usbPreparing && !runtime.usbAttached)
                        CompactIconButton(Icons.Outlined.FolderOpen, stringResource(R.string.usb_drivers_folder), {
                            driverPickerAssetId = asset.id
                            driverDirectoryLauncher.launch(null)
                        }, enabled = driverImport == null && !runtime.busy && !runtime.usbPreparing && !runtime.usbAttached)
                        if (asset.driverHash.isNotEmpty()) CompactIconButton(Icons.Outlined.Delete, stringResource(R.string.usb_drivers_remove), {
                            viewModel.changeDrivers(asset.id, null)
                        }, enabled = driverImport == null && !runtime.busy && !runtime.usbPreparing && !runtime.usbAttached)
                    }
                }
            }
        }
    }
    val detailAsset = assets.firstOrNull { it.id == detailAssetId }
    OverlayDialog(show = detailAsset != null, title = stringResource(R.string.image_details), onDismissRequest = { detailAssetId = null }) {
        detailAsset?.let { asset ->
            key(asset.id) {
                val volumeLabel by produceState<String?>(null) { value = viewModel.imageVolumeLabel(asset.id) }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SelectionContainer {
                        Column(
                            Modifier.heightIn(max = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() * 0.55f })
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ImageDetailField(stringResource(R.string.image_file_name), asset.fileName)
                            ImageDetailField(stringResource(R.string.image_size), formatBytes(asset.fileSize))
                            ImageDetailField(stringResource(R.string.image_source), stringResource(if (asset.source == "microsoft") R.string.download_official else R.string.image_source_import))
                            ImageDetailField(stringResource(R.string.image_added), DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(asset.createdAt)))
                            if (asset.source == "microsoft") {
                                if (asset.product.isNotBlank()) ImageDetailField(stringResource(R.string.image_system), asset.product)
                                IsoArchitecture.entries.firstOrNull { it.name == asset.architecture }?.let {
                                    ImageDetailField(stringResource(R.string.architecture), it.name)
                                }
                                IsoLanguage.entries.firstOrNull { it.name == asset.language }?.let {
                                    ImageDetailField(stringResource(R.string.language), stringResource(if (it == IsoLanguage.Chinese) R.string.iso_chinese else R.string.iso_english))
                                }
                            }
                            volumeLabel?.let { ImageDetailField(stringResource(R.string.image_volume_label), it) }
                            ImageDetailField(stringResource(R.string.image_sha256), asset.sha256, monospace = true)
                        }
                    }
                    CompactButton({ detailAssetId = null }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.close)) }
                }
            }
        }
    }
    OverlayDialog(
        show = pendingAttach != null,
        title = stringResource(R.string.usb_confirmation_title),
        summary = stringResource(R.string.usb_confirmation_detail),
        onDismissRequest = { pendingAttach = null },
    ) {
        ActionRow {
            CompactButton({ pendingAttach = null }, Modifier.weight(1f)) { Text(stringResource(R.string.cancel)) }
            CompactButton({ pendingAttach?.let(viewModel::attachIso); pendingAttach = null }, Modifier.weight(1f)) { Text(stringResource(R.string.usb_confirmation_action)) }
        }
    }
    OverlayDialog(
        show = pendingCancel != null,
        title = stringResource(R.string.cancel_download_title),
        summary = stringResource(R.string.cancel_download_detail),
        onDismissRequest = { pendingCancel = null },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CompactButton({ pendingCancel?.let { viewModel.cancelDownload(it, false) }; pendingCancel = null }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.keep_partial)) }
            CompactButton({ pendingCancel?.let { viewModel.cancelDownload(it, true) }; pendingCancel = null }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.delete_partial)) }
        }
    }
    OverlayDialog(
        show = pendingDelete != null,
        title = stringResource(R.string.delete_image_title),
        summary = stringResource(R.string.delete_image_detail),
        onDismissRequest = { pendingDelete = null },
    ) {
        ActionRow {
            CompactButton({ pendingDelete = null }, Modifier.weight(1f)) { Text(stringResource(R.string.cancel)) }
            CompactButton({ pendingDelete?.let(viewModel::deleteIso); pendingDelete = null }, Modifier.weight(1f), destructive = true) { Text(stringResource(R.string.delete)) }
        }
    }
}

@Composable
private fun ImageDetailField(label: String, value: String, monospace: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        Text(value, fontSize = 13.sp, fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default)
    }
}

@Composable
private fun PreparationProgress(state: RuntimeState) {
    val label = when (state.preparationStage) {
        UsbPreparationStage.CopyFiles -> R.string.media_stage_copy
        UsbPreparationStage.ExtractWim -> R.string.media_stage_extract
        UsbPreparationStage.NormalizeWim -> R.string.media_stage_normalize
        UsbPreparationStage.SplitWim -> R.string.media_stage_split
        UsbPreparationStage.CopyParts -> R.string.media_stage_parts
        UsbPreparationStage.Verify -> R.string.media_stage_verify
        UsbPreparationStage.Finalize -> R.string.media_stage_finalize
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(label), fontSize = 13.sp)
        if (state.preparationTotal > 0) {
            LinearProgressIndicator(progress = (state.preparedBytes.toFloat() / state.preparationTotal).coerceIn(0f, 1f))
            Text(stringResource(R.string.transfer_progress, formatBytes(state.preparedBytes), formatBytes(state.preparationTotal)), fontSize = 12.sp)
        }
    }
}

@Composable
private fun PxeScreen(
    viewModel: MainViewModel,
    padding: PaddingValues,
    form: PxeFormState,
    adapters: List<NetworkAdapter>,
    onFormChanged: (PxeFormState) -> Unit,
    onEditScript: () -> Unit,
) {
    val runtime by viewModel.runtime.collectAsStateWithLifecycle()
    val pxeFiles by viewModel.pxeFiles.collectAsStateWithLifecycle()
    var pendingMode by remember { mutableStateOf<BootMode?>(null) }
    val context = LocalContext.current
    var permissionMode by rememberSaveable { mutableStateOf<String?>(null) }
    var showPermissionDenied by rememberSaveable { mutableStateOf(false) }
    val adapter = form.adapter?.takeIf { it in adapters }
    val adapterIndex = adapters.indexOf(adapter).coerceAtLeast(0)
    val selectedMode = form.mode
    val portValue = form.port.toIntOrNull()
    val bootFileValid = isBootFileUsable(form.bootFile, pxeFiles)
    val configurationValid = adapter != null && form.portValid && form.scriptValid && bootFileValid &&
        (selectedMode != BootMode.Dhcp || form.poolValid)
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) viewModel.importPxeFiles(uris)
    }

    fun startAuthorized(target: BootMode) {
        if (!configurationValid || runtime.busy || runtime.networkRunning) return
        val current = adapter
        val selectedPort = portValue ?: return
        viewModel.startNetwork(target, current, selectedPort, form.bootFile, form.script, form.poolStart, form.poolEnd)
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val target = permissionMode?.let(BootMode::fromWireValue)
        permissionMode = null
        if (granted && target != null) startAuthorized(target)
        else if (!granted) showPermissionDenied = true
    }

    fun launchStart(target: BootMode) {
        if (permissionMode != null) return
        if (context.hasLocalNetworkPermission()) startAuthorized(target)
        else {
            permissionMode = target.wireValue
            permissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            CompactCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                OverlayDropdownPreference(
                    title = stringResource(R.string.network_interface),
                    items = adapters.map { "${it.name} · ${it.address}/${it.prefixLength}" }.ifEmpty { listOf(stringResource(R.string.no_network_interface)) },
                    selectedIndex = adapterIndex.coerceIn(0, (adapters.size - 1).coerceAtLeast(0)),
                    enabled = adapters.isNotEmpty(),
                    onSelectedIndexChange = { onFormChanged(form.selectAdapter(adapters.getOrNull(it))) },
                )
            }
        }
        item {
            SectionTitle(stringResource(R.string.dhcp_mode))
        }
        item {
            ActionRow {
                listOf(BootMode.Proxy to R.string.proxy_dhcp, BootMode.Dhcp to R.string.full_dhcp).forEach { (mode, label) ->
                    CompactButton(
                        onClick = { onFormChanged(form.copy(mode = mode)) },
                        modifier = Modifier.weight(1f).semantics { selected = selectedMode == mode },
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(20.dp)) {
                                if (selectedMode == mode) Icon(Icons.Outlined.Check, null, Modifier.size(20.dp))
                            }
                            Text(stringResource(label), Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        item {
            TextField(form.port, { onFormChanged(form.copy(port = it.filter(Char::isDigit).take(5))) }, Modifier.fillMaxWidth(), label = stringResource(R.string.http_port), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }
        if (!form.portValid) item { HintCard(stringResource(R.string.http_port_invalid), error = true) }
        item { TextField(form.bootFile, { onFormChanged(form.copy(bootFile = it)) }, Modifier.fillMaxWidth(), label = stringResource(R.string.boot_file), singleLine = true) }
        item { Text(stringResource(R.string.boot_file_hint), fontSize = 12.sp) }
        if (!bootFileValid) item { HintCard(stringResource(R.string.boot_file_not_imported), error = true) }
        if (selectedMode == BootMode.Dhcp) {
            item { SectionTitle(stringResource(R.string.dhcp_pool)) }
            item { TextField(form.poolStart, { onFormChanged(form.copy(poolStart = it.filter { char -> char.isDigit() || char == '.' })) }, Modifier.fillMaxWidth(), label = stringResource(R.string.dhcp_pool_start), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) }
            item { TextField(form.poolEnd, { onFormChanged(form.copy(poolEnd = it.filter { char -> char.isDigit() || char == '.' })) }, Modifier.fillMaxWidth(), label = stringResource(R.string.dhcp_pool_end), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) }
        }
        if (selectedMode == BootMode.Dhcp && !form.poolValid) item { HintCard(stringResource(R.string.runtime_error_dhcp_pool), error = true) }
        item {
            CompactCard(Modifier.fillMaxWidth(), onClick = onEditScript) {
                Text(stringResource(R.string.ipxe_script), fontWeight = FontWeight.Medium)
                Text(form.script.lineSequence().take(3).joinToString("\n"), fontSize = 12.sp)
            }
        }
        if (!form.scriptValid) item { HintCard(stringResource(R.string.invalid_ipxe_script), error = true) }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.boot_files), Modifier.weight(1f), fontWeight = FontWeight.Medium, fontSize = 15.sp)
                CompactIconButton(Icons.Outlined.Add, stringResource(R.string.import_boot_files), { fileLauncher.launch(arrayOf("*/*")) })
            }
        }
        item {
            CompactCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                pxeFiles.forEach { file ->
                    CompactComponent(
                        title = file.name,
                        summary = if (file.builtIn) stringResource(R.string.built_in_file_summary, formatBytes(file.size)) else formatBytes(file.size),
                        onClick = { onFormChanged(form.copy(bootFile = file.name)) },
                        endActions = {
                            if (form.bootFile == file.name) Icon(Icons.Outlined.Check, stringResource(R.string.selected_file), Modifier.size(20.dp), tint = MiuixTheme.colorScheme.primary)
                            if (!file.builtIn) CompactIconButton(icon = Icons.Outlined.Delete, contentDescription = stringResource(R.string.delete), onClick = { viewModel.deletePxeFile(file.name) })
                        },
                    )
                }
            }
        }
        item {
            ActionRow {
                CompactButton({ adapter?.let { viewModel.saveProfile(selectedMode, it, portValue ?: 0, form.bootFile, form.script, form.poolStart, form.poolEnd) } }, Modifier.weight(1f), enabled = !runtime.busy && configurationValid) { Text(stringResource(R.string.save_configuration)) }
                CompactButton(
                    onClick = {
                        if (runtime.networkRunning) {
                            viewModel.stopNetwork()
                        } else if (selectedMode == BootMode.Dhcp) {
                            // A second address server can disrupt the LAN; require explicit consent.
                            pendingMode = BootMode.Dhcp
                        } else {
                            launchStart(BootMode.Proxy)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = permissionMode == null && !runtime.busy && (runtime.networkRunning || configurationValid),
                ) { Text(stringResource(if (runtime.networkRunning) R.string.stop_pxe else R.string.start_pxe)) }
            }
        }
        runtime.errorCode?.let { error -> item { HintCard(runtimeErrorText(error), error = true) } }
        item { Text(stringResource(R.string.pxe_files_hint), fontSize = 12.sp) }
    }

    OverlayDialog(
        show = showPermissionDenied,
        title = stringResource(R.string.local_network_permission_title),
        summary = stringResource(R.string.local_network_permission_required),
        onDismissRequest = { showPermissionDenied = false },
    ) {
        ActionRow {
            CompactButton({ showPermissionDenied = false }, Modifier.weight(1f)) { Text(stringResource(R.string.cancel)) }
            CompactButton({
                showPermissionDenied = false
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
            }, Modifier.weight(1f)) { Text(stringResource(R.string.open_app_settings)) }
        }
    }
    OverlayDialog(
        show = pendingMode != null,
        title = stringResource(R.string.full_dhcp_confirm_title),
        summary = stringResource(R.string.full_dhcp_confirm_detail),
        onDismissRequest = { pendingMode = null },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CompactButton({ pendingMode = null }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.cancel)) }
            CompactButton(
                {
                    val target = pendingMode
                    pendingMode = null
                    if (target != null) launchStart(target)
                },
                Modifier.fillMaxWidth(),
                enabled = configurationValid && !runtime.busy,
            ) { Text(stringResource(R.string.full_dhcp_confirm_action)) }
        }
    }
}

@Composable
private fun SettingsScreen(viewModel: MainViewModel, padding: PaddingValues) {
    val uriHandler = LocalUriHandler.current
    val openRepositoryLabel = stringResource(R.string.open_repository)
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var showAbout by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let(viewModel::exportLogs)
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SectionTitle(stringResource(R.string.general)) }
        item {
            CompactCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                OverlayDropdownPreference(items = listOf(R.string.system_theme, R.string.light_theme, R.string.dark_theme).map { stringResource(it) }, selectedIndex = settings.themeMode, title = stringResource(R.string.theme), onSelectedIndexChange = viewModel::setTheme)
                OverlayDropdownPreference(items = listOf("1", "2", "4", "8"), selectedIndex = listOf(1, 2, 4, 8).indexOf(settings.downloadConnections), title = stringResource(R.string.connections), onSelectedIndexChange = { viewModel.setConnections(listOf(1, 2, 4, 8)[it]) })
            }
        }
        item { SectionTitle(stringResource(R.string.diagnostics)) }
        item {
            CompactCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                CompactComponent(
                    title = stringResource(R.string.runtime_logs),
                    onClick = { showLogs = true },
                )
            }
        }
        item {
            CompactCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                CompactComponent(title = stringResource(R.string.about), onClick = { showAbout = true })
            }
        }
    }
    if (showLogs) {
        val events by viewModel.events.collectAsStateWithLifecycle()
        var showClearLogs by remember { mutableStateOf(false) }
        var followLogs by remember { mutableStateOf(true) }
        val logListState = rememberLazyListState()
        val chronologicalEvents = remember(events) { events.asReversed() }
        val draggingLogs by logListState.interactionSource.collectIsDraggedAsState()
        LaunchedEffect(draggingLogs) { if (draggingLogs) followLogs = false }
        LaunchedEffect(chronologicalEvents.lastOrNull()?.id, followLogs) {
            if (followLogs && chronologicalEvents.isNotEmpty()) {
                logListState.scrollToItem(chronologicalEvents.lastIndex)
            }
        }
        OverlayDialog(
            show = showLogs,
            title = stringResource(R.string.runtime_logs),
            onDismissRequest = { showLogs = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CompactIconButton(
                        icon = if (followLogs) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = stringResource(if (followLogs) R.string.pause_follow else R.string.follow_latest),
                        onClick = { followLogs = !followLogs },
                    )
                    CompactIconButton(
                        icon = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.copy_logs),
                        onClick = viewModel::copyLogs,
                        enabled = events.isNotEmpty(),
                    )
                    CompactIconButton(
                        icon = Icons.Outlined.SaveAlt,
                        contentDescription = stringResource(R.string.export_logs),
                        onClick = { exportLauncher.launch("netboot-${System.currentTimeMillis()}.log") },
                    )
                    CompactIconButton(
                        icon = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.clear_logs),
                        onClick = { showClearLogs = true },
                        enabled = events.isNotEmpty(),
                    )
                    CompactIconButton(
                        icon = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.close),
                        onClick = { showLogs = false },
                    )
                }
                Card(
                    // Miuix does not cap dialog height on phones; bound it so logs can scroll.
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() * 0.55f }),
                    cornerRadius = 16.dp,
                    insideMargin = PaddingValues(0.dp),
                    colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
                ) {
                    if (chronologicalEvents.isEmpty()) {
                        Text(
                            stringResource(R.string.no_logs),
                            modifier = Modifier.padding(14.dp),
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    } else {
                        LazyColumn(state = logListState, modifier = Modifier.fillMaxWidth()) {
                            items(chronologicalEvents, key = { "log:${it.id}" }) { event -> LogLine(event) }
                        }
                    }
                }
            }
        }
        OverlayDialog(
            show = showClearLogs,
            title = stringResource(R.string.clear_logs_title),
            summary = stringResource(R.string.clear_logs_detail),
            onDismissRequest = { showClearLogs = false },
        ) {
            ActionRow {
                CompactButton({ showClearLogs = false }, Modifier.weight(1f)) { Text(stringResource(R.string.cancel)) }
                CompactButton({ viewModel.clearLogs(); showClearLogs = false }, Modifier.weight(1f), destructive = true) { Text(stringResource(R.string.clear_logs)) }
            }
        }
    }
    OverlayDialog(
        show = showAbout,
        title = stringResource(R.string.about),
        onDismissRequest = { showAbout = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                modifier = Modifier
                    .heightIn(max = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() * 0.55f })
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.app_name), fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.about_description), fontSize = 13.sp)
                Text(stringResource(R.string.pxe_recommendation), fontSize = 13.sp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = openRepositoryLabel) {
                            uriHandler.openUri("https://github.com/sky22333/netboot-android")
                        }
                        .heightIn(min = 48.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
                        color = MiuixTheme.colorScheme.primary,
                        fontSize = 13.sp,
                    )
                }
            }
            CompactButton({ showAbout = false }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.close)) }
        }
    }
}

@Composable
private fun LogLine(event: RuntimeEventEntity) {
    val scheme = MiuixTheme.colorScheme
    val arguments = remember(event.argumentsJson) {
        runCatching {
            Json.parseToJsonElement(event.argumentsJson).jsonObject.mapValues { it.value.jsonPrimitive.content }
        }.getOrDefault(emptyMap())
    }
    val color = if (event.severity == "error") scheme.error else scheme.onSurface
    Column(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                android.text.format.DateFormat.format("HH:mm:ss", event.timestamp).toString(),
                fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                color = scheme.onSurfaceVariantSummary,
            )
            if (event.severity == "warning") Icon(Icons.Outlined.WarningAmber, stringResource(R.string.log_warning), Modifier.size(16.dp), tint = color)
            Text("${event.source.uppercase()} · ${logEventTitle(event.eventCode)}", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = color)
        }
        logEventDetail(event.eventCode, arguments).takeIf(String::isNotBlank)?.let {
            Text(it, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = scheme.onSurfaceVariantSummary)
        }
    }
}

@Composable
private fun logEventTitle(code: String): String = stringResource(
    when (code) {
        "netboot_started" -> R.string.log_service_started
        "netboot_stopped" -> R.string.log_service_stopped
        "http_failed" -> R.string.log_service_failed
        "dhcp_response" -> R.string.log_dhcp_response
        "boot_file_unsupported" -> R.string.log_dhcp_boot_file_unsupported
        "dhcp_response_failed" -> R.string.log_dhcp_failed
        "request_rejected" -> R.string.log_request_rejected
        "offer_taken_by_other_server" -> R.string.log_dhcp_offer_taken
        "file_unavailable" -> R.string.log_file_unavailable
        "transfer_started" -> R.string.log_transfer_started
        "transfer_timeout" -> R.string.log_transfer_timeout
        "transfer_failed" -> R.string.log_transfer_failed
        "transfer_cancelled" -> R.string.log_transfer_cancelled
        "transfer_peer_stopped" -> R.string.log_transfer_peer_stopped
        "file_served" -> R.string.log_transfer_completed
        "http_request" -> R.string.log_http_request
        "iso_boot_image" -> R.string.log_iso_boot_image
        "operation_failed" -> R.string.log_operation_failed
        "usb_restored" -> R.string.log_usb_restored
        "usb_restore_failed" -> R.string.log_usb_restore_failed
        else -> R.string.log_event
    },
)

private fun logEventDetail(code: String, values: Map<String, String>): String = when (code) {
    "dhcp_response" -> listOfNotNull(values["client"], values["architecture"], values["bootFile"], values["remote"]).joinToString(" · ")
    "transfer_started", "file_served", "transfer_timeout", "transfer_failed", "transfer_cancelled", "transfer_peer_stopped", "file_unavailable" -> (listOfNotNull(
        values["client"], values["path"], values["bytes"]?.toLongOrNull()?.let(::formatBytes),
        values["duration"]?.let { "${it}ms" },
    ) + values.filterKeys { it !in setOf("client", "path", "bytes", "duration") }
        .toSortedMap().map { (key, value) -> "$key=$value" }).joinToString(" · ")
    "http_request" -> listOfNotNull(
        values["client"], listOfNotNull(values["method"], values["path"]).joinToString(" ").takeIf(String::isNotBlank),
        values["status"], values["bytes"]?.toLongOrNull()?.let(::formatBytes), values["duration"]?.let { "${it}ms" },
        values["idleMs"]?.let { "${it}ms" },
        values["range"]?.takeIf(String::isNotBlank),
    ).joinToString(" · ")
    "usb_restore_failed" -> values["steps"].orEmpty()
    else -> values.toSortedMap().entries.joinToString(" · ") { "${it.key}=${it.value}" }
}

@Composable
private fun ActionRow(content: @Composable FlowRowScope.() -> Unit) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        FlowRow(
            Modifier.fillMaxWidth(),
            maxItemsInEachRow = if (maxWidth / fontScale < 320.dp) 1 else 2,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun CompactCard(
    modifier: Modifier = Modifier,
    insideMargin: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = Card(
    modifier = modifier,
    cornerRadius = 16.dp,
    insideMargin = insideMargin,
    onClick = onClick,
    showIndication = onClick != null,
    content = { Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content) },
)

@Composable
private fun HintCard(text: String, error: Boolean = false) {
    val scheme = MiuixTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(12.dp),
        colors = CardDefaults.defaultColors(
            color = if (error) scheme.errorContainer else scheme.surfaceContainer,
            contentColor = if (error) scheme.onErrorContainer else scheme.onSurfaceContainer,
        ),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Icon(if (error) Icons.Outlined.WarningAmber else Icons.Outlined.Info, null, Modifier.size(20.dp))
            Text(text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun CompactButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) = Button(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    colors = when {
        destructive -> ButtonDefaults.buttonColors(color = MiuixTheme.colorScheme.errorContainer, contentColor = MiuixTheme.colorScheme.onErrorContainer)
        else -> ButtonDefaults.buttonColors()
    },
    cornerRadius = 24.dp,
    minHeight = 48.dp,
    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    content = content,
)

@Composable
private fun CompactIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = IconButton(
    onClick = onClick,
    modifier = modifier.semantics { if (!enabled) disabled() },
    enabled = enabled,
    minWidth = 48.dp,
    minHeight = 48.dp,
    cornerRadius = 24.dp,
) {
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        modifier = Modifier.size(24.dp),
        tint = if (enabled) {
            MiuixTheme.colorScheme.onSurface
        } else {
            MiuixTheme.colorScheme.disabledOnSurface
        },
    )
}

@Composable
private fun CompactComponent(
    title: String,
    summary: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    endActions: @Composable (RowScope.() -> Unit)? = null,
) = BasicComponent(
    title = title,
    summary = summary,
    enabled = enabled,
    onClick = onClick,
    endActions = endActions,
    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
)

@Composable
private fun SectionTitle(text: String) = Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp)

@Composable
private fun downloadStateText(state: String): String = stringResource(
    when (state) {
        DownloadState.Queued -> R.string.state_queued
        DownloadState.Running -> R.string.state_running
        DownloadState.Paused -> R.string.state_paused
        DownloadState.Verifying -> R.string.state_verifying
        DownloadState.Failed -> R.string.state_failed
        else -> error("Unexpected visible download state: $state")
    },
)

@Composable
private fun imageStateText(state: String): String = stringResource(
    when (state) {
        IsoState.Importing -> R.string.state_importing
        IsoState.Downloading -> R.string.state_running
        IsoState.Verifying -> R.string.state_verifying
        IsoState.Ready -> R.string.state_ready
        else -> R.string.state_failed
    },
)

@Composable
private fun runtimeErrorText(code: String): String = stringResource(
    when (code) {
        "drivers_missing" -> R.string.drivers_missing
        "drivers_invalid" -> R.string.drivers_invalid
        "drivers_directory_exists" -> R.string.drivers_directory_exists
        "drivers_unsupported_image" -> R.string.drivers_unsupported_image
        "root_unavailable" -> R.string.runtime_error_root
        "remote_file_changed" -> R.string.remote_file_changed
        "range_mismatch", "invalid_content_range", "size_mismatch" -> R.string.download_integrity_failed
        "network_or_storage_error" -> R.string.download_connection_failed
        "broker_start_failed" -> R.string.runtime_error_broker
        "broker_disconnected" -> R.string.runtime_error_disconnected
        "network_interface_changed" -> R.string.runtime_error_network_changed
        "local_network_permission_required" -> R.string.local_network_permission_required
        "network_already_running" -> R.string.runtime_error_already_running
        "http_port_unavailable" -> R.string.runtime_error_http_port
        "tftp_port_unavailable" -> R.string.runtime_error_tftp_port
        "dhcp_port_unavailable" -> R.string.runtime_error_dhcp_port
        "usb_restore_failed" -> R.string.runtime_error_usb_restore
        "configfs_unavailable", "configfs_not_writable", "udc_unavailable",
        "active_gadget_unavailable", "gadget_read_only",
        -> R.string.runtime_error_usb_unsupported
        "lun_node_missing" -> R.string.runtime_error_usb_lun
        "usb_attach_failed", "usb_unbind_failed" -> R.string.runtime_error_usb_link
        "backing_file_mismatch" -> R.string.runtime_error_usb_backing
        "media_large_nonhybrid", "media_optical_limit" -> R.string.media_large_nonhybrid
        "media_storage_required", "insufficient_storage" -> R.string.media_storage_required
        "media_invalid_iso" -> R.string.media_invalid_image
        "media_udf_unreadable", "media_windows_layout" -> R.string.media_windows_layout
        "media_invalid_disk", "media_not_regular", "media_source_changed", "media_not_windows" -> R.string.media_invalid
        "media_file_too_large" -> R.string.media_file_too_large
        "media_io_failed", "media_read_failed", "media_write_failed", "media_format_failed", "media_wim_failed", "media_memory_failed", "media_verify_failed", "media_cleanup_failed", "media_root_forbidden" -> R.string.media_failed
        "iso_outside_private_storage", "iso_symlink_rejected", "iso_not_regular_file", "not_iso" -> R.string.runtime_error_iso_rejected
        "invalid_dhcp_pool" -> R.string.runtime_error_dhcp_pool
        else -> R.string.runtime_error_generic
    },
)

@Composable
private fun usbCapabilityReason(code: String?): String = stringResource(
    when (code) {
        "configfs_unavailable" -> R.string.usb_reason_configfs_missing
        "configfs_not_writable" -> R.string.usb_reason_configfs_readonly
        "udc_unavailable" -> R.string.usb_reason_udc
        "active_gadget_unavailable" -> R.string.usb_reason_no_active_gadget
        "gadget_read_only" -> R.string.usb_reason_gadget_readonly
        else -> R.string.runtime_error_usb_unsupported
    },
)

@Composable
private fun usbHostConnectedText(hostConnected: Boolean): String =
    stringResource(if (hostConnected) R.string.usb_state_host_connected else R.string.usb_state_mapped) +
        "\n" + stringResource(R.string.usb_attached_warning)

private fun messageResource(code: String): Int = when (code) {
    "drivers_saved" -> R.string.drivers_saved
    "drivers_invalid" -> R.string.drivers_invalid
    "drivers_missing" -> R.string.drivers_missing
    "drivers_unsupported_image", "media_udf_unreadable", "media_windows_layout" -> R.string.drivers_unsupported_image
    "media_file_too_large" -> R.string.media_file_too_large
    "import_complete" -> R.string.import_complete
    "media_invalid_iso", "not_iso" -> R.string.media_invalid_image
    "empty_source" -> R.string.empty_source
    "source_unavailable" -> R.string.source_unavailable
    "size_mismatch" -> R.string.download_integrity_failed
    "invalid_dhcp_pool" -> R.string.runtime_error_dhcp_pool
    "configuration_saved" -> R.string.configuration_saved
    "boot_file_not_imported" -> R.string.boot_file_not_imported
    "root_unavailable" -> R.string.root_unavailable
    "image_in_use" -> R.string.image_in_use
    "reserved_file_name" -> R.string.reserved_file_name
    "network_interface_changed" -> R.string.network_interface_changed
    "local_network_permission_required" -> R.string.local_network_permission_required
    "invalid_ipxe_script" -> R.string.invalid_ipxe_script
    "insufficient_storage" -> R.string.insufficient_storage
    "logs_exported" -> R.string.logs_exported
    "logs_copied" -> R.string.logs_copied
    "logs_copy_truncated" -> R.string.logs_copy_truncated
    "logs_cleared" -> R.string.logs_cleared
    "log_export_failed" -> R.string.log_export_failed
    "usb_restore_failed" -> R.string.runtime_error_usb_restore
    else -> R.string.operation_failed
}

internal fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KiB", "MiB", "GiB", "TiB")
    var value = bytes.toDouble()
    var index = -1
    while (value >= 1024 && index < units.lastIndex) { value /= 1024; index++ }
    // Locale.US keeps the decimal separator stable regardless of the system language.
    return String.format(Locale.US, "%.1f %s", value, units[index])
}
