@file:OptIn(ExperimentalMaterial3Api::class)

package com.rustvideoplayer.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rustvideoplayer.RustVideoPlayerApp
import com.rustvideoplayer.ui.components.ChoiceDialog
import com.rustvideoplayer.ui.theme.ThemeMode
import uniffi.player_core.coreVersion

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = (context.applicationContext as RustVideoPlayerApp).settings
    var showThemeDialog by remember { mutableStateOf(false) }
    var cleared by remember { mutableStateOf(false) }

    // Kalau library native gagal dimuat, About tetap jalan.
    val versionText = remember {
        try {
            coreVersion()
        } catch (t: Throwable) {
            "unavailable"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            SectionTitle("Appearance")
            SettingRow(
                title = "Theme",
                subtitle = settings.themeMode.name,
                modifier = Modifier.clickable { showThemeDialog = true }
            )
            SettingRow(
                title = "Dynamic color (Android 12+)",
                subtitle = "Use wallpaper colors",
                trailing = {
                    Switch(
                        checked = settings.dynamicColor,
                        onCheckedChange = { settings.updateDynamicColor(it) }
                    )
                }
            )

            SectionTitle("Playback")
            SettingRow(
                title = "Picture-in-picture",
                subtitle = "Keep video in a small window when leaving the app",
                trailing = {
                    Switch(
                        checked = settings.pipEnabled,
                        onCheckedChange = { settings.updatePipEnabled(it) }
                    )
                }
            )
            SettingRow(
                title = "Clear resume positions",
                subtitle = if (cleared) "Cleared" else "Forget where you stopped in every video",
                modifier = Modifier.clickable {
                    settings.clearAllPositions()
                    cleared = true
                }
            )

            SectionTitle("Subtitles")
            SettingRow(
                title = "Font size",
                subtitle = "${settings.subtitleSize.toInt()} sp (external .srt/.vtt)"
            )
            Slider(
                value = settings.subtitleSize,
                onValueChange = { settings.updateSubtitleSize(it) },
                valueRange = 12f..32f,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            SectionTitle("About")
            SettingRow(title = "Version", subtitle = "1.0.0")
            SettingRow(title = "Rust core", subtitle = versionText)
        }
    }

    if (showThemeDialog) {
        val modes = ThemeMode.values().toList()
        ChoiceDialog(
            title = "Theme",
            options = modes.map { it.name },
            selectedIndex = modes.indexOf(settings.themeMode),
            onSelect = {
                settings.updateThemeMode(modes[it])
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
    )
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailing()
    }
}
