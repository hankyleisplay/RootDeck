package com.hankyleisplay.rootdeck.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hankyleisplay.rootdeck.AppContainer
import com.hankyleisplay.rootdeck.BuildConfig
import com.hankyleisplay.rootdeck.domain.model.DiagnosticsReportFormatter
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.UpdateDownloadProgress
import com.hankyleisplay.rootdeck.domain.model.formatByteSize
import com.hankyleisplay.rootdeck.ui.i18n.AppStrings
import com.hankyleisplay.rootdeck.ui.i18n.LocalAppStrings
import com.hankyleisplay.rootdeck.ui.i18n.stringsFor
import com.hankyleisplay.rootdeck.ui.screens.DashboardScreen
import com.hankyleisplay.rootdeck.ui.screens.ModulesScreen
import com.hankyleisplay.rootdeck.ui.screens.SettingsScreen
import com.hankyleisplay.rootdeck.ui.screens.SuperuserScreen
import com.hankyleisplay.rootdeck.ui.screens.quickActionLabel
import com.hankyleisplay.rootdeck.ui.state.DashboardEvent
import com.hankyleisplay.rootdeck.ui.state.DashboardViewModel
import com.hankyleisplay.rootdeck.ui.state.ModuleUiEvent
import com.hankyleisplay.rootdeck.ui.state.ModulesViewModel
import com.hankyleisplay.rootdeck.ui.state.SettingsViewModel
import com.hankyleisplay.rootdeck.ui.state.SuperuserUiEvent
import com.hankyleisplay.rootdeck.ui.state.SuperuserViewModel
import com.hankyleisplay.rootdeck.ui.state.UpdateUiState
import com.hankyleisplay.rootdeck.ui.state.UpdateViewModel
import com.hankyleisplay.rootdeck.ui.theme.LocalReducedMotion
import com.hankyleisplay.rootdeck.ui.theme.RootDeckTheme
import com.hankyleisplay.rootdeck.ui.theme.RootDeckThemeDefaults
import com.hankyleisplay.rootdeck.ui.theme.isSystemReducedMotion
import kotlinx.coroutines.launch

enum class RootDeckTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    MODULES(Icons.Rounded.Extension, Icons.Outlined.Extension),
    SUPERUSER(Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
    SETTINGS(Icons.Rounded.Settings, Icons.Outlined.Settings);

    fun label(strings: AppStrings): String = when (this) {
        HOME -> strings.navHome
        MODULES -> strings.navModules
        SUPERUSER -> strings.navSuperuser
        SETTINGS -> strings.navSettings
    }
}

@Composable
fun RootDeckApp(
    container: AppContainer,
    initialTab: RootDeckTab = RootDeckTab.HOME,
    autoRefreshOnStart: Boolean = true,
    reducedMotionOverride: Boolean? = null,
) {
    val context = LocalContext.current
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(container.settingsRepository),
    )
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val strings = stringsFor(settings.language)
    val reducedMotion = remember(context, reducedMotionOverride) {
        reducedMotionOverride ?: isSystemReducedMotion(context)
    }

    RootDeckTheme(themeMode = settings.themeMode) {
        CompositionLocalProvider(
            LocalAppStrings provides strings,
            LocalReducedMotion provides reducedMotion,
        ) {
            RootDeckMainContent(
                container = container,
                settingsViewModel = settingsViewModel,
                initialTab = initialTab,
                autoRefreshOnStart = autoRefreshOnStart,
            )
        }
    }
}

