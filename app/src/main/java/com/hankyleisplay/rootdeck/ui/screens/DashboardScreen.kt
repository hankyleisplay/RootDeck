package com.hankyleisplay.rootdeck.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hankyleisplay.rootdeck.domain.model.DeviceInfo
import com.hankyleisplay.rootdeck.domain.model.QuickActionType
import com.hankyleisplay.rootdeck.domain.model.ReleaseInfo
import com.hankyleisplay.rootdeck.domain.model.RootAccessState
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import com.hankyleisplay.rootdeck.domain.model.RootDisplayFormatter
import com.hankyleisplay.rootdeck.domain.model.RootStatus
import com.hankyleisplay.rootdeck.domain.model.SystemIntegrity
import com.hankyleisplay.rootdeck.ui.components.DeckCard
import com.hankyleisplay.rootdeck.ui.components.ExpandableDiagnosticsSection
import com.hankyleisplay.rootdeck.ui.components.MockModeBanner
import com.hankyleisplay.rootdeck.ui.components.NoRootDegradationCard
import com.hankyleisplay.rootdeck.ui.components.NoticeBanner
import com.hankyleisplay.rootdeck.ui.components.SectionHeader
import com.hankyleisplay.rootdeck.ui.components.StatusPill
import com.hankyleisplay.rootdeck.ui.i18n.AppStrings
import com.hankyleisplay.rootdeck.ui.i18n.LocalAppStrings
import com.hankyleisplay.rootdeck.ui.state.DashboardUiState
import com.hankyleisplay.rootdeck.ui.theme.LocalReducedMotion
import com.hankyleisplay.rootdeck.ui.theme.MonospaceTextStyle
import com.hankyleisplay.rootdeck.ui.theme.RootDeckThemeDefaults
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onRefresh: () -> Unit,
    onSwitchToMockMode: () -> Unit,
    onSwitchToRealMode: () -> Unit,
    onQuickActionClick: (QuickActionType) -> Unit,
    onConfirmQuickAction: () -> Unit,
    onDismissQuickAction: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestRoot: () -> Unit = onRefresh,
    onOpenManager: (() -> Unit)? = null,
    onCopyDiagnostics: ((String) -> Unit)? = null,
    availableUpdate: ReleaseInfo? = null,
    onUpdateClick: () -> Unit = {},
) {
    val strings = LocalAppStrings.current
    val hasActiveRoot = uiState.accessState == RootAccessState.GRANTED ||
        uiState.accessState == RootAccessState.MOCK
    val isIndeterminateBackend = uiState.accessState == RootAccessState.GRANTED &&
        uiState.rootStatus.backend == RootBackend.INDETERMINATE

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            DashboardHeader(
                isMockMode = uiState.isMockMode,
                onRefresh = onRefresh,
                isRefreshing = uiState.isRefreshing,
            )
        }

        if (availableUpdate != null) {
            item {
                UpdateAvailableBanner(
                    tagName = availableUpdate.tagName,
                    onClick = onUpdateClick,
                )
            }
        }

        if (uiState.isMockMode) {
            item {
                MockModeBanner(onSwitchBackToReal = onSwitchToRealMode)
            }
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

        if (!hasActiveRoot) {
            item {
                NoRootDegradationCard(
                    accessState = uiState.accessState,
                    errorMessage = uiState.rootStatus.errorMessage,
                    detectedManagerHint = uiState.rootStatus.detectedManagerHint,
                    detectedManagerPackage = uiState.rootStatus.detectedManagerPackage,
                    detectedManagerName = uiState.rootStatus.detectedManagerName,
                    onRequestRoot = onRequestRoot,
                    onOpenManager = onOpenManager,
                    onRetry = onRefresh,
                    onSwitchToMock = onSwitchToMockMode,
                )
            }
            if (!uiState.rootStatus.diagnostics.isNullOrBlank()) {
                item {
                    ExpandableDiagnosticsSection(
                        diagnostics = uiState.rootStatus.diagnostics,
                        onCopyDiagnostics = onCopyDiagnostics,
                    )
                }
            }
            item {
                DeviceInfoCard(deviceInfo = uiState.deviceInfo)
            }
        } else {
            if (isIndeterminateBackend) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        NoticeBanner(
                            text = strings.backendIndeterminateNotice,
                            isError = false,
                        )
                        if (!uiState.rootStatus.diagnostics.isNullOrBlank()) {
                            ExpandableDiagnosticsSection(
                                diagnostics = uiState.rootStatus.diagnostics,
                                onCopyDiagnostics = onCopyDiagnostics,
                            )
                        }
                    }
                }
            }
            item {
                QuickActionsSection(onQuickActionClick = onQuickActionClick)
            }
            item {
                DeviceInfoCard(deviceInfo = uiState.deviceInfo)
            }
            item {
                SystemIntegrityCard(
                    integrity = uiState.systemIntegrity,
                    selinuxMode = uiState.deviceInfo.selinuxMode,
                )
            }
        }
    }

    val pendingAction = uiState.pendingQuickAction
    if (pendingAction != null) {
        val label = quickActionLabel(pendingAction, strings)
        val isMock = uiState.isMockMode
        AlertDialog(
            onDismissRequest = onDismissQuickAction,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = if (isMock) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            },
            title = {
                Text(
                    text = if (isMock) strings.quickActionDialogTitleMock else strings.quickActionDialogTitleReal,
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = if (isMock) {
                        strings.quickActionDialogBodyMock(label)
                    } else {
                        strings.quickActionDialogBodyReal(label)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmQuickAction,
                    colors = if (isMock) {
                        ButtonDefaults.buttonColors()
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        )
                    },
                ) {
                    Text(if (isMock) strings.quickActionDialogConfirmMock else strings.quickActionDialogConfirmReal)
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
    isMockMode: Boolean,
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
                        text = if (isMockMode) strings.mockBadge else strings.versionBadge,
                        containerColor = if (isMockMode) ext.warningContainer else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (isMockMode) ext.warning else MaterialTheme.colorScheme.primary,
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
private fun UpdateAvailableBanner(
    tagName: String,
    onClick: () -> Unit,
) {
    val strings = LocalAppStrings.current
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = strings.updateAvailableBanner(tagName),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
    val reducedMotion = LocalReducedMotion.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val accessState = rootStatus.accessState
    val isActive = accessState == RootAccessState.GRANTED || accessState == RootAccessState.MOCK
    val isIndeterminate = accessState == RootAccessState.GRANTED && rootStatus.backend == RootBackend.INDETERMINATE
    val isWarning = accessState == RootAccessState.DENIED ||
        accessState == RootAccessState.TIMED_OUT ||
        accessState == RootAccessState.MANAGER_GRANT_REQUIRED ||
        isIndeterminate
    val isPending = accessState == RootAccessState.CHECKING ||
        accessState == RootAccessState.NEEDS_REQUEST ||
        accessState == RootAccessState.REQUESTING

    val statusTitle = when (accessState) {
        RootAccessState.GRANTED -> strings.rootActive
        RootAccessState.MOCK -> strings.rootMockActive
        RootAccessState.DENIED -> strings.rootDenied
        RootAccessState.TIMED_OUT -> strings.rootTimedOut
        RootAccessState.NEEDS_REQUEST -> strings.rootNeedsRequest
        RootAccessState.REQUESTING -> strings.rootRequesting
        RootAccessState.MANAGER_GRANT_REQUIRED -> strings.rootManagerGrant
        RootAccessState.NO_ROOT -> strings.rootNotFound
        RootAccessState.CHECKING -> strings.rootChecking
    }

    val ringColors = when {
        isActive && !isIndeterminate -> listOf(ext.ringStart, ext.ringMid, ext.ringEnd, ext.ringStart)
        isWarning -> listOf(ext.warning, ext.warning.copy(alpha = 0.7f), ext.warning)
        isPending -> listOf(ext.ringStart.copy(alpha = 0.7f), ext.ringMid.copy(alpha = 0.7f), ext.ringStart.copy(alpha = 0.7f))
        else -> listOf(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.error.copy(alpha = 0.7f), MaterialTheme.colorScheme.error)
    }

    val rawAccentTint = when {
        isActive && !isIndeterminate -> MaterialTheme.colorScheme.primary
        isWarning -> ext.warning
        isPending -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }

    val accentTint = if (reducedMotion) {
        rawAccentTint
    } else {
        val animated by animateColorAsState(
            targetValue = rawAccentTint,
            animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
            label = "rootAccent",
        )
        animated
    }

    val targetSweep = RootDisplayFormatter.targetSweepAngle(accessState, rootStatus.backend)
    val animatedSweep = if (reducedMotion) {
        targetSweep
    } else {
        val sweepAnim = remember { Animatable(0f) }
        LaunchedEffect(targetSweep) {
            sweepAnim.animateTo(
                targetValue = targetSweep,
                animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            )
        }
        sweepAnim.value
    }

    val glowPulse = if (!reducedMotion && isActive && !isIndeterminate && isResumed) {
        val infiniteTransition = rememberInfiniteTransition(label = "rootGlow")
        val alpha by infiniteTransition.animateFloat(
            initialValue = 0.36f,
            targetValue = 0.64f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "glowAlpha",
        )
        alpha
    } else {
        0.50f
    }

    val ringSubtitle = when {
        isIndeterminate -> strings.backendIndeterminateShort
        isActive -> RootDisplayFormatter.formatRingSubtitle(
            backend = rootStatus.backend,
            backendVersion = rootStatus.backendVersion,
            indeterminateLabel = strings.backendIndeterminateShort,
        )
        accessState == RootAccessState.MANAGER_GRANT_REQUIRED && rootStatus.detectedManagerHint != RootBackend.NONE ->
            rootStatus.detectedManagerName ?: rootStatus.detectedManagerHint.displayName
        else -> "su -c id"
    }

    val modePillText = when {
        isActive -> RootDisplayFormatter.formatModeSummary(
            workingModePrefix = strings.workingModePrefix,
            workingMode = rootStatus.workingMode,
            suVersion = rootStatus.suVersion,
            isIndeterminate = isIndeterminate,
            indeterminateLabel = strings.backendIndeterminateShort,
        )
        else -> "Magisk / KernelSU / APatch"
    }

    DeckCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val glowBaseColor = if (isActive && !isIndeterminate) {
                        ext.heroGlow.copy(alpha = (if (ext.isDark) 0.85f else 0.95f) * glowPulse)
                    } else {
                        accentTint.copy(alpha = (if (ext.isDark) 0.24f else 0.20f) * glowPulse)
                    }
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(glowBaseColor, Color.Transparent),
                            center = Offset(size.width / 2f, 116.dp.toPx()),
                            radius = 170.dp.toPx(),
                        ),
                    )
                }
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

                        drawCircle(
                            color = ext.ringTrack,
                            radius = arcDiameter / 2f,
                            center = center,
                            style = Stroke(width = strokeWidth),
                        )

                        val isFullCircle = animatedSweep >= 359.5f
                        if (isFullCircle) {
                            drawCircle(
                                color = accentTint.copy(alpha = 0.2f * (glowPulse / 0.50f)),
                                radius = arcDiameter / 2f,
                                center = center,
                                style = Stroke(width = strokeWidth + 10.dp.toPx()),
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = ringColors,
                                    center = center,
                                ),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                            )
                        } else if (animatedSweep > 0.5f) {
                            drawArc(
                                color = accentTint.copy(alpha = 0.2f),
                                startAngle = -90f,
                                sweepAngle = animatedSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth + 10.dp.toPx(), cap = StrokeCap.Round),
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = ringColors,
                                    center = center,
                                ),
                                startAngle = -90f,
                                sweepAngle = animatedSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .widthIn(max = 122.dp)
                            .padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(accentTint.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = when {
                                    isIndeterminate -> Icons.Rounded.WarningAmber
                                    isActive || isPending -> Icons.Rounded.VerifiedUser
                                    else -> Icons.Rounded.GppBad
                                },
                                contentDescription = null,
                                tint = accentTint,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = statusTitle,
                            style = if (isActive) {
                                MaterialTheme.typography.titleLarge
                            } else {
                                MaterialTheme.typography.titleMedium
                            },
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = ringSubtitle,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = if (ringSubtitle.length > 14) 11.sp else MaterialTheme.typography.labelMedium.fontSize,
                            ),
                            color = accentTint,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                StatusPill(
                    text = modePillText,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    dotColor = if (isActive && !isIndeterminate) ext.success else accentTint,
                    modifier = Modifier.padding(horizontal = 4.dp),
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                )

                if (isActive) {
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
                            valueColor = if (zygiskActive) ext.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SystemIntegrityCard(
    integrity: SystemIntegrity,
    selinuxMode: String,
) {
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
                        text = if (integrity.playIntegrityChecked) {
                            strings.integritySummaryPassed(integrity.passedPlayIntegrityCount)
                        } else {
                            strings.integritySummaryLocalOnly
                        },
                        containerColor = if (integrity.playIntegrityChecked) {
                            ext.successContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        contentColor = if (integrity.playIntegrityChecked) {
                            ext.success
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                },
            )

            if (integrity.playIntegrityChecked) {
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
            } else {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp),
                    )
                    Text(
                        text = strings.integrityLocalOnlyHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusPill(
                    text = if (integrity.zygiskActive) strings.chipZygiskActive else strings.chipZygiskInactive,
                    containerColor = if (integrity.zygiskActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (integrity.zygiskActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                StatusPill(
                    text = if (integrity.selinuxEnforcing) {
                        strings.chipSelinuxEnforcing
                    } else if (selinuxMode.equals("Permissive", ignoreCase = true)) {
                        strings.chipSelinuxPermissive
                    } else {
                        "SELinux $selinuxMode"
                    },
                    containerColor = if (integrity.selinuxEnforcing) {
                        ext.successContainer
                    } else {
                        ext.warningContainer
                    },
                    contentColor = if (integrity.selinuxEnforcing) ext.success else ext.warning,
                )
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
