package com.hankyleisplay.rootdeck.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.QuickActionType
import com.hankyleisplay.rootdeck.domain.model.RootStatus
import com.hankyleisplay.rootdeck.domain.model.SystemIntegrity
import com.hankyleisplay.rootdeck.ui.components.DeckCard
import com.hankyleisplay.rootdeck.ui.components.MockModeBanner
import com.hankyleisplay.rootdeck.ui.components.SectionHeader
import com.hankyleisplay.rootdeck.ui.components.StatusPill
import com.hankyleisplay.rootdeck.ui.i18n.AppStrings
import com.hankyleisplay.rootdeck.ui.i18n.LocalAppStrings
import com.hankyleisplay.rootdeck.ui.state.DashboardUiState
import com.hankyleisplay.rootdeck.ui.theme.MonospaceTextStyle
import com.hankyleisplay.rootdeck.ui.theme.RootDeckThemeDefaults
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onRefresh: () -> Unit,
    onQuickActionClick: (QuickActionType) -> Unit,
    onConfirmQuickAction: () -> Unit,
    onDismissQuickAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            DashboardHeader(
                onRefresh = onRefresh,
                isRefreshing = uiState.isRefreshing,
            )
        }

        item {
            RootStatusHeroCard(
                rootStatus = uiState.rootStatus,
                enabledModulesCount = uiState.enabledModulesCount,
                totalModulesCount = uiState.totalModulesCount,
                grantedAppsCount = uiState.grantedAppsCount,
                zygiskActive = uiState.systemIntegrity.zygiskActive,
            )
        }

        item {
            QuickActionsSection(onQuickActionClick = onQuickActionClick)
        }

        item {
            DeviceInfoCard(deviceInfo = uiState.deviceInfo)
        }

        item {
            SystemIntegrityCard(integrity = uiState.systemIntegrity)
        }

        item {
            MockModeBanner()
        }
    }

    val pendingAction = uiState.pendingQuickAction
    if (pendingAction != null) {
        val label = quickActionLabel(pendingAction, strings)
        AlertDialog(
            onDismissRequest = onDismissQuickAction,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = {
                Text(
                    text = strings.quickActionDialogTitle,
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = strings.quickActionDialogBody(label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(onClick = onConfirmQuickAction) {
                    Text(strings.quickActionDialogConfirm)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissQuickAction) {
                    Text(strings.quickActionDialogCancel)
                }
            },
        )
    }
}

@Composable
private fun DashboardHeader(
    onRefresh: () -> Unit,
    isRefreshing: Boolean,
) {
    val strings = LocalAppStrings.current
    val ext = RootDeckThemeDefaults.colors

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(ext.ringStart, ext.ringEnd),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "#",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF031726),
                )
            }
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    StatusPill(
                        text = strings.prototypeBadge,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = strings.dashboardSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(
            onClick = onRefresh,
            enabled = !isRefreshing,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = strings.refreshContentDesc,
            )
        }
    }
}

