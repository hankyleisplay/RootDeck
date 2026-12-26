package com.hankyleisplay.rootdeck.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.hankyleisplay.rootdeck.domain.model.AppIconType
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.SuperuserApp
import com.hankyleisplay.rootdeck.domain.model.SuperuserNotice
import com.hankyleisplay.rootdeck.ui.components.DeckCard
import com.hankyleisplay.rootdeck.ui.components.DeckSearchField
import com.hankyleisplay.rootdeck.ui.components.ExpandableDiagnosticsSection
import com.hankyleisplay.rootdeck.ui.components.NoRootDegradationCard
import com.hankyleisplay.rootdeck.ui.components.NoticeBanner
import com.hankyleisplay.rootdeck.ui.components.StatusPill
import com.hankyleisplay.rootdeck.ui.i18n.LocalAppStrings
import com.hankyleisplay.rootdeck.ui.state.SuperuserUiState
import com.hankyleisplay.rootdeck.ui.theme.MonospaceTextStyle
import com.hankyleisplay.rootdeck.ui.theme.RootDeckThemeDefaults

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperuserScreen(
    uiState: SuperuserUiState,
    onPolicyTabSelect: (SuPolicy) -> Unit,
    onSearchChange: (String) -> Unit,
    onTogglePolicy: (String, Boolean) -> Unit,
    onRetryRoot: () -> Unit,
    onSwitchToMockMode: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestRoot: () -> Unit = onRetryRoot,
    detectedManagerHint: RootBackend = RootBackend.NONE,
    detectedManagerPackage: String? = null,
    detectedManagerName: String? = null,
    onOpenManager: (() -> Unit)? = null,
    onCopyDiagnostics: ((String) -> Unit)? = null,
) {
    val strings = LocalAppStrings.current
    val ext = RootDeckThemeDefaults.colors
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
                text = strings.superuserTitle,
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

    val noticeText = when (uiState.capabilities.notice) {
        SuperuserNotice.NONE -> null
        SuperuserNotice.KSU_READ_ONLY -> strings.suKsuReadOnlyNotice
        SuperuserNotice.KSU_UNSUPPORTED -> uiState.capabilities.detailMessage ?: strings.suKsuUnsupportedNotice
        SuperuserNotice.APATCH_READ_ONLY -> strings.suApatchReadOnlyNotice
        SuperuserNotice.BACKEND_INDETERMINATE -> strings.suBackendIndeterminateNotice
        SuperuserNotice.MAGISK_DB_ERROR -> uiState.capabilities.detailMessage ?: strings.suMagiskDbErrorNotice
    }
    val noticeIsError = uiState.capabilities.notice == SuperuserNotice.MAGISK_DB_ERROR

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
                        text = strings.superuserTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = strings.superuserSummary(uiState.allowedCount, uiState.deniedCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(
                    text = "${uiState.allowedCount + uiState.deniedCount} Apps",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    leadingIcon = Icons.Rounded.AdminPanelSettings,
                )
            }

            if (!noticeText.isNullOrBlank()) {
                NoticeBanner(text = noticeText, isError = noticeIsError)
            }
            if (!uiState.capabilities.diagnostics.isNullOrBlank()) {
                ExpandableDiagnosticsSection(
                    diagnostics = uiState.capabilities.diagnostics,
                    onCopyDiagnostics = onCopyDiagnostics,
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = uiState.selectedPolicyTab == SuPolicy.ALLOW,
                    onClick = { onPolicyTabSelect(SuPolicy.ALLOW) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = ext.successContainer,
                        activeContentColor = ext.success,
                        inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        activeBorderColor = ext.success.copy(alpha = 0.5f),
                        inactiveBorderColor = ext.cardBorder,
                    ),
                    icon = {
                        SegmentedButtonDefaults.Icon(active = uiState.selectedPolicyTab == SuPolicy.ALLOW) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                            )
                        }
                    },
                ) {
                    Text(
                        text = "${strings.policyAllow} (${uiState.allowedCount})",
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                SegmentedButton(
                    selected = uiState.selectedPolicyTab == SuPolicy.DENY,
                    onClick = { onPolicyTabSelect(SuPolicy.DENY) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.errorContainer,
                        activeContentColor = MaterialTheme.colorScheme.error,
                        inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        activeBorderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.5f),
                        inactiveBorderColor = ext.cardBorder,
                    ),
                    icon = {
                        SegmentedButtonDefaults.Icon(active = uiState.selectedPolicyTab == SuPolicy.DENY) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                            )
                        }
                    },
                ) {
                    Text(
                        text = "${strings.policyDeny} (${uiState.deniedCount})",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            DeckSearchField(
                query = uiState.searchQuery,
                onQueryChange = onSearchChange,
                placeholder = strings.superuserSearchHint,
            )
        }

        if (uiState.filteredApps.isEmpty()) {
            EmptySuperuserState(
                isAllowTab = uiState.selectedPolicyTab == SuPolicy.ALLOW,
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(
                    items = uiState.filteredApps,
                    key = { "${it.uid}:${it.packageName}" },
                ) { app ->
                    SuperuserAppCard(
                        app = app,
                        canModify = uiState.capabilities.canModify,
                        onToggleAllow = { allow -> onTogglePolicy(app.packageName, allow) },
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberInstalledAppIcon(packageName: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(packageName) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawable.toBitmap(width = 96, height = 96).asImageBitmap()
        }.getOrNull()
    }
}

@Composable
private fun SuperuserAppCard(
    app: SuperuserApp,
    canModify: Boolean,
    onToggleAllow: (Boolean) -> Unit,
) {
    val strings = LocalAppStrings.current
    val ext = RootDeckThemeDefaults.colors
    val allowed = app.policy == SuPolicy.ALLOW
    val badgeStyle = appIconStyle(app.iconType)
    val realIcon = rememberInstalledAppIcon(app.packageName)

    val detailLine = if (app.requestCount > 0) {
        "UID ${app.uid} · ${strings.suRequestCount(app.requestCount)} · ${strings.suLastUsedPrefix} ${app.lastActionTimeLabel}"
    } else {
        "UID ${app.uid} · ${strings.suLastUsedPrefix} ${app.lastActionTimeLabel}"
    }

    DeckCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (realIcon != null) {
                Image(
                    bitmap = realIcon,
                    contentDescription = app.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(badgeStyle.tint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = badgeStyle.icon,
                        contentDescription = null,
                        tint = badgeStyle.tint,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    StatusPill(
                        text = if (allowed) strings.policyAllow else strings.policyDeny,
                        containerColor = if (allowed) ext.successContainer else MaterialTheme.colorScheme.errorContainer,
                        contentColor = if (allowed) ext.success else MaterialTheme.colorScheme.error,
                    )
                }
                Text(
                    text = app.packageName,
                    style = MonospaceTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = detailLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Switch(
                checked = allowed,
                onCheckedChange = onToggleAllow,
                enabled = canModify,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = ext.success,
                    uncheckedThumbColor = MaterialTheme.colorScheme.error,
                    uncheckedTrackColor = MaterialTheme.colorScheme.errorContainer,
                    uncheckedBorderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                ),
            )
        }
    }
}

@Composable
private fun EmptySuperuserState(
    isAllowTab: Boolean,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.AdminPanelSettings,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (isAllowTab) strings.suEmptyAllowTitle else strings.suEmptyDenyTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = strings.suEmptySubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private data class AppBadgeStyle(
    val icon: ImageVector,
    val tint: Color,
)

@Composable
private fun appIconStyle(type: AppIconType): AppBadgeStyle = when (type) {
    AppIconType.TERMINAL -> AppBadgeStyle(Icons.Rounded.Terminal, MaterialTheme.colorScheme.primary)
    AppIconType.BACKUP -> AppBadgeStyle(Icons.Rounded.Backup, MaterialTheme.colorScheme.secondary)
    AppIconType.SHIELD -> AppBadgeStyle(Icons.Rounded.Security, RootDeckThemeDefaults.colors.success)
    AppIconType.FOLDER -> AppBadgeStyle(Icons.Rounded.Folder, RootDeckThemeDefaults.colors.warning)
    AppIconType.TUNE -> AppBadgeStyle(Icons.Rounded.Tune, MaterialTheme.colorScheme.tertiary)
    AppIconType.SPEED -> AppBadgeStyle(Icons.Rounded.Speed, MaterialTheme.colorScheme.primary)
    AppIconType.BUG -> AppBadgeStyle(Icons.Rounded.BugReport, MaterialTheme.colorScheme.error)
    AppIconType.FONT -> AppBadgeStyle(Icons.Rounded.FontDownload, MaterialTheme.colorScheme.secondary)
    AppIconType.NETWORK -> AppBadgeStyle(Icons.Rounded.Lan, MaterialTheme.colorScheme.error)
}