@Composable
fun RootDeckMainContent(
    container: AppContainer,
    settingsViewModel: SettingsViewModel,
    initialTab: RootDeckTab = RootDeckTab.HOME,
    autoRefreshOnStart: Boolean = true,
) {
    val strings = LocalAppStrings.current
    var currentTab by rememberSaveable { mutableStateOf(initialTab) }
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val dashboardViewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModel.factory(
            rootSystemRepository = container.rootSystemRepository,
            moduleRepository = container.moduleRepository,
            superuserRepository = container.superuserRepository,
            settingsRepository = container.settingsRepository,
        ),
    )
    val modulesViewModel: ModulesViewModel = viewModel(
        factory = ModulesViewModel.factory(
            moduleRepository = container.moduleRepository,
            rootSystemRepository = container.rootSystemRepository,
        ),
    )
    val superuserViewModel: SuperuserViewModel = viewModel(
        factory = SuperuserViewModel.factory(
            superuserRepository = container.superuserRepository,
            rootSystemRepository = container.rootSystemRepository,
        ),
    )
    val updateViewModel: UpdateViewModel = viewModel(
        factory = UpdateViewModel.factory(
            appUpdater = container.appUpdater,
            settingsRepository = container.settingsRepository,
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
        ),
    )

    val dashboardState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val modulesState by modulesViewModel.uiState.collectAsStateWithLifecycle()
    val superuserState by superuserViewModel.uiState.collectAsStateWithLifecycle()
    val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

    val openManagerAction: (() -> Unit)? = if (
        container.rootManagerLauncher != null &&
        !dashboardState.rootStatus.detectedManagerPackage.isNullOrBlank()
    ) {
        {
            val pkg = dashboardState.rootStatus.detectedManagerPackage!!
            val backend = dashboardState.rootStatus.detectedManagerHint
            dashboardViewModel.markAwaitingManagerReturn()
            val result = container.rootManagerLauncher!!.launchManager(pkg, backend)
            if (!result.launched) {
                uiScope.launch {
                    snackbarHostState.showSnackbar(
                        message = result.errorMessage ?: "${strings.operationFailedPrefix}：$pkg",
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    } else {
        null
    }

    val copyDiagnosticsAction: (String) -> Unit = { _ ->
        val report = DiagnosticsReportFormatter.format(
            appVersion = BuildConfig.VERSION_NAME,
            rootStatus = dashboardState.rootStatus,
            deviceInfo = dashboardState.deviceInfo,
            integrity = dashboardState.systemIntegrity,
            modules = modulesState.allModules,
        )
        clipboardManager.setText(AnnotatedString(report))
        uiScope.launch {
            snackbarHostState.showSnackbar(
                message = strings.diagnosticsCopiedMessage,
                duration = SnackbarDuration.Short,
            )
        }
    }

    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val stagingHelper = container.zipStagingHelper
        if (stagingHelper == null) {
            modulesViewModel.onOpenInstallZipNotice()
            return@rememberLauncherForActivityResult
        }
        uiScope.launch {
            val staged = stagingHelper.stageZip(uri)
            val validPath = staged.path
            if (validPath == null) {
                modulesViewModel.onShowInstallError(staged.errorMessage ?: "無法讀取模組 ZIP")
            } else {
                modulesViewModel.onInstallModuleZip(
                    stagedZipPath = validPath.value,
                    displayName = staged.displayName,
                    onCleanup = { stagingHelper.cleanup(validPath.value) },
                )
            }
        }
    }

    LaunchedEffect(settings.useMockMode, autoRefreshOnStart) {
        if (autoRefreshOnStart) {
            dashboardViewModel.initializeOnStart()
        }
    }

    LaunchedEffect(autoRefreshOnStart) {
        if (autoRefreshOnStart) {
            updateViewModel.checkOnStartupIfDue()
        }
    }

    DisposableEffect(lifecycleOwner, autoRefreshOnStart) {
        if (!autoRefreshOnStart) {
            return@DisposableEffect onDispose {}
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                dashboardViewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(dashboardViewModel, strings) {
        dashboardViewModel.events.collect { event ->
            val message = when (event) {
                DashboardEvent.Refreshed -> strings.rootRefreshedMessage
                DashboardEvent.RootGranted -> strings.rootGrantedMessage
                is DashboardEvent.QuickActionDone -> {
                    val label = quickActionLabel(event.result.action, strings)
                    when {
                        !event.result.success -> strings.quickActionFailed(
                            label,
                            event.result.errorMessage ?: "unknown error",
                        )
                        event.result.executedInMockMode -> strings.quickActionExecutedMock(label)
                        else -> strings.quickActionExecutedReal(label)
                    }
                }
            }
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short,
            )
        }
    }

    LaunchedEffect(modulesViewModel, strings) {
        modulesViewModel.events.collect { event ->
            val message = when (event) {
                is ModuleUiEvent.Toggled -> strings.moduleToggledMessage(event.moduleName, event.enabled)
                is ModuleUiEvent.RemoveFlagChanged -> strings.moduleRemoveMarkedMessage(event.moduleName, event.marked)
                is ModuleUiEvent.Error -> "${strings.operationFailedPrefix}：${event.message}"
            }
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short,
            )
        }
    }

    LaunchedEffect(superuserViewModel, strings) {
        superuserViewModel.events.collect { event ->
            when (event) {
                is SuperuserUiEvent.PolicyChanged -> {
                    val result = snackbarHostState.showSnackbar(
                        message = strings.suPolicyChangedMessage(
                            event.appName,
                            event.newPolicy == SuPolicy.ALLOW,
                        ),
                        actionLabel = strings.undoAction,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        superuserViewModel.undoPolicyChange(event.packageName, event.previousPolicy)
                    }
                }
                is SuperuserUiEvent.Error -> {
                    snackbarHostState.showSnackbar(
                        message = "${strings.operationFailedPrefix}：${event.message}",
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    RootDeckTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label(strings),
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label(strings),
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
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
                        )
                    }
                }
            },
        ) { innerPadding ->
            val contentModifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)

            when (currentTab) {
                RootDeckTab.HOME -> DashboardScreen(
                    uiState = dashboardState,
                    onRefresh = { dashboardViewModel.refresh(emitEvent = true) },
                    onSwitchToMockMode = dashboardViewModel::switchToMockMode,
                    onSwitchToRealMode = dashboardViewModel::switchToRealMode,
                    onQuickActionClick = dashboardViewModel::requestQuickAction,
                    onConfirmQuickAction = dashboardViewModel::confirmQuickAction,
                    onDismissQuickAction = dashboardViewModel::dismissQuickAction,
                    onRequestRoot = dashboardViewModel::requestRootAccess,
                    onOpenManager = openManagerAction,
                    onCopyDiagnostics = copyDiagnosticsAction,
                    availableUpdate = updateState.availableRelease,
                    onUpdateClick = updateViewModel::openUpdateDialog,
                    modifier = contentModifier,
                )

                RootDeckTab.MODULES -> ModulesScreen(
                    uiState = modulesState,
                    onSearchChange = modulesViewModel::onSearchChange,
                    onFilterSelect = modulesViewModel::onFilterSelect,
                    onToggleModule = modulesViewModel::onToggleModule,
                    onRequestRemoveModule = modulesViewModel::onRequestRemoveModule,
                    onDismissRemoveModule = modulesViewModel::onDismissRemoveModule,
                    onConfirmRemoveModule = modulesViewModel::onConfirmRemoveModule,
                    onUndoRemoveModule = modulesViewModel::onUndoRemoveModule,
                    onSelectModuleDetail = modulesViewModel::onSelectModuleDetail,
                    onDismissDetail = modulesViewModel::onDismissDetail,
                    onInstallZipClick = {
                        if (settings.useMockMode || container.zipStagingHelper == null) {
                            modulesViewModel.onOpenInstallZipNotice()
                        } else {
                            zipPickerLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                        }
                    },
                    onDismissInstallZipNotice = modulesViewModel::onDismissInstallZipNotice,
                    onDismissInstallDialog = modulesViewModel::onDismissInstallDialog,
                    onRetryRoot = { dashboardViewModel.refresh(emitEvent = true) },
                    onSwitchToMockMode = dashboardViewModel::switchToMockMode,
                    onRequestRoot = dashboardViewModel::requestRootAccess,
                    detectedManagerHint = dashboardState.rootStatus.detectedManagerHint,
                    detectedManagerPackage = dashboardState.rootStatus.detectedManagerPackage,
                    detectedManagerName = dashboardState.rootStatus.detectedManagerName,
                    onOpenManager = openManagerAction,
                    modifier = contentModifier,
                )

                RootDeckTab.SUPERUSER -> SuperuserScreen(
                    uiState = superuserState,
                    onPolicyTabSelect = superuserViewModel::onPolicyTabSelect,
                    onSearchChange = superuserViewModel::onSearchChange,
                    onTogglePolicy = superuserViewModel::onTogglePolicy,
                    onRetryRoot = { dashboardViewModel.refresh(emitEvent = true) },
                    onSwitchToMockMode = dashboardViewModel::switchToMockMode,
                    onRequestRoot = dashboardViewModel::requestRootAccess,
                    detectedManagerHint = dashboardState.rootStatus.detectedManagerHint,
                    detectedManagerPackage = dashboardState.rootStatus.detectedManagerPackage,
                    detectedManagerName = dashboardState.rootStatus.detectedManagerName,
                    onOpenManager = openManagerAction,
                    onCopyDiagnostics = copyDiagnosticsAction,
                    modifier = contentModifier,
                )

                RootDeckTab.SETTINGS -> SettingsScreen(
                    settings = settings,
                    onThemeModeSelect = settingsViewModel::setThemeMode,
                    onLanguageSelect = settingsViewModel::setLanguage,
                    onUseMockModeSelect = settingsViewModel::setUseMockMode,
                    updateUiState = updateState,
                    onAutoCheckUpdatesChange = settingsViewModel::setAutoCheckUpdates,
                    onCheckUpdatesNow = updateViewModel::checkNowManual,
                    onCopyDiagnosticsReport = { copyDiagnosticsAction("") },
                    modifier = contentModifier,
                )
            }
        }
    }

    if (updateState.showUpdateDialog && updateState.availableRelease != null) {
        AppUpdateDialog(
            updateState = updateState,
            onDismiss = updateViewModel::dismissUpdateDialog,
            onDownloadAndInstall = updateViewModel::startDownloadAndVerify,
            onOpenPermissionSettings = updateViewModel::openInstallPermissionSettings,
            onInstallVerified = updateViewModel::installVerifiedApk,
        )
    }
}

