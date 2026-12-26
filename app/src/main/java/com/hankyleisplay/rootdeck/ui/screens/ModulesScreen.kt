package com.hankyleisplay.rootdeck.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hankyleisplay.rootdeck.domain.model.ModuleFilter
import com.hankyleisplay.rootdeck.domain.model.ModuleIconType
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import com.hankyleisplay.rootdeck.domain.model.RootModule
import com.hankyleisplay.rootdeck.domain.model.formatByteSize
import com.hankyleisplay.rootdeck.ui.components.DeckCard
import com.hankyleisplay.rootdeck.ui.components.DeckSearchField
import com.hankyleisplay.rootdeck.ui.components.NoRootDegradationCard
import com.hankyleisplay.rootdeck.ui.components.NoticeBanner
import com.hankyleisplay.rootdeck.ui.components.StatusPill
import com.hankyleisplay.rootdeck.ui.i18n.LocalAppStrings
import com.hankyleisplay.rootdeck.ui.state.ModuleInstallUiState
import com.hankyleisplay.rootdeck.ui.state.ModulesUiState
import com.hankyleisplay.rootdeck.ui.theme.MonospaceTextStyle
import com.hankyleisplay.rootdeck.ui.theme.RootDeckThemeDefaults

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModulesScreen(
    uiState: ModulesUiState,
    onSearchChange: (String) -> Unit,
    onFilterSelect: (ModuleFilter) -> Unit,
    onToggleModule: (String, Boolean) -> Unit,
    onRequestRemoveModule: (String) -> Unit,
    onDismissRemoveModule: () -> Unit,
    onConfirmRemoveModule: () -> Unit,
    onUndoRemoveModule: (String) -> Unit,
    onSelectModuleDetail: (String) -> Unit,
    onDismissDetail: () -> Unit,
    onInstallZipClick: () -> Unit,
    onDismissInstallZipNotice: () -> Unit,
    onDismissInstallDialog: () -> Unit,
    onRetryRoot: () -> Unit,
    onSwitchToMockMode: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestRoot: () -> Unit = onRetryRoot,
    detectedManagerHint: RootBackend = RootBackend.NONE,
    detectedManagerPackage: String? = null,
    detectedManagerName: String? = null,
    onOpenManager: (() -> Unit)? = null,
) {
    val strings = LocalAppStrings.current
    val hasActiveRoot = uiState.rootAccessState == RootAccessState.GRANTED ||
        uiState.rootAccessState == RootAccessState.MOCK

    if (!hasActiveRoot) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = strings.modulesTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            NoRootDegradationCard(
                accessState = uiState.rootAccessState,
                errorMessage = null,
                detectedManagerHint = detectedManagerHint,
                detectedManagerPackage = detectedManagerPackage,
                detectedManagerName = detectedManagerName,
                onRequestRoot = onRequestRoot,
                onOpenManager = onOpenManager,
                onRetry = onRetryRoot,
                onSwitchToMock = onSwitchToMockMode,
            )
        }
        return
    }

    val isIndeterminateBackend = uiState.rootAccessState == RootAccessState.GRANTED &&
        uiState.rootBackend == RootBackend.INDETERMINATE

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = strings.modulesTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = strings.modulesSummary(uiState.enabledCount, uiState.totalCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    onClick = onInstallZipClick,
                    enabled = uiState.canInstallZip,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.installZipButton,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            if (isIndeterminateBackend) {
                NoticeBanner(
                    text = strings.installZipDisabledIndeterminate,
                    isError = false,
                )
            }

            DeckSearchField(
                query = uiState.searchQuery,
                onQueryChange = onSearchChange,
                placeholder = strings.modulesSearchHint,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModuleFilterChip(
                    label = "${strings.filterAll} (${uiState.totalCount})",
                    selected = uiState.selectedFilter == ModuleFilter.ALL,
                    onClick = { onFilterSelect(ModuleFilter.ALL) },
                )
                ModuleFilterChip(
                    label = "${strings.filterEnabled} (${uiState.enabledCount})",
                    selected = uiState.selectedFilter == ModuleFilter.ENABLED,
                    onClick = { onFilterSelect(ModuleFilter.ENABLED) },
                )
                ModuleFilterChip(
                    label = "${strings.filterDisabled} (${uiState.disabledCount})",
                    selected = uiState.selectedFilter == ModuleFilter.DISABLED,
                    onClick = { onFilterSelect(ModuleFilter.DISABLED) },
                )
            }
        }

        if (uiState.filteredModules.isEmpty()) {
            EmptyModulesState(modifier = Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(
                    items = uiState.filteredModules,
                    key = { it.id },
                ) { module ->
                    ModuleCard(
                        module = module,
                        onToggle = { enabled -> onToggleModule(module.id, enabled) },
                        onRequestRemove = { onRequestRemoveModule(module.id) },
                        onUndoRemove = { onUndoRemoveModule(module.id) },
                        onClick = { onSelectModuleDetail(module.id) },
                    )
                }
            }
        }
    }

    val detailModule = uiState.selectedModuleDetail
    if (detailModule != null) {
        ModalBottomSheet(
            onDismissRequest = onDismissDetail,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            ModuleDetailSheetContent(
                module = detailModule,
                onToggle = { enabled -> onToggleModule(detailModule.id, enabled) },
                onRequestRemove = {
                    onDismissDetail()
                    onRequestRemoveModule(detailModule.id)
                },
                onUndoRemove = { onUndoRemoveModule(detailModule.id) },
                onClose = onDismissDetail,
            )
        }
    }

    val removeTarget = uiState.pendingRemoveModule
    if (removeTarget != null) {
        AlertDialog(
            onDismissRequest = onDismissRemoveModule,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text(strings.removeModuleDialogTitle) },
            text = {
                Text(
                    text = strings.removeModuleDialogBody(removeTarget.name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmRemoveModule,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(strings.removeModuleDialogConfirm)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRemoveModule) {
                    Text(strings.quickActionDialogCancel)
                }
            },
        )
    }

    if (uiState.showInstallZipNotice) {
        AlertDialog(
            onDismissRequest = onDismissInstallZipNotice,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text(strings.installZipMockTitle) },
            text = {
                Text(
                    text = strings.installZipMockBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(onClick = onDismissInstallZipNotice) {
                    Text(strings.closeButton)
                }
            },
        )
    }

    when (val installState = uiState.installUiState) {
        ModuleInstallUiState.Idle -> Unit
        is ModuleInstallUiState.Installing -> {
            AlertDialog(
                onDismissRequest = {},
                title = { Text(strings.installZipInProgressTitle(installState.fileName)) },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        Text(
                            text = installState.fileName,
                            style = MonospaceTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {},
            )
        }
        is ModuleInstallUiState.Completed -> {
            val ext = RootDeckThemeDefaults.colors
            val ok = installState.result.success
            AlertDialog(
                onDismissRequest = onDismissInstallDialog,
                icon = {
                    Icon(
                        imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (ok) ext.success else MaterialTheme.colorScheme.error,
                    )
                },
                title = {
                    Text(if (ok) strings.installZipSuccessTitle else strings.installZipFailedTitle)
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (ok) {
                            Text(
                                text = strings.installZipHintReboot,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.success,
                            )
                        } else if (!installState.result.errorMessage.isNullOrBlank()) {
                            Text(
                                text = installState.result.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 72.dp, max = 240.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ) {
                            Text(
                                text = installState.result.output.ifBlank { strings.installZipNoOutput },
                                style = MonospaceTextStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(12.dp)
                                    .verticalScroll(rememberScrollState()),
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = onDismissInstallDialog) {
                        Text(strings.closeButton)
                    }
                },
            )
        }
    }
}

@Composable
private fun ModuleFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.primary,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = RootDeckThemeDefaults.colors.cardBorder,
            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
        ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModuleCard(
    module: RootModule,
    onToggle: (Boolean) -> Unit,
    onRequestRemove: () -> Unit,
    onUndoRemove: () -> Unit,
    onClick: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val ext = RootDeckThemeDefaults.colors
    val iconStyle = moduleIconStyle(module.iconType)

    DeckCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        borderColor = when {
            module.isMarkedForRemoval -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
            module.isEnabled -> ext.cardBorder
            else -> ext.cardBorder.copy(alpha = 0.55f)
        },
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            iconStyle.tint.copy(alpha = if (module.isEnabled) 0.16f else 0.08f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = iconStyle.icon,
                        contentDescription = null,
                        tint = if (module.isEnabled) {
                            iconStyle.tint
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = module.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (module.isEnabled) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        StatusPill(
                            text = module.version,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = module.author,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Switch(
                    checked = module.isEnabled,
                    onCheckedChange = onToggle,
                    enabled = !module.isMarkedForRemoval,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        uncheckedBorderColor = ext.cardBorder,
                    ),
                )
            }

            Text(
                text = if (strings.isTraditionalChinese) module.descriptionZh else module.descriptionEn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    module.tags.forEach { tag ->
                        StatusPill(
                            text = tag,
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            contentColor = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (module.isMarkedForRemoval) {
                        StatusPill(
                            text = strings.pendingRemoveBadge,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.error,
                        )
                    } else if (module.isPendingUpdate) {
                        StatusPill(
                            text = strings.pendingUpdateBadge,
                            containerColor = ext.warningContainer,
                            contentColor = ext.warning,
                        )
                    } else if (module.pendingReboot) {
                        StatusPill(
                            text = strings.pendingRebootBadge,
                            containerColor = ext.warningContainer,
                            contentColor = ext.warning,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = formatByteSize(module.sizeBytes),
                        style = MonospaceTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IconButton(
                        onClick = if (module.isMarkedForRemoval) onUndoRemove else onRequestRemove,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = if (module.isMarkedForRemoval) {
                                Icons.Rounded.RestoreFromTrash
                            } else {
                                Icons.Rounded.DeleteOutline
                            },
                            contentDescription = if (module.isMarkedForRemoval) {
                                strings.undoRemoveAction
                            } else {
                                strings.removeModuleAction
                            },
                            tint = if (module.isMarkedForRemoval) {
                                ext.warning
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleDetailSheetContent(
    module: RootModule,
    onToggle: (Boolean) -> Unit,
    onRequestRemove: () -> Unit,
    onUndoRemove: () -> Unit,
    onClose: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val ext = RootDeckThemeDefaults.colors
    val iconStyle = moduleIconStyle(module.iconType)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(iconStyle.tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = iconStyle.icon,
                    contentDescription = null,
                    tint = iconStyle.tint,
                    modifier = Modifier.size(28.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = module.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${module.version} (${module.versionCode})",
                    style = MonospaceTextStyle,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Switch(
                checked = module.isEnabled,
                onCheckedChange = onToggle,
                enabled = !module.isMarkedForRemoval,
            )
        }

        Text(
            text = if (strings.isTraditionalChinese) module.descriptionZh else module.descriptionEn,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.6f))

        DetailMetaRow(strings.moduleIdLabel, module.id, monospace = true)
        DetailMetaRow(strings.moduleAuthorLabel, module.author)
        DetailMetaRow(strings.moduleVersionCodeLabel, module.versionCode.toString(), monospace = true)
        DetailMetaRow(strings.moduleSizeLabel, formatByteSize(module.sizeBytes), monospace = true)
        DetailMetaRow(
            strings.moduleStateLabel,
            when {
                module.isMarkedForRemoval -> strings.pendingRemoveBadge
                module.isEnabled -> strings.statusEnabled
                else -> strings.statusDisabled
            },
        )

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = if (module.isMarkedForRemoval) onUndoRemove else onRequestRemove,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (module.isMarkedForRemoval) ext.warning else MaterialTheme.colorScheme.error,
                ),
            ) {
                Icon(
                    imageVector = if (module.isMarkedForRemoval) Icons.Rounded.RestoreFromTrash else Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (module.isMarkedForRemoval) strings.undoRemoveAction else strings.removeModuleAction)
            }
            TextButton(onClick = onClose) {
                Text(strings.closeButton)
            }
        }
    }
}

@Composable
private fun DetailMetaRow(
    label: String,
    value: String,
    monospace: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = if (monospace) MonospaceTextStyle else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun EmptyModulesState(modifier: Modifier = Modifier) {
    val strings = LocalAppStrings.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Extension,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = strings.moduleEmptyTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = strings.moduleEmptySubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private data class ModuleIconStyle(
    val icon: ImageVector,
    val tint: Color,
)

@Composable
private fun moduleIconStyle(type: ModuleIconType): ModuleIconStyle = when (type) {
    ModuleIconType.ZYGISK -> ModuleIconStyle(Icons.Rounded.Memory, MaterialTheme.colorScheme.primary)
    ModuleIconType.SECURITY -> ModuleIconStyle(Icons.Rounded.Security, RootDeckThemeDefaults.colors.success)
    ModuleIconType.FRAMEWORK -> ModuleIconStyle(Icons.Rounded.Layers, MaterialTheme.colorScheme.secondary)
    ModuleIconType.KEY -> ModuleIconStyle(Icons.Rounded.Key, RootDeckThemeDefaults.colors.warning)
    ModuleIconType.NETWORK -> ModuleIconStyle(Icons.Rounded.Public, MaterialTheme.colorScheme.tertiary)
    ModuleIconType.DNS -> ModuleIconStyle(Icons.Rounded.Dns, MaterialTheme.colorScheme.primary)
    ModuleIconType.AUDIO -> ModuleIconStyle(Icons.Rounded.GraphicEq, MaterialTheme.colorScheme.secondary)
    ModuleIconType.SYSTEM -> ModuleIconStyle(Icons.Rounded.SettingsApplications, MaterialTheme.colorScheme.tertiary)
}
