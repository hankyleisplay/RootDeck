package com.hankyleisplay.rootdeck.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hankyleisplay.rootdeck.AppContainer
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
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
import com.hankyleisplay.rootdeck.ui.theme.RootDeckTheme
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
) {
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(container.settingsRepository),
    )
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val strings = stringsFor(settings.language)

    RootDeckTheme(themeMode = settings.themeMode) {
        CompositionLocalProvider(LocalAppStrings provides strings) {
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

    val dashboardState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val modulesState by modulesViewModel.uiState.collectAsStateWithLifecycle()
    val superuserState by superuserViewModel.uiState.collectAsStateWithLifecycle()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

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
                    modifier = contentModifier,
                )

                RootDeckTab.SETTINGS -> SettingsScreen(
                    settings = settings,
                    onThemeModeSelect = settingsViewModel::setThemeMode,
                    onLanguageSelect = settingsViewModel::setLanguage,
                    onUseMockModeSelect = settingsViewModel::setUseMockMode,
                    modifier = contentModifier,
                )
            }
        }
    }
}
