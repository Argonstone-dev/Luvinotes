package com.rustvideoplayer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun SettingsScreen() {
    val viewModel: SettingsViewModel = viewModel()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val dynamicColor by viewModel.dynamicColor.collectAsStateWithLifecycle()
    val defaultDecoder by viewModel.defaultDecoder.collectAsStateWithLifecycle()
    val subtitleFontSize by viewModel.subtitleFontSize.collectAsStateWithLifecycle()
    val subtitleColor by viewModel.subtitleColor.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Settings", fontWeight = FontWeight.Medium) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow)
        )

        androidx.compose.foundation.lazy.list.LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Appearance section
            item { SettingsSection(title = "Appearance") }
            item {
                SettingsCard {
                    SettingRow(
                        title = "Theme",
                        subtitle = "Choose app theme",
                        trailing = {
                            androidx.compose.material3.DropdownMenu(
                                expanded = false,
                                onDismissRequest = {},
                                content = {}
                            ) {
                                // Simplified - would use ExposedDropdownMenuBox
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SettingsViewModel.ThemeMode.values().forEach { mode ->
                                        RadioButton(
                                            selected = themeMode == mode,
                                            onClick = { viewModel.setThemeMode(mode) },
                                            modifier = Modifier.padding(4.dp)
                                        )
                                        Text(mode.name)
                                    }
                                }
                            }
                        }
                    )
                    Divider()
                    SettingRow(
                        title = "Dynamic Color (Material You)",
                        subtitle = "Use system wallpaper colors",
                        trailing = { Switch(checked = dynamicColor, onCheckedChange = { viewModel.setDynamicColor(it) }) }
                    )
                }
            }

            // Playback section
            item { SettingsSection(title = "Playback") }
            item {
                SettingsCard {
                    SettingRow(
                        title = "Default Decoder",
                        subtitle = "Preferred decoding method",
                        trailing = {
                            // Dropdown for Hardware/Software/Auto
                        }
                    )
                    Divider()
                    SettingRow(
                        title = "Background Playback",
                        subtitle = "Continue playing when app is backgrounded",
                        trailing = { Switch(checked = true, onCheckedChange = {}) }
                    )
                    Divider()
                    SettingRow(
                        title = "Picture-in-Picture",
                        subtitle = "Enable PiP mode",
                        trailing = { Switch(checked = true, onCheckedChange = {}) }
                    )
                }
            }

            // Subtitles section
            item { SettingsSection(title = "Subtitles") }
            item {
                SettingsCard {
                    SettingRow(
                        title = "Font Size",
                        subtitle = "${subtitleFontSize.toInt()}sp",
                        trailing = {
                            androidx.compose.material3.Slider(
                                value = subtitleFontSize,
                                onValueChange = { viewModel.setSubtitleFontSize(it) },
                                valueRange = 12f..48f,
                                modifier = Modifier.width(150.dp)
                            )
                        }
                    )
                    Divider()
                    SettingRow(
                        title = "Font Color",
                        subtitle = "Subtitle text color",
                        trailing = { /* Color picker */ }
                    )
                    Divider()
                    SettingRow(
                        title = "Outline Color",
                        subtitle = "Text outline color",
                        trailing = { /* Color picker */ }
                    )
                    Divider()
                    SettingRow(
                        title = "Background",
                        subtitle = "Subtitle background color",
                        trailing = { /* Color picker */ }
                    )
                }
            }

            // Advanced section
            item { SettingsSection(title = "Advanced") }
            item {
                SettingsCard {
                    SettingRow(
                        title = "Clear Cache",
                        subtitle = "Remove thumbnails and temporary files",
                        trailing = { /* Clear cache action */ }
                    )
                    Divider()
                    SettingRow(
                        title = "Reset Settings",
                        subtitle = "Restore all settings to defaults",
                        trailing = { /* Reset action */ }
                    )
                    Divider()
                    SettingRow(
                        title = "About",
                        subtitle = "Version 1.0.0",
                        trailing = {}
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsSection(title: String) {
    Text(text = title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth())
}

@Composable
fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
fun SettingRow(title: String, subtitle: String, trailing: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column { 
            Text(text = title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge)
            Text(text = subtitle, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

class SettingsViewModel : androidx.lifecycle.ViewModel() {
    enum class ThemeMode { System, Light, Dark, Amoled }
    enum class DecoderMode { Auto, Hardware, Software }

    private val prefs = androidx.lifecycle.viewmodel.compose.viewModelScope.coroutineContext[androidx.lifecycle.ViewModelStoreOwner]?.let { (it as android.app.Application).getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    
    val themeMode = androidx.datastore.preferences.core.PreferencesDataStoreFactory.create("theme_mode", ThemeMode.System)
    val dynamicColor = androidx.datastore.preferences.core.PreferencesDataStoreFactory.create("dynamic_color", true)
    val defaultDecoder = androidx.datastore.preferences.core.PreferencesDataStoreFactory.create("default_decoder", DecoderMode.Auto)
    val subtitleFontSize = androidx.datastore.preferences.core.PreferencesDataStoreFactory.create("subtitle_font_size", 24f)
    val subtitleColor = androidx.datastore.preferences.core.PreferencesDataStoreFactory.create("subtitle_color", 0xFFFFFFFF)

    fun setThemeMode(mode: ThemeMode) { /* save */ }
    fun setDynamicColor(enabled: Boolean) { /* save */ }
    fun setDefaultDecoder(mode: DecoderMode) { /* save */ }
    fun setSubtitleFontSize(size: Float) { /* save */ }
}