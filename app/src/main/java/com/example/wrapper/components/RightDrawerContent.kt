package com.example.wrapper.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppThemeMode

@Composable
fun RightDrawerContent(
    themeMode: AppThemeMode,
    onCycleTheme: () -> Unit,
    onToggleReaderMode: () -> Unit,
    desktopMode: Boolean,
    onToggleDesktopMode: () -> Unit,
    adblockEnabled: Boolean,
    onToggleAdblock: () -> Unit,
    cookieBlockerEnabled: Boolean,
    onToggleCookieBlocker: () -> Unit,
    backgroundPlaybackEnabled: Boolean,
    onToggleBackgroundPlayback: () -> Unit,
    jsEnabled: Boolean,
    onToggleJs: () -> Unit,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onOpenExternal: () -> Unit,
    onOpenUserscripts: () -> Unit,
    onOpenCustomCss: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val scrollState = rememberScrollState()

    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .width(310.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.quick_settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.settings_title),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Reader Mode
                QuickActionButton(
                    icon = Icons.Filled.ChromeReaderMode,
                    title = stringResource(R.string.reader_mode),
                    onClick = onToggleReaderMode
                )

                // 1-Click Theme Toggle Button (cycles System -> Light -> Dark)
                val (themeText, themeIcon) = when (themeMode) {
                    AppThemeMode.SYSTEM -> Pair(stringResource(R.string.theme_system), Icons.Filled.BrightnessAuto)
                    AppThemeMode.LIGHT -> Pair(stringResource(R.string.theme_light), Icons.Filled.LightMode)
                    AppThemeMode.DARK -> Pair(stringResource(R.string.theme_dark), Icons.Filled.DarkMode)
                }
                QuickActionButton(
                    icon = themeIcon,
                    title = themeText,
                    onClick = onCycleTheme
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                // Toggle Toggles
                QuickToggleItem(
                    icon = Icons.Filled.DesktopWindows,
                    title = stringResource(R.string.desktop_mode),
                    checked = desktopMode,
                    onCheckedChange = { onToggleDesktopMode() }
                )

                QuickToggleItem(
                    icon = Icons.Filled.Security,
                    title = stringResource(R.string.adblock),
                    checked = adblockEnabled,
                    onCheckedChange = { onToggleAdblock() }
                )

                QuickToggleItem(
                    icon = Icons.Filled.Cookie,
                    title = stringResource(R.string.cookie_footer_block),
                    checked = cookieBlockerEnabled,
                    onCheckedChange = { onToggleCookieBlocker() }
                )

                QuickToggleItem(
                    icon = Icons.Filled.Headphones,
                    title = stringResource(R.string.background_playback),
                    checked = backgroundPlaybackEnabled,
                    onCheckedChange = { onToggleBackgroundPlayback() }
                )

                QuickToggleItem(
                    icon = Icons.Filled.Code,
                    title = stringResource(R.string.javascript),
                    checked = jsEnabled,
                    onCheckedChange = { onToggleJs() }
                )

                QuickToggleItem(
                    icon = Icons.Filled.Fullscreen,
                    title = stringResource(R.string.fullscreen),
                    checked = isFullscreen,
                    onCheckedChange = { onToggleFullscreen() }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                // Userscripts & CSS & External Browser
                QuickActionButton(
                    icon = Icons.Filled.Javascript,
                    title = stringResource(R.string.userscripts),
                    onClick = onOpenUserscripts
                )

                QuickActionButton(
                    icon = Icons.Filled.Css,
                    title = stringResource(R.string.custom_css),
                    onClick = onOpenCustomCss
                )

                QuickActionButton(
                    icon = Icons.Filled.OpenInBrowser,
                    title = stringResource(R.string.open_external),
                    onClick = onOpenExternal
                )
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun QuickToggleItem(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