@Composable
private fun AppUpdateDialog(
    updateState: UpdateUiState,
    onDismiss: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onOpenPermissionSettings: () -> Unit,
    onInstallVerified: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val ext = RootDeckThemeDefaults.colors
    val release = updateState.availableRelease ?: return
    val progress = updateState.downloadProgress
    val isBusy = progress is UpdateDownloadProgress.Downloading ||
        progress is UpdateDownloadProgress.Verifying

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = if (updateState.needsInstallPermission) {
                    strings.updateNeedInstallPermissionTitle
                } else {
                    strings.updateDialogTitle(release.tagName)
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (updateState.needsInstallPermission) {
                    Text(
                        text = strings.updateNeedInstallPermissionBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    if (release.apkSizeBytes > 0L) {
                        Text(
                            text = "${release.apkAssetName} · ${formatByteSize(release.apkSizeBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp, max = 200.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, ext.cardBorder),
                    ) {
                        Text(
                            text = release.releaseNotesSummary.ifBlank { release.title },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState()),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = ext.success,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp),
                        )
                        Text(
                            text = strings.updateDialogSecurityNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                when (progress) {
                    is UpdateDownloadProgress.Downloading -> {
                        Text(
                            text = strings.updateDownloadingLabel(progress.percent),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (progress.percent != null) {
                            LinearProgressIndicator(
                                progress = { progress.percent / 100f },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                    UpdateDownloadProgress.Verifying -> {
                        Text(
                            text = strings.updateVerifyingLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    is UpdateDownloadProgress.Verified -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ext.success,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = strings.updateVerifiedReadyLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.success,
                            )
                        }
                    }
                    is UpdateDownloadProgress.Failed, null -> Unit
                }

                if (!updateState.installErrorMessage.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(16.dp),
                        )
                        Text(
                            text = updateState.installErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            when {
                updateState.needsInstallPermission -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onOpenPermissionSettings) {
                            Text(strings.updateOpenSettingsButton)
                        }
                        Button(onClick = onInstallVerified) {
                            Text(strings.updateInstallNowButton)
                        }
                    }
                }
                updateState.verifiedApkPath != null -> {
                    Button(onClick = onInstallVerified, enabled = !isBusy) {
                        Text(strings.updateInstallNowButton)
                    }
                }
                else -> {
                    Button(onClick = onDownloadAndInstall, enabled = !isBusy) {
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(strings.updateDownloadInstallButton)
                    }
                }
            }
        },
        dismissButton = {
            if (!isBusy) {
                TextButton(onClick = onDismiss) {
                    Text(strings.updateLaterButton)
                }
            }
        },
    )
}