@Composable
private fun RootStatusHeroCard(
    rootStatus: RootStatus,
    enabledModulesCount: Int,
    totalModulesCount: Int,
    grantedAppsCount: Int,
    zygiskActive: Boolean,
) {
    val strings = LocalAppStrings.current
    val ext = RootDeckThemeDefaults.colors

    DeckCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            ext.heroGlow.copy(alpha = if (ext.isDark) 0.55f else 0.7f),
                            Color.Transparent,
                        ),
                        center = Offset(520f, 180f),
                        radius = 520f,
                    ),
                )
                .padding(horizontal = 20.dp, vertical = 22.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.size(188.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 14.dp.toPx()
                        val outerTickRadius = size.minDimension / 2f - 3.dp.toPx()
                        val arcDiameter = size.minDimension - strokeWidth - 20.dp.toPx()
                        val topLeft = Offset(
                            x = (size.width - arcDiameter) / 2f,
                            y = (size.height - arcDiameter) / 2f,
                        )
                        val arcSize = Size(arcDiameter, arcDiameter)
                        val center = Offset(size.width / 2f, size.height / 2f)

                        // Subtle tick marks around perimeter for instrument aesthetic
                        for (i in 0 until 36) {
                            val angleRad = Math.toRadians((i * 10.0) - 90.0)
                            val tickLength = if (i % 3 == 0) 6.dp.toPx() else 3.dp.toPx()
                            val start = Offset(
                                x = center.x + (outerTickRadius - tickLength) * cos(angleRad).toFloat(),
                                y = center.y + (outerTickRadius - tickLength) * sin(angleRad).toFloat(),
                            )
                            val end = Offset(
                                x = center.x + outerTickRadius * cos(angleRad).toFloat(),
                                y = center.y + outerTickRadius * sin(angleRad).toFloat(),
                            )
                            drawLine(
                                color = ext.ringTrack.copy(alpha = if (i % 3 == 0) 0.9f else 0.55f),
                                start = start,
                                end = end,
                                strokeWidth = if (i % 3 == 0) 2.dp.toPx() else 1.2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }

                        // Base track circle
                        drawArc(
                            color = ext.ringTrack,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )

                        // Soft outer glow layer
                        val sweep = if (rootStatus.isRooted) 308f else 72f
                        drawArc(
                            color = ext.ringMid.copy(alpha = 0.22f),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth + 10.dp.toPx(), cap = StrokeCap.Round),
                        )

                        // Main glowing cyan-to-blue progress arc
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(ext.ringStart, ext.ringMid, ext.ringEnd, ext.ringStart),
                                center = center,
                            ),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (rootStatus.isRooted) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = if (rootStatus.isRooted) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (rootStatus.isRooted) strings.rootActive else strings.rootInactive,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${rootStatus.backend.displayName} · ${rootStatus.backendVersion.substringBefore(" ")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                StatusPill(
                    text = "${strings.workingModePrefix}: ${rootStatus.workingMode} · su ${rootStatus.suVersion}",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    dotColor = ext.success,
                )

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.7f))
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    HeroMetricItem(
                        label = strings.metricActiveModules,
                        value = "$enabledModulesCount / $totalModulesCount",
                        valueColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    HeroMetricItem(
                        label = strings.metricGrantedApps,
                        value = "$grantedAppsCount",
                        valueColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    HeroMetricItem(
                        label = strings.metricZygisk,
                        value = if (zygiskActive) strings.statusEnabled else strings.statusDisabled,
                        valueColor = if (zygiskActive) ext.success else MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetricItem(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickActionsSection(
    onQuickActionClick: (QuickActionType) -> Unit,
) {
    val strings = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title = strings.quickActionsTitle)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickActionButton(
                label = strings.actionReboot,
                icon = Icons.Rounded.RestartAlt,
                accentColor = MaterialTheme.colorScheme.primary,
                onClick = { onQuickActionClick(QuickActionType.REBOOT) },
                modifier = Modifier.weight(1f),
            )
            QuickActionButton(
                label = strings.actionSoftReboot,
                icon = Icons.Rounded.Bolt,
                accentColor = MaterialTheme.colorScheme.secondary,
                onClick = { onQuickActionClick(QuickActionType.SOFT_REBOOT) },
                modifier = Modifier.weight(1f),
            )
            QuickActionButton(
                label = strings.actionRecovery,
                icon = Icons.Rounded.SettingsBackupRestore,
                accentColor = MaterialTheme.colorScheme.tertiary,
                onClick = { onQuickActionClick(QuickActionType.RECOVERY) },
                modifier = Modifier.weight(1f),
            )
            QuickActionButton(
                label = strings.actionBootloader,
                icon = Icons.Rounded.Build,
                accentColor = RootDeckThemeDefaults.colors.warning,
                onClick = { onQuickActionClick(QuickActionType.BOOTLOADER) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, RootDeckThemeDefaults.colors.cardBorder),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DeviceInfoCard(deviceInfo: DeviceInfo) {
    val strings = LocalAppStrings.current
    val ext = RootDeckThemeDefaults.colors

    DeckCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader(
                title = strings.deviceInfoTitle,
                trailing = {
                    StatusPill(
                        text = deviceInfo.abi,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )

            DeviceInfoRow(
                icon = Icons.Rounded.Smartphone,
                label = strings.deviceModelLabel,
                value = "${deviceInfo.model} (${deviceInfo.codename})",
                monospace = false,
            )
            HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.5f))
            DeviceInfoRow(
                icon = Icons.Rounded.DeveloperBoard,
                label = strings.deviceAndroidLabel,
                value = "Android ${deviceInfo.androidVersion} (API ${deviceInfo.apiLevel})",
                monospace = false,
            )
            HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.5f))
            DeviceInfoRow(
                icon = Icons.Rounded.Memory,
                label = strings.deviceKernelLabel,
                value = deviceInfo.kernelVersion,
                monospace = true,
            )
            HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.5f))
            DeviceInfoRow(
                icon = Icons.Rounded.Security,
                label = strings.deviceSecurityPatchLabel,
                value = deviceInfo.securityPatch,
                monospace = true,
            )
        }
    }
}

@Composable
private fun DeviceInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    monospace: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = if (monospace) MonospaceTextStyle else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SystemIntegrityCard(integrity: SystemIntegrity) {
    val strings = LocalAppStrings.current
    val ext = RootDeckThemeDefaults.colors

    DeckCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader(
                title = strings.systemIntegrityTitle,
                trailing = {
                    StatusPill(
                        text = strings.integritySummary(integrity.passedPlayIntegrityCount),
                        containerColor = ext.successContainer,
                        contentColor = ext.success,
                    )
                },
            )

            IntegrityRow(
                label = strings.integrityBasic,
                passed = integrity.basicIntegrity,
            )
            IntegrityRow(
                label = strings.integrityDevice,
                passed = integrity.deviceIntegrity,
            )
            IntegrityRow(
                label = strings.integrityStrong,
                passed = integrity.strongIntegrity,
            )

            HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (integrity.zygiskActive) {
                    StatusPill(
                        text = strings.chipZygiskActive,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                }
                if (integrity.selinuxEnforcing) {
                    StatusPill(
                        text = strings.chipSelinuxEnforcing,
                        containerColor = ext.successContainer,
                        contentColor = ext.success,
                    )
                }
                if (integrity.denyListActive) {
                    StatusPill(
                        text = strings.chipDenyListActive,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun IntegrityRow(
    label: String,
    passed: Boolean,
) {
    val strings = LocalAppStrings.current
    val ext = RootDeckThemeDefaults.colors
    val iconColor = if (passed) ext.success else ext.warning
    val containerColor = if (passed) ext.successContainer else ext.warningContainer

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
                imageVector = if (passed) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MonospaceTextStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        StatusPill(
            text = if (passed) strings.integrityPassed else strings.integrityUnavailable,
            containerColor = containerColor,
            contentColor = iconColor,
        )
    }
}

fun quickActionLabel(action: QuickActionType, strings: AppStrings): String = when (action) {
    QuickActionType.REBOOT -> strings.actionReboot
    QuickActionType.SOFT_REBOOT -> strings.actionSoftReboot
    QuickActionType.RECOVERY -> strings.actionRecovery
    QuickActionType.BOOTLOADER -> strings.actionBootloader
}
