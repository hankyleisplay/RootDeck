package com.hankyleisplay.rootdeck.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hankyleisplay.rootdeck.BuildConfig
import com.hankyleisplay.rootdeck.domain.model.AppLanguage
import com.hankyleisplay.rootdeck.domain.model.AppSettings
import com.hankyleisplay.rootdeck.domain.model.ThemeMode
import com.hankyleisplay.rootdeck.ui.components.DeckCard
import com.hankyleisplay.rootdeck.ui.components.StatusPill
import com.hankyleisplay.rootdeck.ui.i18n.LocalAppStrings
import com.hankyleisplay.rootdeck.ui.state.UpdateStatusFeedback
import com.hankyleisplay.rootdeck.ui.state.UpdateUiState
import com.hankyleisplay.rootdeck.ui.theme.MonospaceTextStyle
import com.hankyleisplay.rootdeck.ui.theme.RootDeckThemeDefaults

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onThemeModeSelect: (ThemeMode) -> Unit,
    onLanguageSelect: (AppLanguage) -> Unit,
    onUseMockModeSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    updateUiState: UpdateUiState = UpdateUiState(),
    onAutoCheckUpdatesChange: (Boolean) -> Unit = {},
    onCheckUpdatesNow: () -> Unit = {},
    onCopyDiagnosticsReport: () -> Unit = {},
) {
    val strings = LocalAppStrings.current
    val ext = RootDeckThemeDefaults.colors
    var showLicenseDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = strings.settingsSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Runtime Mode (Real Root vs Mock Demo)
        item {
            DeckCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsSectionHeader(
                        icon = Icons.Rounded.Terminal,
                        title = strings.runtimeModeSection,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val modes = listOf(
                            Triple(false, strings.runtimeModeReal, Icons.Rounded.VerifiedUser),
                            Triple(true, strings.runtimeModeMock, Icons.Rounded.Science),
                        )
                        modes.forEachIndexed { index, (isMock, label, icon) ->
                            val selected = settings.useMockMode == isMock
                            SegmentedButton(
                                selected = selected,
                                onClick = { onUseMockModeSelect(isMock) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    activeContentColor = MaterialTheme.colorScheme.primary,
                                    inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    inactiveBorderColor = ext.cardBorder,
                                ),
                                icon = {
                                    SegmentedButtonDefaults.Icon(active = selected) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                                        )
                                    }
                                },
                            ) {
                                Text(text = label, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                    Text(
                        text = strings.runtimeModeHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // App Updates (GitHub Releases, optional & user-confirmed)
        item {
            DeckCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsSectionHeader(
                        icon = Icons.Rounded.SystemUpdate,
                        title = strings.updateSection,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.autoCheckUpdatesTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = strings.autoCheckUpdatesHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = settings.autoCheckUpdates,
                            onCheckedChange = onAutoCheckUpdatesChange,
                        )
                    }
                    HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val feedbackText = when (val fb = updateUiState.statusFeedback) {
                            UpdateStatusFeedback.Idle -> ""
                            is UpdateStatusFeedback.UpToDate -> strings.updateUpToDate(fb.version)
                            is UpdateStatusFeedback.Available -> strings.updateAvailableBanner(fb.tagName)
                            is UpdateStatusFeedback.Error -> fb.message
                        }
                        val feedbackColor = when (updateUiState.statusFeedback) {
                            is UpdateStatusFeedback.Available -> MaterialTheme.colorScheme.primary
                            is UpdateStatusFeedback.Error -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(
                            text = if (updateUiState.isChecking) strings.checkingUpdatesLabel else feedbackText,
                            style = MaterialTheme.typography.bodySmall,
                            color = feedbackColor,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        OutlinedButton(
                            onClick = onCheckUpdatesNow,
                            enabled = !updateUiState.isChecking,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            if (updateUiState.isChecking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(strings.checkUpdatesNowButton)
                        }
                    }
                }
            }
        }

        // Appearance
        item {
            DeckCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsSectionHeader(
                        icon = Icons.Rounded.Palette,
                        title = strings.appearanceSection,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = strings.themeModeTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val options = listOf(
                            Triple(ThemeMode.DARK, strings.themeDark, Icons.Rounded.DarkMode),
                            Triple(ThemeMode.LIGHT, strings.themeLight, Icons.Rounded.LightMode),
                            Triple(ThemeMode.SYSTEM, strings.themeSystem, Icons.Rounded.SettingsBrightness),
                        )
                        options.forEachIndexed { index, (mode, label, icon) ->
                            val selected = settings.themeMode == mode
                            SegmentedButton(
                                selected = selected,
                                onClick = { onThemeModeSelect(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    activeContentColor = MaterialTheme.colorScheme.primary,
                                    inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    inactiveBorderColor = ext.cardBorder,
                                ),
                                icon = {
                                    SegmentedButtonDefaults.Icon(active = selected) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                                        )
                                    }
                                },
                            ) {
                                Text(text = label, maxLines = 1)
                            }
                        }
                    }
                    Text(
                        text = strings.themeModeHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Language
        item {
            DeckCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsSectionHeader(
                        icon = Icons.Rounded.Language,
                        title = strings.languageSection,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val languages = listOf(
                            AppLanguage.ZH_TW to strings.languageZhTw,
                            AppLanguage.EN to strings.languageEn,
                        )
                        languages.forEachIndexed { index, (lang, label) ->
                            val selected = settings.language == lang
                            SegmentedButton(
                                selected = selected,
                                onClick = { onLanguageSelect(lang) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = languages.size),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    activeContentColor = MaterialTheme.colorScheme.primary,
                                    inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    inactiveBorderColor = ext.cardBorder,
                                ),
                            ) {
                                Text(text = label, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Text(
                        text = strings.languageHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Privacy & Security
        item {
            DeckCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SettingsSectionHeader(
                        icon = Icons.Rounded.Shield,
                        title = strings.privacySection,
                        tint = ext.success,
                    )
                    PrincipleItem(
                        icon = Icons.Rounded.Lock,
                        title = strings.principleLocalFirst,
                        description = strings.principleLocalFirstDesc,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.5f))
                    PrincipleItem(
                        icon = Icons.Rounded.Shield,
                        title = strings.principleNoTracking,
                        description = strings.principleNoTrackingDesc,
                        tint = ext.success,
                    )
                    HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.5f))
                    PrincipleItem(
                        icon = Icons.Rounded.Terminal,
                        title = strings.principleWhitelistShell,
                        description = strings.principleWhitelistShellDesc,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }

        // Supported Root Backends
        item {
            DeckCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SettingsSectionHeader(
                        icon = Icons.Rounded.VerifiedUser,
                        title = strings.supportedRootSection,
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                    strings.supportedRootItems.forEach { itemText ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            Text(
                                text = itemText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Diagnostics report (always available, not tied to error states)
        item {
            DeckCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsSectionHeader(
                        icon = Icons.Rounded.BugReport,
                        title = strings.diagnosticsSectionTitle,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = strings.diagnosticsSectionDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onCopyDiagnosticsReport,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = strings.copyDiagnosticsButton)
                    }
                }
            }
        }

        // About
        item {
            DeckCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SettingsSectionHeader(
                            icon = Icons.Rounded.Info,
                            title = strings.aboutSection,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        StatusPill(
                            text = "v${BuildConfig.VERSION_NAME}",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary,
                        )
                    }
                    AboutInfoRow(strings.aboutVersionLabel, "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", monospace = true)
                    AboutInfoRow(strings.aboutLicenseLabel, "GNU GPL v3.0", monospace = true)
                    AboutInfoRow(strings.aboutRepoLabel, "hankyleisplay/RootDeck", monospace = true)
                    AboutInfoRow(strings.aboutSeriesLabel, strings.aboutSeriesValue, monospace = false)
                    Spacer(modifier = Modifier.height(2.dp))
                    OutlinedButton(
                        onClick = { showLicenseDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Gavel,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.aboutLicenseButton)
                    }
                }
            }
        }
    }

    if (showLicenseDialog) {
        AlertDialog(
            onDismissRequest = { showLicenseDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text(strings.licenseDialogTitle) },
            text = {
                Text(
                    text = strings.licenseDialogBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(onClick = { showLicenseDialog = false }) {
                    Text(strings.closeButton)
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionHeader(
    icon: ImageVector,
    title: String,
    tint: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun PrincipleItem(
    icon: ImageVector,
    title: String,
    description: String,
    tint: Color,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AboutInfoRow(
    label: String,
    value: String,
    monospace: Boolean,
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
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = if (monospace) MonospaceTextStyle else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
