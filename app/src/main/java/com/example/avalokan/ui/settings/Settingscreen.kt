/*
 * Copyright (C) 2026 Samrat Parajuli
 *
 * This file is part of Avalokan.
 *
 * Avalokan is free software: you can redistribute it and/or modify it under
 * the terms of the GNU Affero General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version.
 *
 * Avalokan is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. See the GNU Affero General Public License for
 * more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with Avalokan. If not, see <https://www.gnu.org/licenses/>.
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.example.avalokan.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.avalokan.BuildConfig
import com.example.avalokan.R
import com.example.avalokan.data.local.PreferencesStore
import com.example.avalokan.ui.common.openUrlInBrowser
import com.example.avalokan.ui.components.CircleIconButton
import com.example.avalokan.ui.theme.AvalokanTheme
import com.example.avalokan.ui.theme.Spacing
import com.example.avalokan.ui.theme.StandardCardShape

private const val SOURCE_CODE_URL = "https://github.com/SamratVsn/Avalokan"
private const val LICENCE_URL = "https://www.gnu.org/licenses/agpl-3.0.html"
private const val THIRD_PARTY_NOTICES_URL =
    "https://github.com/SamratVsn/Avalokan/blob/master/THIRD_PARTY_NOTICES.md"

@Composable
fun SettingsScreen(
    onBackClick: () -> Unit = {},
    onEditProfileClick: () -> Unit = {},
    onSecurityClick: () -> Unit = {},
    onAddPlaceClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    onLoginClick: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.onNotificationsToggle(granted) }
    val onSendSuggestions = {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            putExtra(Intent.EXTRA_SUBJECT, "App Suggestion: Nepal Heritage Explorer")
        }
        context.startActivity(Intent.createChooser(intent, "Send suggestion"))
    }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }
    var showLicencesDialog by rememberSaveable { mutableStateOf(false) }
    if (showAboutDialog) {
        AboutDialog(onDismiss = { showAboutDialog = false })
    }
    if (showLicencesDialog) {
        OpenSourceLicencesDialog(onDismiss = { showLicencesDialog = false })
    }

    fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

    SettingsContent(
        uiState = uiState,
        notificationsGranted = hasNotificationPermission(),
        onNotificationsChange = { wantOn ->
            if (!wantOn || hasNotificationPermission()) {
                viewModel.onNotificationsToggle(wantOn)
            } else {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onThemeCycle = {
            val next = when (uiState.themeChoice) {
                PreferencesStore.THEME_SYSTEM -> PreferencesStore.THEME_LIGHT
                PreferencesStore.THEME_LIGHT -> PreferencesStore.THEME_DARK
                else -> PreferencesStore.THEME_SYSTEM
            }
            viewModel.onThemeChoice(next)
        },
        onClearCache = viewModel::clearCachedData,
        onResetSettings = viewModel::resetSettings,
        onSendSuggestions = onSendSuggestions,
        onAboutClick = { showAboutDialog = true },
        onLicencesClick = { showLicencesDialog = true },
        onLogoutClick = onLogoutClick,
        onLoginClick = onLoginClick,
        onBackClick = onBackClick,
        onEditProfileClick = onEditProfileClick,
        onSecurityClick = onSecurityClick,
        onAddPlaceClick = onAddPlaceClick
    )
}

@Composable
private fun SettingsContent(
    uiState: SettingsUiState,
    notificationsGranted: Boolean,
    onNotificationsChange: (Boolean) -> Unit,
    onThemeCycle: () -> Unit,
    onBackClick: () -> Unit,
    onEditProfileClick: () -> Unit,
    onSecurityClick: () -> Unit,
    onAddPlaceClick: () -> Unit = {},
    onClearCache: () -> Unit,
    onResetSettings: () -> Unit,
    onSendSuggestions: () -> Unit,
    onAboutClick: () -> Unit,
    onLicencesClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onLoginClick: () -> Unit
) {
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(bottom = Spacing.extraLarge)
    ) {
        Spacer(Modifier.height(Spacing.extraSmall))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.sidePadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                onClick = onBackClick,
                containerSize = 36.dp,
                iconSize = 16.dp
            )
            Text(
                text = stringResource(R.string.settings),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier.weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AccountSetting(
                isLoggedIn = uiState.isLoggedIn,
                notificationsChecked = uiState.notificationsEnabled && notificationsGranted,
                onNotificationsChange = onNotificationsChange,
                onEditProfileClick = onEditProfileClick,
                onSecurityClick = onSecurityClick,
                modifier = Modifier.padding(horizontal = Spacing.sidePadding)
            )
            AppearanceSection(
                themeChoice = uiState.themeChoice,
                onThemeCycle = onThemeCycle,
                modifier = Modifier.padding(horizontal = Spacing.sidePadding)
            )
            PlacesSection(
                onAddPlaceClick = onAddPlaceClick,
                modifier = Modifier.padding(horizontal = Spacing.sidePadding)
            )
            SuppNFeed(
                onSendSuggestions = onSendSuggestions,
                onAboutClick = onAboutClick,
                onLicencesClick = onLicencesClick,
                modifier = Modifier.padding(horizontal = Spacing.sidePadding)
            )
            StorageSection(
                onClearCache = { showClearDialog = true },
                onResetSettings = { showResetDialog = true },
                modifier = Modifier.padding(horizontal = Spacing.sidePadding)
            )
            if (uiState.isLoggedIn) {
                SettingCard(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    iconBg = MaterialTheme.colorScheme.errorContainer,
                    iconTint = MaterialTheme.colorScheme.error,
                    settingName = stringResource(R.string.logOut),
                    nameColor = MaterialTheme.colorScheme.error,
                    onClick = { showLogoutDialog = true },
                    modifier = Modifier.padding(horizontal = Spacing.sidePadding)
                )
            } else {
                SettingCard(
                    icon = Icons.AutoMirrored.Filled.Login,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.primary,
                    settingName = stringResource(R.string.logIn),
                    nameColor = MaterialTheme.colorScheme.primary,
                    onClick = onLoginClick,
                    modifier = Modifier.padding(horizontal = Spacing.sidePadding)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Crafted with ❤ for Nepal's Heritage",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Text(
            text = stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        if (showClearDialog) {
            AlertDialog(
                onDismissRequest = { showClearDialog = false },
                title = { Text(text = "Clear cached data?") },
                text = { Text(text = "Downloaded places and stories will be removed and re-fetched from the server. Places you added stay on this device.") },
                confirmButton = {
                    TextButton(onClick = {
                        showClearDialog = false
                        onClearCache()
                    }) { Text(text = "Clear") }
                },
                dismissButton = {
                    TextButton(onClick = { showClearDialog = false }) { Text(text = "Cancel") }
                }
            )
        }
        if (showResetDialog) {
            AlertDialog(
                onDismissRequest = { showResetDialog = false },
                title = { Text(text = "Reset all settings?") },
                text = { Text(text = "Theme, notifications, avatar and saved places return to defaults. Places you added stay on this device.") },
                confirmButton = {
                    TextButton(onClick = {
                        showResetDialog = false
                        onResetSettings()
                    }) { Text(text = "Reset") }
                },
                dismissButton = {
                    TextButton(onClick = { showResetDialog = false }) { Text(text = "Cancel") }
                }
            )
        }
        if (showLogoutDialog) {
            AlertDialog(
                onDismissRequest = { showLogoutDialog = false },
                title = { Text(text = "Log out?") },
                text = { Text(text = "You will be signed out on this device.") },
                confirmButton = {
                    TextButton(onClick = {
                        showLogoutDialog = false
                        onLogoutClick()
                    }) { Text(text = "Log out") }
                },
                dismissButton = {
                    TextButton(onClick = { showLogoutDialog = false }) { Text(text = "Cancel") }
                }
            )
        }
    }
}

@Composable
private fun PlacesSection(
    onAddPlaceClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.places_section).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(
            shape = StandardCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            SettingRow(
                icon = Icons.Default.Place,
                iconBg = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.primary,
                name = stringResource(R.string.add_place_title),
                onClick = onAddPlaceClick
            )
        }
    }
}

@Composable
private fun StorageSection(
    onClearCache: () -> Unit,
    onResetSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Storage & Data".uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(
            shape = StandardCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column {
                SettingRow(
                    icon = Icons.Default.Delete,
                    iconBg = MaterialTheme.colorScheme.errorContainer,
                    iconTint = MaterialTheme.colorScheme.error,
                    name = "Clear cached data",
                    onClick = onClearCache
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                )
                SettingRow(
                    icon = Icons.Default.Refresh,
                    iconBg = MaterialTheme.colorScheme.errorContainer,
                    iconTint = MaterialTheme.colorScheme.error,
                    name = "Reset all settings",
                    onClick = onResetSettings
                )
            }
        }
    }
}

@Composable
private fun AccountSetting(
    isLoggedIn: Boolean,
    notificationsChecked: Boolean,
    onNotificationsChange: (Boolean) -> Unit,
    onEditProfileClick: () -> Unit,
    onSecurityClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.account).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(
            shape = StandardCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column {
                if (isLoggedIn) {
                    SettingRow(
                        icon = Icons.Default.Person,
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.primary,
                        name = stringResource(R.string.editProfile),
                        onClick = onEditProfileClick
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    )
                    SettingRow(
                        icon = Icons.Default.Shield,
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.primary,
                        name = stringResource(R.string.security),
                        onClick = onSecurityClick
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(32.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.notifications),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = notificationsChecked,
                        onCheckedChange = onNotificationsChange
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearanceSection(
    themeChoice: String,
    onThemeCycle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = when (themeChoice) {
        PreferencesStore.THEME_LIGHT -> "Light"
        PreferencesStore.THEME_DARK -> "Dark"
        else -> "System"
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Appearance".uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(
            shape = StandardCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable(onClick = onThemeCycle)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(32.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun SuppNFeed(
    onSendSuggestions: () -> Unit,
    onAboutClick: () -> Unit,
    onLicencesClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.suppNFe).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(
            shape = StandardCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column {
                SettingRow(
                    icon = Icons.Default.Lightbulb,
                    iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    name = stringResource(R.string.sendSugRep),
                    onClick = onSendSuggestions
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                )
                SettingRow(
                    icon = Icons.Default.Info,
                    iconBg = MaterialTheme.colorScheme.surfaceVariant,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    name = stringResource(R.string.appVersion),
                    trailing = BuildConfig.VERSION_NAME,
                    onClick = onAboutClick
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                )
                SettingRow(
                    icon = Icons.Default.Code,
                    iconBg = MaterialTheme.colorScheme.surfaceVariant,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    name = stringResource(R.string.open_source_licences),
                    onClick = onLicencesClick
                )
            }
        }
    }
}

@Composable
private fun SettingCard(
    icon: ImageVector,
    settingName: String,
    modifier: Modifier = Modifier,
    iconBg: Color = MaterialTheme.colorScheme.errorContainer,
    iconTint: Color = MaterialTheme.colorScheme.error,
    nameColor: Color = MaterialTheme.colorScheme.error,
    onClick: () -> Unit = {}
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = StandardCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(32.dp)
                    .background(color = iconBg, shape = RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(16.dp))
            }
            Text(
                text = settingName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = nameColor,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    name: String,
    trailing: String? = null,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(32.dp)
                .background(color = iconBg, shape = RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(16.dp))
        }
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun OpenSourceLicencesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.open_source_licences)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.licence_copyright),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.licence_summary),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(R.string.licence_third_party),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = { context.openUrlInBrowser(LICENCE_URL) },
                    contentPadding = PaddingValues(0.dp)
                ) { Text(text = stringResource(R.string.view_licence)) }
                TextButton(
                    onClick = { context.openUrlInBrowser(SOURCE_CODE_URL) },
                    contentPadding = PaddingValues(0.dp)
                ) { Text(text = stringResource(R.string.view_source)) }
                TextButton(
                    onClick = { context.openUrlInBrowser(THIRD_PARTY_NOTICES_URL) },
                    contentPadding = PaddingValues(0.dp)
                ) { Text(text = stringResource(R.string.third_party_notices)) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.close_action)) }
        }
    )
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Avalokan") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.avalokansplash),
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                    tint = Color.Unspecified
                )
                Text(
                    text = "Nepal Heritage Explorer",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Crafted with ♥ for Nepal's Heritage. Heritage data syncs from Firestore and stays available offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.licence_about_line),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(text = "Close") }
        }
    )
}

@Preview
@Composable
private fun SettingsPreview() {
    AvalokanTheme {
        SettingsContent(
            uiState = SettingsUiState(isLoggedIn = true),
            notificationsGranted = true,
            onNotificationsChange = {},
            onThemeCycle = {},
            onBackClick = {},
            onEditProfileClick = {},
            onSecurityClick = {},
            onAddPlaceClick = {},
            onClearCache = {},
            onResetSettings = {},
            onSendSuggestions = {},
            onAboutClick = {},
            onLicencesClick = {},
            onLogoutClick = {},
            onLoginClick = {}
        )
    }
}
