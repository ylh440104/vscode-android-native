package dev.ylh.vscode.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.theme.VsColors
import java.io.File
import kotlin.ranges.ClosedFloatingPointRange

@Composable
fun SettingsPane(state: AppState, modifier: Modifier) {
    val settings = state.settings
    var query by remember { mutableStateOf("") }
    Column(modifier = modifier.fillMaxSize().background(VsColors.editorBackground)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(35.dp).background(VsColors.sideBarBackground),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Settings",
                color = VsColors.foreground,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 14.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Box(
                modifier = Modifier
                    .width(320.dp)
                    .background(VsColors.inputBackground)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                if (query.isEmpty()) {
                    Text(text = "Search settings", color = VsColors.inputPlaceholder, fontSize = 12.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = VsColors.inputForeground, fontSize = 12.sp),
                    cursorBrush = SolidColor(VsColors.cursor),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier.size(34.dp).clickable { state.settingsVisible = false },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close Settings",
                    tint = VsColors.foreground,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 10.dp)) {
            SettingsSection("Editor", query)
            if (matches(query, "Font Size", "Controls the font size in pixels")) {
                SettingsSliderRow(
                    title = "Font Size",
                    description = "Controls the font size in pixels.",
                    value = settings.fontSize.toFloat(),
                    range = 9f..24f,
                    steps = 14
                ) { settings.updateFontSize(it.toInt()) }
            }
            if (matches(query, "Tab Size", "The number of spaces a tab is equal to")) {
                SettingsChoiceRow(
                    title = "Tab Size",
                    description = "The number of spaces a tab is equal to.",
                    options = listOf(2, 4, 8),
                    selected = settings.tabSize
                ) { settings.updateTabSize(it) }
            }
            if (matches(query, "Word Wrap", "Controls how lines should wrap")) {
                SettingsSwitchRow(
                    title = "Word Wrap",
                    description = "Controls how lines should wrap.",
                    checked = settings.wordWrap
                ) { settings.updateWordWrap(it) }
            }
            if (matches(query, "Line Numbers", "Controls the display of line numbers")) {
                SettingsSwitchRow(
                    title = "Line Numbers",
                    description = "Controls the display of line numbers.",
                    checked = settings.lineNumbers
                ) { settings.updateLineNumbers(it) }
            }
            if (matches(query, "Minimap", "Controls whether the editor shows a minimap")) {
                SettingsSwitchRow(
                    title = "Minimap",
                    description = "Controls whether the editor shows a minimap.",
                    checked = settings.minimap
                ) { settings.updateMinimap(it) }
            }
            if (matches(query, "Bracket Pair Colorization", "Controls whether bracket pair colorization is enabled")) {
                SettingsSwitchRow(
                    title = "Bracket Pair Colorization",
                    description = "Controls whether bracket pair colorization is enabled.",
                    checked = settings.bracketPairColorization
                ) { settings.updateBracketPairColorization(it) }
            }
            SettingsSection("Workbench", query)
            if (matches(query, "Breadcrumbs", "Controls whether breadcrumbs are shown below the tabs")) {
                SettingsSwitchRow(
                    title = "Breadcrumbs",
                    description = "Controls whether breadcrumbs are shown below the tabs.",
                    checked = settings.breadcrumbs
                ) { settings.updateBreadcrumbs(it) }
            }
            if (matches(query, "Auto Save", "Controls whether files are saved automatically")) {
                SettingsSwitchRow(
                    title = "Auto Save",
                    description = "Controls whether files are saved automatically.",
                    checked = settings.autoSave
                ) { settings.updateAutoSave(it) }
            }
            SettingsSection("Terminal", query)
            if (matches(query, "Terminal Font Size", "Controls the font size of the integrated terminal")) {
                SettingsSliderRow(
                    title = "Terminal Font Size",
                    description = "Controls the font size of the integrated terminal.",
                    value = settings.terminalFontSize.toFloat(),
                    range = 9f..22f,
                    steps = 12
                ) { settings.updateTerminalFontSize(it.toInt()) }
            }
            if (matches(query, "Shell", "The shell used by the integrated terminal")) {
                SettingsTextRow(
                    title = "Terminal Shell",
                    description = "The shell used by the integrated terminal."
                )
            }
            SettingsSection("About", query)
            if (matches(query, "About Version", "Visual Studio Code version information")) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Visual Studio Code", color = VsColors.foreground, fontSize = 13.sp)
                        Text(text = "Version 1.150.0   Native Android build", color = VsColors.description, fontSize = 11.sp)
                    }
                    TextButton(onClick = { state.aboutVisible = true }) {
                        Text(text = "Details", color = VsColors.focusBorder, fontSize = 12.sp)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = {
                    val folder = File(state.workspace.root, ".vscode")
                    folder.mkdirs()
                    val file = File(folder, "settings.json")
                    file.writeText(state.settings.toJson())
                    state.workspace.refresh()
                    state.open(file)
                }) {
                    Text(text = "Edit in settings.json", color = VsColors.focusBorder, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.width(12.dp))
                TextButton(onClick = { state.settings.reset() }) {
                    Text(text = "Reset to Defaults", color = VsColors.focusBorder, fontSize = 12.sp)
                }
            }
        }
    }
}

private fun matches(query: String, title: String, description: String): Boolean {
    if (query.isBlank()) {
        return true
    }
    return title.contains(query, ignoreCase = true) || description.contains(query, ignoreCase = true)
}

@Composable
private fun SettingsSection(title: String, query: String) {
    if (query.isNotBlank()) {
        return
    }
    Text(
        text = title.uppercase(),
        color = VsColors.description,
        fontSize = 11.sp,
        letterSpacing = 1.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsSwitchRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = VsColors.foreground, fontSize = 13.sp)
            Text(text = description, color = VsColors.description, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingsTextRow(title: String, description: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = VsColors.foreground, fontSize = 13.sp)
            Text(text = description, color = VsColors.description, fontSize = 11.sp)
        }
        Text(text = "/system/bin/sh", color = VsColors.inputForeground, fontSize = 12.sp)
    }
}

@Composable
private fun SettingsChoiceRow(title: String, description: String, options: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = VsColors.foreground, fontSize = 13.sp)
            Text(text = description, color = VsColors.description, fontSize = 11.sp)
        }
        Row {
            options.forEach { option ->
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .background(if (option == selected) VsColors.focusBorder else VsColors.inputBackground)
                        .clickable { onSelect(option) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = option.toString(),
                        color = if (option == selected) VsColors.badgeForeground else VsColors.foreground,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSliderRow(
    title: String,
    description: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        Text(text = title, color = VsColors.foreground, fontSize = 13.sp)
        Text(text = description, color = VsColors.description, fontSize = 11.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = value,
                onValueChange = onChange,
                valueRange = range,
                steps = steps,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(text = value.toInt().toString(), color = VsColors.foreground, fontSize = 12.sp)
        }
    }
}
